package com.psdk.crates;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * GUI de edição de itens de uma crate. O admin pode:
 * - Clicar com item no cursor → coloca no slot
 * - Clicar num slot ocupado com cursor vazio → remove o item
 */
public class CrateEditGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final List<Integer> REWARD_SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 20, 21, 22);

    private final Crate crate;
    private final Inventory inventory;

    public CrateEditGUI(Crate crate) {
        this.crate = crate;
        this.inventory = Bukkit.createInventory(this, 36,
                mm.deserialize("<#e22c27>Editando: <#fcc850>" + crate.getNome()));
        buildSlots();
    }

    private void buildSlots() {
        List<ItemStack> itens = crate.getItens();
        for (int i = 0; i < REWARD_SLOTS.size(); i++) {
            int slot = REWARD_SLOTS.get(i);
            if (i < itens.size() && itens.get(i) != null && !itens.get(i).getType().isAir()) {
                inventory.setItem(slot, itens.get(i).clone());
            }
        }
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    public boolean isRewardSlot(int slot) { return REWARD_SLOTS.contains(slot); }
    public int getRewardIndex(int slot)   { return REWARD_SLOTS.indexOf(slot); }
    public Crate getCrate()               { return crate; }

    @Override
    public Inventory getInventory() { return inventory; }

    public static List<Integer> getRewardSlots() { return REWARD_SLOTS; }
}
