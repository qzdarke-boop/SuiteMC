package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.afk.AfkManager;
import com.psdk.region.RegionFlag;
import com.psdk.thepit.PlayerData;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

public class CombatListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public CombatListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (AfkManager.isInAfkWorld(victim)) return;
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker == victim) return;
        if (AfkManager.isInAfkWorld(attacker)) return;
        if (!plugin.getRegionManager().isAllowed(victim.getLocation(), RegionFlag.PVP)) return;
        plugin.getCombatManager().registerHit(victim, attacker);
    }

    private Player resolveAttacker(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        PlayerData victimData = plugin.getPlayerDataManager().getPlayerData(victim);
        if (victimData != null) {
            victimData.addDeath();
        }

        plugin.getCombatManager().clear(victim.getUniqueId());

        if (killer == null || killer == victim) return;
        plugin.getLevelManager().onKill(killer);
    }
}
