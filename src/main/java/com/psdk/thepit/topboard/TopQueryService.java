package com.psdk.thepit.topboard;

import com.psdk.PSDK;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.logging.Level;

/**
 * Consultas unificadas de ranking com cache de 15 segundos (até 100 entradas por tipo/período).
 */
public class TopQueryService {

    public static final int MAX_RANK = 100;
    public static final int PAGE_SIZE = 10;

    private final PSDK plugin;
    private final Map<String, List<TopEntry>> cache = new HashMap<>();
    private volatile long lastRefreshMs;

    public TopQueryService(PSDK plugin) {
        this.plugin = plugin;
        startRefreshTask();
    }

    public void startRefreshTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                refreshAll();
            }
        }.runTaskTimerAsynchronously(plugin, 20L, 300L);
        new BukkitRunnable() {
            @Override
            public void run() {
                refreshAll();
            }
        }.runTaskAsynchronously(plugin);
    }

    public List<TopEntry> getPage(TopBoardType type, TopPeriod period, int page) {
        ensureFresh();
        List<TopEntry> all = cache.getOrDefault(cacheKey(type, period), List.of());
        int start = Math.max(0, page) * PAGE_SIZE;
        if (start >= all.size()) return List.of();
        int end = Math.min(all.size(), start + PAGE_SIZE);
        return all.subList(start, end);
    }

    public TopEntry getEntry(TopBoardType type, TopPeriod period, int rank) {
        if (rank < 1 || rank > MAX_RANK) return null;
        ensureFresh();
        List<TopEntry> all = cache.getOrDefault(cacheKey(type, period), List.of());
        int index = rank - 1;
        if (index >= all.size()) return null;
        return all.get(index);
    }

    private void ensureFresh() {
        if (System.currentTimeMillis() - lastRefreshMs > 20_000L && plugin.isEnabled()) {
            refreshAll();
        }
    }

    public void refreshAll() {
        Map<String, List<TopEntry>> next = new HashMap<>();
        for (TopBoardType type : TopBoardType.values()) {
            for (TopPeriod period : TopPeriod.values()) {
                next.put(cacheKey(type, period), queryTop(type, period));
            }
        }
        synchronized (cache) {
            cache.clear();
            cache.putAll(next);
            lastRefreshMs = System.currentTimeMillis();
        }
    }

    private String cacheKey(TopBoardType type, TopPeriod period) {
        return period.getId() + "_" + type.getId();
    }

    private List<TopEntry> queryTop(TopBoardType type, TopPeriod period) {
        String sql = buildSql(type, period);
        if (sql == null) return List.of();

        List<TopEntry> list = new ArrayList<>();
        try (Connection conn = plugin.getDatabaseManager().newConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, MAX_RANK);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString("name");
                    list.add(new TopEntry(parseUuid(rs.getString("uuid")),
                            name != null ? name : "Desconhecido", rs.getDouble("v")));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao consultar top " + type + "/" + period, e);
        }
        return list;
    }

    private String buildSql(TopBoardType type, TopPeriod period) {
        if (period == TopPeriod.GLOBAL) {
            return switch (type) {
                case KILLS -> "SELECT uuid, name, kills AS v FROM player_data ORDER BY kills DESC LIMIT ?";
                case COINS -> "SELECT uuid, name, coins AS v FROM player_economy ORDER BY coins DESC LIMIT ?";
                case HOURS -> "SELECT uuid, name, total_playtime_ms AS v FROM player_data ORDER BY total_playtime_ms DESC LIMIT ?";
            };
        }

        String column = switch (type) {
            case KILLS -> period == TopPeriod.WEEKLY ? "weekly_kills" : "monthly_kills";
            case COINS -> period == TopPeriod.WEEKLY ? "weekly_coins" : "monthly_coins";
            case HOURS -> period == TopPeriod.WEEKLY ? "weekly_playtime_ms" : "monthly_playtime_ms";
        };
        return "SELECT uuid, name, " + column + " AS v FROM player_period_stats ORDER BY " + column + " DESC LIMIT ?";
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
