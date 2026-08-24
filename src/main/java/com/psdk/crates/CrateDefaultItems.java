package com.psdk.crates;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

import com.psdk.PSDK;
import com.psdk.util.NexoUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class CrateDefaultItems {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    /**
     * Monta os itens padrão da Caixa Rara (diamante).
     * Retorna lista de 10 posições (MAX_ITENS), com itens nos índices 0-6 (em linha).
     */
    public static List<ItemStack> buildRaraItems() {
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(Crate.MAX_ITENS, null));

        items.set(0, buildArmor(Material.DIAMOND_HELMET, "<#55cdfc>Capacete raro",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.WARD, TrimMaterial.LAPIS));

        items.set(1, buildArmor(Material.DIAMOND_CHESTPLATE, "<#55cdfc>Peitoral raro",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.WARD, TrimMaterial.LAPIS));

        items.set(2, buildArmor(Material.DIAMOND_LEGGINGS, "<#55cdfc>Calça rara",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.WARD, TrimMaterial.LAPIS));

        items.set(3, buildArmor(Material.DIAMOND_BOOTS, "<#55cdfc>Bota rara",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.WARD, TrimMaterial.LAPIS));

        items.set(4, buildWeapon(Material.DIAMOND_SWORD, "<#55cdfc>Espada rara",
                Map.of(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));

        items.set(5, buildWeapon(Material.DIAMOND_AXE, "<#55cdfc>Machado raro",
                Map.of(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));

        items.set(6, buildWeapon(Material.DIAMOND_PICKAXE, "<#55cdfc>Picareta rara",
                Map.of(Enchantment.EFFICIENCY, 4, Enchantment.UNBREAKING, 3, Enchantment.FORTUNE, 1)));

        return items;
    }

    /**
     * Monta os itens padrão da Caixa Eye: ITEM REAL DO NEXO (textura garantida) com a
     * FUNÇÃO de netherite aplicada por cima via data-components (atributos/ferramenta).
     * Encantamentos máximos + Mending + Unbreaking V.
     * Retorna lista de 10 posições (MAX_ITENS), com itens nos índices 0-6 (em linha).
     */
    public static List<ItemStack> buildEyeItems() {
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(Crate.MAX_ITENS, null));

        items.set(0, buildEyeItem("azgad_helmet", Material.NETHERITE_HELMET, "Capacete Eye",
                Map.of(Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1)));

        items.set(1, buildEyeItem("azgad_chestplate", Material.NETHERITE_CHESTPLATE, "Peitoral Eye",
                Map.of(Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1)));

        items.set(2, buildEyeItem("azgad_leggings", Material.NETHERITE_LEGGINGS, "Calça Eye",
                Map.of(Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1, Enchantment.SWIFT_SNEAK, 3,
                        Enchantment.BLAST_PROTECTION, 5)));

        items.set(3, buildEyeItem("azgad_boots", Material.NETHERITE_BOOTS, "Bota Eye",
                Map.of(Enchantment.PROTECTION, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1,
                        Enchantment.DEPTH_STRIDER, 3, Enchantment.FEATHER_FALLING, 4)));

        items.set(4, buildEyeItem("azgad_weapon_sword", Material.NETHERITE_SWORD, "Espada Eye",
                Map.of(Enchantment.SHARPNESS, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1, Enchantment.SWEEPING_EDGE, 3,
                        Enchantment.FIRE_ASPECT, 2, Enchantment.LOOTING, 3)));

        items.set(5, buildEyeItem("azgad_weapon_axe", Material.NETHERITE_AXE, "Machado Eye",
                Map.of(Enchantment.SHARPNESS, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1, Enchantment.EFFICIENCY, 5)));

        items.set(6, buildEyeItem("azgad_weapon_pickaxe", Material.NETHERITE_PICKAXE, "Picareta Eye",
                Map.of(Enchantment.EFFICIENCY, 5, Enchantment.UNBREAKING, 5,
                        Enchantment.MENDING, 1, Enchantment.FORTUNE, 3)));

        return items;
    }

    /**
     * Monta um item da Caixa Eye usando o ITEM REAL DO NEXO como base (textura 100%
     * correta no inventário, na mão e VESTIDO no corpo, pois é literalmente o item do
     * Nexo). Como esses itens usam material base fraco (couro/ferro/papel), aplicamos
     * a FUNÇÃO de netherite por cima via data-components:
     * <ul>
     *   <li><b>Armadura</b> (couro): modificadores de atributo de Armadura + Tenacidade
     *       + Resistência a Empurrão equivalentes (ou melhores) ao netherite.</li>
     *   <li><b>Picareta</b> (papel, não mina nada sozinha): componente {@code tool} com
     *       velocidade alta e "correto para drops" em todos os blocos de picareta.</li>
     *   <li><b>Espada/Machado</b> (ferro): já funcionam; os encantamentos (Sharpness V,
     *       Fire Aspect, Looting...) deixam bem acima da Especial.</li>
     * </ul>
     * Se o Nexo não devolver o item (desligado/id errado), cai no netherite vanilla.
     */
    private static ItemStack buildEyeItem(String nexoId, Material fallbackMat,
                                          String displayName, Map<Enchantment, Integer> enchants) {
        java.util.logging.Logger log = PSDK.getInstance().getLogger();

        ItemStack nexo = NexoUtil.buildItem(nexoId);
        boolean fromNexo = nexo != null;
        ItemStack item = fromNexo ? nexo : new ItemStack(fallbackMat);

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(mm.deserialize("<!italic><gradient:#ff0000:#8b0000>" + displayName));

        // Encantamentos NÃO entram no meta aqui. Protection e Blast Protection são
        // exclusivos no vanilla: meta.addEnchant descarta um dos dois. Aplicamos depois
        // com addUnsafeEnchantment, que aceita os dois juntos.
        boolean isArmor = enchants.containsKey(Enchantment.PROTECTION);
        // Esconde a linha "Color: #..." que o couro tingido do Nexo exibe.
        meta.addItemFlags(ItemFlag.HIDE_DYE);

        // Atributos REMOVIDOS a pedido: limpamos os modificadores próprios do Nexo e
        // escondemos a seção de atributos do tooltip (cobre também os atributos implícitos
        // do netherite, caso o Nexo não devolva o item). Resultado: nenhuma linha de atributo.
        clearAttributeModifiers(meta);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

        // Mantém apenas a função de mineração da picareta (não é atributo).
        applyNetheriteFunction(meta, fallbackMat);

        // Picareta Eye: +1.5x coins ADITIVO ao minerar minérios (soma ao multiplicador de rank).
        if (fallbackMat == Material.NETHERITE_PICKAXE) {
            com.psdk.pitems.PSDKItems.tagMiningBonus(meta, 1.5);
        }

        if (isArmor) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            meta.lore(buildEyeArmorLore(enchants));
        }

        item.setItemMeta(meta);

        // Encantamentos reais (depois do meta). Protection V de verdade —
        // addUnsafeEnchantment aceita P5 e Blast Protection juntos na calça.
        for (Map.Entry<Enchantment, Integer> e : enchants.entrySet()) {
            item.addUnsafeEnchantment(e.getKey(), e.getValue());
        }

        if (!fromNexo) {
            log.warning("[CaixaEye] '" + nexoId + "' -> Nexo devolveu null; usando NETHERITE vanilla "
                    + "(sem textura). Verifique se o Nexo está ativo e se o id existe (/nexo iteminfo).");
        } else {
            log.info("[CaixaEye] '" + nexoId + "' base=" + item.getType()
                    + " (item real do Nexo) -> textura garantida + funcao netherite aplicada.");
        }
        return item;
    }

    /**
     * Atributos REMOVIDOS a pedido: os itens da Eye não recebem nenhum modificador de
     * atributo (dano, velocidade de ataque, armadura, tenacidade, etc.). Mantemos apenas
     * a função de mineração da picareta — que NÃO é um atributo — para ela continuar
     * quebrando blocos normalmente.
     */
    private static void applyNetheriteFunction(ItemMeta meta, Material profile) {
        if (profile == Material.NETHERITE_PICKAXE) {
            pickaxeTool(meta);
        }
    }

    /** Remove TODOS os modificadores de atributo já presentes no item (limpa os atributos do Nexo). */
    private static void clearAttributeModifiers(ItemMeta meta) {
        var existing = meta.getAttributeModifiers();
        if (existing != null) {
            for (Attribute a : new java.util.HashSet<>(existing.keySet())) {
                meta.removeAttributeModifier(a);
            }
        }
    }

    // Nomes PT-BR dos encantamentos exibidos na lore da armadura Eye.
    private static final Map<Enchantment, String> ENCH_PT = Map.of(
            Enchantment.PROTECTION, "Proteção",
            Enchantment.BLAST_PROTECTION, "Proteção contra Explosões",
            Enchantment.UNBREAKING, "Inquebrável",
            Enchantment.MENDING, "Consertar",
            Enchantment.SWIFT_SNEAK, "Passo Ágil",
            Enchantment.DEPTH_STRIDER, "Passada nas Profundezas",
            Enchantment.FEATHER_FALLING, "Queda de Pena");

    private static String roman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            default -> String.valueOf(n);
        };
    }

    private static Component enchLine(Enchantment ench, int level) {
        String name = ENCH_PT.getOrDefault(ench, ench.getKey().getKey());
        String lvl = (ench == Enchantment.MENDING) ? "" : " " + roman(level);
        return mm.deserialize("<!italic><#a4a4a4>" + name + lvl);
    }

    /** Lore da armadura Eye: Proteção V igual ao encantamento real. */
    private static List<Component> buildEyeArmorLore(Map<Enchantment, Integer> display) {
        List<Component> lore = new ArrayList<>();
        lore.add(enchLine(Enchantment.PROTECTION, display.getOrDefault(Enchantment.PROTECTION, 5)));
        if (display.containsKey(Enchantment.BLAST_PROTECTION)) {
            lore.add(enchLine(Enchantment.BLAST_PROTECTION, display.get(Enchantment.BLAST_PROTECTION)));
        }
        for (Map.Entry<Enchantment, Integer> e : display.entrySet()) {
            if (e.getKey() == Enchantment.PROTECTION || e.getKey() == Enchantment.BLAST_PROTECTION) continue;
            lore.add(enchLine(e.getKey(), e.getValue()));
        }
        return lore;
    }

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private static String plain(Component c) {
        return c == null ? "" : PLAIN.serialize(c);
    }

    private static String plainName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) return "";
        return plain(meta.displayName());
    }

    /** Calça Eye da caixa (nome) ou calça com "Eye" no nome. */
    public static boolean looksLikeEyeLeggings(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        String name = plainName(item).toLowerCase(java.util.Locale.ROOT);
        if (name.contains("calça eye") || name.contains("calca eye")) return true;
        return item.getType().name().endsWith("_LEGGINGS") && name.contains("eye");
    }

    /** Qualquer peça da armadura Eye (capacete/peitoral/calça/bota). */
    public static boolean looksLikeEyeArmor(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        String type = item.getType().name();
        if (!type.endsWith("_HELMET") && !type.endsWith("_CHESTPLATE")
                && !type.endsWith("_LEGGINGS") && !type.endsWith("_BOOTS")) {
            return false;
        }
        String name = plainName(item).toLowerCase(java.util.Locale.ROOT);
        return name.contains("eye")
                || name.contains("capacete eye")
                || name.contains("peitoral eye")
                || name.contains("calça eye") || name.contains("calca eye")
                || name.contains("bota eye");
    }

    /**
     * Garante Proteção V real na armadura Eye já existente (caixa no banco,
     * inventário, EC). Peças antigas tinham lore de P5 com encantamento P4.
     */
    public static boolean upgradeEyeArmor(ItemStack item) {
        if (!looksLikeEyeArmor(item)) return false;
        boolean changed = applyProtectionV(item);
        if (looksLikeEyeLeggings(item)) changed |= applyBlastProtectionV(item);
        return changed;
    }

    /** Compat: mesma rotina da armadura Eye. */
    public static boolean upgradeEyeLeggings(ItemStack item) {
        return upgradeEyeArmor(item);
    }

    /** Aplica Proteção V de verdade + lore, mesmo se o nome não bater. */
    public static boolean applyProtectionV(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        boolean needsEnchant = item.getEnchantmentLevel(Enchantment.PROTECTION) < 5;
        boolean needsLore = !hasProtectionLoreV(item);
        ItemMeta probe = item.getItemMeta();
        boolean needsToughnessGone = hasEyeP5Toughness(probe);
        if (!needsEnchant && !needsLore && !needsToughnessGone) return false;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_DYE);
        List<Component> lore = meta.lore();
        if (lore == null) lore = new ArrayList<>();
        meta.lore(upsertProtectionLore(lore));
        stripEyeP5Toughness(meta);
        item.setItemMeta(meta);
        item.addUnsafeEnchantment(Enchantment.PROTECTION, 5);
        return true;
    }

    /** Aplica BP V + lore mesmo se o nome não bater (slot 2 da caixa eye). */
    public static boolean applyBlastProtectionV(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        boolean needsEnchant = item.getEnchantmentLevel(Enchantment.BLAST_PROTECTION) < 5;
        boolean needsLore = !hasBlastProtLoreV(item);
        if (!needsEnchant && !needsLore) return false;

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_DYE);
        List<Component> lore = meta.lore();
        if (lore == null) lore = new ArrayList<>();
        meta.lore(upsertBlastProtLore(lore));
        item.setItemMeta(meta);
        item.addUnsafeEnchantment(Enchantment.BLAST_PROTECTION, 5);
        return true;
    }

    public static void upgradePlayerEyeLeggings(Player player) {
        if (player == null) return;
        upgradeInventory(player.getInventory());
        ItemStack[] armor = player.getInventory().getArmorContents();
        boolean armorChanged = false;
        for (int i = 0; i < armor.length; i++) {
            if (upgradeEyeArmor(armor[i])) armorChanged = true;
        }
        if (armorChanged) player.getInventory().setArmorContents(armor);
        upgradeInventory(player.getEnderChest());
    }

    public static void upgradeInventory(Inventory inv) {
        if (inv == null) return;
        ItemStack[] contents = inv.getContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            if (upgradeEyeArmor(contents[i])) changed = true;
        }
        if (changed) inv.setContents(contents);
    }

    private static boolean hasProtectionLoreV(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || meta.lore() == null) return false;
        for (Component line : meta.lore()) {
            String t = plain(line).toLowerCase(java.util.Locale.ROOT);
            if (isProtectionLore(t) && (t.contains(" v") || t.endsWith("v") || t.contains(" 5"))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isProtectionLore(String t) {
        if (isBlastProtLore(t)) return false;
        return t.contains("proteção") || t.contains("protecao") || t.contains("protection");
    }

    private static List<Component> upsertProtectionLore(List<Component> lore) {
        List<Component> out = new ArrayList<>(lore);
        Component line = enchLine(Enchantment.PROTECTION, 5);
        int found = -1;
        for (int i = 0; i < out.size(); i++) {
            if (isProtectionLore(plain(out.get(i)).toLowerCase(java.util.Locale.ROOT))) {
                found = i;
                break;
            }
        }
        if (found >= 0) {
            out.set(found, line);
            return out;
        }
        out.add(0, line);
        return out;
    }

    private static boolean hasEyeP5Toughness(ItemMeta meta) {
        if (meta == null) return false;
        var mods = meta.getAttributeModifiers(Attribute.ARMOR_TOUGHNESS);
        if (mods == null || mods.isEmpty()) return false;
        for (var m : mods) {
            NamespacedKey k = m.getKey();
            if (k != null && "eye_p5_toughness".equals(k.getKey())) return true;
        }
        return false;
    }

    private static void stripEyeP5Toughness(ItemMeta meta) {
        if (meta == null) return;
        var mods = meta.getAttributeModifiers(Attribute.ARMOR_TOUGHNESS);
        if (mods == null || mods.isEmpty()) return;
        for (var m : new ArrayList<>(mods)) {
            NamespacedKey k = m.getKey();
            if (k != null && "eye_p5_toughness".equals(k.getKey())) {
                meta.removeAttributeModifier(Attribute.ARMOR_TOUGHNESS, m);
            }
        }
    }

    private static boolean hasBlastProtLoreV(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || meta.lore() == null) return false;
        for (Component line : meta.lore()) {
            String t = plain(line).toLowerCase(java.util.Locale.ROOT);
            if (isBlastProtLore(t) && (t.contains(" v") || t.endsWith("v") || t.contains(" 5"))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBlastProtLore(String t) {
        return t.contains("proteção contra explosões")
                || t.contains("protecao contra explosoes")
                || t.contains("blast protection");
    }

    private static List<Component> upsertBlastProtLore(List<Component> lore) {
        List<Component> out = new ArrayList<>(lore);
        Component line = enchLine(Enchantment.BLAST_PROTECTION, 5);
        int found = -1;
        for (int i = 0; i < out.size(); i++) {
            if (isBlastProtLore(plain(out.get(i)).toLowerCase(java.util.Locale.ROOT))) {
                found = i;
                break;
            }
        }
        if (found >= 0) {
            out.set(found, line);
            return out;
        }
        int insert = 0;
        for (int i = 0; i < out.size(); i++) {
            String t = plain(out.get(i)).toLowerCase(java.util.Locale.ROOT);
            if ((t.startsWith("proteção") || t.startsWith("protecao")) && !t.contains("explos")) {
                insert = i + 1;
                break;
            }
        }
        out.add(insert, line);
        return out;
    }

    /** Faz um item (mesmo de papel) minerar como/melhor que netherite e dropar minérios. */
    private static void pickaxeTool(ItemMeta meta) {
        ToolComponent tool = meta.getTool();
        tool.setDefaultMiningSpeed(12.0f);
        tool.setDamagePerBlock(1);
        Tag<Material> mineable = Bukkit.getTag(Tag.REGISTRY_BLOCKS,
                NamespacedKey.minecraft("mineable/pickaxe"), Material.class);
        if (mineable != null) {
            tool.addRule(mineable, 12.0f, true);
        }
        meta.setTool(tool);
    }

    /**
     * Monta os itens padrão da Caixa Especial (netherite).
     * Retorna lista de 10 posições (MAX_ITENS), com itens nos índices 0-6 (em linha).
     */
    public static List<ItemStack> buildEspecialItems() {
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(Crate.MAX_ITENS, null));

        items.set(0, buildArmor(Material.NETHERITE_HELMET, "<#b06dff>Capacete especial",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.FLOW, TrimMaterial.AMETHYST));

        items.set(1, buildArmor(Material.NETHERITE_CHESTPLATE, "<#b06dff>Peitoral especial",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.SNOUT, TrimMaterial.AMETHYST));

        items.set(2, buildArmor(Material.NETHERITE_LEGGINGS, "<#b06dff>Calça especial",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.SILENCE, TrimMaterial.AMETHYST));

        items.set(3, buildArmor(Material.NETHERITE_BOOTS, "<#b06dff>Bota especial",
                Map.of(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3),
                TrimPattern.WAYFINDER, TrimMaterial.AMETHYST));

        items.set(4, buildWeapon(Material.NETHERITE_SWORD, "<#b06dff>Espada especial",
                Map.of(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));

        items.set(5, buildWeapon(Material.NETHERITE_AXE, "<#b06dff>Machado especial",
                Map.of(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));

        items.set(6, buildWeapon(Material.NETHERITE_PICKAXE, "<#b06dff>Picareta especial",
                Map.of(Enchantment.EFFICIENCY, 4, Enchantment.UNBREAKING, 4, Enchantment.FORTUNE, 2)));

        return items;
    }

    private static ItemStack buildArmor(Material mat, String displayName,
                                        Map<Enchantment, Integer> enchants,
                                        TrimPattern trimPattern, TrimMaterial trimMaterial) {
        ItemStack item = new ItemStack(mat);
        ArmorMeta meta = (ArmorMeta) item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(mm.deserialize("<!italic>" + displayName));
        enchants.forEach((ench, level) -> meta.addEnchant(ench, level, true));
        meta.setTrim(new ArmorTrim(trimMaterial, trimPattern));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildWeapon(Material mat, String displayName,
                                         Map<Enchantment, Integer> enchants) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        meta.displayName(mm.deserialize("<!italic>" + displayName));
        enchants.forEach((ench, level) -> meta.addEnchant(ench, level, true));
        item.setItemMeta(meta);
        return item;
    }
}
