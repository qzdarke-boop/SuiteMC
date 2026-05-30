package com.psdk.thepit;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumMap;
import java.util.Map;

public class BlockMineListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    public record MineableBlock(double coins, String subtitle, Sound sound) {}

    static final Map<Material, MineableBlock> MINEABLE = new EnumMap<>(Material.class);
    static {
        MINEABLE.put(Material.DIAMOND_ORE,           new MineableBlock(30,  "<#55ffff><bold>+</bold>30 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_DIAMOND_ORE, new MineableBlock(35,  "<#55ffff><bold>+</bold>35 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.GOLD_ORE,              new MineableBlock(20,  "<#efa600><bold>+</bold>20 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_GOLD_ORE,    new MineableBlock(22,  "<#efa600><bold>+</bold>22 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.IRON_ORE,              new MineableBlock(10,  "<#a4a4a4><bold>+</bold>10 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_IRON_ORE,    new MineableBlock(12,  "<#a4a4a4><bold>+</bold>12 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.EMERALD_ORE,           new MineableBlock(50,  "<#10fc46><bold>+</bold>50 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_EMERALD_ORE, new MineableBlock(55,  "<#10fc46><bold>+</bold>55 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.LAPIS_ORE,             new MineableBlock(8,   "<#5555ff><bold>+</bold>8 coins",  Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_LAPIS_ORE,   new MineableBlock(10,  "<#5555ff><bold>+</bold>10 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.COAL_ORE,              new MineableBlock(3,   "<#404040><bold>+</bold>3 coins",  Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_COAL_ORE,    new MineableBlock(5,   "<#404040><bold>+</bold>5 coins",  Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.REDSTONE_ORE,          new MineableBlock(6,   "<#ff0000><bold>+</bold>6 coins",  Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.DEEPSLATE_REDSTONE_ORE,new MineableBlock(8,   "<#ff0000><bold>+</bold>8 coins",  Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.NETHER_QUARTZ_ORE,     new MineableBlock(15,  "<#ffffff><bold>+</bold>15 coins", Sound.BLOCK_AMETHYST_BLOCK_BREAK));
        MINEABLE.put(Material.ANCIENT_DEBRIS,        new MineableBlock(100, "<#ff55ff><bold>+</bold>100 coins", Sound.BLOCK_ANVIL_LAND));
    }

    private final PSDK plugin;

    public BlockMineListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Material blockType = event.getBlock().getType();

        MineableBlock blockData = MINEABLE.get(blockType);
        if (blockData == null) return;

        event.setDropItems(false);

        double money = blockData.coins();

        ItemStack tool = player.getInventory().getItemInMainHand();
        int fortuneLevel = tool.getEnchantmentLevel(Enchantment.FORTUNE);
        money += switch (fortuneLevel) {
            case 1 -> 5;
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 35;
            case 5 -> 50;
            default -> 0;
        };

        plugin.getEconomyManager().addCoins(player.getUniqueId(), player.getName(), money);

        if (!blockData.subtitle().isEmpty()) {
            player.sendMessage(mm.deserialize(blockData.subtitle()));
        }
        player.playSound(event.getBlock().getLocation(), blockData.sound(), 1f, 1f);
    }
}
