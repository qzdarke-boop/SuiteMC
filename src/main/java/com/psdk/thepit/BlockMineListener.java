package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.pitems.PSDKItems;
import com.psdk.vip.VipBonus;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

import java.util.EnumMap;
import java.util.Map;

public class BlockMineListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    public record MineableBlock(double coins, String colorHex, Sound sound) {}

    public static final Map<Material, MineableBlock> MINEABLE = new EnumMap<>(Material.class);
    static {
        MINEABLE.put(Material.DIAMOND_ORE,           new MineableBlock(40,  "<#55ffff>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_DIAMOND_ORE, new MineableBlock(40,  "<#55ffff>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.GOLD_ORE,              new MineableBlock(25,  "<#efa600>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_GOLD_ORE,    new MineableBlock(25,  "<#efa600>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.IRON_ORE,              new MineableBlock(15,  "<#a4a4a4>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_IRON_ORE,    new MineableBlock(15,  "<#a4a4a4>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.EMERALD_ORE,           new MineableBlock(60,  "<#10fc46>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_EMERALD_ORE, new MineableBlock(60,  "<#10fc46>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.LAPIS_ORE,             new MineableBlock(12,  "<#5555ff>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_LAPIS_ORE,   new MineableBlock(12,  "<#5555ff>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.COAL_ORE,              new MineableBlock(8,   "<#404040>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_COAL_ORE,    new MineableBlock(8,   "<#404040>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.NETHER_QUARTZ_ORE,     new MineableBlock(20,  "<#ffffff>", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.ANCIENT_DEBRIS,        new MineableBlock(100, "<#ff55ff>", Sound.BLOCK_ANVIL_LAND));
    }

    public static boolean isRedstoneOre(Material type) {
        return type == Material.REDSTONE_ORE || type == Material.DEEPSLATE_REDSTONE_ORE;
    }

    private final PSDK plugin;

    public BlockMineListener(PSDK plugin) {
        this.plugin = plugin;
    }

    /**
     * Redstone nunca quebra em Survival: nem na arena, nem com flag ORE_BREAK.
     * LOWEST cancela cedo; HIGHEST segura se outro plugin reabrir o evento.
     * Criativo continua podendo remover o bloco pra edição do mapa.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void denyRedstoneBreakEarly(BlockBreakEvent event) {
        denyRedstoneBreak(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void denyRedstoneBreakLate(BlockBreakEvent event) {
        denyRedstoneBreak(event);
    }

    private static void denyRedstoneBreak(BlockBreakEvent event) {
        if (!isRedstoneOre(event.getBlock().getType())) return;
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) return;
        event.setCancelled(true);
        event.setDropItems(false);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void denyRedstoneExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> isRedstoneOre(b.getType()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void denyRedstoneBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> isRedstoneOre(b.getType()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Material blockType = event.getBlock().getType();

        MineableBlock blockData = MINEABLE.get(blockType);
        if (blockData == null) return;

        // Picareta Infernal gerencia seus próprios coins com bônus 1.3x
        if ("Picareta_Infernal".equals(PSDKItems.getItemTypeId(
                player.getInventory().getItemInMainHand()))) return;

        event.setDropItems(false);

        double money = blockData.coins();

        // Bônus ADITIVO da ferramenta (Picareta Eye / Picareta do Kit Suite 30D): +2x que
        // SOMA ao multiplicador de rank. Ex.: rank Suite 2.75x + picareta 2.0 = 4.75x.
        double pickaxeBonus = PSDKItems.getMiningBonus(player.getInventory().getItemInMainHand());

        // Bônus de Fortuna: +30% (0.3x) por nível de Fortuna
        double fortuneBonus = 0;
        org.bukkit.inventory.ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand != null && hand.hasItemMeta()) {
            try { 
                org.bukkit.enchantments.Enchantment fortune = org.bukkit.enchantments.Enchantment.FORTUNE;
                if (hand.containsEnchantment(fortune)) {
                    fortuneBonus = hand.getEnchantmentLevel(fortune) * 0.3;
                }
            } catch (NoSuchFieldError e) {
                // Fallback for older versions if needed (not needed on 1.21, but just in case)
                try {
                    org.bukkit.enchantments.Enchantment fortuneOld = (org.bukkit.enchantments.Enchantment) org.bukkit.enchantments.Enchantment.class.getField("LOOT_BONUS_BLOCKS").get(null);
                    if (hand.containsEnchantment(fortuneOld)) {
                        fortuneBonus = hand.getEnchantmentLevel(fortuneOld) * 0.3;
                    }
                } catch (Exception ignored) {}
            }
        }

        // Admin Abuse x (VIP + bônus da picareta + fortuna) multiplicam o valor base
        money *= plugin.getAdminAbuseManager().getMiningMultiplier();
        money *= (VipBonus.getMiningMultiplier(player) + pickaxeBonus + fortuneBonus);
        money = Math.round(money);   // valor inteiro: o que entra na conta é o mesmo que aparece
        plugin.getEconomyManager().addCoins(player.getUniqueId(), player.getName(), money);

        // Mostra o valor REALMENTE ganho (com bônus de tag/evento), na cor do minério.
        player.sendMessage(mm.deserialize(
                blockData.colorHex() + "<bold>+</bold>" + (long) money + " coins"));
        player.playSound(event.getBlock().getLocation(), blockData.sound(), 1f, 1f);
    }
}
