package com.rede.wins.paper.topboard;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class PlayerDisplayNames {
    private PlayerDisplayNames() {}

    public static Component displayName(UUID uuid, String fallback) {
        Player online = uuid == null ? null : Bukkit.getPlayer(uuid);
        if (online != null) {
            return Component.empty()
                    .color(NamedTextColor.WHITE)
                    .append(online.displayName());
        }
        Component luckPerms = luckPermsName(uuid, fallback);
        if (luckPerms != null) return luckPerms;
        return Component.text(fallback == null ? "Desconhecido" : fallback, NamedTextColor.WHITE);
    }

    private static Component luckPermsName(UUID uuid, String fallback) {
        if (uuid == null || Bukkit.getPluginManager().getPlugin("LuckPerms") == null) return null;
        try {
            Object provider = Class.forName("net.luckperms.api.LuckPermsProvider").getMethod("get").invoke(null);
            Object userManager = provider.getClass().getMethod("getUserManager").invoke(provider);
            Object user = userManager.getClass().getMethod("getUser", UUID.class).invoke(userManager, uuid);
            if (user == null) return null;
            Object cached = user.getClass().getMethod("getCachedData").invoke(user);
            Object meta = cached.getClass().getMethod("getMetaData").invoke(cached);
            Object prefix = meta.getClass().getMethod("getPrefix").invoke(meta);
            String name = fallback == null ? "Desconhecido" : fallback;
            if (prefix instanceof String text && !text.isBlank()) {
                return LegacyComponentSerializer.legacyAmpersand().deserialize(text + name);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
