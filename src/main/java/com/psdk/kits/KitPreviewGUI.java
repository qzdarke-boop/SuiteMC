package com.psdk.kits;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class KitPreviewGUI {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    public static final String TITLE_PREFIX = "Visualizando ";
    public static final int    SLOT_BACK    = 18;

    /** Slot inicial da linha do meio (9–17), por kit, pra centralizar a visualização. */
    private static int startSlot(Kit kit) {
        return switch (kit) {
            case COMIDA -> 13; // 1 slot à direita
            case PVP    -> 11; // 1 slot à esquerda (espada + armadura)
            default     -> 12;
        };
    }

    public static Inventory build(Kit kit) {
        Component title = MM.deserialize("<#a4a4a4>" + TITLE_PREFIX + kit.getName());
        KitsInventoryHolder holder = KitsInventoryHolder.basicPreview(kit);
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.bind(inv);

        List<ItemStack> items = kit.getItems();
        int start = startSlot(kit);
        for (int i = 0; i < items.size(); i++) {
            int slot = start + i;
            if (slot >= inv.getSize()) break;
            inv.setItem(slot, items.get(i).clone());
        }

        ItemStack back = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta meta = back.getItemMeta();
        meta.displayName(MM.deserialize("<!italic><#ff0000>ᴠᴏʟᴛᴀʀ"));
        meta.lore(List.of(MM.deserialize("<!italic><gray>Clique para voltar")));
        back.setItemMeta(meta);
        inv.setItem(SLOT_BACK, back);
        return inv;
    }

    public static boolean isPreviewTitle(Component title) {
        return PlainTextComponentSerializer.plainText().serialize(title).contains(TITLE_PREFIX);
    }
}
