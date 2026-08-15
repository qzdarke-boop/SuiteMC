package com.psdk.config;

import com.psdk.PSDK;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class ConfigManager {

    private final PSDK plugin;

    private FileConfiguration mensagensConfig;
    private FileConfiguration menusConfig;
    private FileConfiguration kitsConfig;
    private FileConfiguration colinaConfig;
    private FileConfiguration lixeiroConfig;
    private FileConfiguration vipKitsConfig;
    private FileConfiguration shopConfig;
    private FileConfiguration deathMessagesConfig;

    public ConfigManager(PSDK plugin) {
        this.plugin = plugin;
    }

    public void carregarConfigs() {
        mensagensConfig = loadConfig("mensagens.yml");
        menusConfig = loadConfig("menu.yml");
        kitsConfig = loadConfig("kits.yml");
        colinaConfig = loadConfig("colina.yml");
        lixeiroConfig = loadConfig("lixeiro.yml");
        vipKitsConfig = loadConfig("vip-kits.yml");
        shopConfig = loadConfig("shop.yml");
        deathMessagesConfig = loadConfig("death-messages.yml");
        loadConfig("database.yml"); // Apenas salva o arquivo na pasta plugins/PSDK/

        for (com.psdk.kits.Kit k : com.psdk.kits.Kit.values()) {
            k.load(kitsConfig);
        }
        for (com.psdk.kits.VipKit vk : com.psdk.kits.VipKit.values()) {
            vk.resolveSlotItems(plugin);
        }
    }

    private FileConfiguration loadConfig(String fileName) {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            plugin.saveResource(fileName, false);
        }
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.load(new java.io.InputStreamReader(new java.io.FileInputStream(file), StandardCharsets.UTF_8));
            // Faz merge SOMENTE em memória dos defaults internos. Configs antigas continuam
            // respeitando tudo que o usuário editou, mas chaves novas deixam de virar
            // "Config missing"/sumir até alguém apagar o arquivo manualmente.
            try (InputStream defaultsStream = plugin.getResource(fileName)) {
                if (defaultsStream != null) {
                    YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                            new InputStreamReader(defaultsStream, StandardCharsets.UTF_8));
                    // Mescla somente folhas ausentes. Assim não sobrescreve nenhuma edição
                    // do servidor e também não depende de apagar configs antigas para que
                    // mensagens/itens novos do plugin passem a existir em memória.
                    boolean addedMissing = false;
                    for (String key : defaults.getKeys(true)) {
                        Object value = defaults.get(key);
                        if (!config.contains(key) && !(value instanceof org.bukkit.configuration.ConfigurationSection)) {
                            config.set(key, value);
                            addedMissing = true;
                        }
                    }

                    // As novas opções de cor das death-messages precisam ficar visíveis no
                    // arquivo para o dono do servidor poder editá-las sem apagar a config.
                    // Persistimos apenas esse arquivo para evitar reescrever todos os YAMLs.
                    if (addedMissing && fileName.equalsIgnoreCase("death-messages.yml")) {
                        try {
                            config.save(file);
                        } catch (IOException saveError) {
                            plugin.getLogger().warning("Falha ao salvar novas opções em " + fileName + ": " + saveError.getMessage());
                        }
                    }
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Falha ao carregar " + fileName + ": " + e.getMessage());
        }
        return config;
    }

    public FileConfiguration getMensagens() { return mensagensConfig; }
    public FileConfiguration getMenus() { return menusConfig; }
    public FileConfiguration getKits() { return kitsConfig; }
    public FileConfiguration getColina() { return colinaConfig; }
    public FileConfiguration getLixeiro() { return lixeiroConfig; }
    public FileConfiguration getVipKits() { return vipKitsConfig; }
    public FileConfiguration getShop() { return shopConfig; }
    public FileConfiguration getDeathMessages() { return deathMessagesConfig; }
    
    public void saveShop() {
        try {
            shopConfig.save(new File(plugin.getDataFolder(), "shop.yml"));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}

