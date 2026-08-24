package com.rede.wins.paper.topboard;

import com.rede.wins.paper.WinsPaper;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class TopWinsPlayerListener implements Listener {
    private final WinsPaper plugin;

    public TopWinsPlayerListener(WinsPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                plugin.getNetwork().requestSnapshot();
                plugin.getTopWinsManager().updatePlayerHolograms(event.getPlayer());
            }
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getTopWinsManager().removeAllPlayerHolograms(event.getPlayer());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null) return;
        plugin.getServer().getScheduler().runTask(plugin, () ->
                plugin.getTopWinsManager().updatePlayerHolograms(event.getPlayer()));
    }
}
