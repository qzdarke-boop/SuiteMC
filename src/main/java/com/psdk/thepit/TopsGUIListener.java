package com.psdk.thepit;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public class TopsGUIListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TopsGUI gui)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        int slot = event.getSlot();
        TopsGUI.TopType type = gui.getCurrentType();
        int page = gui.getPage();

        if (slot == 49) {
            player.closeInventory();
            return;
        }
        if (slot == 48 && page > 0) {
            TopsGUI.open(player, type, page - 1);
            return;
        }
        if (slot == 50) {
            TopsGUI.open(player, type, page + 1);
            return;
        }
        if (slot == 45 && type.ordinal() > 0) {
            TopsGUI.open(player, TopsGUI.TopType.values()[type.ordinal() - 1], 0);
            return;
        }
        if (slot == 53 && type.ordinal() < TopsGUI.TopType.values().length - 1) {
            TopsGUI.open(player, TopsGUI.TopType.values()[type.ordinal() + 1], 0);
        }
    }
}
