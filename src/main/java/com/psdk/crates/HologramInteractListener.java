package com.psdk.crates;

import com.psdk.PSDK;
import com.psdk.crates.CrateGUI;
import com.psdk.crates.Crate;
import org.bukkit.Sound;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HologramInteractListener implements Listener {

    private final PSDK plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public HologramInteractListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Interaction interaction)) return;
        event.setCancelled(true);
        tryOpen(event.getPlayer(), interaction.getUniqueId().toString());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Interaction interaction)) return;
        event.setCancelled(true);
        tryOpen(event.getPlayer(), interaction.getUniqueId().toString());
    }

    private void tryOpen(Player player, String interactionUUID) {
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < 500) return;
        cooldowns.put(player.getUniqueId(), now);

        Crate crate = plugin.getCrateManager().getCrateByInteractionUUID(interactionUUID);
        if (crate == null) return;

        int saldo = plugin.getCrateManager().getSaldo(player.getUniqueId(), crate.getNome());
        double reais = plugin.getEconomyManager().getReais(player.getUniqueId());

        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
        new CrateGUI(crate, player, saldo, reais).open(player);
    }
}
