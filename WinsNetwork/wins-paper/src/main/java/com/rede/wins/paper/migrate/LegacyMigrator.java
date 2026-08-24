package com.rede.wins.paper.migrate;

import com.rede.wins.common.MigratePayload;
import com.rede.wins.common.PlayerWinsData;
import com.rede.wins.paper.WinsPaper;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

public final class LegacyMigrator {
    private final WinsPaper plugin;

    public LegacyMigrator(WinsPaper plugin) {
        this.plugin = plugin;
    }

    public void tryMigrate() {
        if (!plugin.getConfig().getBoolean("migration.auto", true)) return;
        if (plugin.getConfig().getBoolean("migration.completed", false)) return;

        File folder = new File(plugin.getDataFolder().getParentFile(), "WinsSystem");
        File yaml = new File(folder, "data.yml");
        File sqlite = new File(folder, "wins.db");
        if (!yaml.exists() && !sqlite.exists()) return;

        MigratePayload payload = new MigratePayload();
        payload.origin = plugin.getConfig().getString("server-id", "paper");
        if (yaml.exists()) loadYaml(yaml, payload);
        if (sqlite.exists()) loadSqlite(sqlite, payload);
        if (payload.players.isEmpty()) return;

        plugin.getNetwork().sendMigration(payload);
        plugin.getConfig().set("migration.completed", true);
        plugin.saveConfig();
        plugin.getLogger().info("Migracao do WinsSystem enviada para a Proxy: " + payload.players.size() + " jogadores.");
    }

    private void loadYaml(File file, MigratePayload payload) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                int wins = config.getInt(key, 0);
                if (wins > 0) {
                    payload.players.add(new PlayerWinsData(uuid, "Desconhecido", wins));
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void loadSqlite(File file, MigratePayload payload) {
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
             PreparedStatement stmt = conn.prepareStatement("SELECT uuid, wins FROM wins WHERE wins > 0");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                try {
                    payload.players.add(new PlayerWinsData(
                            UUID.fromString(rs.getString("uuid")),
                            "Desconhecido",
                            rs.getInt("wins")));
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Falha ao ler wins.db legado: " + e.getMessage());
        }
    }
}
