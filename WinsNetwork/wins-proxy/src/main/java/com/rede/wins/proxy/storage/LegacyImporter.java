package com.rede.wins.proxy.storage;

import com.rede.wins.proxy.WinsProxy;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class LegacyImporter {
    private final WinsProxy plugin;

    public LegacyImporter(WinsProxy plugin) {
        this.plugin = plugin;
    }

    public List<WinsRecord> loadFromImportFolder() {
        Path folder = plugin.getDataDirectory().resolve("import");
        List<WinsRecord> records = new ArrayList<>();
        records.addAll(loadYaml(folder.resolve("data.yml")));
        records.addAll(loadSqlite(folder.resolve("wins.db")));
        return records;
    }

    public List<WinsRecord> loadYaml(Path file) {
        List<WinsRecord> records = new ArrayList<>();
        if (!Files.exists(file)) return records;
        try (InputStream in = Files.newInputStream(file)) {
            Object data = new Yaml(new LoaderOptions()).load(in);
            if (!(data instanceof Map<?, ?> map)) return records;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                try {
                    UUID uuid = UUID.fromString(String.valueOf(entry.getKey()));
                    int wins = Integer.parseInt(String.valueOf(entry.getValue()));
                    if (wins > 0) {
                        records.add(new WinsRecord(uuid, "Desconhecido", wins));
                    }
                } catch (Exception ignored) {
                }
            }
            plugin.getLogger().info("YAML legado lido: {} entradas em {}", records.size(), file.getFileName());
        } catch (Exception e) {
            plugin.getLogger().error("Falha ao ler YAML legado {}", file, e);
        }
        return records;
    }

    public List<WinsRecord> loadSqlite(Path file) {
        List<WinsRecord> records = new ArrayList<>();
        if (!Files.exists(file)) return records;
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
             PreparedStatement stmt = conn.prepareStatement("SELECT uuid, wins FROM wins WHERE wins > 0");
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                try {
                    records.add(new WinsRecord(
                            UUID.fromString(rs.getString("uuid")),
                            "Desconhecido",
                            rs.getInt("wins")));
                } catch (Exception ignored) {
                }
            }
            plugin.getLogger().info("SQLite legado lido: {} entradas em {}", records.size(), file.getFileName());
        } catch (Exception e) {
            plugin.getLogger().error("Falha ao ler SQLite legado {}", file, e);
        }
        return records;
    }
}
