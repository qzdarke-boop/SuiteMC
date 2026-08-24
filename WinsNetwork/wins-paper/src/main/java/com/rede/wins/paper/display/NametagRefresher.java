package com.rede.wins.paper.display;

import com.rede.wins.paper.WinsPaper;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.UUID;

public final class NametagRefresher {
    private final WinsPaper plugin;

    public NametagRefresher(WinsPaper plugin) {
        this.plugin = plugin;
    }

    public void refreshAll() {
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player);
            }
            plugin.getTopWinsManager().refreshAllNow();
        });
    }

    public void refresh(UUID uuid) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = uuid == null ? null : Bukkit.getPlayer(uuid);
            if (player != null) refresh(player);
            plugin.getTopWinsManager().refreshAllNow();
        });
    }

    public void refresh(Player player) {
        refreshTab(player);
    }

    private void refreshTab(Player player) {
        if (Bukkit.getPluginManager().getPlugin("TAB") == null) return;
        try {
            Class<?> apiClass = Class.forName("me.neznamy.tab.api.TabAPI");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            Method getPlayer = findMethod(apiClass, "getPlayer", UUID.class);
            if (getPlayer == null) return;
            Object tabPlayer = getPlayer.invoke(api, player.getUniqueId());
            if (tabPlayer == null) return;

            Method getPlaceholderManager = findMethod(apiClass, "getPlaceholderManager");
            if (getPlaceholderManager == null) return;
            Object manager = getPlaceholderManager.invoke(api);
            if (manager == null) return;

            Method forceUpdate = findMethod(manager.getClass(), "findPlaceholder", String.class);
            if (forceUpdate != null) {
                forceUpdate.invoke(manager, "%wins%");
                forceUpdate.invoke(manager, "%wins_count%");
            }
        } catch (Throwable ignored) {
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        try {
            return type.getMethod(name, params);
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
