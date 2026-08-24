package com.rede.wins.proxy.storage;

import com.rede.wins.proxy.WinsProxy;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class WinsRepository {
    private final WinsProxy plugin;
    private Connection connection;

    public WinsRepository(WinsProxy plugin) {
        this.plugin = plugin;
    }

    public synchronized void open() {
        try {
            Path file = plugin.getDataDirectory().resolve("wins.db");
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode=WAL");
                stmt.execute("PRAGMA busy_timeout=10000");
                stmt.execute("""
                        CREATE TABLE IF NOT EXISTS wins (
                            uuid TEXT PRIMARY KEY,
                            name TEXT NOT NULL,
                            wins INTEGER NOT NULL DEFAULT 0,
                            updated_at INTEGER NOT NULL
                        )
                        """);
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_wins_amount ON wins(wins DESC)");
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_wins_name ON wins(name COLLATE NOCASE)");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao abrir SQLite de wins", e);
        }
    }

    public synchronized void close() {
        if (connection == null) return;
        try {
            connection.close();
        } catch (Exception e) {
            plugin.getLogger().warn("Erro ao fechar SQLite: {}", e.getMessage());
        }
    }

    public synchronized int getWins(UUID uuid) {
        try (PreparedStatement stmt = connection.prepareStatement("SELECT wins FROM wins WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? Math.max(0, rs.getInt("wins")) : 0;
            }
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao ler wins de {}", uuid, e);
            return 0;
        }
    }

    public synchronized Optional<WinsRecord> findByName(String name) {
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT uuid, name, wins FROM wins WHERE name = ? COLLATE NOCASE LIMIT 1")) {
            stmt.setString(1, name);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new WinsRecord(
                        UUID.fromString(rs.getString("uuid")),
                        rs.getString("name"),
                        rs.getInt("wins")));
            }
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao buscar jogador {}", name, e);
            return Optional.empty();
        }
    }

    public synchronized void upsert(UUID uuid, String name, int wins) {
        if (wins <= 0) {
            delete(uuid);
            return;
        }
        try (PreparedStatement stmt = connection.prepareStatement("""
                INSERT INTO wins (uuid, name, wins, updated_at) VALUES (?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    wins = excluded.wins,
                    updated_at = excluded.updated_at
                """)) {
            stmt.setString(1, uuid.toString());
            stmt.setString(2, name == null || name.isBlank() ? "Desconhecido" : name);
            stmt.setInt(3, wins);
            stmt.setLong(4, System.currentTimeMillis());
            stmt.executeUpdate();
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao salvar wins de {}", uuid, e);
        }
    }

    public synchronized void delete(UUID uuid) {
        try (PreparedStatement stmt = connection.prepareStatement("DELETE FROM wins WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            stmt.executeUpdate();
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao deletar wins de {}", uuid, e);
        }
    }

    public synchronized void resetAll() {
        try (PreparedStatement stmt = connection.prepareStatement("DELETE FROM wins")) {
            stmt.executeUpdate();
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao resetar todas as wins", e);
        }
    }

    public synchronized List<WinsRecord> findAllPositive() {
        List<WinsRecord> list = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT uuid, name, wins FROM wins WHERE wins > 0 ORDER BY wins DESC, name ASC")) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(new WinsRecord(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("name"),
                            rs.getInt("wins")));
                }
            }
        } catch (Exception e) {
            plugin.getLogger().error("Erro ao listar wins", e);
        }
        return list;
    }

    /**
     * Importa um lote sem sobrescrever um valor maior ja existente.
     * Assim a migracao nunca reduz wins de um jogador.
     */
    public synchronized int importPreservingMax(List<WinsRecord> records) {
        int imported = 0;
        try {
            connection.setAutoCommit(false);
            for (WinsRecord record : records) {
                if (record.wins() <= 0) continue;
                int current = getWins(record.uuid());
                if (record.wins() < current) continue;
                upsert(record.uuid(), record.name(), record.wins());
                imported++;
            }
            connection.commit();
            connection.setAutoCommit(true);
        } catch (Exception e) {
            try {
                connection.rollback();
                connection.setAutoCommit(true);
            } catch (Exception ignored) {
            }
            plugin.getLogger().error("Erro na importacao de wins", e);
        }
        return imported;
    }
}
