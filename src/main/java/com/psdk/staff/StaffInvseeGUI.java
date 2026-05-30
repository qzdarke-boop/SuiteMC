package com.psdk.staff;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class StaffInvseeGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final Inventory inventory;

    private StaffInvseeGUI(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static void open(Player staff, Player target) {
        StaffInvseeGUI holder = new StaffInvseeGUI(null);
        holder.inventory = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Invsee: <white>" + target.getName()));
        PlayerInventory inv = target.getInventory();
        ItemStack[] armor = inv.getArmorContents();
        holder.inventory.setItem(0, armor[3]);
        holder.inventory.setItem(1, armor[2]);
        holder.inventory.setItem(2, armor[1]);
        holder.inventory.setItem(3, armor[0]);
        holder.inventory.setItem(4, inv.getItemInOffHand());
        for (int i = 0; i < 36; i++) {
            holder.inventory.setItem(9 + i, inv.getItem(i));
        }
        staff.openInventory(holder.inventory);
    }
}
