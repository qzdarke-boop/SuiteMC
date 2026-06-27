package com.psdk.thepit;

import com.psdk.PSDK;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class PlayerSessionListener implements Listener {

    private final PSDK plugin;

    public PlayerSessionListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataManager().loadPlayer(player);
        plugin.getEconomyManager().ensureAccount(player.getUniqueId(), player.getName());

        Location spawn = plugin.getSpawnLocation();
        if (spawn != null) {
            player.teleport(spawn);
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) plugin.getKitManager().give(player);
            }
        }.runTaskLater(plugin, 10L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        plugin.getAfkManager().removeAfk(event.getEntity());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        // No reinício/parada do servidor NÃO pune combat log (senão todo mundo em combate morre e perde tudo).
        if (!plugin.getServer().isStopping() && plugin.getCombatManager().shouldKillOnQuit(player)) {
            player.setHealth(0);
        }
        plugin.getCombatManager().clear(player.getUniqueId());
        plugin.getPlayerDataManager().unloadPlayer(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();

        Location deathSpawn = plugin.getDeathSpawnLocation();
        if (deathSpawn != null) {
            event.setRespawnLocation(deathSpawn);
        } else {
            Location spawn = plugin.getSpawnLocation();
            if (spawn != null) {
                event.setRespawnLocation(spawn);
            }
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) plugin.getKitManager().give(player);
            }
        }.runTaskLater(plugin, 2L);
    }
}
