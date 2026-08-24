package com.rede.wins.paper.topboard;

import com.rede.wins.paper.WinsPaper;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TopWinsListener implements Listener {
    private static final long COOLDOWN_MS = 400;

    private final WinsPaper plugin;
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public TopWinsListener(WinsPaper plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRightClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (handleClick(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRightClickAt(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (handleClick(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLeftClickPre(PrePlayerAttackEntityEvent event) {
        if (handleClick(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLeftClickDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (handleClick(player, event.getEntity())) {
            event.setCancelled(true);
        }
    }

    private boolean handleClick(Player player, Entity clicked) {
        TopWinsBoard board = resolveBoard(player, clicked);
        if (board == null) return false;
        if (!tryCooldown(player)) return true;
        plugin.getTopWinsManager().nextPage(player, board);
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 0.9f);
        return true;
    }

    private TopWinsBoard resolveBoard(Player player, Entity entity) {
        TopWinsManager manager = plugin.getTopWinsManager();
        if (!manager.isTopBoardEntity(entity)) return null;
        if (entity instanceof Interaction interaction) {
            TopWinsBoard board = manager.getByInteraction(interaction.getUniqueId());
            if (board != null) return board;
            return interaction.getLocation() == null ? null : manager.findNearest(interaction.getLocation(), 16.0);
        }
        if (entity instanceof TextDisplay) {
            TopWinsBoard board = manager.getByPlayerDisplay(player.getUniqueId(), entity.getUniqueId());
            if (board != null) return board;
            return entity.getLocation() == null ? null : manager.findNearest(entity.getLocation(), 16.0);
        }
        return null;
    }

    private boolean tryCooldown(Player player) {
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < COOLDOWN_MS) return false;
        cooldowns.put(player.getUniqueId(), now);
        return true;
    }
}
