package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.thepit.ArenaData;
import com.psdk.thepit.ArenaData.BlockPosition;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.sql.*;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class ArenaManager {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    public static final long ARENA_RESET_TICKS = 12000L;
    private static final int SAVE_BLOCKS_PER_TICK = 5000;
    private static final int RESET_BLOCKS_PER_TICK = 5000;
    private static final int DB_BATCH_SIZE = 10000;
    private static final long MAX_ARENA_VOLUME = 50_000_000L; // 50 milhões de blocos máximo
    private static final long WARN_ARENA_VOLUME = 5_000_000L; // Avisa acima de 5 milhões

    private final PSDK plugin;
    private ArenaData arenaData;
    private boolean resetting = false;
    private boolean saving = false;
    private BukkitTask autoResetTask;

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
                String worldName = rs.getString("world");
                if (worldName == null || worldName.isEmpty()) return;
                World world = Bukkit.getWorld(worldName);
                if (world == null) {
                    plugin.getLogger().warning("[ThePit] Mundo da arena nao encontrado: " + worldName);
                    return;
                }
                arenaData.setPos1(new Location(world, rs.getInt("pos1_x"), rs.getInt("pos1_y"), rs.getInt("pos1_z")));
                arenaData.setPos2(new Location(world, rs.getInt("pos2_x"), rs.getInt("pos2_y"), rs.getInt("pos2_z")));
            }
            if (!arenaData.hasBothPositions()) return;

            // Conta registros primeiro para pré-alocar o HashMap
            int blockCount = 0;
            try (Statement countStmt = conn.createStatement();
                 ResultSet countRs = countStmt.executeQuery("SELECT COUNT(*) FROM arena_blocks")) {
                if (countRs.next()) blockCount = countRs.getInt(1);
            }

            if (blockCount > 0) {
                arenaData.setOriginalBlocks(new HashMap<>());
                arenaData.setBlocksInDatabase(blockCount);
                arenaData.setDefined(true);
                refreshBoundsCache();
                plugin.getLogger().info("[ThePit] Arena definida com " + String.format("%,d", blockCount)
                        + " blocos no SQLite (sem carregar na RAM).");
                startAutoReset();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "[ThePit] Erro ao carregar arena", e);
        }
    }

    public void saveArena() {
        if (!arenaData.hasBothPositions()) return;
        World world = arenaData.getPos1().getWorld();
        if (world == null) return;

        Map<BlockPosition, BlockData> blocks = arenaData.getOriginalBlocks();
        if (blocks.isEmpty() && arenaData.getBlocksInDatabase() > 0) return;
        String worldName = world.getName();
        int p1x = arenaData.getPos1().getBlockX(), p1y = arenaData.getPos1().getBlockY(), p1z = arenaData.getPos1().getBlockZ();
        int p2x = arenaData.getPos2().getBlockX(), p2y = arenaData.getPos2().getBlockY(), p2z = arenaData.getPos2().getBlockZ();

        Map<BlockPosition, String> serialized = new HashMap<>();
        for (Map.Entry<BlockPosition, BlockData> entry : blocks.entrySet()) {
            serialized.put(entry.getKey(), entry.getValue().getAsString());
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Connection conn = plugin.getDatabaseManager().getConnection();
                synchronized (conn) {
                    conn.setAutoCommit(false);

                    try (PreparedStatement ps = conn.prepareStatement("""
                            INSERT OR REPLACE INTO arena_meta (id, world, pos1_x, pos1_y, pos1_z, pos2_x, pos2_y, pos2_z)
                            VALUES ('main', ?, ?, ?, ?, ?, ?, ?)""")) {
                        ps.setString(1, worldName);
                        ps.setInt(2, p1x);
                        ps.setInt(3, p1y);
                        ps.setInt(4, p1z);
                        ps.setInt(5, p2x);
                        ps.setInt(6, p2y);
                        ps.setInt(7, p2z);
                        ps.executeUpdate();
                    }

                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM arena_blocks");
                    }

                    try (PreparedStatement ins = conn.prepareStatement(
                            "INSERT INTO arena_blocks (x, y, z, block_data) VALUES (?, ?, ?, ?)")) {
                        int count = 0;
                        for (Map.Entry<BlockPosition, String> entry : serialized.entrySet()) {
                            BlockPosition pos = entry.getKey();
                            ins.setInt(1, pos.getX());
                            ins.setInt(2, pos.getY());
                            ins.setInt(3, pos.getZ());
                            ins.setString(4, entry.getValue());
                            ins.addBatch();
                            count++;
                            if (count % DB_BATCH_SIZE == 0) {
                                ins.executeBatch();
                            }
                        }
                        ins.executeBatch();
                    }

                    conn.commit();
                    conn.setAutoCommit(true);
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "[ThePit] Erro ao salvar arena", e);
                try { plugin.getDatabaseManager().getConnection().rollback(); } catch (SQLException ignored) {}
                try { plugin.getDatabaseManager().getConnection().setAutoCommit(true); } catch (SQLException ignored) {}
            }
        });
    }

    public void saveSnapshot(Location pos1, Location pos2, Player requester) {
        if (saving) {
            if (requester != null)
                requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#e22c27>Já existe um salvamento em progresso."));
            return;
        }
        if (pos1.getWorld() == null) return;

        arenaData.setPos1(pos1);
        arenaData.setPos2(pos2);

        long volume = arenaData.getVolume();

        if (volume > MAX_ARENA_VOLUME) {
            if (requester != null) {
                requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#e22c27>Arena muito grande!"));
                requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#e22c27>Volume: <#fcc850>" + 
                        String.format("%,d", volume) + " <#e22c27>blocos (max: <#fcc850>" + 
                        String.format("%,d", MAX_ARENA_VOLUME) + "<#e22c27>)"));
                requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#a4a4a4>Reduza a seleção ou aumente MAX_ARENA_VOLUME no código."));
            }
            return;
        }

        if (volume > WARN_ARENA_VOLUME && requester != null) {
            long estimatedMB = (volume * 100) / (1024 * 1024); // ~100 bytes por bloco
            requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#fcc850>AVISO: Arena grande!"));
            requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#a4a4a4>Memoria estimada: <#fcc850>~" + estimatedMB + " MB"));
            requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#a4a4a4>Isso pode demorar alguns minutos..."));
        }

        saving = true;
        World world = pos1.getWorld();
        int minX = arenaData.getMinX(), maxX = arenaData.getMaxX();
        int minY = arenaData.getMinY(), maxY = arenaData.getMaxY();
        int minZ = arenaData.getMinZ(), maxZ = arenaData.getMaxZ();

        // Pré-aloca o HashMap para evitar rehashing (causa picos de memória)
        int initialCapacity = (int) Math.min(volume * 1.4, Integer.MAX_VALUE - 16);
        Map<BlockPosition, BlockData> snapshot = new HashMap<>(initialCapacity);

        if (requester != null)
            requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#fcc850>Salvando arena (" + volume + " blocos)..."));

        new BukkitRunnable() {
            int cx = minX, cy = minY, cz = minZ;

            @Override
            public void run() {
                int processed = 0;
                while (processed < SAVE_BLOCKS_PER_TICK) {
                    if (cx > maxX) break;

                    Block block = world.getBlockAt(cx, cy, cz);
                    snapshot.put(new BlockPosition(cx, cy, cz), block.getBlockData().clone());
                    processed++;

                    cz++;
                    if (cz > maxZ) {
                        cz = minZ;
                        cy++;
                        if (cy > maxY) {
                            cy = minY;
                            cx++;
                        }
                    }
                }

                if (cx > maxX) {
                    cancel();
                    int total = snapshot.size();
                    arenaData.setOriginalBlocks(new HashMap<>());
                    arenaData.setBlocksInDatabase(total);
                    arenaData.setDefined(true);
                    refreshBoundsCache();
                    saving = false;
                    persistSnapshotToDatabase(snapshot, world.getName(), requester);
                    snapshot.clear();
                    startAutoReset();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static final int RESET_DB_FETCH = 8000;

    public void resetArena(Runnable onComplete) {
        if (resetting || !arenaData.isDefined()) return;
        resetting = true;
        World world = arenaData.getPos1().getWorld();
        if (world == null) { resetting = false; return; }

        final int[] offset = {0};
        final boolean[] busy = {false};

        new BukkitRunnable() {
            @Override
            public void run() {
                if (busy[0]) return;
                busy[0] = true;
                int currentOffset = offset[0];

                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    List<String[]> batch = fetchBlockBatch(currentOffset, RESET_BLOCKS_PER_TICK);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        for (String[] row : batch) {
                            try {
                                world.getBlockAt(Integer.parseInt(row[0]), Integer.parseInt(row[1]), Integer.parseInt(row[2]))
                                        .setBlockData(Bukkit.createBlockData(row[3]), false);
                            } catch (Exception ignored) {}
                        }
                        offset[0] += batch.size();
                        busy[0] = false;
                        if (batch.isEmpty()) {
                            cancel();
                            resetting = false;
                            if (onComplete != null) onComplete.run();
                        }
                    });
                });
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private List<String[]> fetchBlockBatch(int offset, int limit) {
        List<String[]> rows = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT x, y, z, block_data FROM arena_blocks LIMIT ? OFFSET ?")) {
            ps.setInt(1, limit);
            ps.setInt(2, offset);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                rows.add(new String[]{
                        String.valueOf(rs.getInt("x")),
                        String.valueOf(rs.getInt("y")),
                        String.valueOf(rs.getInt("z")),
                        rs.getString("block_data")
                });
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "[ThePit] Erro ao ler blocos da arena", e);
        }
        return rows;
    }

    private void persistSnapshotToDatabase(Map<BlockPosition, BlockData> snapshot, String worldName, Player requester) {
        int p1x = arenaData.getPos1().getBlockX(), p1y = arenaData.getPos1().getBlockY(), p1z = arenaData.getPos1().getBlockZ();
        int p2x = arenaData.getPos2().getBlockX(), p2y = arenaData.getPos2().getBlockY(), p2z = arenaData.getPos2().getBlockZ();
        int total = snapshot.size();

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Connection conn = plugin.getDatabaseManager().getConnection();
                synchronized (conn) {
                    conn.setAutoCommit(false);
                    try (PreparedStatement ps = conn.prepareStatement("""
                            INSERT OR REPLACE INTO arena_meta (id, world, pos1_x, pos1_y, pos1_z, pos2_x, pos2_y, pos2_z)
                            VALUES ('main', ?, ?, ?, ?, ?, ?, ?)""")) {
                        ps.setString(1, worldName);
                        ps.setInt(2, p1x); ps.setInt(3, p1y); ps.setInt(4, p1z);
                        ps.setInt(5, p2x); ps.setInt(6, p2y); ps.setInt(7, p2z);
                        ps.executeUpdate();
                    }
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("DELETE FROM arena_blocks");
                    }
                    try (PreparedStatement ins = conn.prepareStatement(
                            "INSERT INTO arena_blocks (x, y, z, block_data) VALUES (?, ?, ?, ?)")) {
                        int count = 0;
                        for (Map.Entry<BlockPosition, BlockData> entry : snapshot.entrySet()) {
                            BlockPosition pos = entry.getKey();
                            ins.setInt(1, pos.getX());
                            ins.setInt(2, pos.getY());
                            ins.setInt(3, pos.getZ());
                            ins.setString(4, entry.getValue().getAsString());
                            ins.addBatch();
                            if (++count % DB_BATCH_SIZE == 0) ins.executeBatch();
                        }
                        ins.executeBatch();
                    }
                    conn.commit();
                    conn.setAutoCommit(true);
                }
                if (requester != null && requester.isOnline()) {
                    Bukkit.getScheduler().runTask(plugin, () ->
                            requester.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#10fc46>Arena salva! <#fcc850>"
                                    + String.format("%,d", total) + " <#10fc46>blocos no SQLite.")));
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "[ThePit] Erro ao salvar arena no SQLite", e);
            }
        });
    }

    public void startAutoReset() {
        if (autoResetTask != null) autoResetTask.cancel();
        autoResetTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!arenaData.isDefined()) return;
                plugin.getServer().sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#fcc850>Resetando arena..."));
                resetArena(() ->
                        plugin.getServer().sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>The Pit<#a4a4a4>] <#10fc46>Arena resetada com sucesso!")));
            }
        }.runTaskTimer(plugin, ARENA_RESET_TICKS, ARENA_RESET_TICKS);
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

    public ArenaData getArenaData() { return arenaData; }
    public boolean isResetting()    { return resetting; }
    public boolean isSaving()       { return saving; }
}
