package com.psdk.thepit.topboard;

import com.psdk.util.ClanText;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class TopBoardFormat {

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

    /** Tag LuckPerms (prefix + nick + suffix) em MiniMessage para o holograma. */
    public static String playerTag(UUID uuid, String name) {
        if (name == null || name.isBlank()) name = "Desconhecido";

        Player online = uuid != null ? Bukkit.getPlayer(uuid) : null;
        if (online == null) online = Bukkit.getPlayerExact(name);

        if (online != null) {
            return ClanText.resolvePlayerTag(online);
        }
        if (uuid != null) {
            return ClanText.resolveOfflinePlayerTag(uuid, name);
        }
        return name;
    }
}
