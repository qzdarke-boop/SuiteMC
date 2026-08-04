package com.psdk.shop;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Factory central das Lanças (Spears) do /shop.
 *
 * A API de COMPILAÇÃO do projeto é a Paper 1.21.4, que NÃO conhece o material
 * Spear nem o encantamento Lunge — ambos chegaram no 1.21.11 (versão que o
 * servidor realmente roda). Por isso resolvemos os dois DINAMICAMENTE em runtime
 * ({@link Material#matchMaterial}/{@link Registry}) — no servidor eles existem.
 * Se por algum motivo não existirem, caímos em fallbacks seguros (TRIDENT / sem
 * Lunge) para NUNCA quebrar o menu da loja.
 *
 * Cada lança é definida UMA única vez aqui (material + encantamentos + nome +
 * preço). O {@link ShopManager} converte em {@link ShopManager.ShopEntry}, então
 * o ícone exibido e o item entregue nascem da MESMA definição — sem divergência.
 * A lore de menu (preço/instrução) é acrescentada só na exibição pelo ShopGUI.
 */
public final class SpearFactory {

    private SpearFactory() {}

    // Resolvidos no carregamento da classe (que ocorre no enable, já em 1.21.11).
    // Fallback do material: TRIDENT (ícone parecido) só para não quebrar o menu.
    private static final Material DIAMOND_SPEAR   = resolveMaterial("diamond_spear");
    private static final Material NETHERITE_SPEAR = resolveMaterial("netherite_spear");
    /** Encantamento exclusivo da lança; {@code null} se indisponível (aí não é aplicado). */
    private static final Enchantment LUNGE = resolveEnchant("lunge");

    private static Material resolveMaterial(String key) {
        Material m = Material.matchMaterial(key);
        return m != null ? m : Material.TRIDENT;
    }

    private static Enchantment resolveEnchant(String key) {
        try {
            return Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key));
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Material diamondSpearMaterial()   { return DIAMOND_SPEAR; }
    public static Material netheriteSpearMaterial() { return NETHERITE_SPEAR; }

    // ─────────────────────────────────────────────────────────────────────────
    //  Definição dos tiers
    //
    //  Progressão: da lança básica (barata) à premium (Lunge III + Afiação alta,
    //  entre os itens mais caros). Netherita é sempre mais forte/resistente e mais
    //  cara que a de diamante equivalente. Preços em BASE (antes do ×2 global do
    //  ShopManager) — batem com a economia das espadas/machados do /shop.
    //  Encantamentos compatíveis com a lança no 1.21.11: os de espada (menos Fio
    //  Cortante) + Lunge exclusivo. Aqui: Afiação, Aspecto Flamejante, Inquebrável,
    //  Consertar e Lunge.
    // ─────────────────────────────────────────────────────────────────────────

    private record Tier(double basePrice, Map<Enchantment, Integer> enchants) {}

    /** Monta o mapa de encantamentos preservando a ordem; ignora chaves nulas (ex.: Lunge ausente). */
    private static Map<Enchantment, Integer> ench(Object... kv) {
        Map<Enchantment, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            Enchantment e = (Enchantment) kv[i];
            if (e == null) continue;
            m.put(e, (Integer) kv[i + 1]);
        }
        return m;
    }

    private static List<Tier> diamondTiers() {
        List<Tier> t = new ArrayList<>();
        t.add(new Tier( 200, ench()));
        t.add(new Tier( 300, ench(Enchantment.UNBREAKING, 2)));
        t.add(new Tier( 400, ench(Enchantment.SHARPNESS, 1, Enchantment.UNBREAKING, 2)));
        t.add(new Tier( 500, ench(Enchantment.SHARPNESS, 2, Enchantment.UNBREAKING, 2)));
        t.add(new Tier( 700, ench(Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier( 900, ench(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));
        t.add(new Tier( 800, ench(Enchantment.SHARPNESS, 3, Enchantment.FIRE_ASPECT, 1, Enchantment.UNBREAKING, 2)));
        t.add(new Tier( 800, ench(LUNGE, 1, Enchantment.UNBREAKING, 2)));
        t.add(new Tier(1000, ench(LUNGE, 1, Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 2)));
        t.add(new Tier(1300, ench(LUNGE, 2, Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1500, ench(LUNGE, 2, Enchantment.SHARPNESS, 4, Enchantment.FIRE_ASPECT, 1, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1700, ench(LUNGE, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(2100, ench(LUNGE, 3, Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(2500, ench(LUNGE, 3, Enchantment.SHARPNESS, 5, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3, Enchantment.MENDING, 1)));
        return t;
    }

    private static List<Tier> netheriteTiers() {
        List<Tier> t = new ArrayList<>();
        t.add(new Tier( 350, ench()));
        t.add(new Tier( 500, ench(Enchantment.UNBREAKING, 3)));
        t.add(new Tier( 650, ench(Enchantment.SHARPNESS, 2, Enchantment.UNBREAKING, 3)));
        t.add(new Tier( 850, ench(Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1100, ench(Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1300, ench(Enchantment.SHARPNESS, 4, Enchantment.FIRE_ASPECT, 1, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1400, ench(LUNGE, 1, Enchantment.SHARPNESS, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(1800, ench(LUNGE, 2, Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(2100, ench(LUNGE, 2, Enchantment.SHARPNESS, 5, Enchantment.FIRE_ASPECT, 1, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(2300, ench(LUNGE, 3, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(2700, ench(LUNGE, 3, Enchantment.SHARPNESS, 4, Enchantment.UNBREAKING, 3)));
        t.add(new Tier(3250, ench(LUNGE, 3, Enchantment.SHARPNESS, 5, Enchantment.FIRE_ASPECT, 2, Enchantment.UNBREAKING, 3, Enchantment.MENDING, 1)));
        return t;
    }

    // Escala para o TOPO de cada lista bater exatamente no valor pedido (após o ×PRICE_MULTIPLIER
    // global): diamante premium (base 2500) → 5760 final; netherita premium (base 3250) → 6760 (+1000).
    private static final double DIAMOND_PRICE_SCALE   = 5760.0 / (2500.0 * ShopManager.PRICE_MULTIPLIER);
    private static final double NETHERITE_PRICE_SCALE = 6760.0 / (3250.0 * ShopManager.PRICE_MULTIPLIER);

    /** Ofertas das Lanças de Diamante (ordenadas da mais simples à premium). */
    public static List<ShopManager.ShopEntry> diamondEntries() {
        return toEntries(DIAMOND_SPEAR, diamondTiers(), DIAMOND_PRICE_SCALE);
    }

    /** Ofertas das Lanças de Netherita (ordenadas da mais simples à premium). */
    public static List<ShopManager.ShopEntry> netheriteEntries() {
        return toEntries(NETHERITE_SPEAR, netheriteTiers(), NETHERITE_PRICE_SCALE);
    }

    // Sem nome customizado: a lança mantém o NOME NORMAL do item (igual às espadas/machados
    // do /shop). As variações se distinguem pelos encantamentos e preço mostrados na lore.
    private static List<ShopManager.ShopEntry> toEntries(Material material, List<Tier> tiers, double scale) {
        List<ShopManager.ShopEntry> out = new ArrayList<>();
        for (Tier tier : tiers) {
            out.add(new ShopManager.ShopEntry(material, tier.basePrice() * scale, tier.enchants()));
        }
        return out;
    }
}
