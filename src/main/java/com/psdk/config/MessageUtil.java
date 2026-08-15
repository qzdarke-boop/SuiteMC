package com.psdk.config;

import com.psdk.PSDK;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;

public class MessageUtil {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    public static String getErrorNoPermission() {
        return getMessage("ERROR.NO-PERMISSION", "<#FF0000>Você não tem permissão.");
    }

    public static String getErrorPlayerOnly() {
        return getMessage("ERROR.PLAYER-ONLY", "<#FF0000>Apenas jogadores.");
    }

    public static String getErrorPlayerOffline() {
        return getMessage("ERROR.PLAYER-OFFLINE", "<#FF0000>Jogador não encontrado.");
    }

    public static String getErrorInvalidNumber() {
        return getMessage("ERROR.INVALID-NUMBER", "<#FF0000>Número inválido.");
    }

    private static String getMessage(String path, String def) {
        FileConfiguration config = PSDK.getInstance().getConfigManager().getMensagens();
        String text = config.getString(path);
        if (text == null) {
            return def;
        }
        return text;
    }

    public static Component get(String path, Object... replacements) {
        FileConfiguration config = PSDK.getInstance().getConfigManager().getMensagens();
        String text = config.getString(path);
        
        if (text == null) {
            return mm.deserialize("<red>Config missing: " + path);
        }

        for (int i = 0; i < replacements.length; i += 2) {
            if (i + 1 < replacements.length) {
                text = text.replace("{" + replacements[i] + "}", String.valueOf(replacements[i + 1]));
            }
        }
        
        return mm.deserialize(text);
    }

    public static void send(CommandSender sender, String path, Object... replacements) {
        sender.sendMessage(get(path, replacements));
    }
}
