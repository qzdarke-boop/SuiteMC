package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.thepit.PlayerData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class PlayerDataManager {

    private final PSDK plugin;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    public PlayerDataManager(PSDK plugin) {
        this.plugin = plugin;
        startAutoSaveTask();
    }

    private void startAutoSaveTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                List<PlayerData> dirty = new ArrayList<>();
                for (PlayerData data : cache.values()) {
                    if (data.isDirty()) dirty.add(data);
                }
                if (!dirty.isEmpty()) saveBatchSync(dirty);
            }
        }.runTaskTimerAsynchronously(plugin, 6000L, 6000L);
    }

    public void loadPlayer(Player player) {
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        loadPlayerAsync(uuid, name).thenAccept(data -> {
            data.setName(name);
            cache.put(uuid, data);
        });
    }

    public void unloadPlayer(Player player) {
        PlayerData data = cache.remove(player.getUniqueId());
        if (data != null && data.isDirty()) {
            savePlayerAsync(data);
        }
    }

    public void saveAllPlayers() {
        List<PlayerData> all = new ArrayList<>(cache.values());
        if (!all.isEmpty()) saveBatchSync(all);
    }

    public PlayerData getPlayerData(Player player) {
        return cache.get(player.getUniqueId());
    }

    public PlayerData getPlayerData(UUID uuid) {
        return cache.get(uuid);
    }

    public boolean isLoaded(Player player) {
        return cache.containsKey(player.getUniqueId());
    }

    // --- Async/sync DB operations ---

    private CompletableFuture<PlayerData> loadPlayerAsync(UUID uuid, String name) {
        CompletableFuture<PlayerData> future = new CompletableFuture<>();
        new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    future.complete(loadPlayerSync(uuid, name));
                } catch (Exception e) {
                    plugin.getLogger().log(Level.SEVERE, "Erro ao carregar jogador: " + uuid, e);
                    future.complete(new PlayerData(uuid, name));
                }
            }
        }.runTaskAsynchronously(plugin);
        return future;
    }

    private PlayerData loadPlayerSync(UUID uuid, String name) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                .prepareStatement("SELECT * FROM player_data WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new PlayerData(uuid, rs.getString("name"),
                        rs.getInt("level"), rs.getLong("xp"),
                        rs.getInt("kills"), rs.getInt("deaths"),
                        rs.getLong("blocks_placed"), rs.getLong("blocks_broken"));
            }
            PlayerData newData = new PlayerData(uuid, name);
            savePlayerSync(newData);
            return newData;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Erro ao carregar jogador " + uuid, e);
            return new PlayerData(uuid, name);
        }
    }

    private void savePlayerAsync(PlayerData data) {
        new BukkitRunnable() {
            @Override
            public void run() { savePlayerSync(data); }
        }.runTaskAsynchronously(plugin);
    }

    private void savePlayerSync(PlayerData data) {
        String sql = """
                INSERT OR REPLACE INTO player_data (uuid, name, level, xp, kills, deaths, blocks_placed, blocks_broken, last_updated)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, data.getUuid().toString());
            ps.setString(2, data.getName());
            ps.setInt(3, data.getLevel());
            ps.setLong(4, data.getXp());
            ps.setInt(5, data.getKills());
            ps.setInt(6, data.getDeaths());
            ps.setLong(7, data.getBlocksPlaced());
            ps.setLong(8, data.getBlocksBroken());
            ps.setLong(9, System.currentTimeMillis());
            ps.executeUpdate();
            data.markClean();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Erro ao salvar jogador " + data.getUuid(), e);
        }
    }

    private void saveBatchSync(List<PlayerData> players) {
        String sql = """
                INSERT OR REPLACE INTO player_data (uuid, name, level, xp, kills, deaths, blocks_placed, blocks_broken, last_updated)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        try {
            Connection conn = plugin.getDatabaseManager().getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (PlayerData data : players) {
                    ps.setString(1, data.getUuid().toString());
                    ps.setString(2, data.getName());
                    ps.setInt(3, data.getLevel());
                    ps.setLong(4, data.getXp());
                    ps.setInt(5, data.getKills());
                    ps.setInt(6, data.getDeaths());
                    ps.setLong(7, data.getBlocksPlaced());
                    ps.setLong(8, data.getBlocksBroken());
                    ps.setLong(9, System.currentTimeMillis());
                    ps.addBatch();
                    data.markClean();
                }
                ps.executeBatch();
            }
            conn.commit();
            conn.setAutoCommit(true);
        } catch (SQLException e) {
            try { plugin.getDatabaseManager().getConnection().rollback(); } catch (SQLException ignored) {}
            try { plugin.getDatabaseManager().getConnection().setAutoCommit(true); } catch (SQLException ignored) {}
            plugin.getLogger().log(Level.SEVERE, "Erro ao salvar batch de jogadores", e);
        }
    }
}
