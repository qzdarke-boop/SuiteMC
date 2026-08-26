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
        refreshUnlimitedNametags(player);
        refreshTab(player);
    }

    private void refreshUnlimitedNametags(Player player) {
        if (!isEnabled("UnlimitedNameTags") && !isEnabled("UnlimitedNametags")) return;
        try {
            Class<?> paperApi = Class.forName("org.alexdev.unlimitednametags.api.UNTPaperAPI");
            Object api = paperApi.getMethod("getInstance").invoke(null);
            if (invokeForceRefresh(api, player)) return;

            Method managerMethod = findMethod(paperApi, "nametagManager");
            if (managerMethod != null) {
                invokeForceRefresh(managerMethod.invoke(api), player);
            }
        } catch (Throwable ignored) {
            try {
                Class<?> apiClass = Class.forName("org.alexdev.unlimitednametags.api.UNTAPI");
                Object api = apiClass.getMethod("getInstance").invoke(null);
                Method refresh = findMethod(apiClass, "forceRefresh", UUID.class);
                if (refresh != null) {
                    refresh.invoke(api, player.getUniqueId());
                }
            } catch (Throwable ignoredAgain) {
            }
        }
    }

    private boolean invokeForceRefresh(Object target, Player player) {
        if (target == null) return false;
        Method withPlayer = findMethod(target.getClass(), "forceRefresh", Player.class);
        if (withPlayer != null) {
            try {
                withPlayer.invoke(target, player);
                return true;
            } catch (Throwable ignored) {
            }
        }
        Method withForce = findMethod(target.getClass(), "forceRefresh", Player.class, boolean.class);
        if (withForce != null) {
            try {
                withForce.invoke(target, player, true);
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static boolean isEnabled(String name) {
        return Bukkit.getPluginManager().isPluginEnabled(name);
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
