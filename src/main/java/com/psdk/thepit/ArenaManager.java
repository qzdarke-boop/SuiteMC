package com.psdk.thepit;

import com.psdk.PSDK;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public class ArenaManager {

    // Cores legacy RGB geradas manualmente para evitar conflito de versões do Adventure.
    private static final String RED = hex("#FF0000");
    private static final String GOLD = hex("#fcc850");
    private static final String GRAY = hex("#a4a4a4");
    private static final String GREEN = hex("#10fc46");

    private static String hex(String value) {
        String h = value.charAt(0) == '#' ? value.substring(1) : value;
        StringBuilder out = new StringBuilder("§x");
        for (char c : h.toCharArray()) out.append('§').append(c);
        return out.toString();
    }

    // ── Save snapshot ──────────────────────────────────────────────────────
    // O scanner usa orçamento por tempo em vez de um limite fixo de 8k/tick:
    // em máquinas rápidas ele avança muito mais; em máquinas lentas ele para
    // antes de monopolizar a main thread.
    private static final long SAVE_TICK_BUDGET_NANOS = 30_000_000L; // ~30ms/tick
    private static final int SAVE_MAX_BLOCKS_PER_TICK = 100_000;
    private static final int SAVE_ROWS_PER_QUEUE_BATCH = 4096;
    private static final int SAVE_QUEUE_BATCH_CAPACITY = 64; // ~262k blocos em trânsito

    // SQLite: executeBatch grande + commits bem menos frequentes. O snapshot é
    // montado em arena_blocks_next (sem PK) e trocado atomically no final.
    private static final int DB_BATCH_SIZE = 10_000;
    private static final int DB_COMMIT_EVERY = 25_000;

    // ── Regen (reset) ────────────────────────────────────────────────────────
    // Orçamento de tempo por tick para aplicar blocos: a main thread processa o
    // máximo que conseguir dentro deste limite e cede o resto do tick ao servidor.
    // Adaptativo => o mais rápido possível sem causar lag, independente do tamanho.
    private static final long RESET_TICK_BUDGET_NANOS = 30_000_000L; // ~30ms/tick
    private static final int RESET_DB_FETCH_SIZE = 20_000;           // cursor de leitura
    // Filas limitadas mantêm a RAM constante (streaming): o produtor bloqueia/pausa
    // quando a fila enche, em vez de carregar o volume inteiro de uma vez.
    private static final int RESET_QUEUE_CAPACITY = 50_000;  // refs de BlockData compartilhadas (palette)
    private static final long MAX_ARENA_VOLUME = 500_000_000L; // 500 milhões de blocos máximo
    private static final long WARN_ARENA_VOLUME = 5_000_000L; // Avisa acima de 5 milhões

    // ── Regen automático — tempos e mensagens hand-coded (mude à vontade) ──────
    /** A arena reinicia sozinha a cada X segundos (8 minutos). */
    private static final int AUTO_RESET_INTERVAL_SECONDS = 8 * 60;
    /** Em quais segundos restantes avisar antes de reiniciar. */
    private static final java.util.Set<Integer> AUTO_RESET_WARN_SECONDS = java.util.Set.of(30, 10, 5, 3, 2, 1);

    private final PSDK plugin;
    private ArenaData arenaData;
    private boolean resetting = false;
    private boolean resetQueued = false;
    private boolean saving = false;
    private boolean saveWaiterRunning = false;
    private Runnable queuedOnComplete;
    private int resetRetries = 0;
    private static final int MAX_RESET_RETRIES = 3;
    private int autoResetSecondsLeft = AUTO_RESET_INTERVAL_SECONDS;

    // Blocos colocados por jogadores DENTRO da arena. Só estes podem ser quebrados
    // (além dos minérios). Tudo é limpo no regen, que devolve a arena ao snapshot.
    private final java.util.Set<Long> placedBlocks = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Cached bounds to avoid repeated Math.min/max calls in hot paths
    private int minX, maxX, minY, maxY, minZ, maxZ;
    private World cachedWorld;

    public ArenaManager(PSDK plugin) {
        this.plugin = plugin;
        this.arenaData = new ArenaData();
    }

    private void refreshBoundsCache() {
        if (!arenaData.hasBothPositions()) return;
        minX = arenaData.getMinX(); maxX = arenaData.getMaxX();
        minY = arenaData.getMinY(); maxY = arenaData.getMaxY();
        minZ = arenaData.getMinZ(); maxZ = arenaData.getMaxZ();
        cachedWorld = arenaData.getPos1().getWorld();
    }

    public void loadArena() {
        arenaData = new ArenaData();
        try {
            Connection conn = plugin.getDatabaseManager().getConnection();

            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM arena_meta WHERE id = 'main'");
                 ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return;
                String worldName = rs.getString("WORLD");
                if (worldName == null || worldName.isEmpty()) return;
                World world = Bukkit.getWorld(worldName);
                if (world == null) {
                    plugin.getLogger().warning("[ThePit] Mundo da arena nao encontrado: " + worldName);
                    return;
                }
                arenaData.setPos1(new Location(world, rs.getInt("POS1_X"), rs.getInt("POS1_Y"), rs.getInt("POS1_Z")));
                arenaData.setPos2(new Location(world, rs.getInt("POS2_X"), rs.getInt("POS2_Y"), rs.getInt("POS2_Z")));
            }
            if (!arenaData.hasBothPositions()) return;

            // Conta registros primeiro para pré-alocar o HashMap
            int blockCount = 0;
            try (Statement countStmt = conn.createStatement();
                 ResultSet countRs = countStmt.executeQuery("SELECT COUNT(*) FROM arena_blocks")) {
                if (countRs.next()) blockCount = countRs.getInt(1);
            }

            if (blockCount > 0) {
                arenaData.setBlocksInDatabase(blockCount);
                arenaData.setDefined(true);
                refreshBoundsCache();
                plugin.getLogger().info("[ThePit] Arena definida com " + String.format("%,d", blockCount)
                        + " blocos no SQLite (sem carregar na RAM).");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "[ThePit] Erro ao carregar arena", e);
        }
    }

    public void saveSnapshot(Location pos1, Location pos2, Player requester) {
        if (resetting || resetQueued) {
            if (requester != null)
                requester.sendMessage(RED + "Aguarde o reset da arena terminar antes de salvar.");
            return;
        }
        if (saving) {
            if (requester != null)
                requester.sendMessage(RED + "Já existe um salvamento em progresso.");
            return;
        }
        if (pos1.getWorld() == null) return;

        arenaData.setPos1(pos1);
        arenaData.setPos2(pos2);

        final long volume = arenaData.getVolume();
        if (volume > MAX_ARENA_VOLUME) {
            if (requester != null) {
                requester.sendMessage(RED + "Arena muito grande!");
                requester.sendMessage(RED + "Volume: " + GOLD + String.format("%,d", volume)
                        + RED + " blocos (max: " + GOLD + String.format("%,d", MAX_ARENA_VOLUME) + RED + ")");
                requester.sendMessage(GRAY + "Reduza a seleção ou aumente MAX_ARENA_VOLUME no código.");
            }
            return;
        }

        if (volume > WARN_ARENA_VOLUME && requester != null) {
            requester.sendMessage(GOLD + "AVISO: Arena grande!");
            requester.sendMessage(GRAY + "O salvamento otimizado será feito em streaming, sem carregar a arena inteira na RAM.");
        }

        saving = true;
        final World world = pos1.getWorld();
        final String worldName = world.getName();
        final int minX = arenaData.getMinX(), maxX = arenaData.getMaxX();
        final int minY = arenaData.getMinY(), maxY = arenaData.getMaxY();
        final int minZ = arenaData.getMinZ(), maxZ = arenaData.getMaxZ();
        final int sizeY = maxY - minY + 1;
        final int sizeZ = maxZ - minZ + 1;
        final long yzPlane = (long) sizeY * sizeZ;
        final int p1x = arenaData.getPos1().getBlockX(), p1y = arenaData.getPos1().getBlockY(), p1z = arenaData.getPos1().getBlockZ();
        final int p2x = arenaData.getPos2().getBlockX(), p2y = arenaData.getPos2().getBlockY(), p2z = arenaData.getPos2().getBlockZ();

        if (requester != null)
            requester.sendMessage(GOLD + "Salvando arena otimizada (" + String.format("%,d", volume) + " blocos)...");

        // A fila agora transporta lotes de 4096 strings em vez de criar um objeto
        // BlockRow para CADA bloco. Isso reduz drasticamente GC em arenas grandes.
        final LinkedBlockingQueue<SaveBatch> queue = new LinkedBlockingQueue<>(SAVE_QUEUE_BATCH_CAPACITY);
        final AtomicBoolean scanDone = new AtomicBoolean(false);
        // Sinaliza que o scanner (main thread) morreu por exceção no meio da leitura.
        // Sem isto, o escritor faria a troca atômica com um snapshot PELA METADE,
        // corrompendo a arena; e a flag 'saving' ficaria presa em true para sempre.
        final AtomicBoolean scanFailed = new AtomicBoolean(false);

        // ── Escritor assíncrono ───────────────────────────────────────────────
        // Grava em arena_blocks_next. O snapshot antigo fica intacto até o save
        // novo terminar por completo; só então as tabelas são trocadas.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            long written = 0;
            boolean success = false;
            try (Connection conn = plugin.getDatabaseManager().newConnection()) {
                conn.setAutoCommit(false);

                // Cache maior apenas nesta conexão de save. temp_store em memória
                // reduz I/O auxiliar sem mudar o modo WAL global do banco.
                try (Statement tuning = conn.createStatement()) {
                    tuning.execute("PRAGMA cache_size=-65536"); // ~64 MiB
                    tuning.execute("PRAGMA temp_store=MEMORY");
                    tuning.execute("PRAGMA busy_timeout=30000");
                    tuning.execute("DROP TABLE IF EXISTS arena_blocks_next");
                    tuning.execute("CREATE TABLE arena_blocks_next ("
                            + "x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL, block_data TEXT NOT NULL)");
                }
                conn.commit();

                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO arena_blocks_next (x, y, z, block_data) VALUES (?, ?, ?, ?)")) {
                    int pendingBatchRows = 0;
                    int rowsSinceCommit = 0;

                    while (true) {
                        SaveBatch batch = queue.poll();
                        if (batch == null) {
                            if (scanDone.get() && queue.isEmpty()) break;
                            try { Thread.sleep(2); }
                            catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                scanFailed.set(true);
                                break;
                            }
                            continue;
                        }

                        for (int i = 0; i < batch.size(); i++) {
                            long linear = batch.startIndex() + i;
                            int x = minX + (int) (linear / yzPlane);
                            long rem = linear % yzPlane;
                            int y = minY + (int) (rem / sizeZ);
                            int z = minZ + (int) (rem % sizeZ);

                            ins.setInt(1, x);
                            ins.setInt(2, y);
                            ins.setInt(3, z);
                            ins.setString(4, batch.data()[i]);
                            ins.addBatch();
                            written++;
                            pendingBatchRows++;
                            rowsSinceCommit++;

                            if (pendingBatchRows >= DB_BATCH_SIZE) {
                                ins.executeBatch();
                                pendingBatchRows = 0;
                            }
                            if (rowsSinceCommit >= DB_COMMIT_EVERY) {
                                if (pendingBatchRows > 0) {
                                    ins.executeBatch();
                                    pendingBatchRows = 0;
                                }
                                conn.commit();
                                rowsSinceCommit = 0;
                                // Libera a janela de escrita por alguns ms para CombatSave,
                                // economia e outros managers conseguirem gravar no mesmo SQLite.
                                try { Thread.sleep(2L); }
                                catch (InterruptedException ie) {
                                    Thread.currentThread().interrupt();
                                    scanFailed.set(true);
                                }
                            }
                        }
                    }

                    if (pendingBatchRows > 0) ins.executeBatch();
                    conn.commit();
                }

                // Se o scanner falhou no meio, o snapshot em arena_blocks_next está
                // incompleto. NÃO trocamos as tabelas: preservamos o snapshot anterior
                // (bom) e descartamos o parcial. O reset segue usando o snapshot íntegro.
                if (scanFailed.get()) {
                    try (Statement drop = conn.createStatement()) {
                        drop.execute("DROP TABLE IF EXISTS arena_blocks_next");
                    }
                    conn.commit();
                    plugin.getLogger().severe("[ThePit] Save abortado (scanner falhou); "
                            + "snapshot anterior preservado, snapshot parcial descartado.");
                } else {
                    // Troca atômica: o reset nunca enxerga um snapshot pela metade.
                    try (Statement swap = conn.createStatement()) {
                        swap.execute("DROP TABLE arena_blocks");
                        swap.execute("ALTER TABLE arena_blocks_next RENAME TO arena_blocks");
                    }
                    try (PreparedStatement ps = conn.prepareStatement("""
                            INSERT OR REPLACE INTO arena_meta (id, world, pos1_x, pos1_y, pos1_z, pos2_x, pos2_y, pos2_z)
                            VALUES ('main', ?, ?, ?, ?, ?, ?, ?)""")) {
                        ps.setString(1, worldName);
                        ps.setInt(2, p1x); ps.setInt(3, p1y); ps.setInt(4, p1z);
                        ps.setInt(5, p2x); ps.setInt(6, p2y); ps.setInt(7, p2z);
                        ps.executeUpdate();
                    }
                    conn.commit();
                    success = true;
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "[ThePit] Erro ao salvar arena no SQLite", e);
            } catch (Throwable t) {
                plugin.getLogger().log(Level.SEVERE, "[ThePit] Falha inesperada ao salvar a arena", t);
            } finally {
                final int total = (int) Math.min(Integer.MAX_VALUE, written);
                final boolean ok = success;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    saving = false;
                    if (!ok) {
                        if (requester != null && requester.isOnline()) {
                            requester.sendMessage(RED + "Falha ao salvar a arena. O snapshot anterior foi preservado.");
                        }
                        return;
                    }

                    arenaData.setBlocksInDatabase(total);
                    arenaData.setDefined(true);
                    refreshBoundsCache();
                    placedBlocks.clear();
                    if (requester != null && requester.isOnline()) {
                        requester.sendMessage(GREEN + "Arena salva! " + GOLD + String.format("%,d", total)
                                + GREEN + " blocos no SQLite.");
                    }
                });
            }
        });

        // ── Scanner adaptativo na main thread ────────────────────────────────
        // Block/getBlockData precisam ficar na thread principal. Em vez de parar
        // rigidamente em 8k, processamos até ~30ms/tick (com teto de 100k).
        new BukkitRunnable() {
            long index = 0L;
            String[] buffer = new String[SAVE_ROWS_PER_QUEUE_BATCH];
            int bufferSize = 0;
            long bufferStartIndex = 0L;
            SaveBatch pendingBatch = null;
            boolean finishedReading = false;

            // A chave é BlockData, não a String: estados repetidos (stone, air,
            // glass...) só executam getAsString() UMA vez durante o save inteiro.
            final java.util.HashMap<BlockData, String> palette = new java.util.HashMap<>();

            @Override
            public void run() {
              try {
                // Se a fila estava cheia no tick anterior, primeiro tenta liberar
                // o lote pendente. Nenhum bloco é re-lido ou perdido.
                if (pendingBatch != null) {
                    if (!queue.offer(pendingBatch)) return;
                    pendingBatch = null;
                }

                if (finishedReading) {
                    cancel();
                    scanDone.set(true);
                    return;
                }

                final long deadline = System.nanoTime() + SAVE_TICK_BUDGET_NANOS;
                int processed = 0;

                while (index < volume && processed < SAVE_MAX_BLOCKS_PER_TICK) {
                    if (bufferSize == 0) bufferStartIndex = index;

                    int x = minX + (int) (index / yzPlane);
                    long rem = index % yzPlane;
                    int y = minY + (int) (rem / sizeZ);
                    int z = minZ + (int) (rem % sizeZ);

                    BlockData blockData = world.getBlockAt(x, y, z).getBlockData();
                    String data = palette.get(blockData);
                    if (data == null) {
                        data = blockData.getAsString();
                        palette.put(blockData, data);
                    }
                    buffer[bufferSize++] = data;
                    index++;
                    processed++;

                    if (bufferSize == buffer.length) {
                        SaveBatch full = new SaveBatch(bufferStartIndex, buffer, bufferSize);
                        buffer = new String[SAVE_ROWS_PER_QUEUE_BATCH];
                        bufferSize = 0;
                        if (!queue.offer(full)) {
                            pendingBatch = full;
                            return;
                        }
                    }

                    // nanoTime só a cada 512 blocos para não gastar tempo medindo.
                    if ((processed & 511) == 0 && System.nanoTime() >= deadline) break;
                }

                if (index >= volume) {
                    finishedReading = true;
                    if (bufferSize > 0) {
                        SaveBatch partial = new SaveBatch(bufferStartIndex, buffer, bufferSize);
                        buffer = new String[SAVE_ROWS_PER_QUEUE_BATCH];
                        bufferSize = 0;
                        if (!queue.offer(partial)) {
                            pendingBatch = partial;
                            return;
                        }
                    }
                    cancel();
                    scanDone.set(true);
                }
              } catch (Throwable t) {
                // Falha inesperada ao ler blocos: sinaliza o escritor para NÃO trocar as
                // tabelas (evita snapshot corrompido) e o libera do laço de espera (evita
                // 'saving' preso em true e thread vazando).
                scanFailed.set(true);
                scanDone.set(true);
                cancel();
                plugin.getLogger().log(Level.SEVERE,
                        "[ThePit] Scanner do save da arena falhou; snapshot anterior será preservado", t);
              }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Lote compacto: coordenadas são reconstruídas a partir do índice linear. */
    private record SaveBatch(long startIndex, String[] data, int size) {}

    /** Linha crua do snapshot; BlockData é criado apenas na main thread. */
    private record RawBlock(int x, int y, int z, String data) {}

    /**
     * Reseta a arena deixando-a EXATAMENTE igual ao snapshot salvo. Por ler do
     * SQLite, SEMPRE volta ao último estado salvo e sobrevive a reinícios — o
     * snapshot é recarregado no boot por {@link #loadArena()}, então NÃO é preciso
     * re-salvar a arena após reiniciar o servidor.
     *
     * <p>Autoritativo e com o MÍNIMO de trabalho na main thread (menos lag possível):
     * <ul>
     *   <li>Lê do banco APENAS a estrutura (blocos não-ar) — o ar é o padrão e não
     *       trafega pelo banco/fila/GC, cortando a maioria esmagadora das linhas;</li>
     *   <li><b>PASSO A</b> restaura a estrutura (pulando o que já está correto, sem
     *       update/relight/pacote) e marca cada posição num BitSet linear;</li>
     *   <li><b>PASSO B</b> varre o volume e remove (vira ar) tudo que NÃO é estrutura,
     *       usando {@code getType()} (barato, sem alocar) — posições já vazias custam
     *       quase nada. É o que garante o reset de blocos extras de QUALQUER origem
     *       (jogador, pistão, areia, fluido) e imune a rastreio perdido em restart;</li>
     *   <li>Tudo por ORÇAMENTO DE TEMPO (~30ms/tick): nunca trava o servidor,
     *       independente do tamanho da arena;</li>
     *   <li>A JAULA é preservada: toda escrita consulta o {@code CageManager}, que
     *       mantém o vidro da casca e atualiza a restauração pendente da Jaula.</li>
     * </ul>
     *
     * <p>Em estado ocioso NÃO mantém nenhum bloco da arena na RAM — só as estruturas
     * temporárias do próprio regen (fila limitada + BitSet), liberadas ao terminar.
     */
    public void resetArena(Runnable onComplete) {
        if (resetting) {
            enqueueReset(onComplete);
            plugin.getLogger().info("[ThePit] Reset enfileirado: outro reset ainda está em andamento.");
            return;
        }

        // Se o snapshot ainda está sendo salvo, NÃO disputa arena_blocks com a
        // troca de tabela. O reset entra na fila mesmo no primeiro save da arena.
        if (saving) {
            enqueueReset(onComplete);
            plugin.getLogger().info("[ThePit] Reset da arena enfileirado até o /arena save terminar.");
            startSaveWaiter();
            return;
        }

        if (!arenaData.isDefined() || cachedWorld == null) {
            plugin.getLogger().warning("[ThePit] Reset ignorado: arena sem snapshot salvo.");
            return;
        }

        resetting = true;
        final World world = cachedWorld;
        final Runnable complete = onComplete;

        try {
            removeLooseEntities(world);
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING,
                    "[ThePit] Falha ao limpar entidades soltas no reset (seguindo com os blocos)", t);
        }

        // ── Estratégia AUTORITATIVA e de MÍNIMO custo na main thread ──────────────
        // A arena volta EXATAMENTE ao snapshot salvo, não importa como um bloco surgiu
        // (colocado por jogador, pistão, areia caindo, metade de porta/cama) nem se o
        // rastreio em memória foi perdido num restart. Para gastar o mínimo possível na
        // main thread (menos lag):
        //   • Lê do SQLite APENAS a estrutura (blocos não-ar). O ar é o padrão e não
        //     precisa trafegar pelo banco/fila/GC — corta a esmagadora maioria das linhas.
        //   • PASSO A: aplica a estrutura (pulando o que já está correto) e marca cada
        //     posição num BitSet linear.
        //   • PASSO B: varre o volume e remove (vira ar) tudo que NÃO é estrutura, usando
        //     getType() (barato, sem alocar) — posições que já são ar custam quase nada.
        //   • Tudo por orçamento de tempo (~30ms/tick): nunca trava o servidor.
        //   • A JAULA é preservada em toda escrita (consulta o CageManager).
        // Sempre o retângulo do ÚLTIMO snapshot salvo (cache), NÃO o pos1/pos2
        // temporário do /arena pos1|pos2 — senão o reset varre a caixa errada
        // e a arena "salva" parece não voltar.
        final int rMinX = minX, rMinY = minY, rMinZ = minZ;
        final int rMaxX = maxX, rMaxY = maxY, rMaxZ = maxZ;
        final int rSizeZ = rMaxZ - rMinZ + 1;
        final long rYzPlane = (long) (rMaxY - rMinY + 1) * rSizeZ;
        final long rVolume = (long) (rMaxX - rMinX + 1) * rYzPlane;
        if (rVolume <= 0) {
            plugin.getLogger().warning("[ThePit] Reset ignorado: volume do snapshot inválido.");
            finishReset(true, complete);
            return;
        }

        // BitSet indexado pelo índice linear da posição: marca as posições de ESTRUTURA
        // (não-ar no snapshot). Só existe durante o reset (liberado ao fim). Custa
        // volume/8 bytes (ex.: 2 milhões de blocos ≈ 250 KB).
        final java.util.BitSet structural;
        try {
            structural = new java.util.BitSet((int) Math.min(Integer.MAX_VALUE, rVolume));
        } catch (Throwable t) {
            plugin.getLogger().log(Level.SEVERE, "[ThePit] Sem memória para o BitSet do reset", t);
            finishReset(false, null);
            retryResetSoon(complete);
            return;
        }

        final LinkedBlockingQueue<RawBlock> queue = new LinkedBlockingQueue<>(RESET_QUEUE_CAPACITY);
        final AtomicBoolean readDone = new AtomicBoolean(false);
        final AtomicBoolean readFailed = new AtomicBoolean(false);
        final java.util.concurrent.atomic.AtomicLong rowsRead = new java.util.concurrent.atomic.AtomicLong();

        // O thread assíncrono agora faz SOMENTE I/O SQLite. Bukkit.createBlockData
        // fica na main thread, evitando acesso concorrente ao registry do servidor.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            final java.util.HashMap<String, String> stringPalette = new java.util.HashMap<>();
            try {
                int attempt = 0;
                while (true) {
                    try (Connection conn = plugin.getDatabaseManager().newConnection()) {
                        try (Statement st = conn.createStatement()) {
                            st.execute("PRAGMA busy_timeout=30000");
                        }
                        // Lê APENAS a estrutura (blocos não-ar). O ar é reconstruído pelo
                        // PASSO B na main thread, sem trafegar milhões de linhas de AIR pelo
                        // banco/fila/GC. Menos I/O, menos GC, menos disputa com outros
                        // sistemas que gravam no mesmo SQLite (economia, combate...).
                        try (PreparedStatement ps = conn.prepareStatement(
                                "SELECT x, y, z, block_data FROM arena_blocks "
                                        + "WHERE block_data NOT IN ('minecraft:air','minecraft:cave_air','minecraft:void_air')")) {
                            ps.setFetchSize(RESET_DB_FETCH_SIZE);
                            try (ResultSet rs = ps.executeQuery()) {
                                while (rs.next()) {
                                    String data = rs.getString(4);
                                    String canonical = stringPalette.putIfAbsent(data, data);
                                    if (canonical != null) data = canonical;
                                    try {
                                        queue.put(new RawBlock(rs.getInt(1), rs.getInt(2), rs.getInt(3), data));
                                        rowsRead.incrementAndGet();
                                    } catch (InterruptedException ie) {
                                        Thread.currentThread().interrupt();
                                        readFailed.set(true);
                                        return;
                                    }
                                }
                            }
                        }
                        break;
                    } catch (SQLException e) {
                        // Retry só é seguro antes de produzir qualquer linha.
                        if (rowsRead.get() == 0 && isDatabaseBusy(e) && attempt++ < 30) {
                            try { Thread.sleep(Math.min(1000L, 100L + attempt * 50L)); }
                            catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                readFailed.set(true);
                                return;
                            }
                            continue;
                        }
                        readFailed.set(true);
                        plugin.getLogger().log(Level.SEVERE,
                                "[ThePit] Erro ao ler blocos da arena para reset", e);
                        return;
                    }
                }

                // Zero linhas é válido para uma arena totalmente vazia (AIR).
            } catch (Throwable t) {
                readFailed.set(true);
                plugin.getLogger().log(Level.SEVERE,
                        "[ThePit] Falha inesperada no leitor do reset da arena", t);
            } finally {
                readDone.set(true);
            }
        });

        new BukkitRunnable() {
            final java.util.HashMap<String, BlockData> palette = new java.util.HashMap<>();
            final BlockData air = Bukkit.createBlockData("minecraft:air");
            long applied = 0L;
            long clearedStray = 0L;
            long ticks = 0L;
            boolean structuralDone = false; // PASSO A concluído?
            long sweepIndex = 0L;            // cursor do PASSO B (varredura do volume)

            @Override
            public void run() {
              try {
                final long deadline = System.nanoTime() + RESET_TICK_BUDGET_NANOS;
                int sinceTimeCheck = 0;

                // ── PASSO A: restaura a estrutura (blocos não-ar do snapshot) ─────────
                if (!structuralDone) {
                    RawBlock row;
                    while ((row = queue.poll()) != null) {
                        // Marca a posição como estrutura ANTES de qualquer parse, para o
                        // PASSO B NUNCA remover um bloco que pertence ao snapshot (mesmo se
                        // o block_data for inválido e não puder ser recriado).
                        long linear = (long) (row.x() - rMinX) * rYzPlane
                                + (long) (row.y() - rMinY) * rSizeZ
                                + (row.z() - rMinZ);
                        if (linear >= 0 && linear < rVolume) structural.set((int) linear);

                        BlockData target = palette.get(row.data());
                        if (target == null) {
                            try {
                                target = Bukkit.createBlockData(row.data());
                                palette.put(row.data(), target);
                            } catch (IllegalArgumentException ex) {
                                if ((++sinceTimeCheck & 1023) == 0 && System.nanoTime() >= deadline) return;
                                continue;
                            }
                        }

                        // Jaula: preserva o vidro da casca e atualiza a restauração pendente.
                        if (preserveForCage(world, row.x(), row.y(), row.z(), target)) {
                            if ((++sinceTimeCheck & 1023) == 0 && System.nanoTime() >= deadline) return;
                            continue;
                        }
                        Block block = world.getBlockAt(row.x(), row.y(), row.z());
                        if (!block.getBlockData().equals(target)) {
                            block.setBlockData(target, false);
                            applied++;
                        }
                        if ((++sinceTimeCheck & 1023) == 0 && System.nanoTime() >= deadline) return;
                    }

                    // Só encerra o PASSO A quando o leitor terminou E a fila esvaziou —
                    // o BitSet de estrutura precisa estar COMPLETO antes de o PASSO B limpar.
                    if (!readDone.get() || !queue.isEmpty()) {
                        ticks++;
                        if ((ticks % 100L) == 0L) {
                            plugin.getLogger().info("[ThePit] Reset (restaurando estrutura): "
                                    + String.format("%,d", rowsRead.get()) + " lidos, "
                                    + String.format("%,d", applied) + " aplicados, fila=" + queue.size());
                        }
                        return; // aguarda mais linhas no próximo tick
                    }

                    if (readFailed.get()) {
                        // Leitura falhou: NÃO limpamos nada, para não zerar uma arena com
                        // estrutura incompleta. Tenta de novo em alguns segundos.
                        cancel();
                        plugin.getLogger().severe("[ThePit] Reset da arena ABORTADO na leitura; "
                                + "nenhum bloco extra foi removido para não corromper a arena.");
                        finishReset(false, null);
                        retryResetSoon(complete);
                        return;
                    }
                    structuralDone = true;
                    if (System.nanoTime() >= deadline) return; // PASSO B começa no próximo tick
                }

                // ── PASSO B: remove tudo que NÃO é estrutura (blocos extras -> ar) ────
                // Varre o volume por índice linear. Posições de estrutura são puladas de
                // graça (bit setado). Para o resto, getType() é barato: se já é ar, nada
                // a fazer (a maior parte do volume); se há bloco, ele é removido — a menos
                // que seja o vidro de uma Jaula ativa (preservado + restauração p/ ar).
                while (sweepIndex < rVolume) {
                    int idx = (int) sweepIndex;
                    sweepIndex++;

                    if (structural.get(idx)) {
                        if ((++sinceTimeCheck & 2047) == 0 && System.nanoTime() >= deadline) return;
                        continue;
                    }

                    int x = rMinX + (int) (idx / rYzPlane);
                    long rem = idx % rYzPlane;
                    int y = rMinY + (int) (rem / rSizeZ);
                    int z = rMinZ + (int) (rem % rSizeZ);

                    Block block = world.getBlockAt(x, y, z);
                    if (!block.getType().isAir()
                            && !preserveForCage(world, x, y, z, air)) {
                        block.setType(Material.AIR, false);
                        clearedStray++;
                    }

                    if ((++sinceTimeCheck & 1023) == 0 && System.nanoTime() >= deadline) return;
                }

                // ── Concluído ─────────────────────────────────────────────────────────
                cancel();
                placedBlocks.clear();
                if (plugin.getCageManager() != null) plugin.getCageManager().finishResetTouched();
                plugin.getLogger().info("[ThePit] Reset concluído: "
                        + String.format("%,d", rowsRead.get()) + " blocos de estrutura restaurados ("
                        + String.format("%,d", applied) + " alterados) e "
                        + String.format("%,d", clearedStray) + " blocos extras removidos.");
                resetRetries = 0;
                finishReset(true, complete);
              } catch (Throwable t) {
                // Qualquer exceção inesperada aqui cancelaria a tarefa e deixaria a flag
                // 'resetting' presa em true — travando TODOS os resets futuros até reiniciar
                // o servidor. Liberamos o estado explicitamente para o sistema se recuperar.
                cancel();
                plugin.getLogger().log(Level.SEVERE,
                        "[ThePit] Reset da arena falhou com exceção; estado liberado para novo reset", t);
                finishReset(false, null);
                retryResetSoon(complete);
              }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static boolean isDatabaseBusy(SQLException e) {
        SQLException current = e;
        while (current != null) {
            String msg = current.getMessage();
            if ((msg != null && (msg.contains("SQLITE_BUSY") || msg.toLowerCase().contains("database is locked")))
                    || current.getErrorCode() == 5) {
                return true;
            }
            current = current.getNextException();
        }
        return false;
    }

    // ════════════════════════════════════════════════════════════════════════
    //  REGEN AUTOMÁTICO (a cada X minutos, com aviso) — mensagens hand-coded.
    // ════════════════════════════════════════════════════════════════════════

    /** Inicia o regen automático da arena (a cada {@link #AUTO_RESET_INTERVAL_SECONDS}s). */
    public void startAutoReset() {
        autoResetSecondsLeft = AUTO_RESET_INTERVAL_SECONDS;
        new BukkitRunnable() {
            @Override public void run() {
                if (!arenaData.isDefined()) return; // sem snapshot salvo: não faz nada
                autoResetSecondsLeft--;
                if (autoResetSecondsLeft <= 0) {
                    autoResetSecondsLeft = AUTO_RESET_INTERVAL_SECONDS;
                    // Anuncia só quando o reset TERMINA. Antes anunciava e depois
                    // podia ser ignorado (reset preso / ainda rodando) — a arena
                    // ficava igual e o jogador achava que já tinha resetado.
                    resetArena(() -> announceArena(GOLD + "§lA arena foi reiniciada!"));
                } else if (AUTO_RESET_WARN_SECONDS.contains(autoResetSecondsLeft)) {
                    announceArena(GRAY + "A arena reinicia em " + RED + autoResetSecondsLeft + GRAY + "s!");
                }
            }
        }.runTaskTimer(plugin, 20L, 20L); // a cada 1s
    }

    /** Segundos até o próximo regen automático. */
    public int getAutoResetSecondsLeft() { return autoResetSecondsLeft; }

    /** Envia mensagem sem depender de Adventure/MiniMessage. */
    private void announceArena(String message) {
        if (cachedWorld == null) return;
        for (Player p : cachedWorld.getPlayers()) p.sendMessage(message);
    }

    public boolean isInsideArena(Location location) {
        if (!arenaData.isDefined() || cachedWorld == null) return false;
        if (location.getWorld() == null || !location.getWorld().equals(cachedWorld)) return false;
        return isInsideArena(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    /** World-agnostic check — caller must ensure the block is in the arena's world. */
    public boolean isInsideArena(int x, int y, int z) {
        return arenaData.isDefined()
                && x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    public World getCachedWorld() { return cachedWorld; }

    // ── Rastreio de blocos colocados por jogadores dentro da arena ─────────────
    // Empacota (x,y,z) num único long: 26 bits p/ x e z (±33M) e 12 bits p/ y.
    private static long packKey(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF))
                | ((long) (z & 0x3FFFFFF) << 26)
                | ((long) (y & 0xFFF) << 52);
    }

    /** Marca um bloco como colocado por jogador (pode ser quebrado depois). */
    public void markPlaced(int x, int y, int z) { placedBlocks.add(packKey(x, y, z)); }

    /** Esquece um bloco colocado (ao ser quebrado). */
    public void unmarkPlaced(int x, int y, int z) { placedBlocks.remove(packKey(x, y, z)); }

    /** True se o bloco foi colocado por um jogador (e não faz parte do snapshot). */
    public boolean isPlayerPlaced(int x, int y, int z) { return placedBlocks.contains(packKey(x, y, z)); }

    /**
     * Remove entidades soltas dentro da arena (barcos, carrinhos, itens no chão,
     * blocos caindo e TNT). Chamado no início do regen — deve rodar na main thread.
     */
    private void removeLooseEntities(World world) {
        if (!arenaData.isDefined()) return;
        for (org.bukkit.entity.Entity e : world.getEntities()) {
            if (!(e instanceof org.bukkit.entity.Vehicle
                    || e instanceof org.bukkit.entity.Item
                    || e instanceof org.bukkit.entity.FallingBlock
                    || e instanceof org.bukkit.entity.TNTPrimed)) continue;
            Location l = e.getLocation();
            if (isInsideArena(l.getBlockX(), l.getBlockY(), l.getBlockZ())) e.remove();
        }
    }

    public ArenaData getArenaData() { return arenaData; }
    public boolean isResetting()    { return resetting || resetQueued; }
    public boolean isSaving()       { return saving; }

    private boolean preserveForCage(World world, int x, int y, int z, BlockData data) {
        var cm = plugin.getCageManager();
        return cm != null && cm.shouldPreserveDuringReset(world, x, y, z, data);
    }

    private void enqueueReset(Runnable onComplete) {
        resetQueued = true;
        queuedOnComplete = chain(queuedOnComplete, onComplete);
    }

    private static Runnable chain(Runnable a, Runnable b) {
        if (a == null) return b;
        if (b == null) return a;
        return () -> { a.run(); b.run(); };
    }

    private void startSaveWaiter() {
        if (saveWaiterRunning) return;
        saveWaiterRunning = true;
        new BukkitRunnable() {
            @Override
            public void run() {
                if (saving) return;
                cancel();
                saveWaiterRunning = false;
                Runnable next = queuedOnComplete;
                queuedOnComplete = null;
                resetQueued = false;
                resetArena(next);
            }
        }.runTaskTimer(plugin, 1L, 5L);
    }

    private void finishReset(boolean runQueued, Runnable onComplete) {
        resetting = false;
        if (onComplete != null) {
            try { onComplete.run(); }
            catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "[ThePit] Callback do reset falhou", t);
            }
        }
        if (runQueued && resetQueued && !saving) {
            Runnable next = queuedOnComplete;
            queuedOnComplete = null;
            resetQueued = false;
            resetArena(next);
        }
    }

    private void retryResetSoon(Runnable onComplete) {
        if (resetRetries >= MAX_RESET_RETRIES) {
            plugin.getLogger().severe("[ThePit] Reset da arena falhou " + MAX_RESET_RETRIES
                    + " vezes seguidas; o próximo ciclo automático tenta de novo.");
            resetRetries = 0;
            enqueueReset(onComplete);
            return;
        }
        resetRetries++;
        final int attempt = resetRetries;
        plugin.getLogger().warning("[ThePit] Reagendando reset da arena (tentativa "
                + attempt + "/" + MAX_RESET_RETRIES + ") em 5s.");
        new BukkitRunnable() {
            @Override public void run() { resetArena(onComplete); }
        }.runTaskLater(plugin, 100L);
    }
}
