package com.psdk.shop;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

import java.util.*;

public class ShopManager {

    /**
     * Multiplicador GLOBAL de preço da loja — único lugar pra deixar tudo mais
     * caro/barato de uma vez. Aplicado a TODAS as ofertas no construtor do
     * {@link ShopEntry}. Ex.: 2.5 = 2,5× mais caro que os valores-base abaixo.
     */
    public static final double PRICE_MULTIPLIER = 2.0;

    /**
     * Uma oferta da loja. {@code potion} != null aplica um efeito de poção real ao item.
     * {@code displayName} (MiniMessage) != null dá um nome customizado ao ícone E ao item
     * entregue (usado pelas Lanças) — mantendo item exibido == item entregue.
     */
    public record ShopEntry(Material material, double price, Map<Enchantment, Integer> enchantments,
                            PotionType potion, String displayName, List<PotionEffect> customEffects, int page, int slot) {
        public ShopEntry {
            // Aplica o multiplicador global e arredonda para múltiplos de 5.
            price = Math.max(5, Math.round((price * PRICE_MULTIPLIER) / 5.0) * 5.0);
            if (customEffects == null) customEffects = List.of();
        }
        public ShopEntry(Material material, double price) {
            this(material, price, Map.of(), null, null, List.of(), 0, 0);
        }
        public ShopEntry(Material material, double price, Map<Enchantment, Integer> enchantments) {
            this(material, price, enchantments, null, null, List.of(), 0, 0);
        }
        public ShopEntry(Material material, double price, PotionType potion) {
            this(material, price, Map.of(), potion, null, List.of(), 0, 0);
        }
        /** Oferta com nome customizado (Lanças): material + encantamentos + nome MiniMessage. */
        public ShopEntry(Material material, double price, Map<Enchantment, Integer> enchantments, String displayName) {
            this(material, price, enchantments, null, displayName, List.of(), 0, 0);
        }
        /** Poção com cor-base + efeitos customizados (ex.: Velocidade II + Força II) e nome próprio. */
        public ShopEntry(Material material, double price, PotionType potion, String displayName, List<PotionEffect> customEffects) {
            this(material, price, Map.of(), potion, displayName, customEffects, 0, 0);
        }
    }

    /** Aplica o tipo de poção (cor + nome localizado automático) ao item, se houver. */
    public static void applyPotion(ItemStack item, PotionType type) {
        if (type == null || item == null) return;
        if (item.getItemMeta() instanceof PotionMeta pm) {
            pm.setBasePotionType(type);
            item.setItemMeta(pm);
        }
    }

    /**
     * Aplica os dados de poção de uma oferta: cor/efeito base + efeitos customizados
     * (poções combinadas, ex.: Velocidade II + Força II). No-op se o item não for poção.
     */
    public static void applyPotionData(ItemStack item, ShopEntry entry) {
        if (item == null || entry == null) return;
        if (!(item.getItemMeta() instanceof PotionMeta pm)) return;
        if (entry.potion() != null) pm.setBasePotionType(entry.potion());
        for (PotionEffect eff : entry.customEffects()) pm.addCustomEffect(eff, true);
        item.setItemMeta(pm);
    }

    private final Map<String, List<ShopEntry>> items = new LinkedHashMap<>();

    public static final List<String> CATEGORIES = List.of(
            "armas", "armaduras", "blocos", "pocoes", "comida", "utilitarios", "misto");

    // ── MISTO: seletor Variados / Itens Especiais ───────────────────────────
    // Slots dos dois botões do menu intermediário do Misto (centralizados aqui,
    // não espalhados pelos listeners), no estilo do seletor de Armas.
    public static final int MISTO_VARIADOS_SLOT  = 11;
    public static final int MISTO_ESPECIAIS_SLOT = 15;

    /**
     * Um produto especial da loja (Itens Especiais do Misto). Entrega a versão
     * PERMANENTE do item real, produzido pela factory {@link com.psdk.pitems.PSDKItems}
     * (ID interno/PDC/brilho/lore/habilidade corretos). O preço é FINAL — não passa
     * pelo {@link #PRICE_MULTIPLIER} — para bater exatamente com o valor pedido.
     */
    public record SpecialEntry(com.psdk.pitems.PSDKItems.ItemType type, double price, int slot) {}

    // Três itens centralizados na 2ª linha (slots 11/13/15), com um slot vazio entre eles.
    // Preços centralizados aqui (Troca de Posição = 600, conforme pedido).
    private final List<SpecialEntry> specialItems = List.of(
            new SpecialEntry(com.psdk.pitems.PSDKItems.ItemType.TROCA_POSICAO, 600,  11),
            new SpecialEntry(com.psdk.pitems.PSDKItems.ItemType.TRAP,          600,  13),
            new SpecialEntry(com.psdk.pitems.PSDKItems.ItemType.JAULA,         8000, 15)
    );

    public ShopManager() {
        org.bukkit.configuration.file.FileConfiguration config = com.psdk.PSDK.getInstance().getConfigManager().getShop();
        if (!config.contains("CATEGORIAS")) {
            populateDefaults();
            saveToConfig(config);
            loadFromConfig(config); // Recarrega para puxar as páginas e slots calculados pro RAM
        } else {
            // Grava 800 no YAML ANTES de carregar: o shop.yml antigo (PRECO 300)
            // prevalecia e a loja ficava com o valor velho mesmo com jar novo.
            forceTntPriceInYaml(config);
            loadFromConfig(config);
            bumpTntPriceIfNeeded(config);
            ensureEnchantBooks(config);
        }
        logTntPrices();
    }

    /** Preço FINAL da TNT no /shop (já com o ×2.0). 300 antigo + 500 = 800. */
    private static final double TNT_SHOP_PRICE = 800.0;

    /**
     * Percorre o shop.yml inteiro e força {@code PRECO: 800} em todo item TNT,
     * inclusive categorias antigas ({@code misto}, {@code misto_variados}, etc.).
     */
    private void forceTntPriceInYaml(org.bukkit.configuration.file.FileConfiguration config) {
        org.bukkit.configuration.ConfigurationSection cats = config.getConfigurationSection("CATEGORIAS");
        if (cats == null) return;
        boolean changed = forceTntInSection(cats);
        if (changed) {
            com.psdk.PSDK.getInstance().getConfigManager().saveShop();
            com.psdk.PSDK.getInstance().getLogger().info(
                    "[Shop] shop.yml: TNT forçada para " + String.format("%.0f", TNT_SHOP_PRICE) + " coins.");
        }
    }

    private boolean forceTntInSection(org.bukkit.configuration.ConfigurationSection sec) {
        boolean changed = false;
        for (String key : sec.getKeys(false)) {
            org.bukkit.configuration.ConfigurationSection child = sec.getConfigurationSection(key);
            if (child == null) continue;
            String mat = child.getString("MATERIAL");
            if (mat != null && mat.equalsIgnoreCase("TNT")) {
                double preco = child.getDouble("PRECO");
                if (Math.abs(preco - TNT_SHOP_PRICE) > 0.01) {
                    com.psdk.PSDK.getInstance().getLogger().info(
                            "[Shop] YAML " + child.getCurrentPath() + ": TNT "
                                    + String.format("%.0f", preco) + " → "
                                    + String.format("%.0f", TNT_SHOP_PRICE));
                    child.set("PRECO", TNT_SHOP_PRICE);
                    changed = true;
                }
            } else {
                changed |= forceTntInSection(child);
            }
        }
        return changed;
    }

    /**
     * Força a TNT da loja para {@link #TNT_SHOP_PRICE} em QUALQUER categoria na RAM.
     */
    private void bumpTntPriceIfNeeded(org.bukkit.configuration.file.FileConfiguration config) {
        boolean changed = false;
        for (Map.Entry<String, List<ShopEntry>> cat : items.entrySet()) {
            List<ShopEntry> list = cat.getValue();
            if (list == null) continue;
            for (int i = 0; i < list.size(); i++) {
                ShopEntry e = list.get(i);
                if (e.material() != Material.TNT) continue;
                if (Math.abs(e.price() - TNT_SHOP_PRICE) < 0.01) continue;
                double old = e.price();
                list.set(i, new ShopEntry(e.material(), TNT_SHOP_PRICE / PRICE_MULTIPLIER,
                        e.enchantments(), e.potion(),
                        e.displayName(), e.customEffects(), e.page(), e.slot()));
                changed = true;
                com.psdk.PSDK.getInstance().getLogger().info(
                        "[Shop] Preço da TNT atualizado: " + String.format("%.0f", old)
                                + " → " + String.format("%.0f", TNT_SHOP_PRICE) + " coins.");
            }
        }
        if (changed) saveToConfig(config);
    }

    private void logTntPrices() {
        int found = 0;
        for (Map.Entry<String, List<ShopEntry>> cat : items.entrySet()) {
            if (cat.getValue() == null) continue;
            for (ShopEntry e : cat.getValue()) {
                if (e.material() != Material.TNT) continue;
                found++;
                com.psdk.PSDK.getInstance().getLogger().info(
                        "[Shop] TNT em '" + cat.getKey() + "': "
                                + String.format("%.0f", e.price()) + " coins.");
            }
        }
        if (found == 0) {
            com.psdk.PSDK.getInstance().getLogger().warning("[Shop] Nenhuma TNT encontrada na loja.");
        }
    }

    /**
     * Garante os livros de Proteção IV e Proteção contra Explosões IV na seção
     * Encantamentos. shop.yml antigo pode ter sido salvo antes desses itens.
     */
    private void ensureEnchantBooks(org.bukkit.configuration.file.FileConfiguration config) {
        List<ShopEntry> list = items.computeIfAbsent("encantamentos", k -> new ArrayList<>());
        boolean changed = false;
        if (!hasStoredEnchant(list, Enchantment.PROTECTION, 4)) {
            list.add(new ShopEntry(Material.ENCHANTED_BOOK, 600, Map.of(Enchantment.PROTECTION, 4)));
            changed = true;
        }
        if (!hasStoredEnchant(list, Enchantment.BLAST_PROTECTION, 4)) {
            list.add(new ShopEntry(Material.ENCHANTED_BOOK, 350, Map.of(Enchantment.BLAST_PROTECTION, 4)));
            changed = true;
        }
        if (changed) saveToConfig(config);
    }

    private static boolean hasStoredEnchant(List<ShopEntry> list, Enchantment ench, int level) {
        for (ShopEntry e : list) {
            if (e.material() != Material.ENCHANTED_BOOK) continue;
            Integer lv = e.enchantments().get(ench);
            if (lv != null && lv == level) return true;
        }
        return false;
    }

    private void loadFromConfig(org.bukkit.configuration.file.FileConfiguration config) {
        items.clear();
        org.bukkit.configuration.ConfigurationSection cats = config.getConfigurationSection("CATEGORIAS");
        if (cats != null) {
            for (String catName : cats.getKeys(false)) {
                List<ShopEntry> list = new ArrayList<>();
                org.bukkit.configuration.ConfigurationSection catSec = cats.getConfigurationSection(catName);
                if (catSec != null) {
                    for (String itemKey : catSec.getKeys(false)) {
                        org.bukkit.configuration.ConfigurationSection itemSec = catSec.getConfigurationSection(itemKey);
                        if (itemSec == null) continue;
                        
                        Material material = Material.matchMaterial(itemSec.getString("MATERIAL", "STONE"));
                        if (material == null) material = Material.STONE;
                        
                        double price = itemSec.getDouble("PRECO");
                        String displayName = itemSec.getString("DISPLAYNAME", null);
                        
                        PotionType potion = null;
                        if (itemSec.contains("POTION")) {
                            try {
                                potion = PotionType.valueOf(itemSec.getString("POTION"));
                            } catch (Exception ignored) {}
                        }
                        
                        Map<Enchantment, Integer> enchantments = new LinkedHashMap<>();
                        if (itemSec.contains("ENCHANTMENTS")) {
                            org.bukkit.configuration.ConfigurationSection enchSec = itemSec.getConfigurationSection("ENCHANTMENTS");
                            for (String enchName : enchSec.getKeys(false)) {
                                Enchantment ench = org.bukkit.Registry.ENCHANTMENT.get(org.bukkit.NamespacedKey.minecraft(enchName.toLowerCase()));
                                if (ench != null) enchantments.put(ench, enchSec.getInt(enchName));
                            }
                        }
                        
                        List<PotionEffect> customEffects = new ArrayList<>();
                        if (itemSec.contains("CUSTOMEFFECTS")) {
                            for (Map<?, ?> effMap : itemSec.getMapList("CUSTOMEFFECTS")) {
                                try {
                                    PotionEffectType type = org.bukkit.Registry.POTION_EFFECT_TYPE.get(org.bukkit.NamespacedKey.minecraft(effMap.get("TYPE").toString().toLowerCase()));
                                    if (type != null) {
                                        customEffects.add(new PotionEffect(type, 
                                            Integer.parseInt(effMap.get("DURATION").toString()), 
                                            Integer.parseInt(effMap.get("AMPLIFIER").toString())));
                                    }
                                } catch (Exception ignored) {}
                            }
                        }
                        int page = itemSec.getInt("PAGE", 1) - 1; // YAML = 1-indexed, internally 0-indexed
                        int slot = itemSec.getInt("SLOT", 0);
                        
                        list.add(new ShopEntry(material, price / PRICE_MULTIPLIER, enchantments, potion, displayName, customEffects, page, slot));
                    }
                }
                items.put(catName.toLowerCase(), list);
            }
        }
    }

    private void saveToConfig(org.bukkit.configuration.file.FileConfiguration config) {
        int[] STANDARD_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
        };
        int[] ARMOR_PIECE_ROW_BASE = {10, 19, 28, 37};

        for (Map.Entry<String, List<ShopEntry>> cat : items.entrySet()) {
            String category = cat.getKey();
            List<ShopEntry> entries = cat.getValue();
            boolean isArmor = category.startsWith("armaduras_");
            
            for (int i = 0; i < entries.size(); i++) {
                ShopEntry entry = entries.get(i);
                int page = 0;
                int slot = 0;
                
                if (isArmor) {
                    int varPerPiece = entries.size() / 4;
                    int pieceIdx = i / varPerPiece;
                    int varIdx = i % varPerPiece;
                    
                    page = (varIdx / 7);
                    int col = varIdx % 7;
                    slot = ARMOR_PIECE_ROW_BASE[pieceIdx] + col;
                } else {
                    page = (i / 28);
                    slot = STANDARD_SLOTS[i % 28];
                }

                String path = "CATEGORIAS." + category.toUpperCase() + ".ITEM_" + i;
                config.set(path + ".MATERIAL", entry.material().name().toUpperCase());
                config.set(path + ".PRECO", entry.price());
                config.set(path + ".PAGE", page + 1);
                config.set(path + ".SLOT", slot);
                
                if (entry.displayName() != null) config.set(path + ".DISPLAYNAME", entry.displayName());
                if (entry.potion() != null) config.set(path + ".POTION", entry.potion().name().toUpperCase());
                
                if (!entry.enchantments().isEmpty()) {
                    for (Map.Entry<Enchantment, Integer> ench : entry.enchantments().entrySet()) {
                        config.set(path + ".ENCHANTMENTS." + ench.getKey().getKey().getKey().toUpperCase(), ench.getValue());
                    }
                }
                
                if (!entry.customEffects().isEmpty()) {
                    List<Map<String, Object>> effectsList = new ArrayList<>();
                    for (PotionEffect effect : entry.customEffects()) {
                        Map<String, Object> effMap = new LinkedHashMap<>();
                        effMap.put("TYPE", effect.getType().getKey().getKey().toUpperCase());
                        effMap.put("DURATION", effect.getDuration());
                        effMap.put("AMPLIFIER", effect.getAmplifier());
                        effectsList.add(effMap);
                    }
                    config.set(path + ".CUSTOMEFFECTS", effectsList);
                }
            }
        }
        com.psdk.PSDK.getInstance().getConfigManager().saveShop();
    }

    private void populateDefaults() {
        // Layout: cada COLUNA = uma peça de armadura (capacete col0, peitoral col1, calça col2, bota col3)
        // Linha = nível de encantamento (Proteção 1-4, Inquebrável 1-3)
        // buildColumnArmor() produz entradas na ordem: col0_row0, col1_row0, col2_row0, col3_row0, col0_row1, ...
        items.put("armaduras_diamante", buildColumnArmor(
                Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE,
                Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS, 1.0));
        items.put("armaduras_netherite", buildColumnArmor(
                Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE,
                Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS, 1.8));

        // ── ARMAS ──────────────────────────────────────────────────────────────
        // Sub-menu por material (diamante/netherita) e depois por tipo (espada/machado).
        // O material é herdado da seleção anterior: espada e machado do mesmo metal.
        // Espadas: diamante escalada para o topo (Afiação 5 + Inquebrável 3) custar 3770;
        // netherita = a de diamante equivalente + 1000 (baseOffset 500, que vira +1000 com o ×2 global).
        items.put("armas_diamante_espada",   buildSwordWeapons(Material.DIAMOND_SWORD,    0));
        items.put("armas_diamante_machado",  buildAxeWeapons(Material.DIAMOND_AXE,        1.0));
        items.put("armas_netherite_espada",  buildSwordWeapons(Material.NETHERITE_SWORD,  500));
        items.put("armas_netherite_machado", buildAxeWeapons(Material.NETHERITE_AXE,      1.8));

        // Lanças (Spears) — material/encantamento Lunge resolvidos em runtime pela
        // SpearFactory (não existem na API de compilação 1.21.4). Página única cada.
        items.put("armas_spear_diamante",  SpearFactory.diamondEntries());
        items.put("armas_spear_netherite", SpearFactory.netheriteEntries());

        // Arco, besta, tridente
        items.put("armas_outros", List.of(
                new ShopEntry(Material.BOW,      150, ench(Enchantment.POWER, 1, Enchantment.UNBREAKING, 1)),
                new ShopEntry(Material.BOW,      220, ench(Enchantment.POWER, 2, Enchantment.UNBREAKING, 1)),
                new ShopEntry(Material.BOW,      300, ench(Enchantment.POWER, 3, Enchantment.UNBREAKING, 2)),
                new ShopEntry(Material.BOW,      400, ench(Enchantment.POWER, 4, Enchantment.UNBREAKING, 2)),
                new ShopEntry(Material.BOW,      550, ench(Enchantment.POWER, 5, Enchantment.UNBREAKING, 3)),
                new ShopEntry(Material.CROSSBOW, 200, ench(Enchantment.QUICK_CHARGE, 1, Enchantment.UNBREAKING, 1)),
                new ShopEntry(Material.CROSSBOW, 300, ench(Enchantment.QUICK_CHARGE, 2, Enchantment.UNBREAKING, 2)),
                new ShopEntry(Material.CROSSBOW, 450, ench(Enchantment.QUICK_CHARGE, 3, Enchantment.UNBREAKING, 3)),
                new ShopEntry(Material.TRIDENT,  600),
                new ShopEntry(Material.ARROW,      5),
                new ShopEntry(Material.SPECTRAL_ARROW, 8)
        ));

        // ── BLOCOS ─────────────────────────────────────────────────────────────
        // Mais baratos: blk() aplica BLOCK_SCALE (0.5) sobre a base original.
        items.put("blocos", List.of(
                blk(Material.OAK_LOG,       5),
                blk(Material.SPRUCE_LOG,    5),
                blk(Material.BIRCH_LOG,     5),
                blk(Material.DARK_OAK_LOG,  5),
                blk(Material.JUNGLE_LOG,    5),
                blk(Material.ACACIA_LOG,    5),
                blk(Material.CHERRY_LOG,    8),
                blk(Material.MANGROVE_LOG,  6),
                blk(Material.OAK_PLANKS,    3),
                blk(Material.SPRUCE_PLANKS, 3),
                blk(Material.COBBLESTONE,   2),
                blk(Material.STONE,         4),
                blk(Material.STONE_BRICKS,  5),
                blk(Material.DEEPSLATE,     6),
                blk(Material.COBBLED_DEEPSLATE, 5),
                blk(Material.SANDSTONE,     4),
                blk(Material.GRAVEL,        3),
                blk(Material.DIRT,          2),
                blk(Material.GLASS,         5),
                blk(Material.TINTED_GLASS, 12),
                blk(Material.BRICKS,        8),
                blk(Material.QUARTZ_BLOCK, 10),
                blk(Material.PRISMARINE,   12),
                blk(Material.OBSIDIAN,     50)
        ));

        // ── POÇÕES ─────────────────────────────────────────────────────────────
        // Mais caras: pot() aplica POTION_SCALE (1.5) sobre a base original.
        // Velocidade II / Força II e a combinada (Velocidade II + Força II) têm preço
        // FIXO (base = valor final ÷ 2). Combinada = (VelocidadeII + ForçaII) − 500.
        items.put("pocoes", List.of(
                // Bebíveis
                pot(Material.POTION,  80,  PotionType.HEALING),
                pot(Material.POTION, 140,  PotionType.STRONG_HEALING),
                pot(Material.POTION, 120,  PotionType.REGENERATION),
                pot(Material.POTION, 100,  PotionType.SWIFTNESS),                        // Velocidade I → 250
                new ShopEntry(Material.POTION, 350, PotionType.STRONG_SWIFTNESS),        // Velocidade II → 700
                pot(Material.POTION, 160,  PotionType.STRENGTH),                         // Força I → 400
                new ShopEntry(Material.POTION, 450, PotionType.STRONG_STRENGTH),         // Força II → 900
                combinedPotion(Material.POTION, 750),                                    // Vel II + Força II → 1500
                pot(Material.POTION, 120,  PotionType.FIRE_RESISTANCE),
                pot(Material.POTION, 100,  PotionType.LEAPING),
                pot(Material.POTION, 140,  PotionType.NIGHT_VISION),
                pot(Material.POTION, 140,  PotionType.WATER_BREATHING),
                new ShopEntry(Material.POTION, 450, PotionType.INVISIBILITY),            // Invisibilidade → 900
                pot(Material.POTION, 180,  PotionType.SLOW_FALLING),
                pot(Material.POTION, 160,  PotionType.LUCK),
                // Arremessáveis (splash) — versões especiais ainda mais caras
                pot(Material.SPLASH_POTION, 160,  PotionType.HEALING),
                pot(Material.SPLASH_POTION, 200,  PotionType.STRONG_HEALING),
                pot(Material.SPLASH_POTION, 220,  PotionType.STRONG_HARMING),
                pot(Material.SPLASH_POTION, 140,  PotionType.POISON),
                pot(Material.SPLASH_POTION, 180,  PotionType.STRONG_POISON),
                pot(Material.SPLASH_POTION, 140,  PotionType.SLOWNESS),
                pot(Material.SPLASH_POTION, 170,  PotionType.STRONG_SLOWNESS),
                pot(Material.SPLASH_POTION, 120,  PotionType.WEAKNESS),
                pot(Material.SPLASH_POTION, 140,  PotionType.REGENERATION),
                pot(Material.SPLASH_POTION, 160,  PotionType.SWIFTNESS),                 // Velocidade I splash
                new ShopEntry(Material.SPLASH_POTION, 475, PotionType.STRONG_SWIFTNESS), // Velocidade II splash → 950 (+250)
                pot(Material.SPLASH_POTION, 180,  PotionType.STRENGTH),                  // Força I splash
                new ShopEntry(Material.SPLASH_POTION, 575, PotionType.STRONG_STRENGTH),  // Força II splash → 1150 (+250)
                combinedPotion(Material.SPLASH_POTION, 875),                             // splash Vel II + Força II → 1750
                pot(Material.SPLASH_POTION, 150,  PotionType.NIGHT_VISION),
                pot(Material.SPLASH_POTION, 130,  PotionType.FIRE_RESISTANCE),
                pot(Material.SPLASH_POTION, 200,  PotionType.SLOW_FALLING),
                // Persistentes (lingering)
                pot(Material.LINGERING_POTION, 260, PotionType.REGENERATION),
                pot(Material.LINGERING_POTION, 240, PotionType.SWIFTNESS),
                pot(Material.LINGERING_POTION, 280, PotionType.POISON),
                pot(Material.LINGERING_POTION, 260, PotionType.HEALING),
                pot(Material.LINGERING_POTION, 300, PotionType.HARMING),
                pot(Material.LINGERING_POTION, 220, PotionType.SLOWNESS),
                pot(Material.LINGERING_POTION, 240, PotionType.STRENGTH),
                pot(Material.LINGERING_POTION, 230, PotionType.WEAKNESS),
                // Garrafa de XP
                new ShopEntry(Material.EXPERIENCE_BOTTLE, 15)   // 30 coins final (×2.0)
        ));

        // ── COMIDA ─────────────────────────────────────────────────────────────
        items.put("comida", List.of(
                new ShopEntry(Material.BREAD,              5),
                new ShopEntry(Material.COOKED_BEEF,       10),
                new ShopEntry(Material.COOKED_PORKCHOP,   10),
                new ShopEntry(Material.COOKED_CHICKEN,     8),
                new ShopEntry(Material.GOLDEN_CARROT,     25),
                new ShopEntry(Material.CAKE,              30),
                new ShopEntry(Material.PUMPKIN_PIE,       12),
                new ShopEntry(Material.COOKIE,             3),
                new ShopEntry(Material.GOLDEN_APPLE,     125)   // 250 coins final (×2.0)
        ));

        // ── UTILITÁRIOS (sub-categorias) ───────────────────────────────────────
        // Picaretas separadas por material
        items.put("utilitarios_picaretas_diamante",  buildPickaxeEntries(Material.DIAMOND_PICKAXE,   1.0));
        items.put("utilitarios_picaretas_netherite", buildPickaxeEntries(Material.NETHERITE_PICKAXE, 1.8));
        // Machados no Utilitários (mesmas ofertas dos machados de Armas; chaves próprias
        // para o "Voltar" retornar ao seletor de Machados do Utilitários, e não ao de Armas).
        items.put("utilitarios_machados_diamante",   buildAxeWeapons(Material.DIAMOND_AXE,   1.0));
        items.put("utilitarios_machados_netherite",  buildAxeWeapons(Material.NETHERITE_AXE, 1.8));

        // ── MISTO › VARIADOS ────────────────────────────────────────────────────
        // Subcategoria "Variados" do Misto. É EXATAMENTE o antigo menu "misto"
        // (mesmos produtos/preços/slots); só mudou a chave interna e o acesso, que
        // agora passa pelo seletor intermediário Misto → Variados / Itens Especiais.
        items.put("misto_variados", List.of(
                new ShopEntry(Material.ENDER_PEARL,    62.5), // 125 coins final (×2.0)
                new ShopEntry(Material.WIND_CHARGE,      60),
                new ShopEntry(Material.TNT,             400), // 800 coins final (×2.0); era 300 (+500)
                new ShopEntry(Material.SHULKER_BOX,     350), // 700 coins com o multiplicador global

                new ShopEntry(Material.LADDER,            5),
                new ShopEntry(Material.SHIELD,           85, Map.of(Enchantment.UNBREAKING, 3)),  // só o Unbreaking 3
                new ShopEntry(Material.COBWEB,           20),
                new ShopEntry(Material.ARROW,             3),
                new ShopEntry(Material.SPECTRAL_ARROW,    8),
                new ShopEntry(Material.TOTEM_OF_UNDYING, 400), // 800 coins final (×2.0)
                new ShopEntry(Material.ANVIL,            50),   // 100 coins com o multiplicador global
                new ShopEntry(Material.FISHING_ROD,      40),   // movido da antiga seção "Outros"
                new ShopEntry(Material.SPYGLASS,         30),   // movido da antiga seção "Outros"
                new ShopEntry(Material.POINTED_DRIPSTONE, 30),
                new ShopEntry(Material.SLIME_BLOCK,       50)
        ));

        // ── ENCANTAMENTOS ──────────────────────────────────────────────────────
        // Livros encantados úteis para a arena de PvP. Preços por importância/nível:
        // encantamentos mais fortes ou mais procurados são mais caros. Só níveis
        // que fazem sentido — sem poluir o menu com todos os degraus.
        // Agrupados por uso: espadas, armaduras, arcos, bestas e durabilidade.
        items.put("encantamentos", List.of(
                // Espadas
                new ShopEntry(Material.ENCHANTED_BOOK, 400,  Map.of(Enchantment.SHARPNESS, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 700,  Map.of(Enchantment.SHARPNESS, 5)),
                new ShopEntry(Material.ENCHANTED_BOOK, 350,  Map.of(Enchantment.FIRE_ASPECT, 2)),
                new ShopEntry(Material.ENCHANTED_BOOK, 300,  Map.of(Enchantment.KNOCKBACK, 2)),
                // Armaduras
                new ShopEntry(Material.ENCHANTED_BOOK, 600,  Map.of(Enchantment.PROTECTION, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 400,  Map.of(Enchantment.PROJECTILE_PROTECTION, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 350,  Map.of(Enchantment.BLAST_PROTECTION, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 400,  Map.of(Enchantment.FEATHER_FALLING, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 350,  Map.of(Enchantment.THORNS, 3)),
                // Arcos
                new ShopEntry(Material.ENCHANTED_BOOK, 350,  Map.of(Enchantment.POWER, 4)),
                new ShopEntry(Material.ENCHANTED_BOOK, 550,  Map.of(Enchantment.POWER, 5)),
                new ShopEntry(Material.ENCHANTED_BOOK, 300,  Map.of(Enchantment.PUNCH, 2)),
                new ShopEntry(Material.ENCHANTED_BOOK, 300,  Map.of(Enchantment.FLAME, 1)),
                new ShopEntry(Material.ENCHANTED_BOOK, 500,  Map.of(Enchantment.INFINITY, 1)),
                // Bestas
                new ShopEntry(Material.ENCHANTED_BOOK, 350,  Map.of(Enchantment.QUICK_CHARGE, 3)),
                new ShopEntry(Material.ENCHANTED_BOOK, 300,  Map.of(Enchantment.PIERCING, 4)),
                // Durabilidade
                new ShopEntry(Material.ENCHANTED_BOOK, 300,   Map.of(Enchantment.UNBREAKING, 3)),
                new ShopEntry(Material.ENCHANTED_BOOK, 7500, Map.of(Enchantment.MENDING, 1)) // 15.000 coins final (×2.0)
        ));
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  ARMADURA: layout enfileirado por coluna (uma peça por coluna)
    //  Ordem de inserção: slot10=capacete, slot19=capacete_row1, slot28=capacete_row2, slot37=capacete_row3...
    //  Para isso, geramos: [capacete_var0, peitoral_var0, calça_var0, bota_var0,
    //                        capacete_var1, peitoral_var1, calça_var1, bota_var1, ...]
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Gera entradas na ordem de exibição enfileirada:
     *  linha 0: capacete var0, peitoral var0, calça var0, bota var0
     *  linha 1: capacete var1, peitoral var1, calça var1, bota var1
     *  ...
     * Variações: Proteção 1-4 × Inquebrável 1-3 = 12 variações por peça → 12 linhas × 4 colunas
     */
    /** Nº de peças por set de armadura (capacete, peitoral, calça, bota). */
    public static final int ARMOR_PIECES = 4;

    /**
     * Gera as armaduras AGRUPADAS por peça e ordenadas do pior ao melhor:
     *  [capacete_0..capacete_N, peitoral_0..peitoral_N, calça_0..calça_N, bota_0..bota_N]
     * O {@link ShopGUI} posiciona cada peça na sua própria COLUNA, do pior (embaixo)
     * ao melhor (em cima).
     */
    private static List<ShopEntry> buildColumnArmor(Material helmet, Material chest,
                                                     Material legs, Material boots, double mul) {
        List<ShopEntry> hList = pieceMatrix(helmet, Enchantment.PROTECTION, 160, 150, 60, mul);
        List<ShopEntry> cList = pieceMatrix(chest,  Enchantment.PROTECTION, 300, 200, 70, mul);
        List<ShopEntry> lList = pieceMatrix(legs,   Enchantment.PROTECTION, 250, 170, 65, mul);
        List<ShopEntry> bList = pieceMatrix(boots,  Enchantment.PROTECTION, 160, 140, 55, mul);

        // Ordena cada peça do pior (mais barato) ao melhor (mais caro).
        Comparator<ShopEntry> byPrice = Comparator.comparingDouble(ShopEntry::price);
        hList.sort(byPrice);
        cList.sort(byPrice);
        lList.sort(byPrice);
        bList.sort(byPrice);

        List<ShopEntry> out = new ArrayList<>();
        out.addAll(hList);
        out.addAll(cList);
        out.addAll(lList);
        out.addAll(bList);
        return out;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  ARMAS: espadas e machados gerados separadamente, um por sub-categoria.
    //  O material (diamante/netherita) vem da seleção anterior no sub-menu, então
    //  espada e machado da mesma sub-categoria compartilham o metal escolhido.
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Escala das espadas: a mais cara de diamante (Afiação 5 + Inquebrável 3) tem base 750,
     * então escalamos para que, após o ×PRICE_MULTIPLIER global, o preço final seja 3770.
     */
    private static final double SWORD_SCALE = 3770.0 / (750.0 * PRICE_MULTIPLIER);

    /**
     * Espadas com todas combinações de encantamentos.
     * Encantamentos: Sharpness 1-5, Fire Aspect 1, Unbreaking 1-3.
     * OBS.: Repulsão (Knockback) foi REMOVIDA de todas as espadas do /shop — as antigas
     * combinações com Knockback, sem ela, virariam duplicatas exatas das linhas acima
     * (mesmos encantamentos), então não geram novas entradas.
     * {@code baseOffset} é somado à base escalada (0 = diamante; 500 = netherita → +1000 finais).
     */
    private static List<ShopEntry> buildSwordWeapons(Material sword, double baseOffset) {
        List<ShopEntry> out = new ArrayList<>();

        // Sharpness 1-5 × Unbreaking 1-3
        for (int s = 1; s <= 5; s++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((200 + (s - 1) * 100 + u * 50) * SWORD_SCALE + baseOffset);
                out.add(new ShopEntry(sword, price, ench(Enchantment.SHARPNESS, s, Enchantment.UNBREAKING, u)));
            }
        }
        // Sharpness 3-5 + Fire Aspect 1 × Unbreaking 1-3
        for (int s = 3; s <= 5; s++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((300 + (s - 3) * 120 + u * 60) * SWORD_SCALE + baseOffset);
                Map<Enchantment, Integer> e = new LinkedHashMap<>();
                e.put(Enchantment.SHARPNESS, s);
                e.put(Enchantment.FIRE_ASPECT, 1);
                e.put(Enchantment.UNBREAKING, u);
                out.add(new ShopEntry(sword, price, e));
            }
        }

        return out;
    }

    /**
     * Machados com todas combinações de encantamentos.
     * Encantamentos: Sharpness 1-5, Efficiency 1-5, Unbreaking 1-3
     */
    private static List<ShopEntry> buildAxeWeapons(Material axe, double mul) {
        List<ShopEntry> out = new ArrayList<>();

        // Sharpness 1-5 × Unbreaking 1-3
        for (int s = 1; s <= 5; s++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((180 + (s - 1) * 90 + u * 45) * mul);
                out.add(new ShopEntry(axe, price, ench(Enchantment.SHARPNESS, s, Enchantment.UNBREAKING, u)));
            }
        }
        // Efficiency 1-5 × Unbreaking 1-3
        for (int ef = 1; ef <= 5; ef++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((160 + (ef - 1) * 80 + u * 40) * mul);
                out.add(new ShopEntry(axe, price, ench(Enchantment.EFFICIENCY, ef, Enchantment.UNBREAKING, u)));
            }
        }
        // Sharpness 3-5 + Efficiency 3-5 × Unbreaking 2-3
        for (int s = 3; s <= 5; s++) {
            for (int ef = 3; ef <= 5; ef++) {
                for (int u = 2; u <= 3; u++) {
                    double price = roundToFive((400 + (s - 3) * 100 + (ef - 3) * 80 + u * 60) * mul);
                    Map<Enchantment, Integer> e = new LinkedHashMap<>();
                    e.put(Enchantment.SHARPNESS, s);
                    e.put(Enchantment.EFFICIENCY, ef);
                    e.put(Enchantment.UNBREAKING, u);
                    out.add(new ShopEntry(axe, price, e));
                }
            }
        }

        return out;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  UTILITÁRIOS: picaretas (Diamante + Netherite intercaladas por variação)
    // ─────────────────────────────────────────────────────────────────────────

    /** Picaretas de um único material com Efficiency, Fortune e Silk Touch. */
    private static List<ShopEntry> buildPickaxeEntries(Material mat, double mul) {
        List<ShopEntry> out = new ArrayList<>();
        // Efficiency 1-5 × Unbreaking 1-3
        for (int ef = 1; ef <= 5; ef++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((150 + (ef - 1) * 70 + u * 40) * mul);
                out.add(new ShopEntry(mat, price, ench(Enchantment.EFFICIENCY, ef, Enchantment.UNBREAKING, u)));
            }
        }
        // Fortune 1-3 × Efficiency 3-5 × Unbreaking 2-3
        for (int f = 1; f <= 3; f++) {
            for (int ef = 3; ef <= 5; ef++) {
                for (int u = 2; u <= 3; u++) {
                    double price = roundToFive((400 + f * 80 + (ef - 3) * 70 + u * 50) * mul);
                    Map<Enchantment, Integer> e = new LinkedHashMap<>();
                    e.put(Enchantment.EFFICIENCY, ef);
                    e.put(Enchantment.FORTUNE, f);
                    e.put(Enchantment.UNBREAKING, u);
                    out.add(new ShopEntry(mat, price, e));
                }
            }
        }
        // Silk Touch + Efficiency 3-5 × Unbreaking 2-3
        for (int ef = 3; ef <= 5; ef++) {
            for (int u = 2; u <= 3; u++) {
                double price = roundToFive((380 + (ef - 3) * 60 + u * 50) * mul);
                Map<Enchantment, Integer> e = new LinkedHashMap<>();
                e.put(Enchantment.EFFICIENCY, ef);
                e.put(Enchantment.SILK_TOUCH, 1);
                e.put(Enchantment.UNBREAKING, u);
                out.add(new ShopEntry(mat, price, e));
            }
        }
        return out;
    }

    /** Pás de um único material com Efficiency × Unbreaking. */
    private static List<ShopEntry> buildShovelEntries(Material mat, double mul) {
        List<ShopEntry> out = new ArrayList<>();
        for (int ef = 1; ef <= 5; ef++) {
            for (int u = 1; u <= 3; u++) {
                double price = roundToFive((80 + (ef - 1) * 50 + u * 30) * mul);
                out.add(new ShopEntry(mat, price, ench(Enchantment.EFFICIENCY, ef, Enchantment.UNBREAKING, u)));
            }
        }
        return out;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private static Map<Enchantment, Integer> ench(Enchantment a, int av, Enchantment b, int bv) {
        Map<Enchantment, Integer> m = new LinkedHashMap<>();
        m.put(a, av);
        m.put(b, bv);
        return m;
    }

    /** Fator global dos blocos (mais baratos) e das poções (mais caras). */
    private static final double BLOCK_SCALE  = 0.5;
    private static final double POTION_SCALE = 1.25;

    /** Bloco com preço-base reduzido pelo fator global (deixa a categoria mais barata de uma vez). */
    private static ShopEntry blk(Material mat, double base) {
        return new ShopEntry(mat, base * BLOCK_SCALE);
    }

    /** Poção com preço-base escalado pelo fator global (deixa a categoria mais cara de uma vez). */
    private static ShopEntry pot(Material mat, double base, PotionType type) {
        return new ShopEntry(mat, base * POTION_SCALE, type);
    }

    /**
     * Poção COMBINADA Velocidade II + Força II. Cor/efeito base = Velocidade II (STRONG_SWIFTNESS)
     * e Força II entra como efeito customizado (1:30 = 1800 ticks), então o tooltip mostra os dois.
     * Preço fixo ({@code base} × PRICE_MULTIPLIER = valor final).
     */
    private static ShopEntry combinedPotion(Material mat, double base) {
        return new ShopEntry(mat, base, PotionType.STRONG_SWIFTNESS,
                "<!italic><#e22c27>Poção de Força & Velocidade II",
                List.of(new PotionEffect(PotionEffectType.STRENGTH, 1800, 1)));
    }

    private static double roundToFive(double raw) {
        return Math.round(raw / 5.0) * 5;
    }

    private static List<ShopEntry> pieceMatrix(Material mat, Enchantment primary,
                                               double base, double primaryStep, double unbStep, double mul) {
        List<ShopEntry> out = new ArrayList<>();
        for (int p = 1; p <= 4; p++) {
            for (int u = 1; u <= 3; u++) {
                double raw = (base + (p - 1) * primaryStep + u * unbStep) * mul;
                out.add(new ShopEntry(mat, raw, ench(primary, p, Enchantment.UNBREAKING, u)));
            }
        }
        return out;
    }

    // ─────────────────────────────────────────────────────────────────────────
    //  API pública
    // ─────────────────────────────────────────────────────────────────────────

    public int getCategorySize(String category) { return 54; }

    public List<ShopEntry> getItems(String category) {
        return items.getOrDefault(category, List.of());
    }

    public ShopEntry getEntry(String category, int index) {
        List<ShopEntry> list = items.get(category);
        if (list == null || index < 0 || index >= list.size()) return null;
        return list.get(index);
    }

    // ── Itens Especiais (Misto → Itens Especiais) ───────────────────────────

    /** Lista imutável dos produtos especiais (Troca de Posição, Cadeia, Jaula). */
    public List<SpecialEntry> getSpecialItems() { return specialItems; }

    /** Produto especial posicionado em {@code slot}, ou null se o slot não tiver produto. */
    public SpecialEntry getSpecialBySlot(int slot) {
        for (SpecialEntry e : specialItems) if (e.slot() == slot) return e;
        return null;
    }

    /** Produto especial pelo índice na lista, ou null se fora do intervalo. */
    public SpecialEntry getSpecial(int index) {
        if (index < 0 || index >= specialItems.size()) return null;
        return specialItems.get(index);
    }

    /** Índice de um produto especial pelo slot do menu, ou -1 se não houver. */
    public int getSpecialIndexBySlot(int slot) {
        for (int i = 0; i < specialItems.size(); i++) {
            if (specialItems.get(i).slot() == slot) return i;
        }
        return -1;
    }

    public Material getIcon(String category) {
        return switch (category) {
            case "armas"                  -> Material.DIAMOND_SWORD;
            case "armas_arsenal"          -> Material.DIAMOND_SWORD; // menu unificado (diamante + netherita)
            case "armas_diamante_espada"  -> Material.DIAMOND_SWORD;
            case "armas_diamante_machado" -> Material.DIAMOND_AXE;
            case "armas_netherite_espada" -> Material.NETHERITE_SWORD;
            case "armas_netherite_machado"-> Material.NETHERITE_AXE;
            case "armas_spear"            -> SpearFactory.diamondSpearMaterial();
            case "armas_spear_diamante"   -> SpearFactory.diamondSpearMaterial();
            case "armas_spear_netherite"  -> SpearFactory.netheriteSpearMaterial();
            case "armas_outros"           -> Material.BOW;
            case "armaduras"              -> Material.DIAMOND_CHESTPLATE;
            case "armaduras_diamante"     -> Material.DIAMOND_CHESTPLATE;
            case "armaduras_netherite"    -> Material.NETHERITE_CHESTPLATE;
            case "blocos"                 -> Material.OAK_LOG;
            case "pocoes"                 -> Material.POTION; // ícone = poção de velocidade (aplicado em buildMain)
            case "comida"                 -> Material.GOLDEN_CARROT;
            case "utilitarios"                    -> Material.DIAMOND_PICKAXE;
            case "utilitarios_picaretas"          -> Material.DIAMOND_PICKAXE;
            case "utilitarios_picaretas_diamante" -> Material.DIAMOND_PICKAXE;
            case "utilitarios_picaretas_netherite"-> Material.NETHERITE_PICKAXE;
            case "utilitarios_machados"           -> Material.DIAMOND_AXE;
            case "utilitarios_machados_diamante"  -> Material.DIAMOND_AXE;
            case "utilitarios_machados_netherite" -> Material.NETHERITE_AXE;
            case "utilitarios_pas"                -> Material.DIAMOND_SHOVEL;
            case "utilitarios_pas_diamante"       -> Material.DIAMOND_SHOVEL;
            case "utilitarios_pas_netherite"      -> Material.NETHERITE_SHOVEL;
            case "utilitarios_outros"             -> Material.SHEARS;
            case "misto"                  -> Material.FIRE_CHARGE;
            case "misto_variados"         -> Material.FIRE_CHARGE;
            case "misto_especiais"        -> Material.NETHER_STAR;
            case "encantamentos"          -> Material.ENCHANTED_BOOK;
            default                       -> Material.STONE;
        };
    }

    /** Tipo de poção do ícone (para poções/velocidade e outros). */
    public PotionType getIconPotion(String category) {
        return switch (category) {
            case "pocoes" -> PotionType.SWIFTNESS;
            default       -> null;
        };
    }

    public List<String> getCategories() { return CATEGORIES; }
}