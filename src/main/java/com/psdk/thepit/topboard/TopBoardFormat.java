package com.psdk.thepit.topboard;

import com.psdk.PSDK;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public final class TopBoardFormat {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private TopBoardFormat() {}

    public static String formatValue(TopBoardType type, double value) {
        if (type == TopBoardType.HOURS) {
            long totalMinutes = (long) (value / 60_000L);
            long hours = totalMinutes / 60;
            long minutes = totalMinutes % 60;
            return hours + "h " + minutes + "m";
        }
        return String.format("%,d", (long) value).replace(",", ".");
    }

    public static String playerTag(String name) {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return name;
        }

        OfflinePlayer player = Bukkit.getOfflinePlayer(name);
        String prefix = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix%");
        String suffix = PlaceholderAPI.setPlaceholders(player, "%luckperms_suffix%");
        if (prefix == null) prefix = "";
        if (suffix == null) suffix = "";

        String raw = prefix + name + suffix;
        try {
            Component component = LegacyComponentSerializer.legacyAmpersand()
                    .deserialize(raw.replace('§', '&'));
            return MM.serialize(component)
                    .replace("\\<", "<")
                    .replace("\\>", ">")
                    .replace("\\/", "/");
        } catch (Exception ignored) {
            return name;
        }
    }
}
