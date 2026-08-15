package com.psdk.bounty;

import com.psdk.PSDK;
import com.psdk.util.MenuInventoryGuard;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;

public class BountyGUIListener implements Listener {

    private final PSDK plugin;

    public BountyGUIListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        HumanEntity clicker = event.getWhoClicked();
        if (!(clicker instanceof Player player)) return;
        Object holder = event.getInventory().getHolder();

        if (holder instanceof BountyGUI gui) {
            if (MenuInventoryGuard.shouldCancelClick(event)) event.setCancelled(true);
            Inventory clicked = event.getClickedInventory();
            if (clicked == null || !clicked.equals(event.getInventory())) return;
            handleListClick(player, gui, event.getSlot());
        } else if (holder instanceof BountyConfirmGUI gui) {
            if (MenuInventoryGuard.shouldCancelClick(event)) event.setCancelled(true);
            Inventory clicked = event.getClickedInventory();
            if (clicked == null || !clicked.equals(event.getInventory())) return;
            handleConfirmClick(player, gui, event.getSlot());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        BountyHeadFactory.cacheProfile(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        Object holder = event.getInventory().getHolder();
        if ((holder instanceof BountyGUI || holder instanceof BountyConfirmGUI)
                && MenuInventoryGuard.shouldCancelDrag(event)) {
            event.setCancelled(true);
        }
    }

    private void handleListClick(Player player, BountyGUI gui, int slot) {
        if (gui.isPrevSlot(slot)) {
            if (!gui.hasPreviousPage()) return;
            scheduleOpen(player, gui.getPage() - 1, gui.getSortMode());
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
            return;
        }

        if (gui.isNextSlot(slot)) {
            if (!gui.hasNextPage()) return;
            scheduleOpen(player, gui.getPage() + 1, gui.getSortMode());
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
            return;
        }

        if (gui.isFilterSlot(slot)) {
            BountyGUI.SortMode next = gui.getSortMode().next();
            scheduleOpen(player, gui.getPage(), next);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
            return;
        }

        if (gui.isRefreshSlot(slot)) {
            scheduleOpen(player, gui.getPage(), gui.getSortMode());
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.5f);
        }
    }

    private void scheduleOpen(Player player, int page, BountyGUI.SortMode sortMode) {
        plugin.getServer().getScheduler().runTask(plugin, () -> open(player, page, sortMode));
    }

    private void scheduleClose(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, (Runnable) player::closeInventory);
    }

    private void open(Player player, int page, BountyGUI.SortMode sortMode) {
        BountyGUI gui = new BountyGUI(plugin.getBountyManager().getSortedDescending(), page, sortMode);
        player.openInventory(gui.getInventory());
    }

    private void handleConfirmClick(Player player, BountyConfirmGUI gui, int slot) {
        if (gui.isCancelSlot(slot)) {
            scheduleClose(player);
            player.sendMessage(BountyText.color("#FF5555", "Recompensa cancelada."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        if (!gui.isConfirmSlot(slot)) return;

        double amount = gui.getAmountToAdd();
        if (!plugin.getEconomyManager().removeCoins(player.getUniqueId(), amount)) {
            scheduleClose(player);
            player.sendMessage(BountyText.color("#FF0000", "Você não tem coins suficientes para essa recompensa!"));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }

        boolean ok = plugin.getBountyManager().addBounty(gui.getTarget(), gui.getTargetName(), amount);
        if (!ok) {
            plugin.getEconomyManager().addCoinsNoStat(player.getUniqueId(), player.getName(), amount);
            scheduleClose(player);
            player.sendMessage(BountyText.color("#FF0000", "Erro ao registrar a recompensa. Seus coins foram devolvidos."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }
        scheduleClose(player);
        player.sendMessage(BountyText.color("#10fc46", "Você adicionou ")
                + BountyText.color("#fcc850", BountyManager.fmt(amount))
                + BountyText.color("#10fc46", " de recompensa pelo abate de ")
                + BountyText.color("#fcc850", gui.getTargetName())
                + BountyText.color("#10fc46", "."));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
    }
}
