package com.psdk.util;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Formatação de tag de jogador e cores de clan (hex / gradient MiniMessage).
 */
public final class ClanText {

    private ClanText() {}

    /** Tag LP (prefix + suffix), com %player_name% resolvido — sem duplicar o nick. */
    public static String resolvePlayerTag(Player player) {
        if (player == null) return "";
        try {
            RegisteredServiceProvider<LuckPerms> provider =
                    Bukkit.getServicesManager().getRegistration(LuckPerms.class);
            if (provider == null) return player.getName();

            User user = provider.getProvider().getPlayerAdapter(Player.class).getUser(player);
            String prefix = user.getCachedData().getMetaData().getPrefix();
            String suffix = user.getCachedData().getMetaData().getSuffix();
            prefix = prefix != null ? prefix : "";
            suffix = suffix != null ? suffix : "";

            String tag = prefix + suffix;
            if (MessageFormatter.hasPAPI()) {
                tag = PlaceholderAPI.setPlaceholders(player, tag);
            }
            tag = MessageFormatter.replaceName(player, tag);
            tag = tag.replace("{reset}", "<reset>");
            tag = tag.replace("&r", "<reset>");
            tag = tag.replace("§r", "<reset>");

            String name = player.getName();
            if (suffix.contains(name) && prefix.contains(name)) {
                prefix = prefix.replace(name, "").trim();
                tag = prefix + suffix;
            }
            if (!tag.contains(name)) {
                tag = tag + name;
            }
            return tag;
        } catch (Exception e) {
            return player.getName();
        }
    }

    /** Aplica cor do clan a um texto (hex #RRGGBB ou tag gradient). */
    public static String applyColor(String colorTag, String content) {
        if (colorTag == null || colorTag.isEmpty()) return content;
        if (colorTag.startsWith("<gradient")) {
            String open = colorTag.endsWith(">") ? colorTag : colorTag + ">";
            if (!open.endsWith(">")) open = colorTag;
            return open + content + "</gradient>";
        }
        if (colorTag.startsWith("<")) return colorTag + content;
        if (colorTag.startsWith("#")) return colorTag + content;
        return "<" + colorTag + ">" + content;
    }

    /** Formata tag do clan com cor: [TAG] */
    public static String formatClanTag(String colorHex, String tag) {
        return applyColor(colorHex, "[" + tag + "]");
    }
}
