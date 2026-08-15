package com.psdk.thepit;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

public class MaceNerfListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMaceDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) return;

        Player attacker = null;
        if (event.getDamager() instanceof Player) {
            attacker = (Player) event.getDamager();
        }
        if (attacker == null) return;

        if (attacker.getInventory().getItemInMainHand().getType().name().equals("MACE") || attacker.getInventory().getItemInOffHand().getType().name().equals("MACE")) {
            // Cancela o dano em área (Sweep Attack) da Maçã para evitar matar quem está em volta
            String cause = event.getCause().name(); if (cause.equals("ENTITY_SWEEP_ATTACK") || cause.equals("MACE_SMASH")) {
                event.setCancelled(true);
                return;
            }

            // Limita o dano máximo da Maçã a 12 de dano (6 corações) para não ser instakill
            if (event.getDamage() > 12.0) {
                event.setDamage(12.0);
            }
        }
    }
}



