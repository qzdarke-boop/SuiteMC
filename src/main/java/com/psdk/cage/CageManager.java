package com.psdk.cage;

import com.psdk.PSDK;
import com.psdk.pitems.AbilityCooldownManager;
import com.psdk.region.RegionFlag;
import com.psdk.thepit.ArenaManager;
import com.psdk.region.RegionManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Gerenciador central das Jaulas (item especial).
 *
 * <p>Responsável por: criação com validação de volume completo, casca temporária com
 * rollback, índices espaciais (por mundo/chunk/bloco), contador compartilhado de
 * tentativas, destruição/limpeza, persistência para recuperação em crash/reload e
 * as consultas de fronteira reutilizáveis por outros itens especiais
 * ({@link #getCageAt}, {@link #getCageByBlock}, {@link #isInsideCage},
 * {@link #wouldCrossCageBoundary}, {@link #canTeleportBetween}).
 *
 * <p>Tudo roda na main thread (eventos), então mapas simples bastam; usamos
 * {@link ConcurrentHashMap} apenas por robustez.
 */
public class CageManager {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    // Parede dupla: cubo externo 10x10x10 (2 camadas de vidro) envolvendo um interior
    // oco 6x6x6 IDÊNTICO ao original. Como a casca agora tem {@link Cage#WALL} blocos de
    // espessura, os deslocamentos do bloco clicado até as faces EXTERNAS cresceram 1 em
    // relação à versão de casca única (NEG 3→4, POS 4→5, e o eixo Y ganhou 1 abaixo/acima).
    /** Bloco clicado → face externa no sentido negativo (x/z). */
    private static final int NEG = 4;
    /** Bloco clicado → face externa no sentido positivo (x/z). */
    private static final int POS = 5;
    /** Camadas externas abaixo do bloco clicado (piso duplo). */
    private static final int Y_DOWN = 1;
    /** Bloco clicado → face externa superior (teto duplo). */
    private static final int Y_UP = 8;
    private static final int HITS_TO_BREAK = 5;
    /**
     * Duração MÁXIMA da estrutura, INDEPENDENTE do cooldown do item: 3 minutos.
     * (O cooldown de 5 min para reutilizar o item fica no {@code AbilityCooldownManager.Ability.JAULA}.
     * A estrutura some primeiro; o cooldown continua correndo os 5 min mesmo assim.)
     */
    private static final int CAGE_MAX_DURATION_MINUTES = 3;
    private static final long CAGE_MAX_DURATION_TICKS = CAGE_MAX_DURATION_MINUTES * 60L * 20L;
    /** Dedupe de tentativas de quebra (anti botão-pressionado / eventos duplicados). */
    private static final long ATTEMPT_DEBOUNCE_MS = 250L;
    private static final long OUTSIDE_MSG_COOLDOWN_MS = 1500L;

    private final PSDK plugin;
    private final BlockData glassData = Material.RED_STAINED_GLASS.createBlockData();

    private final Map<UUID, Cage> cages = new ConcurrentHashMap<>();
    // world -> (packedBlock -> cageId): só blocos da casca. Consulta O(1) por bloco.
    private final Map<String, Map<Long, UUID>> blockIndex = new ConcurrentHashMap<>();
    // world -> (packedChunk -> cageIds): candidatos por chunk para consultas por local.
    private final Map<String, Map<Long, Set<UUID>>> chunkIndex = new ConcurrentHashMap<>();
    // jogador -> jaula em que está preso (mantido em criação/move/quit/death/destroy).
    private final Map<UUID, UUID> playerCage = new ConcurrentHashMap<>();
    /** Pérolas já consumidas no arremesso e ainda sem reembolso (anti-dupe). */
    private final Map<UUID, Integer> pendingPearlRefunds = new ConcurrentHashMap<>();

    private final Map<UUID, Long> attemptDebounce = new HashMap<>();
    private final Map<UUID, Long> outsideMsgCooldown = new HashMap<>();
    // Timer de duração máxima por Jaula (cada instância tem o seu, independente).
    private final Map<UUID, org.bukkit.scheduler.BukkitTask> durationTasks = new HashMap<>();
    // Jaulas cujo estado de restauração foi atualizado durante um reset em andamento
    // (re-persistidas em lote ao fim do reset, ver finishResetTouched()).
    private final Set<UUID> resetTouched = ConcurrentHashMap.newKeySet();

    public CageManager(PSDK plugin) {
        this.plugin = plugin;
    }

    // ─────────────────────────────── Empacotamento ────────────────────────────
    // Mesmo esquema do ArenaManager: 26 bits p/ x e z, 12 bits p/ y.
    private static long packBlock(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF))
                | ((long) (z & 0x3FFFFFF) << 26)
                | ((long) (y & 0xFFF) << 52);
    }

    private static long packChunk(int cx, int cz) {
        return ((long) cx & 0xFFFFFFFFL) | ((long) cz << 32);
    }

    // ─────────────────────────────── Criação ──────────────────────────────────

    /**
     * Tenta criar uma Jaula ao redor do bloco clicado. Não causa nenhum efeito
     * colateral se inválido (não coloca vidro, não consome item).
     *
     * @return {@code null} em caso de sucesso (Jaula criada e presos avisados);
     *         caso contrário uma mensagem MiniMessage explicando o motivo da falha.
     */
    public String tryCreateCage(Player player, Block clicked) {
        World world = clicked.getWorld();
        ArenaManager arena = plugin.getArenaManager();
        RegionManager rm = plugin.getRegionManager();

        if (arena.getCachedWorld() == null || !world.equals(arena.getCachedWorld())) {
            return "<#e22c27>Você só pode usar a Jaula na arena de PvP!";
        }

        final int cx = clicked.getX();
        final int cy = clicked.getY();
        final int cz = clicked.getZ();

        // Limites EXTERNOS já incluindo as duas camadas de vidro (parede dupla).
        final int minX = cx - NEG, maxX = cx + POS;
        final int minZ = cz - NEG, maxZ = cz + POS;
        final int minY = cy - Y_DOWN, maxY = cy + Y_UP;

        if (minY < world.getMinHeight() || maxY >= world.getMaxHeight()) {
            return "<#e22c27>Não há espaço vertical para a Jaula aqui!";
        }

        // 1) Volume COMPLETO precisa estar dentro da arena de PvP ativa.
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (!arena.isInsideArena(x, cy, z)
                            || !rm.isAllowed(new Location(world, x, cy, z), RegionFlag.PVP)) {
                        return "<#e22c27>A Jaula precisa caber inteira na arena de PvP!";
                    }
                }
            }
        }

        // 2) Sem sobreposição com outra Jaula ativa.
        for (Cage other : cages.values()) {
            if (other.isActive()
                    && other.intersectsBox(world.getName(), minX, minY, minZ, maxX, maxY, maxZ)) {
                return "<#e22c27>A Jaula não pode sobrepor outra Jaula!";
            }
        }

        // 3) Coleta a casca e valida que cada bloco pode ser substituído com segurança.
        List<int[]> shell = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    // Casca = qualquer bloco dentro das WALL camadas externas em algum eixo
                    // (preenche as DUAS paredes por completo, inclusive quinas/arestas).
                    boolean isShell = isShellPlane(x, y, z, minX, minY, minZ, maxX, maxY, maxZ);
                    if (!isShell) continue;
                    Block b = world.getBlockAt(x, y, z);
                    if (!isSafeToReplace(b)) {
                        return "<#e22c27>A Jaula não pode ser criada sobre blocos especiais!";
                    }
                    shell.add(new int[]{x, y, z});
                }
            }
        }

        // 4) Resolve jogadores dentro do cubo: quem cair numa posição de casca é
        //    movido para o interior antes da construção (evita sufocamento).
        Set<Player> trapped = new HashSet<>();
        Map<Player, Location> nudges = new HashMap<>();
        for (Player p : world.getPlayers()) {
            Location pl = p.getLocation();
            int px = pl.getBlockX(), py = pl.getBlockY(), pz = pl.getBlockZ();
            boolean inFootprint = px >= minX && px <= maxX
                    && pz >= minZ && pz <= maxZ
                    && py >= minY && py <= maxY;
            if (!inFootprint) continue;

            boolean feetShell = isShellPlane(px, py, pz, minX, minY, minZ, maxX, maxY, maxZ);
            boolean headShell = isShellPlane(px, py + 1, pz, minX, minY, minZ, maxX, maxY, maxZ);
            if (feetShell || headShell) {
                Location safe = findSafeInterior(world, minX, minY, minZ, maxX, maxY, maxZ, px, pz, pl);
                if (safe == null) {
                    return "<#e22c27>Há jogadores em posição insegura para a Jaula!";
                }
                nudges.put(p, safe);
            }
            trapped.add(p);
        }

        // 5) Commit: move os jogadores em risco e ergue a casca (com rollback).
        for (Map.Entry<Player, Location> e : nudges.entrySet()) {
            e.getKey().teleport(e.getValue());
        }

        UUID id = UUID.randomUUID();
        List<Cage.TempBlock> temps = new ArrayList<>(shell.size());
        try {
            for (int[] pos : shell) {
                Block b = world.getBlockAt(pos[0], pos[1], pos[2]);
                // SEMPRE vira vidro: blocos sólidos na casca (pedra, terra, minério…)
                // não podem ficar no lugar — quebrá-los abria um buraco na Jaula.
                // O BlockData original é salvo e restaurado ao destruir.
                String orig = b.getBlockData().getAsString();
                temps.add(new Cage.TempBlock(pos[0], pos[1], pos[2], orig));
                b.setBlockData(glassData, false); // sem física
            }
        } catch (Throwable t) {
            // Rollback imediato de tudo que já foi alterado.
            for (Cage.TempBlock tb : temps) {
                try {
                    world.getBlockAt(tb.x(), tb.y(), tb.z())
                            .setBlockData(Bukkit.createBlockData(tb.originalData()), false);
                } catch (Throwable ignored) { }
            }
            plugin.getLogger().log(Level.WARNING, "Falha ao erguer Jaula, rollback executado", t);
            return "<#e22c27>Falha ao criar a Jaula!";
        }

        Cage cage = new Cage(id, player.getUniqueId(), world.getName(),
                minX, minY, minZ, maxX, maxY, maxZ, System.currentTimeMillis(), temps);
        register(cage);
        persist(cage);

        for (Player p : trapped) {
            playerCage.put(p.getUniqueId(), id);
            // Pérola já no ar: some e volta ao inventário (não foi usada).
            cancelInFlightPearls(p);
        }
        // Mesmo tick da criação vs. impacto da pérola: reconfere no tick seguinte.
        final Set<UUID> trappedIds = new HashSet<>();
        for (Player p : trapped) trappedIds.add(p.getUniqueId());
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (UUID uid : trappedIds) {
                Player p = Bukkit.getPlayer(uid);
                if (p != null && p.isOnline() && isPlayerInsideActiveCage(p)) {
                    cancelInFlightPearls(p);
                }
            }
        });
        announceTrapped(cage);
        creationEffect(cage);
        scheduleDuration(cage);
        return null;
    }

    /**
     * Agenda a remoção automática desta Jaula após {@link #CAGE_MAX_DURATION_MINUTES} min.
     * A tarefa é vinculada exclusivamente a esta instância; é cancelada em {@link #destroyCage}
     * caso a Jaula seja destruída antes (5 tentativas / limpeza), evitando dupla remoção.
     */
    private void scheduleDuration(Cage cage) {
        org.bukkit.scheduler.BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            durationTasks.remove(cage.getId());
            Cage current = cages.get(cage.getId());
            if (current != null && current.isActive()) {
                // MESMA rotina completa das 5 quebras — só o motivo muda (mensagem/som/log).
                destroyCage(current, DestroyReason.TIME_EXPIRED);
            }
        }, CAGE_MAX_DURATION_TICKS);
        durationTasks.put(cage.getId(), task);
    }

    /** Um bloco só é substituível se não guardar dados que a restauração possa perder. */
    private boolean isSafeToReplace(Block b) {
        Material m = b.getType();
        if (m.isAir()) return true;
        switch (m) {
            case NETHER_PORTAL:
            case END_PORTAL:
            case END_GATEWAY:
            case END_PORTAL_FRAME:
                return false;
            default:
                break;
        }
        BlockState state = b.getState();
        // Baús/funis/etc. (perderiam conteúdo) e tile-entities com NBT (placas, spawners...).
        if (state instanceof InventoryHolder) return false;
        if (state instanceof TileState) return false;
        return true;
    }

    /** True se {@code (x,y,z)} cai em qualquer uma das {@link Cage#WALL} camadas de parede. */
    private boolean isShellPlane(int x, int y, int z,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        boolean inCube = x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        if (!inCube) return false;
        final int w = Cage.WALL;
        return x < minX + w || x > maxX - w
                || y < minY + w || y > maxY - w
                || z < minZ + w || z > maxZ - w;
    }

    /** Acha uma coluna interior segura (2 blocos de ar) mantendo x/z próximos do jogador. */
    private Location findSafeInterior(World world,
                                      int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                      int px, int pz, Location keepAngles) {
        // Interior oco começa APÓS as WALL camadas de parede (mesmo alcance de antes: 6x6x6).
        final int w = Cage.WALL;
        int ix = Math.min(Math.max(px, minX + w), maxX - w);
        int iz = Math.min(Math.max(pz, minZ + w), maxZ - w);
        for (int iy = minY + w; iy <= maxY - w; iy++) {
            Block feet = world.getBlockAt(ix, iy, iz);
            Block head = world.getBlockAt(ix, iy + 1, iz);
            if (isPassable(feet) && (iy + 1 > maxY - w || isPassable(head))) {
                Location loc = new Location(world, ix + 0.5, iy, iz + 0.5);
                loc.setYaw(keepAngles.getYaw());
                loc.setPitch(keepAngles.getPitch());
                return loc;
            }
        }
        return null;
    }

    private boolean isPassable(Block b) {
        return b.isPassable() || b.getType().isAir();
    }

    // ─────────────────────────────── Índices ──────────────────────────────────

    private void register(Cage cage) {
        cages.put(cage.getId(), cage);

        Map<Long, UUID> bi = blockIndex.computeIfAbsent(cage.getWorld(), k -> new HashMap<>());
        for (Cage.TempBlock tb : cage.getTempBlocks()) {
            bi.put(packBlock(tb.x(), tb.y(), tb.z()), cage.getId());
        }

        Map<Long, Set<UUID>> ci = chunkIndex.computeIfAbsent(cage.getWorld(), k -> new HashMap<>());
        for (int cxk = cage.getMinX() >> 4; cxk <= cage.getMaxX() >> 4; cxk++) {
            for (int czk = cage.getMinZ() >> 4; czk <= cage.getMaxZ() >> 4; czk++) {
                ci.computeIfAbsent(packChunk(cxk, czk), k -> new HashSet<>()).add(cage.getId());
            }
        }
    }

    private void unregister(Cage cage) {
        Map<Long, UUID> bi = blockIndex.get(cage.getWorld());
        if (bi != null) {
            for (Cage.TempBlock tb : cage.getTempBlocks()) {
                bi.remove(packBlock(tb.x(), tb.y(), tb.z()));
            }
            if (bi.isEmpty()) blockIndex.remove(cage.getWorld());
        }
        Map<Long, Set<UUID>> ci = chunkIndex.get(cage.getWorld());
        if (ci != null) {
            for (int cxk = cage.getMinX() >> 4; cxk <= cage.getMaxX() >> 4; cxk++) {
                for (int czk = cage.getMinZ() >> 4; czk <= cage.getMaxZ() >> 4; czk++) {
                    long key = packChunk(cxk, czk);
                    Set<UUID> set = ci.get(key);
                    if (set != null) {
                        set.remove(cage.getId());
                        if (set.isEmpty()) ci.remove(key);
                    }
                }
            }
            if (ci.isEmpty()) chunkIndex.remove(cage.getWorld());
        }
    }

    // ───────────────────────────── Consultas ──────────────────────────────────

    /** Jaula cujo bloco de casca é este {@code block} (O(1)); {@code null} se nenhum. */
    public Cage getCageByBlock(Block block) {
        Map<Long, UUID> bi = blockIndex.get(block.getWorld().getName());
        if (bi == null || bi.isEmpty()) return null;
        UUID id = bi.get(packBlock(block.getX(), block.getY(), block.getZ()));
        return id == null ? null : cages.get(id);
    }

    /** Jaula cujo INTERIOR contém a localização; {@code null} se nenhuma. */
    public Cage getCageAt(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        Map<Long, Set<UUID>> ci = chunkIndex.get(loc.getWorld().getName());
        if (ci == null || ci.isEmpty()) return null;
        Set<UUID> ids = ci.get(packChunk(loc.getBlockX() >> 4, loc.getBlockZ() >> 4));
        if (ids == null || ids.isEmpty()) return null;
        for (UUID id : ids) {
            Cage c = cages.get(id);
            if (c != null && c.isActive() && c.isInsideInterior(loc)) return c;
        }
        return null;
    }

    public boolean isInsideCage(Location loc) {
        return getCageAt(loc) != null;
    }

    /**
     * True se o jogador está preso numa Jaula ATIVA agora (interior ou rastreio).
     * Jaula já encerrada ({@code active=false} / fora do mapa) retorna {@code false}
     * na hora — pérola e outras habilidades voltam a funcionar após 5 quebras ou 3 min.
     */
    public boolean isPlayerInsideActiveCage(Player player) {
        return player != null && resolvePlayerCage(player) != null;
    }

    /** Arremesso consumiu a pérola — marca para reembolso se o uso for anulado. */
    public void notePearlLaunched(Player player) {
        if (player == null) return;
        pendingPearlRefunds.merge(player.getUniqueId(), 1, Integer::sum);
    }

    /**
     * Devolve 1 pérola se havia um arremesso pendente, e zera o cooldown de 6s.
     * @return false se não havia pérola a devolver (evita duplicar item).
     */
    public boolean refundOneLaunchedPearl(Player player) {
        if (player == null) return false;
        UUID id = player.getUniqueId();
        Integer n = pendingPearlRefunds.get(id);
        if (n == null || n <= 0) return false;
        if (n <= 1) pendingPearlRefunds.remove(id);
        else pendingPearlRefunds.put(id, n - 1);
        givePearls(player, 1);
        plugin.getAbilityCooldownManager().clear(player, AbilityCooldownManager.Ability.ENDER_PEARL);
        return true;
    }

    /**
     * Remove pérolas em voo deste jogador e devolve cada uma ao inventário.
     * Usado ao prender na Jaula e como rede de segurança no impacto/teleporte.
     */
    public void cancelInFlightPearls(Player player) {
        if (player == null || !player.isOnline()) return;
        World world = player.getWorld();
        if (world == null) return;
        int removed = 0;
        for (EnderPearl pearl : world.getEntitiesByClass(EnderPearl.class)) {
            if (!(pearl.getShooter() instanceof Player shooter)) continue;
            if (!shooter.getUniqueId().equals(player.getUniqueId())) continue;
            pearl.remove();
            removed++;
        }
        for (int i = 0; i < removed; i++) refundOneLaunchedPearl(player);
    }

    public void clearPearlRefundState(UUID playerId) {
        if (playerId != null) pendingPearlRefunds.remove(playerId);
    }

    private void givePearls(Player player, int amount) {
        if (amount <= 0 || !player.isOnline()) return;
        Map<Integer, ItemStack> overflow =
                player.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, amount));
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    // ──────────────── Fronteira de explosão (TNT / creeper / etc.) ─────────────

    /**
     * Determina se uma explosão e um jogador estão em LADOS OPOSTOS da fronteira de
     * uma MESMA Jaula ativa (a casca de vidro vermelho). É a verificação central e
     * ÚNICA usada por todas as rotas de dano de explosão (TNT personalizada, TNT da
     * loja, TNT colocada, explosão vanilla) para conter a explosão ANTES de aplicar
     * dano, knockback, fogo, desgaste de armadura/Escudo e Combat Log.
     *
     * <p>Como os vidros da Jaula são blocos TEMPORÁRIOS controlados pelo plugin, esta
     * checagem NÃO depende do ray tracing/lista de blocos sólidos da explosão vanilla
     * (que vaza dano pelas quinas): consulta o gerenciador real de Jaulas — interior
     * oco + rastreio do preso.
     *
     * <p>Regras:
     * <ul>
     *   <li>Explosão fora + jogador dentro → separados (bloqueado);</li>
     *   <li>Explosão dentro + jogador fora → separados (bloqueado);</li>
     *   <li>Explosão e jogador na MESMA Jaula → NÃO separados (segue a lógica normal
     *       do Escudo, idêntica à de fora da Jaula);</li>
     *   <li>Explosão e jogador ambos fora de qualquer Jaula → NÃO separados
     *       (comportamento normal preservado).</li>
     * </ul>
     *
     * @return {@code true} se a explosão deve ser COMPLETAMENTE bloqueada para este jogador.
     */
    public boolean isSeparatedByActiveCage(Location explosionLocation, Player player) {
        if (explosionLocation == null || player == null) return false;
        Cage inCage = resolvePlayerCage(player);
        Cage boomCage = getCageAt(explosionLocation);
        // Mesmo lado (mesma Jaula ativa, ou ambos fora de qualquer Jaula) → não bloqueia.
        // Lados diferentes de uma fronteira de Jaula ativa → explosão contida.
        return inCage != boomCage;
    }

    /**
     * Jaula ativa que contém o jogador. Usa a posição atual (interior oco) e, como
     * reforço anti-dessincronização (knockback/glitch podem empurrar o preso para cima
     * da casca por um instante), o rastreio do preso mantido pelo gerenciador.
     */
    private Cage resolvePlayerCage(Player player) {
        Cage byLoc = getCageAt(player.getLocation());
        if (byLoc != null) return byLoc;
        UUID tracked = playerCage.get(player.getUniqueId());
        if (tracked != null) {
            Cage c = cages.get(tracked);
            if (c != null && c.isActive()) return c;
        }
        return null;
    }

    // ─────────────── Integração com o RESET da arena (proteção de Jaulas) ───────
    // Chamado pelos resets (arena principal e arena do Boss) para CADA bloco do snapshot
    // ANTES de aplicá-lo. Apenas a CASCA temporária da Jaula é preservada; o interior
    // continua sendo resetado normalmente. Para a casca, o estado de restauração pendente
    // é atualizado para o bloco correto pós-reset, de modo que ao destruir a Jaula ela
    // restaure o terreno atualizado (sem desfazer o reset).
    //
    // Caminho rápido: quando não há nenhuma Jaula ativa (o normal), retorna false na hora,
    // sem custo perceptível no reset.

    /**
     * @return {@code true} somente se o reset deve PULAR este bloco por ele fazer parte
     *         da casca temporária de uma Jaula ativa; {@code false} para o interior e demais blocos.
     */
    public boolean shouldPreserveDuringReset(World world, int x, int y, int z, BlockData snapshotData) {
        if (cages.isEmpty()) return false;                 // caminho rápido: sem Jaulas ativas
        String wName = world.getName();

        // 1) Bloco da casca (vidro): mantém o vidro e atualiza a restauração pendente.
        Map<Long, UUID> bi = blockIndex.get(wName);
        if (bi != null && !bi.isEmpty()) {
            UUID id = bi.get(packBlock(x, y, z));
            if (id != null) {
                Cage cage = cages.get(id);
                if (cage != null && cage.isActive()) {
                    if (snapshotData != null
                            && cage.updateRestoreState(x, y, z, snapshotData.getAsString())) {
                        resetTouched.add(cage.getId());
                    }
                    return true;
                }
            }
        }

        // 2) O INTERIOR da Jaula NÃO é preservado. Somente a casca temporária acima
        //    é protegida. Assim o /arena reset e o reset do Boss continuam restaurando
        //    normalmente minérios, chão e blocos colocados/quebrados dentro da Jaula,
        //    sem remover o vidro que mantém a Jaula ativa.
        return false;
    }

    /**
     * Re-persiste as Jaulas cujo estado de restauração foi atualizado durante o reset,
     * para que a recuperação em crash reflita o terreno pós-reset. Chamado ao FIM do reset.
     * Idempotente e best-effort.
     */
    public void finishResetTouched() {
        if (resetTouched.isEmpty()) return;
        List<UUID> ids = new ArrayList<>(resetTouched);
        resetTouched.clear();
        for (UUID id : ids) {
            Cage cage = cages.get(id);
            if (cage != null && cage.isActive()) persist(cage);
        }
    }

    /**
     * True se um deslocamento de {@code from} para {@code to} atravessaria a fronteira
     * de alguma Jaula (dentro→fora, fora→dentro ou entre jaulas diferentes).
     * Mudança de mundo é considerada fluxo administrativo e nunca é bloqueada.
     */
    public boolean wouldCrossCageBoundary(Location from, Location to) {
        if (from == null || to == null) return false;
        if (from.getWorld() == null || to.getWorld() == null) return false;
        if (!from.getWorld().equals(to.getWorld())) return false;
        Cage a = getCageAt(from);
        Cage b = getCageAt(to);
        return a != b;
    }

    /** Inverso de {@link #wouldCrossCageBoundary} — para outros itens especiais consultarem. */
    public boolean canTeleportBetween(Location from, Location to) {
        return !wouldCrossCageBoundary(from, to);
    }

    public Cage getCage(UUID id) {
        return id == null ? null : cages.get(id);
    }

    public UUID getTrackedCage(Player player) {
        return playerCage.get(player.getUniqueId());
    }

    public void untrack(Player player) {
        playerCage.remove(player.getUniqueId());
    }

    // ─────────────────────── Sistema de tentativas ────────────────────────────

    /**
     * Registra uma tentativa de quebra vinda de {@code p} contra a Jaula {@code cage}.
     * Só conta se o jogador estiver fisicamente dentro daquela mesma Jaula. Trata
     * dedupe (botão pressionado / eventos duplicados), progresso e destruição em 5/5.
     */
    public void tryRegisterAttempt(Cage cage, Player p) {
        if (cage == null || !cage.isActive()) return;

        Cage at = getCageAt(p.getLocation());
        if (at != cage) {
            // Jogador de fora tentando quebrar: sem contagem, mensagem com throttle.
            long now = System.currentTimeMillis();
            Long last = outsideMsgCooldown.get(p.getUniqueId());
            if (last == null || now - last > OUTSIDE_MSG_COOLDOWN_MS) {
                outsideMsgCooldown.put(p.getUniqueId(), now);
                p.sendActionBar(mm.deserialize("<#e22c27>Você não pode quebrar a Jaula por fora!"));
            }
            return;
        }

        if (cage.isBreakLocked()) {
            int seg = cage.breakLockSecondsLeft();
            p.sendActionBar(mm.deserialize(
                    "<#e22c27>A Jaula só pode ser quebrada em <bold>" + seg + "</bold>s!"));
            return;
        }

        long now = System.currentTimeMillis();
        Long last = attemptDebounce.get(p.getUniqueId());
        if (last != null && now - last < ATTEMPT_DEBOUNCE_MS) return;
        attemptDebounce.put(p.getUniqueId(), now);

        cage.addHit();
        World world = Bukkit.getWorld(cage.getWorld());
        if (world != null) {
            world.playSound(p.getLocation(), Sound.BLOCK_GLASS_HIT, 1f, 1.2f);
        }
        showProgress(cage);

        if (cage.getHits() >= HITS_TO_BREAK) {
            destroyCage(cage, DestroyReason.BREAK_COUNT);
        }
    }

    private void showProgress(Cage cage) {
        World world = Bukkit.getWorld(cage.getWorld());
        if (world == null) return;
        String bar = "<#e22c27><bold>Jaula: <#fcc850>" + cage.getHits() + "/" + HITS_TO_BREAK;
        for (Player p : world.getPlayers()) {
            if (getCageAt(p.getLocation()) == cage) {
                p.sendActionBar(mm.deserialize(bar));
            }
        }
    }

    private void announceTrapped(Cage cage) {
        World world = Bukkit.getWorld(cage.getWorld());
        if (world == null) return;
        for (Player p : world.getPlayers()) {
            if (getCageAt(p.getLocation()) == cage) {
                p.sendMessage(mm.deserialize(
                        "<#e22c27><bold>Jaula ▸ <reset><#cbd1d7>Você está preso em uma Jaula! "
                                + "<#a4a4a4>Aguarde <#fcc850>10 segundos <#a4a4a4>e depois quebre os vidros "
                                + "<#fcc850>" + HITS_TO_BREAK
                                + " <#a4a4a4>vezes <#cbd1d7>ou espere <#fcc850>" + CAGE_MAX_DURATION_MINUTES
                                + " minutos <#a4a4a4>para escapar."));
                p.playSound(p.getLocation(), Sound.BLOCK_GLASS_PLACE, 1f, 0.8f);
            }
        }
    }

    private void creationEffect(Cage cage) {
        World world = Bukkit.getWorld(cage.getWorld());
        if (world == null) return;
        Location center = new Location(world, cage.centerX(), cage.centerY(), cage.centerZ());
        world.playSound(center, Sound.BLOCK_GLASS_PLACE, 1f, 0.6f);
    }

    // ─────────────────────────────── Destruição ───────────────────────────────

    /**
     * Motivo do encerramento da Jaula. Só influencia mensagens/sons/logs — a rotina de
     * limpeza e libertação é EXATAMENTE a mesma para todos (ver {@link #destroyCage}).
     */
    public enum DestroyReason {
        BREAK_COUNT,   // 5 quebras válidas pelos presos
        TIME_EXPIRED,  // duração máxima da estrutura (3 min) esgotada
        EMPTY,         // ficou sem ninguém dentro → limpeza automática
        SHUTDOWN       // reload / desligamento do servidor
    }

    /**
     * Método CENTRAL e ÚNICO de encerramento da Jaula, usado por TODOS os fluxos
     * (5 quebras, tempo esgotado, limpeza por vazio e shutdown). Cuida tanto da
     * estrutura física quanto do estado LÓGICO dos presos, de forma idempotente:
     *
     * <ol>
     *   <li>Marca a Jaula como encerrada e a remove do registro ativo ANTES de limpar
     *       (idempotência: uma 2ª chamada — ex.: 5ª quebra ~junto do fim do tempo — retorna cedo);</li>
     *   <li>Cancela a tarefa de duração vinculada (evita 2º encerramento);</li>
     *   <li>Restaura os blocos originais (só onde ainda for o nosso vidro);</li>
     *   <li>Limpa índices espaciais, persistência e TODAS as referências da estrutura;</li>
     *   <li>Liberta cada preso: remove o estado lógico, ressincroniza o cliente (mata a
     *       colisão-fantasma dos vidros que sumiram), garante posição segura e reconfere
     *       no tick seguinte (spawn como último recurso).</li>
     * </ol>
     *
     * Como o estado lógico (playerCage / índices / active=false) é limpo aqui, todas as
     * verificações que dependem da Jaula ({@code onMove}, teleporte, /spawn, Ender Pearl,
     * itens especiais) voltam ao normal IMEDIATAMENTE, nos dois fluxos de destruição.
     */
    public void destroyCage(Cage cage, DestroyReason reason) {
        if (cage == null) return;
        // IDEMPOTÊNCIA: só o primeiro encerramento passa daqui (marca como encerrada antes de limpar).
        if (cages.remove(cage.getId()) == null) return;
        cage.setActive(false);

        // Cancela SEMPRE a tarefa de duração desta Jaula (se as 5 quebras encerraram antes,
        // isso impede a remoção automática de rodar de novo; e vice-versa).
        org.bukkit.scheduler.BukkitTask task = durationTasks.remove(cage.getId());
        if (task != null) task.cancel();

        // 1) Restaura os blocos originais (guarda os que voltaram para ressincronizar o cliente).
        World world = Bukkit.getWorld(cage.getWorld());
        List<Block> restored = new ArrayList<>();
        if (world != null) {
            for (Cage.TempBlock tb : cage.getTempBlocks()) {
                Block b = world.getBlockAt(tb.x(), tb.y(), tb.z());
                // Só restaura se ainda for o nosso vidro — não sobrescreve mudanças alheias.
                if (b.getType() == Material.RED_STAINED_GLASS) {
                    try {
                        b.setBlockData(Bukkit.createBlockData(tb.originalData()), false);
                        restored.add(b);
                    } catch (Throwable ignored) { }
                }
            }
        }

        // 2) Limpa índices espaciais e persistência da estrutura.
        unregister(cage);
        deletePersist(cage);

        // 3) Liberta os presos (mesma rotina para todos os motivos "vivos").
        boolean announce   = (reason == DestroyReason.BREAK_COUNT || reason == DestroyReason.TIME_EXPIRED);
        boolean liveServer = (reason != DestroyReason.SHUTDOWN); // no shutdown não dá pra teleportar/agendar
        List<UUID> freed = new ArrayList<>();
        for (Map.Entry<UUID, UUID> e : playerCage.entrySet()) {
            if (e.getValue().equals(cage.getId())) freed.add(e.getKey());
        }
        for (UUID uid : freed) {
            // Remove TODO o estado lógico do jogador vinculado a esta Jaula.
            playerCage.remove(uid);
            attemptDebounce.remove(uid);
            outsideMsgCooldown.remove(uid);

            Player p = Bukkit.getPlayer(uid);
            if (p == null || !p.isOnline()) continue;
            if (liveServer) releasePlayer(p, cage, restored);
            if (announce) {
                p.sendMessage(mm.deserialize("<#10fc46><bold>Jaula ▸ <reset><#cbd1d7>A Jaula foi destruída! Você está livre."));
            }
        }

        destructionEffect(cage, world);
    }

    /**
     * Solta de fato um jogador da Jaula recém-encerrada:
     * <ul>
     *   <li>Ressincroniza os blocos restaurados para o cliente;</li>
     *   <li><b>SEMPRE</b> reposiciona o jogador (teleporte real) para uma posição segura.
     *       Esse teleporte é o que de fato "solta" a colisão-fantasma dos vidros que já
     *       sumiram — era a causa de o jogador parado ficar preso no 8x8 quando a Jaula
     *       expirava por tempo (parado, o cliente não reavaliava a colisão sozinho).
     *       Só reenviar o bloco não bastava; o teleporte força o resync completo;</li>
     *   <li>Reconfere no tick seguinte para não sobrar dessincronização (spawn como
     *       último recurso).</li>
     * </ul>
     */
    private void releasePlayer(Player p, Cage cage, List<Block> restored) {
        // Ressincroniza os vidros que voltaram a ser o bloco original (reforço visual).
        for (Block b : restored) {
            try { p.sendBlockChange(b.getLocation(), b.getBlockData()); } catch (Throwable ignored) { }
        }

        // Alvo seguro: posição ATUAL (centralizada no bloco) se já for segura — assim o
        // jogador quase não se move, mas o teleporte ainda força o resync; senão, uma
        // coluna livre do antigo interior; spawn como fallback final.
        Location target = safeReleaseTarget(p, cage);
        if (target != null) p.teleport(target);

        // Verificação no tick seguinte: se ainda estiver preso/dessincronizado, corrige.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (safeStandingOrNull(p.getLocation()) != null) return; // já está livre
            Location retry = findSafeInterior(p.getWorld(),
                    cage.getMinX(), cage.getMinY(), cage.getMinZ(),
                    cage.getMaxX(), cage.getMaxY(), cage.getMaxZ(),
                    p.getLocation().getBlockX(), p.getLocation().getBlockZ(), p.getLocation());
            if (retry == null) retry = plugin.getSpawnLocation();
            if (retry != null) p.teleport(retry);
        });
    }

    /**
     * Destino do teleporte de libertação. Se a posição atual já é segura, usa-a
     * centralizada no bloco (movimento mínimo, mas garante um teleporte de verdade →
     * resync). Caso contrário, procura o interior antigo; por fim, o spawn.
     */
    private Location safeReleaseTarget(Player p, Cage cage) {
        Location cur = p.getLocation();
        if (safeStandingOrNull(cur) != null) {
            return new Location(cur.getWorld(),
                    cur.getBlockX() + 0.5, cur.getY(), cur.getBlockZ() + 0.5,
                    cur.getYaw(), cur.getPitch());
        }
        Location interior = findSafeInterior(p.getWorld(),
                cage.getMinX(), cage.getMinY(), cage.getMinZ(),
                cage.getMaxX(), cage.getMaxY(), cage.getMaxZ(),
                cur.getBlockX(), cur.getBlockZ(), cur);
        return interior != null ? interior : plugin.getSpawnLocation();
    }

    /** A própria localização se pés e cabeça estiverem livres (não sufoca); senão {@code null}. */
    private Location safeStandingOrNull(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        Block feet = loc.getBlock();
        Block head = feet.getRelative(0, 1, 0);
        if (feet.getType().isSolid() || head.getType().isSolid()) return null;
        return loc;
    }

    private void destructionEffect(Cage cage, World world) {
        if (world == null) return;
        Location center = new Location(world, cage.centerX(), cage.centerY(), cage.centerZ());
        world.playSound(center, Sound.BLOCK_GLASS_BREAK, 1f, 1f);
        world.spawnParticle(Particle.BLOCK, center, 40, 2.5, 2.5, 2.5, glassData);
    }

    // ─────────────────── Saída de jogadores / limpeza automática ───────────────

    /**
     * Chamado quando um jogador some da Jaula (quit/death/mudança de mundo). Se a
     * Jaula ficar sem nenhum jogador dentro, é removida automaticamente.
     */
    public void handlePlayerRemoved(Player player) {
        UUID cageId = playerCage.remove(player.getUniqueId());
        attemptDebounce.remove(player.getUniqueId());
        outsideMsgCooldown.remove(player.getUniqueId());
        clearPearlRefundState(player.getUniqueId());
        if (cageId == null) return;
        Cage cage = cages.get(cageId);
        if (cage == null) return;
        if (!hasAnyPlayerInside(cage)) {
            destroyCage(cage, DestroyReason.EMPTY);
        }
    }

    private boolean hasAnyPlayerInside(Cage cage) {
        World world = Bukkit.getWorld(cage.getWorld());
        if (world == null) return false;
        for (Player p : world.getPlayers()) {
            if (getCageAt(p.getLocation()) == cage) return true;
        }
        return false;
    }

    // ─────────────────────────────── Persistência ─────────────────────────────

    private void persist(Cage cage) {
        try {
            Connection conn = plugin.getDatabaseManager().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR REPLACE INTO cage_blocks (cage_id, world, x, y, z, block_data) VALUES (?,?,?,?,?,?)")) {
                for (Cage.TempBlock tb : cage.getTempBlocks()) {
                    ps.setString(1, cage.getId().toString());
                    ps.setString(2, cage.getWorld());
                    ps.setInt(3, tb.x());
                    ps.setInt(4, tb.y());
                    ps.setInt(5, tb.z());
                    ps.setString(6, tb.originalData());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        } catch (SQLException e) {
            // Best-effort: a Jaula segue funcional em memória (destroy/shutdown restauram).
            plugin.getLogger().log(Level.WARNING, "Não foi possível persistir a Jaula " + cage.getId(), e);
        }
    }

    private void deletePersist(Cage cage) {
        try {
            Connection conn = plugin.getDatabaseManager().getConnection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM cage_blocks WHERE cage_id = ?")) {
                ps.setString(1, cage.getId().toString());
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Não foi possível limpar a Jaula " + cage.getId() + " do banco", e);
        }
    }

    /**
     * Recupera blocos de Jaulas deixados por um crash (onDisable não rodou): restaura
     * o estado ORIGINAL de cada bloco persistido e limpa a tabela. Chamado no onEnable.
     */
    public void recoverFromDatabase() {
        int restored = 0;
        try {
            Connection conn = plugin.getDatabaseManager().getConnection();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT world, x, y, z, block_data FROM cage_blocks")) {
                while (rs.next()) {
                    World world = Bukkit.getWorld(rs.getString("WORLD"));
                    if (world == null) continue;
                    Block b = world.getBlockAt(rs.getInt("X"), rs.getInt("Y"), rs.getInt("Z"));
                    try {
                        b.setBlockData(Bukkit.createBlockData(rs.getString("BLOCK_DATA")), false);
                        restored++;
                    } catch (Throwable ignored) { }
                }
            }
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("DELETE FROM cage_blocks");
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Falha na recuperação de Jaulas do banco", e);
        }
        if (restored > 0) {
            plugin.getLogger().info("[Jaula] Recuperados " + restored + " blocos de Jaulas de uma sessão anterior.");
        }
    }

    /** Restaura e limpa TODAS as Jaulas ativas. Chamado no onDisable (antes do DB fechar). */
    public void shutdown() {
        for (Cage cage : new ArrayList<>(cages.values())) {
            destroyCage(cage, DestroyReason.SHUTDOWN);
        }
        cages.clear();
        blockIndex.clear();
        chunkIndex.clear();
        playerCage.clear();
        attemptDebounce.clear();
        outsideMsgCooldown.clear();
        durationTasks.clear();
    }
}
