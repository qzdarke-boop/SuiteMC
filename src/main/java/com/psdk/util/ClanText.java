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

    private static final java.util.regex.Pattern VALID_HEX = java.util.regex.Pattern.compile(
            "#[0-9a-fA-F]{3,6}");
    private static final java.util.regex.Pattern VALID_GRADIENT = java.util.regex.Pattern.compile(
            "<?gradient(:[^>]+)?>?", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Aplica cor do clan a um texto (hex #RRGGBB ou tag gradient). */
    public static String applyColor(String colorTag, String content) {
        if (colorTag == null || colorTag.isBlank()) return content;
        String trimmed = colorTag.strip();
        if (trimmed.isEmpty()) return content;

        // Gradient completo: <gradient:#A:#B>
        if (trimmed.startsWith("<gradient")) {
            String open = trimmed.endsWith(">") ? trimmed : trimmed + ">";
            return open + content + "</gradient>";
        }
        // Gradient sem os <>: gradient:#A:#B
        if (trimmed.toLowerCase().startsWith("gradient")) {
            return "<" + trimmed + ">" + content + "</gradient>";
        }
        // Tag MiniMessage genérica com <> (ex: <#abc123> ou <color:#abc123>)
        if (trimmed.startsWith("<") && trimmed.endsWith(">")) {
            return trimmed + content;
        }
        // Hex puro: #FFFFFF ou #FFF
        if (trimmed.startsWith("#") && VALID_HEX.matcher(trimmed).matches()) {
            return "<" + trimmed + ">" + content;
        }
        // Hex sem #: FFFFFF
        if (trimmed.matches("[0-9a-fA-F]{6}")) {
            return "<#" + trimmed + ">" + content;
        }
        // Formato não reconhecido: retorna conteúdo sem cor (evita tag malformada)
        return content;
    }

    /** Formata tag do clan com cor: [TAG] */
    public static String formatClanTag(String colorHex, String tag) {
        return applyColor(colorHex, "[" + tag + "]");
    }

    /** Alias de {@link #applyColor(String, String)} — aplica a cor/gradiente do clan ao conteúdo. */
    public static String colorize(String colorTag, String content) {
        return applyColor(colorTag, content);
    }
}
