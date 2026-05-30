package com.psdk.pitems;

import com.psdk.PSDK;
import com.psdk.pitems.PSDKItems;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public class PSDKItemListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final BlockFace[] FACES = {
            BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };
    private static final int VEIN_MAX = 64;

    private final PSDK plugin;

    public PSDKItemListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        EquipmentSlot slot = findTotemSlot(player);
        if (slot == null) return;

        ItemStack totem = player.getInventory().getItem(slot);
        if (totem == null) return;

        String typeId = PSDKItems.getItemTypeId(totem);
        if (!"Totem_INFERNAL".equals(typeId)) return;

        if (PSDKItems.isExpired(totem)) return;

        event.setCancelled(false);

        int uses = PSDKItems.getTotemUses(totem);
        uses--;

        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, 1, 0));

        if (uses > 0) {
            PSDKItems.setTotemUses(totem, uses);
            player.getInventory().setItem(slot, totem);
        } else {
            player.getInventory().setItem(slot, null);
        }

        player.sendMessage(mm.deserialize("<#e22c27>Você usou seu totem infernal! <#e22c27>Usos restantes: <#10fc46>" + Math.max(uses, 0)));
    }

    private EquipmentSlot findTotemSlot(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (isCustomTotem(mainHand)) return EquipmentSlot.HAND;

        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (isCustomTotem(offHand)) return EquipmentSlot.OFF_HAND;

        return null;
    }

    private boolean isCustomTotem(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        return "Totem_INFERNAL".equals(PSDKItems.getItemTypeId(item));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();

        String typeId = PSDKItems.getItemTypeId(tool);
        if (!"Picareta_Lendaria".equals(typeId)) return;

        Block broken = event.getBlock();
        if (!isOre(broken.getType())) return;

        if (PSDKItems.isExpired(tool)) {
            event.setCancelled(true);
            player.getInventory().setItemInMainHand(null);
            player.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Sua <gradient:#55ffff:#00AAAA>Picareta Lendaria</gradient> <#e22c27>expirou!"));
            return;
        }

        Material oreMaterial = broken.getType();
        Set<Block> vein = findVein(broken, oreMaterial);

        event.setCancelled(true);

        for (Block b : vein) {
            b.breakNaturally(tool);
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_STONE_BREAK, 0.5f, 1.0f);
        }
    }

    private Set<Block> findVein(Block start, Material material) {
        Set<Block> visited = new HashSet<>();
        Queue<Block> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && visited.size() < VEIN_MAX) {
            Block current = queue.poll();
            for (BlockFace face : FACES) {
                Block neighbor = current.getRelative(face);
                if (neighbor.getType() == material && visited.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }
        return visited;
    }

    private boolean isOre(Material material) {
        return material.name().contains("ORE");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        String typeId = PSDKItems.getItemTypeId(item);
        if (!"Netherite_Golden_Apple".equals(typeId)) return;

        if (PSDKItems.isExpired(item)) {
            event.setCancelled(true);
            int slot = player.getInventory().first(item);
            if (slot >= 0) player.getInventory().setItem(slot, null);
            player.sendMessage(mm.deserialize("<#a4a4a4>[<#fcc850>Items<#a4a4a4>] <#e22c27>Sua <gradient:#FFD700:#FF8C00>Mega Apple</gradient> <#e22c27>expirou!"));
            return;
        }

        event.setCancelled(true);

        int slot = player.getInventory().first(item);
        if (slot >= 0) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != null) {
                if (stack.getAmount() > 1) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    player.getInventory().setItem(slot, null);
                }
            }
        }

        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 4800, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 600, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 12000, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 12000, 0));

        player.sendMessage(mm.deserialize("<#FFD700>Maçã de netherite consumida! Boa sorte!"));
    }
}
