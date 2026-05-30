package com.psdk.economy;

import com.psdk.PSDK;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.*;
import java.util.*;
import java.util.logging.Level;

public class EconomyManager {

    public record TopEntry(String name, double value) {}

    private enum Currency {
        REAIS("reais"), COINS("coins");
        final String col;
        Currency(String col) { this.col = col; }
    }

    private final PSDK plugin;
    private volatile List<TopEntry> topReaisCache = List.of();
    private volatile List<TopEntry> topCoinsCache = List.of();
    private volatile List<TopEntry> topKillsCache = List.of();
    private volatile List<TopEntry> topDeathsCache = List.of();

    public EconomyManager(PSDK plugin) {
        this.plugin = plugin;
        startTopCacheTask();
    }

    private void startTopCacheTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                refreshTopCaches();
            }
        }.runTaskTimerAsynchronously(plugin, 100L, 6000L);
    }

    private void refreshTopCaches() {
        topReaisCache = queryTop("SELECT name, reais AS value FROM player_economy ORDER BY reais DESC LIMIT 10");
        topCoinsCache = queryTop("SELECT name, coins AS value FROM player_economy ORDER BY coins DESC LIMIT 10");
        topKillsCache = queryTop("SELECT name, kills AS value FROM player_data ORDER BY kills DESC LIMIT 10");
        topDeathsCache = queryTop("SELECT name, deaths AS value FROM player_data ORDER BY deaths DESC LIMIT 10");
    }

    private List<TopEntry> queryTop(String sql) {
        List<TopEntry> list = new ArrayList<>();
        try (Statement stmt = plugin.getDatabaseManager().getConnection().createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new TopEntry(rs.getString("name"), rs.getDouble("value")));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao consultar top", e);
        }
        return list;
    }

    // ==================== REAIS (moeda paga) ====================

    public double getReais(UUID uuid) {
        return getCurrency(uuid, Currency.REAIS);
    }

    public void setReais(UUID uuid, String name, double amount) {
        setCurrency(uuid, name, Currency.REAIS, amount);
    }

    public void addReais(UUID uuid, String name, double amount) {
        addCurrency(uuid, name, Currency.REAIS, amount);
    }

    public boolean removeReais(UUID uuid, double amount) {
        return removeCurrency(uuid, Currency.REAIS, amount);
    }

    public boolean hasReais(UUID uuid, double amount) {
        return getReais(uuid) >= amount;
    }

    // ==================== COINS (moeda in-game) ====================

    public double getCoins(UUID uuid) {
        return getCurrency(uuid, Currency.COINS);
    }

    public void setCoins(UUID uuid, String name, double amount) {
        setCurrency(uuid, name, Currency.COINS, amount);
    }

    public void addCoins(UUID uuid, String name, double amount) {
        addCurrency(uuid, name, Currency.COINS, amount);
    }

    public boolean removeCoins(UUID uuid, double amount) {
        return removeCurrency(uuid, Currency.COINS, amount);
    }

    public boolean hasCoins(UUID uuid, double amount) {
        return getCoins(uuid) >= amount;
    }

    // ==================== Generic helpers ====================

    private double getCurrency(UUID uuid, Currency currency) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                .prepareStatement("SELECT " + currency.col + " FROM player_economy WHERE uuid = ?");) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble(1);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao obter " + currency.col, e);
        }
        return 0;
    }

    private void setCurrency(UUID uuid, String name, Currency currency, double amount) {
        String sql = "INSERT INTO player_economy (uuid, name, " + currency.col + ") VALUES (?, ?, ?) " +
                "ON CONFLICT(uuid) DO UPDATE SET " + currency.col + " = excluded." + currency.col + ", name = excluded.name";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.setDouble(3, Math.max(0, amount));
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao definir " + currency.col, e);
        }
    }

    private void addCurrency(UUID uuid, String name, Currency currency, double amount) {
        if (amount == 0) return;
        ensureAccount(uuid, name);
        String sql = "UPDATE player_economy SET " + currency.col + " = " + currency.col + " + ?, name = ? WHERE uuid = ?";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setDouble(1, amount);
            ps.setString(2, name);
            ps.setString(3, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao adicionar " + currency.col, e);
        }
    }
    private boolean removeCurrency(UUID uuid, Currency currency, double amount) {
        double current = getCurrency(uuid, currency);
        if (current < amount) return false;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                .prepareStatement("UPDATE player_economy SET " + currency.col + " = " + currency.col + " - ? WHERE uuid = ?")) {
            ps.setDouble(1, amount);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover " + currency.col, e);
            return false;
        }
    }

    public void ensureAccount(UUID uuid, String name) {
        String sql = """
                INSERT INTO player_economy (uuid, name, reais, coins) VALUES (?, ?, 0, 0)
                ON CONFLICT(uuid) DO UPDATE SET name = excluded.name""";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao criar conta de economia", e);
        }
    }

    public List<TopEntry> getTopReais() { return topReaisCache; }
    public List<TopEntry> getTopCoins() { return topCoinsCache; }
    public List<TopEntry> getTopKills() { return topKillsCache; }
    public List<TopEntry> getTopDeaths() { return topDeathsCache; }
}
