package com.rede.wins.proxy.config;

import com.rede.wins.proxy.WinsProxy;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ConfigManager {
    private final WinsProxy plugin;
    private final Path configFile;
    private Map<String, Object> root = new LinkedHashMap<>();

    public ConfigManager(WinsProxy plugin) {
        this.plugin = plugin;
        this.configFile = plugin.getDataDirectory().resolve("config.yml");
    }

    public void load() {
        try {
            Files.createDirectories(plugin.getDataDirectory());
            if (!Files.exists(configFile)) {
                try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
                    if (in == null) throw new IOException("config.yml ausente no jar");
                    Files.copy(in, configFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            try (InputStream in = Files.newInputStream(configFile)) {
                Yaml yaml = new Yaml(new LoaderOptions());
                Object data = yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                if (data instanceof Map<?, ?> map) {
                    root = cast(map);
                } else {
                    root = new LinkedHashMap<>();
                }
            }
        } catch (IOException e) {
            plugin.getLogger().error("Falha ao carregar config.yml", e);
            root = new LinkedHashMap<>();
        }
    }

    public void save() {
        try {
            DumperOptions options = new DumperOptions();
            options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            options.setPrettyFlow(true);
            options.setIndent(2);
            Yaml yaml = new Yaml(options);
            try (OutputStream out = Files.newOutputStream(configFile)) {
                out.write(yaml.dumpAsMap(root).getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            plugin.getLogger().error("Falha ao salvar config.yml", e);
        }
    }

    public String getString(String path, String def) {
        Object value = get(path);
        return value == null ? def : String.valueOf(value);
    }

    public int getInt(String path, int def) {
        Object value = get(path);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public boolean getBoolean(String path, boolean def) {
        Object value = get(path);
        if (value instanceof Boolean bool) return bool;
        if (value instanceof String text) return Boolean.parseBoolean(text);
        return def;
    }

    public void set(String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object next = current.get(parts[i]);
            if (!(next instanceof Map<?, ?>)) {
                Map<String, Object> created = new LinkedHashMap<>();
                current.put(parts[i], created);
                current = created;
            } else {
                current = cast((Map<?, ?>) next);
            }
        }
        current.put(parts[parts.length - 1], value);
    }

    private Object get(String path) {
        String[] parts = path.split("\\.");
        Object current = root;
        for (String part : parts) {
            if (!(current instanceof Map<?, ?> map)) return null;
            current = map.get(part);
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> cast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }
}
