package com.psdk.shop;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;

import java.util.*;

public class ShopManager {

    public record ShopEntry(Material material, double price, Map<Enchantment, Integer> enchantments) {
        public ShopEntry(Material material, double price) {
            this(material, price, Map.of());
        }
    }

    private final Map<String, List<ShopEntry>> items = new LinkedHashMap<>();

    public static final List<String> CATEGORIES = List.of(
            "armas", "armaduras", "blocos", "pocoes", "comida", "utilitarios", "misto");

    public ShopManager() {
        items.put("armas", List.of(
                new ShopEntry(Material.DIAMOND_SWORD, 300, Map.of(Enchantment.SHARPNESS, 1)),
                new ShopEntry(Material.DIAMOND_SWORD, 500, Map.of(Enchantment.SHARPNESS, 2)),
                new ShopEntry(Material.DIAMOND_SWORD, 800, Map.of(Enchantment.SHARPNESS, 3)),
                new ShopEntry(Material.DIAMOND_SWORD, 1200, Map.of(Enchantment.SHARPNESS, 4)),
                new ShopEntry(Material.NETHERITE_SWORD, 600, Map.of(Enchantment.SHARPNESS, 1)),
                new ShopEntry(Material.NETHERITE_SWORD, 900, Map.of(Enchantment.SHARPNESS, 2)),
                new ShopEntry(Material.NETHERITE_SWORD, 1400, Map.of(Enchantment.SHARPNESS, 3)),
                new ShopEntry(Material.NETHERITE_SWORD, 2000, Map.of(Enchantment.SHARPNESS, 4)),
                new ShopEntry(Material.BOW, 150, Map.of(Enchantment.POWER, 2)),
                new ShopEntry(Material.BOW, 350, Map.of(Enchantment.POWER, 4)),
                new ShopEntry(Material.CROSSBOW, 200, Map.of(Enchantment.QUICK_CHARGE, 2)),
                new ShopEntry(Material.CROSSBOW, 450, Map.of(Enchantment.QUICK_CHARGE, 3)),
                new ShopEntry(Material.TRIDENT, 600),
                new ShopEntry(Material.ARROW, 5)
        ));

        items.put("armaduras_diamante", List.of(
                new ShopEntry(Material.DIAMOND_HELMET, 200, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.DIAMOND_HELMET, 350, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.DIAMOND_HELMET, 550, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.DIAMOND_HELMET, 800, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 300, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 500, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 750, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 1100, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.DIAMOND_LEGGINGS, 250, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.DIAMOND_LEGGINGS, 450, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.DIAMOND_LEGGINGS, 680, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.DIAMOND_LEGGINGS, 1000, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.DIAMOND_BOOTS, 180, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.DIAMOND_BOOTS, 320, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.DIAMOND_BOOTS, 500, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.DIAMOND_BOOTS, 750, Map.of(Enchantment.PROTECTION, 4))
        ));

        items.put("armaduras_netherite", List.of(
                new ShopEntry(Material.NETHERITE_HELMET, 400, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.NETHERITE_HELMET, 650, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.NETHERITE_HELMET, 950, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.NETHERITE_HELMET, 1400, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.NETHERITE_CHESTPLATE, 550, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.NETHERITE_CHESTPLATE, 850, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.NETHERITE_CHESTPLATE, 1200, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.NETHERITE_CHESTPLATE, 1800, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.NETHERITE_LEGGINGS, 480, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.NETHERITE_LEGGINGS, 750, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.NETHERITE_LEGGINGS, 1100, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.NETHERITE_LEGGINGS, 1600, Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.NETHERITE_BOOTS, 350, Map.of(Enchantment.PROTECTION, 1)),
                new ShopEntry(Material.NETHERITE_BOOTS, 580, Map.of(Enchantment.PROTECTION, 2)),
                new ShopEntry(Material.NETHERITE_BOOTS, 880, Map.of(Enchantment.PROTECTION, 3)),
                new ShopEntry(Material.NETHERITE_BOOTS, 1300, Map.of(Enchantment.PROTECTION, 4))
        ));

        items.put("blocos", List.of(
                new ShopEntry(Material.OAK_LOG, 5),
                new ShopEntry(Material.SPRUCE_LOG, 5),
                new ShopEntry(Material.BIRCH_LOG, 5),
                new ShopEntry(Material.DARK_OAK_LOG, 5),
                new ShopEntry(Material.JUNGLE_LOG, 5),
                new ShopEntry(Material.ACACIA_LOG, 5),
                new ShopEntry(Material.CHERRY_LOG, 8),
                new ShopEntry(Material.MANGROVE_LOG, 6),
                new ShopEntry(Material.OAK_PLANKS, 3),
                new ShopEntry(Material.SPRUCE_PLANKS, 3),
                new ShopEntry(Material.COBBLESTONE, 2),
                new ShopEntry(Material.STONE, 4),
                new ShopEntry(Material.STONE_BRICKS, 5),
                new ShopEntry(Material.DEEPSLATE, 6),
                new ShopEntry(Material.COBBLED_DEEPSLATE, 5),
                new ShopEntry(Material.SAND, 3),
                new ShopEntry(Material.SANDSTONE, 4),
                new ShopEntry(Material.RED_SAND, 4),
                new ShopEntry(Material.GRAVEL, 3),
                new ShopEntry(Material.DIRT, 2),
                new ShopEntry(Material.GLASS, 5),
                new ShopEntry(Material.TINTED_GLASS, 12),
                new ShopEntry(Material.BRICKS, 8),
                new ShopEntry(Material.QUARTZ_BLOCK, 10),
                new ShopEntry(Material.PRISMARINE, 12),
                new ShopEntry(Material.OBSIDIAN, 50)
        ));

        items.put("pocoes", List.of(
                new ShopEntry(Material.SPLASH_POTION, 50),
                new ShopEntry(Material.LINGERING_POTION, 80),
                new ShopEntry(Material.POTION, 30),
                new ShopEntry(Material.EXPERIENCE_BOTTLE, 20),
                new ShopEntry(Material.GOLDEN_APPLE, 2500),
                new ShopEntry(Material.ENCHANTED_GOLDEN_APPLE, 5000)
        ));

        items.put("comida", List.of(
                new ShopEntry(Material.BREAD, 5),
                new ShopEntry(Material.COOKED_BEEF, 10),
                new ShopEntry(Material.COOKED_PORKCHOP, 10),
                new ShopEntry(Material.COOKED_CHICKEN, 8),
                new ShopEntry(Material.GOLDEN_CARROT, 25),
                new ShopEntry(Material.CAKE, 30),
                new ShopEntry(Material.PUMPKIN_PIE, 12),
                new ShopEntry(Material.COOKIE, 3)
        ));

        items.put("utilitarios", List.of(
                new ShopEntry(Material.IRON_PICKAXE, 60, Map.of(Enchantment.EFFICIENCY, 2)),
                new ShopEntry(Material.DIAMOND_PICKAXE, 250, Map.of(Enchantment.EFFICIENCY, 3)),
                new ShopEntry(Material.DIAMOND_PICKAXE, 500, Map.of(Enchantment.EFFICIENCY, 4)),
                new ShopEntry(Material.NETHERITE_PICKAXE, 800, Map.of(Enchantment.EFFICIENCY, 4)),
                new ShopEntry(Material.IRON_AXE, 50, Map.of(Enchantment.EFFICIENCY, 2)),
                new ShopEntry(Material.DIAMOND_AXE, 220, Map.of(Enchantment.EFFICIENCY, 3)),
                new ShopEntry(Material.NETHERITE_AXE, 550, Map.of(Enchantment.EFFICIENCY, 4)),
                new ShopEntry(Material.IRON_SHOVEL, 30),
                new ShopEntry(Material.DIAMOND_SHOVEL, 100),
                new ShopEntry(Material.SHEARS, 20),
                new ShopEntry(Material.FISHING_ROD, 40)
        ));

        items.put("misto", List.of(
                new ShopEntry(Material.ENDER_PEARL, 80),
                new ShopEntry(Material.WIND_CHARGE, 60),
                new ShopEntry(Material.LADDER, 5),
                new ShopEntry(Material.SHIELD, 40),
                new ShopEntry(Material.SPYGLASS, 30),
                new ShopEntry(Material.COBWEB, 20),
                new ShopEntry(Material.WATER_BUCKET, 30),
                new ShopEntry(Material.FISHING_ROD, 40),
                new ShopEntry(Material.SNOWBALL, 5),
                new ShopEntry(Material.EGG, 5),
                new ShopEntry(Material.BOW, 80),
                new ShopEntry(Material.CROSSBOW, 120),
                new ShopEntry(Material.ARROW, 3),
                new ShopEntry(Material.SPECTRAL_ARROW, 8),
                new ShopEntry(Material.GOLDEN_APPLE, 2500),
                new ShopEntry(Material.TOTEM_OF_UNDYING, 800),
                new ShopEntry(Material.OBSIDIAN, 150),
                new ShopEntry(Material.ANVIL, 80),
                new ShopEntry(Material.SAND, 10)
        ));
    }

    public int getCategorySize(String category) {
        return 54;
    }

    public List<ShopEntry> getItems(String category) {
        return items.getOrDefault(category, List.of());
    }

    public ShopEntry getEntry(String category, int index) {
        List<ShopEntry> list = items.get(category);
        if (list == null || index < 0 || index >= list.size()) return null;
        return list.get(index);
    }

    public Material getIcon(String category) {
        return switch (category) {
            case "armas" -> Material.DIAMOND_SWORD;
            case "armaduras" -> Material.DIAMOND_CHESTPLATE;
            case "armaduras_diamante" -> Material.DIAMOND_CHESTPLATE;
            case "armaduras_netherite" -> Material.NETHERITE_CHESTPLATE;
            case "blocos" -> Material.OAK_LOG;
            case "pocoes" -> Material.SPLASH_POTION;
            case "comida" -> Material.GOLDEN_CARROT;
            case "utilitarios" -> Material.DIAMOND_PICKAXE;
            case "misto" -> Material.FIRE_CHARGE;
            default -> Material.STONE;
        };
    }

    public List<String> getCategories() { return CATEGORIES; }
}
