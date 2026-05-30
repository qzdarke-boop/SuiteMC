package com.psdk.crates;

import com.psdk.PSDK;
import com.psdk.crates.Crate;
import com.psdk.crates.CrateKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class KeyManager {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;
    private static final String CRATE_NAME_PDC = "psdk_crate_name";

    public KeyManager(PSDK plugin) {
        this.plugin = plugin;
    }

    public ItemStack createKeyItem(Crate crate, int amount) {
        CrateKey crateKey = crate.getItemChave();
        if (crateKey == null) return null;

        ItemStack item = new ItemStack(crateKey.getMaterial(), Math.max(1, Math.min(amount, 64)));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(mm.deserialize(crateKey.getDisplayName()));

        if (crateKey.getLore() != null && !crateKey.getLore().isEmpty()) {
            List<Component> loreComponents = new ArrayList<>();
            for (String line : crateKey.getLore()) {
                loreComponents.add(mm.deserialize(line));
            }
            meta.lore(loreComponents);
        }

        NamespacedKey nbtKey = new NamespacedKey(plugin, crateKey.getNbtKey());
        NamespacedKey crateNameKey = new NamespacedKey(plugin, CRATE_NAME_PDC);

        meta.getPersistentDataContainer().set(nbtKey, PersistentDataType.BOOLEAN, true);
        meta.getPersistentDataContainer().set(crateNameKey, PersistentDataType.STRING, crate.getNome());

        item.setItemMeta(meta);
        return item;
    }

    public boolean isValidKey(ItemStack item, Crate crate) {
        if (item == null || item.getType().isAir()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;

        CrateKey crateKey = crate.getItemChave();
        if (crateKey == null) return false;

        NamespacedKey nbtKey = new NamespacedKey(plugin, crateKey.getNbtKey());
        return meta.getPersistentDataContainer().has(nbtKey, PersistentDataType.BOOLEAN);
    }

    public String getCrateNameFromKey(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;

        NamespacedKey crateNameKey = new NamespacedKey(plugin, CRATE_NAME_PDC);
        return meta.getPersistentDataContainer().get(crateNameKey, PersistentDataType.STRING);
    }
}
