package com.psdk.crates;

import com.psdk.PSDK;
import com.psdk.util.MenuInventoryGuard;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Listener do modo de edição de crates.
 * Permite colocar/remover itens nos slots de recompensa da GUI.
 */
public class CrateEditGUIListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public CrateEditGUIListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CrateEditGUI gui)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (MenuInventoryGuard.shouldCancelClick(event)) event.setCancelled(true);

        Inventory clicked = event.getClickedInventory();
        if (clicked == null) return;

        if (clicked.equals(event.getInventory())) {
            int slot = event.getSlot();
            if (!gui.isRewardSlot(slot)) return;

            Crate crate = gui.getCrate();
            int idx = gui.getRewardIndex(slot);

            ItemStack cursor = event.getCursor();
            ItemStack current = clicked.getItem(slot);

            // Cursor com item → coloca/substitui no slot
            if (cursor != null && !cursor.getType().isAir()) {
                crate.setItemAt(idx, cursor.clone());
                clicked.setItem(slot, cursor.clone());
                plugin.getCrateManager().saveCrate(crate);
                player.sendMessage(mm.deserialize("<#10fc46>Item definido no slot <#fcc850>" + slot
                        + " <#10fc46>da caixa <#efa600>" + crate.getNome()));
                return;
            }

            // Cursor vazio + slot ocupado → remove o item
            if (current != null && !current.getType().isAir()) {
                crate.removeItemAt(idx);
                clicked.setItem(slot, null);
                plugin.getCrateManager().saveCrate(crate);
                player.sendMessage(mm.deserialize("<#e22c27>Item removido do slot <#fcc850>" + slot
                        + " <#e22c27>da caixa <#efa600>" + crate.getNome()));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof CrateEditGUI
                && MenuInventoryGuard.shouldCancelDrag(event)) {
            event.setCancelled(true);
        }
    }
}
