package com.psdk.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class ConfigItemUtil {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    /**
     * Parse an ItemStack from a ConfigurationSection.
     * Expects:
     * - MATERIAL: string
     * - NAME: string (optional)
     * - AMOUNT: int (optional, default 1)
     * - LORE: list of strings (optional)
     */
    public static ItemStack getItem(ConfigurationSection section) {
        if (section == null) return null;

        String matName = section.getString("MATERIAL", "STONE");
        Material mat = Material.matchMaterial(matName);
        if (mat == null) mat = Material.STONE;

        int amount = section.getInt("AMOUNT", 1);
        ItemStack item = new ItemStack(mat, amount);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            if (section.contains("NAME")) {
                meta.displayName(mm.deserialize("<!italic>" + section.getString("NAME")));
            }

            if (section.contains("LORE")) {
                List<String> loreStrings = section.getStringList("LORE");
                List<Component> lore = new ArrayList<>();
                for (String line : loreStrings) {
                    lore.add(mm.deserialize("<!italic>" + line));
                }
                meta.lore(lore);
            }
            item.setItemMeta(meta);
        }

        return item;
    }

    /**
     * Gets the slot from the ConfigurationSection. Returns -1 if not found.
     */
    public static int getSlot(ConfigurationSection section) {
        if (section == null) return -1;
        return section.getInt("SLOT", -1);
    }
}
