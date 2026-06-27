package com.psdk.ec;

import com.psdk.PSDK;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class EnderChestGUI implements InventoryHolder {

    private final Player player;
    private final Inventory inventory;
    private final PSDK plugin;

    public EnderChestGUI(Player player, PSDK plugin) {
        this.player = player;
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 54, net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                .deserialize("<#9b59b6>Ender Chest"));
        load();
    }

    private void load() {
        // Fonte única: banco (54 slots).
        ItemStack[] db = plugin.getEnderChestManager().load(player.getUniqueId());
        for (int i = 0; i < EnderChestManager.SLOTS; i++) {
            if (db[i] != null) inventory.setItem(i, db[i]);
        }

        // Migração/segurança: se ainda houver itens na EC vanilla (versões antigas), traz
        // para o nosso inventário e ESVAZIA a vanilla — ela nunca pode ser uma 2ª cópia.
        ItemStack[] vanilla = player.getEnderChest().getContents();
        boolean migrou = false;
        for (ItemStack it : vanilla) {
            if (it == null || it.getType().isAir()) continue;
            int free = inventory.firstEmpty();
            if (free >= 0 && free < EnderChestManager.SLOTS) {
                inventory.setItem(free, it);
            } else {
                player.getInventory().addItem(it).values()
                        .forEach(o -> player.getWorld().dropItemNaturally(player.getLocation(), o));
            }
            migrou = true;
        }
        if (migrou || !isVanillaEmpty()) {
            player.getEnderChest().clear();
        }
    }

    /** Persiste os 54 slots no banco e garante a EC vanilla vazia (anti-dupe). */
    public void save() {
        ItemStack[] contents = new ItemStack[EnderChestManager.SLOTS];
        for (int i = 0; i < EnderChestManager.SLOTS; i++) {
            contents[i] = inventory.getItem(i);
        }
        plugin.getEnderChestManager().save(player.getUniqueId(), contents);
        if (!isVanillaEmpty()) player.getEnderChest().clear();
    }

    private boolean isVanillaEmpty() {
        for (ItemStack it : player.getEnderChest().getContents()) {
            if (it != null && !it.getType().isAir()) return false;
        }
        return true;
    }

    public Player getPlayer() { return player; }

    @Override public Inventory getInventory() { return inventory; }
}
