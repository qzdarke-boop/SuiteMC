package com.psdk.shop;

import com.psdk.PSDK;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ShopGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    public static final Component TITLE = mm.deserialize("<#e22c27><bold>LOJA");

    private static final int[] CAT_SLOTS = {10, 11, 12, 13, 14, 15, 16};
    private static final String[] CAT_DISPLAY = {
            "<!italic><#e22c27><bold>Armas", "<!italic><#e22c27><bold>Armaduras", "<!italic><#e22c27><bold>Blocos",
            "<!italic><#e22c27><bold>Poções", "<!italic><#e22c27><bold>Comida", "<!italic><#e22c27><bold>Utilitários",
            "<!italic><#e22c27><bold>Misto"
    };

    private Inventory inventory;

    private ShopGUI() {}

    @Override
    public Inventory getInventory() { return inventory; }

    public static Inventory buildMain(ShopManager sm) {
        ShopGUI holder = new ShopGUI();
        Inventory inv = Bukkit.createInventory(holder, 36, TITLE);
        holder.inventory = inv;

        List<String> cats = sm.getCategories();
        for (int i = 0; i < CAT_SLOTS.length && i < cats.size(); i++) {
            ItemStack icon = new ItemStack(sm.getIcon(cats.get(i)));
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.displayName(mm.deserialize(CAT_DISPLAY[i]));
                meta.lore(List.of(mm.deserialize("<!italic><#a4a4a4>Clique para ver")));
                icon.setItemMeta(meta);
            }
            inv.setItem(CAT_SLOTS[i], icon);
        }

        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = close.getItemMeta();
        if (closeMeta != null) {
            closeMeta.displayName(mm.deserialize("<!italic><#e22c27>Fechar"));
            close.setItemMeta(closeMeta);
        }
        inv.setItem(31, close);

        return inv;
    }

    public static Inventory buildArmorMat(ShopManager sm) {
        ShopGUI holder = new ShopGUI();
        Inventory inv = Bukkit.createInventory(holder, 36, TITLE);
        holder.inventory = inv;

        ItemStack diamond = new ItemStack(Material.DIAMOND_CHESTPLATE);
        ItemMeta diamondMeta = diamond.getItemMeta();
        if (diamondMeta != null) {
            diamondMeta.displayName(mm.deserialize("<!italic><#55FFFF><bold>Armaduras de Diamante"));
            diamondMeta.lore(List.of(mm.deserialize("<!italic><#a4a4a4>Clique para ver")));
            diamond.setItemMeta(diamondMeta);
        }
        inv.setItem(11, diamond);

        ItemStack netherite = new ItemStack(Material.NETHERITE_CHESTPLATE);
        ItemMeta netheriteMeta = netherite.getItemMeta();
        if (netheriteMeta != null) {
            netheriteMeta.displayName(mm.deserialize("<!italic><#8B8B8B><bold>Armaduras de Netherita"));
            netheriteMeta.lore(List.of(mm.deserialize("<!italic><#a4a4a4>Clique para ver")));
            netherite.setItemMeta(netheriteMeta);
        }
        inv.setItem(15, netherite);

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(mm.deserialize("<!italic><#fcc850>Voltar"));
            back.setItemMeta(backMeta);
        }
        inv.setItem(31, back);

        return inv;
    }

    // Armor-specific layout: each row = one piece type, each column = enchantment level
    private static final int[] ARMOR_SLOTS = {
        10, 11, 12, 13,   // helmets   (row 1, cols 1-4)
        19, 20, 21, 22,   // chestplates (row 2)
        28, 29, 30, 31,   // leggings  (row 3)
        37, 38, 39, 40    // boots     (row 4)
    };

    public static Inventory buildArmorCategory(ShopManager sm, String category) {
        ShopGUI holder = new ShopGUI();
        Inventory inv = Bukkit.createInventory(holder, 54, TITLE);
        holder.inventory = inv;

        List<ShopManager.ShopEntry> entries = sm.getItems(category);
        for (int i = 0; i < ARMOR_SLOTS.length && i < entries.size(); i++) {
            ShopManager.ShopEntry entry = entries.get(i);
            ItemStack display = new ItemStack(entry.material());
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<Component> lore = new ArrayList<>();
                for (Map.Entry<Enchantment, Integer> ench : entry.enchantments().entrySet()) {
                    lore.add(mm.deserialize("<!italic><#a4a4a4>" + formatEnchantName(ench.getKey()) + " " + toRoman(ench.getValue())));
                }
                if (!lore.isEmpty()) lore.add(Component.empty());
                lore.add(mm.deserialize("<!italic><#e22c27>💲 " + String.format("%.0f", entry.price()) + " coins"));
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(ARMOR_SLOTS[i], display);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(mm.deserialize("<!italic><#fcc850>Voltar"));
            back.setItemMeta(backMeta);
        }
        inv.setItem(49, back);

        return inv;
    }

    public static Inventory buildCategory(ShopManager sm, String category, int page) {
        ShopGUI holder = new ShopGUI();
        Inventory inv = Bukkit.createInventory(holder, 54, TITLE);
        holder.inventory = inv;

        List<ShopManager.ShopEntry> entries = sm.getItems(category);
        int perPage = 28;
        int start = page * perPage;
        int end = Math.min(start + perPage, entries.size());

        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34,
                       37, 38, 39, 40, 41, 42, 43};

        for (int i = start; i < end; i++) {
            ShopManager.ShopEntry entry = entries.get(i);
            ItemStack display = new ItemStack(entry.material());
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<Component> lore = new ArrayList<>();
                if (!entry.enchantments().isEmpty()) {
                    for (Map.Entry<Enchantment, Integer> ench : entry.enchantments().entrySet()) {
                        String enchName = formatEnchantName(ench.getKey());
                        lore.add(mm.deserialize("<!italic><#a4a4a4>" + enchName + " " + toRoman(ench.getValue())));
                    }
                    lore.add(Component.empty());
                }
                lore.add(mm.deserialize("<!italic><#e22c27>\uD83D\uDCB2 " + String.format("%.0f", entry.price()) + " coins"));
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(slots[i - start], display);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(mm.deserialize("<!italic><#fcc850>Voltar"));
            back.setItemMeta(backMeta);
        }
        inv.setItem(49, back);

        if (page > 0) {
            ItemStack prev = new ItemStack(Material.ARROW);
            ItemMeta prevMeta = prev.getItemMeta();
            if (prevMeta != null) {
                prevMeta.displayName(mm.deserialize("<!italic><#fcc850>Página anterior"));
                prev.setItemMeta(prevMeta);
            }
            inv.setItem(48, prev);
        }

        if (end < entries.size()) {
            ItemStack next = new ItemStack(Material.ARROW);
            ItemMeta nextMeta = next.getItemMeta();
            if (nextMeta != null) {
                nextMeta.displayName(mm.deserialize("<!italic><#fcc850>Próxima página"));
                next.setItemMeta(nextMeta);
            }
            inv.setItem(50, next);
        }

        return inv;
    }

    public static Inventory buildQuantity(ShopManager sm, String category, int index, Player player) {
        ShopGUI holder = new ShopGUI();
        Inventory inv = Bukkit.createInventory(holder, 36, TITLE);
        holder.inventory = inv;

        ShopManager.ShopEntry entry = sm.getEntry(category, index);
        if (entry == null) return inv;

        double playerCoins = PSDK.getInstance().getEconomyManager().getCoins(player.getUniqueId());

        ItemStack preview = new ItemStack(entry.material());
        ItemMeta previewMeta = preview.getItemMeta();
        if (previewMeta != null) {
            List<Component> lore = new ArrayList<>();
            if (!entry.enchantments().isEmpty()) {
                for (Map.Entry<Enchantment, Integer> ench : entry.enchantments().entrySet()) {
                    String enchName = formatEnchantName(ench.getKey());
                    lore.add(mm.deserialize("<!italic><#a4a4a4>" + enchName + " " + toRoman(ench.getValue())));
                }
                lore.add(Component.empty());
            }
            lore.add(mm.deserialize("<!italic><#a4a4a4>Preço unitário: <#fcc850>" + String.format("%.0f", entry.price()) + " coins"));
            previewMeta.lore(lore);
            preview.setItemMeta(previewMeta);
        }
        inv.setItem(11, preview);

        int[] qtdSlots = {12, 13, 14, 15};
        int[] qtds = {1, 5, 10, 32};
        for (int i = 0; i < qtdSlots.length; i++) {
            double total = qtds[i] * entry.price();
            boolean canAfford = playerCoins >= total;
            Material glassMat = canAfford ? Material.GREEN_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
            ItemStack btn = new ItemStack(glassMat);
            ItemMeta btnMeta = btn.getItemMeta();
            if (btnMeta != null) {
                if (canAfford) {
                    btnMeta.displayName(mm.deserialize("<!italic><#10fc46><bold>" + qtds[i] + "x <#a4a4a4>- <#fcc850>" + String.format("%.0f", total) + " coins"));
                } else {
                    btnMeta.displayName(mm.deserialize("<!italic><#e22c27><bold>" + qtds[i] + "x <#a4a4a4>- <#fcc850>" + String.format("%.0f", total) + " coins"));
                    btnMeta.lore(List.of(mm.deserialize("<!italic><#e22c27>Saldo insuficiente!")));
                }
                btn.setItemMeta(btnMeta);
            }
            inv.setItem(qtdSlots[i], btn);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(mm.deserialize("<!italic><#fcc850>Voltar"));
            back.setItemMeta(backMeta);
        }
        inv.setItem(27, back);

        return inv;
    }

    private static String formatEnchantName(Enchantment ench) {
        String key = ench.getKey().getKey();
        return switch (key) {
            case "sharpness" -> "Afiação";
            case "protection" -> "Proteção";
            case "efficiency" -> "Eficiência";
            case "power" -> "Força";
            case "quick_charge" -> "Recarga Rápida";
            case "unbreaking" -> "Inquebrável";
            case "fire_aspect" -> "Aspecto Flamejante";
            case "knockback" -> "Repulsão";
            default -> key.replace("_", " ");
        };
    }

    private static String toRoman(int num) {
        return switch (num) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(num);
        };
    }
}
