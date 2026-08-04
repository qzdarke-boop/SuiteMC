package com.psdk.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PortableShulkerListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static final String SHULKER_MSG = "<#FF0000>Você não pode colocar shulkers dentro de shulkers.";

    // Enquanto o menu está aberto, o shulker vive SÓ na memória (fora da mão). Este
    // registro liga cada jogador ao seu holder para: (1) devolver o item por QUALQUER
    // saída (close/quit/kick/morte/disable) e (2) impedir abrir dois ao mesmo tempo.
    private static final Map<UUID, PortableShulkerHolder> OPEN = new ConcurrentHashMap<>();

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() == null) return;

        ItemStack item = event.getItem();
        if (!isShulker(item)) return;

        Player player = event.getPlayer();
        event.setCancelled(true);

        // Trava de concorrência (padrão editLocks): um menu por jogador. Sem isso, spam
        // de clique no mesmo tick abriria vários holders e consumiria mais de um shulker
        // do stack antes do primeiro devolver.
        if (OPEN.containsKey(player.getUniqueId())) return;

        ItemStack opened = item.clone();
        opened.setAmount(1);
        removeOneFromHand(player, event.getHand(), item);

        PortableShulkerHolder holder = new PortableShulkerHolder(player.getUniqueId(), opened);
        Inventory inventory = Bukkit.createInventory(holder, 27, title(opened));
        holder.inventory = inventory;
        loadContents(opened, inventory);
        OPEN.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PortableShulkerHolder)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (wouldInsertShulker(event, player)) {
            event.setCancelled(true);
            player.sendMessage(MM.deserialize(SHULKER_MSG));
        }
    }

    /**
     * Detecta QUALQUER caminho que colocaria um shulker dentro do menu: colocar do
     * cursor, shift-click de baixo pra cima, tecla numérica (hotbar swap), F/SWAP_OFFHAND
     * e duplo-clique (collect-to-cursor). Bloqueia apenas inserções — retirar continua ok.
     */
    private static boolean wouldInsertShulker(InventoryClickEvent event, Player player) {
        int topSize = event.getView().getTopInventory().getSize();
        int raw = event.getRawSlot();
        boolean clickedTop = raw >= 0 && raw < topSize;

        switch (event.getClick()) {
            case NUMBER_KEY -> {
                if (!clickedTop) return false;
                return isShulker(player.getInventory().getItem(event.getHotbarButton()));
            }
            case SWAP_OFFHAND -> {
                if (!clickedTop) return false;
                return isShulker(player.getInventory().getItemInOffHand());
            }
            case DOUBLE_CLICK -> {
                return isShulker(event.getCursor());
            }
            default -> {
                if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                    return !clickedTop && isShulker(event.getCurrentItem());
                }
                return clickedTop && isShulker(event.getCursor());
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PortableShulkerHolder)) return;
        if (!isShulker(event.getOldCursor())) return;

        int topSize = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw >= 0 && raw < topSize) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    player.sendMessage(MM.deserialize(SHULKER_MSG));
                }
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableShulkerHolder holder)) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        returnShulker(player, holder, event.getInventory());
    }

    // Desconexão/queda: o InventoryClose pode não disparar. Devolvemos aqui também;
    // o flag closed torna a devolução idempotente se os dois caminhos rodarem.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        flush(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKick(PlayerKickEvent event) {
        flush(event.getPlayer());
    }

    private static void flush(Player player) {
        PortableShulkerHolder holder = OPEN.get(player.getUniqueId());
        if (holder != null) returnShulker(player, holder, holder.inventory);
    }

    /**
     * Morte com o menu aberto: o shulker está FORA do inventário, então não entra nos
     * drops nem em keepInventory sozinho — devolvê-lo depois (onClose/addItem) manteria
     * o item apesar da morte (dupe). Tratamos manualmente: dropa nos drops da morte, ou
     * devolve quando keepInventory está ligado. O flag closed neutraliza o onClose depois.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        PortableShulkerHolder holder = OPEN.get(player.getUniqueId());
        if (holder == null || holder.closed) return;
        holder.closed = true;
        OPEN.remove(holder.owner, holder);

        ItemStack updated = holder.item.clone();
        saveContents(updated, holder.inventory);

        if (event.getKeepInventory()) {
            giveOrDrop(player, updated);
        } else {
            event.getDrops().add(updated);
        }
    }

    /**
     * Devolve o shulker (conteúdo atualizado) ao jogador. Idempotente: o flag
     * {@code closed} garante devolução ÚNICA mesmo se dois caminhos (ex.: close + quit)
     * dispararem no mesmo tick.
     */
    private static void returnShulker(Player player, PortableShulkerHolder holder, Inventory inv) {
        if (holder.closed) return;
        holder.closed = true;
        OPEN.remove(holder.owner, holder);
        ItemStack updated = holder.item.clone();
        saveContents(updated, inv);
        giveOrDrop(player, updated);
    }

    /** addItem + drop do overflow numa só passada: nada é duplicado entre dar e dropar. */
    private static void giveOrDrop(Player player, ItemStack item) {
        var overflow = player.getInventory().addItem(item);
        overflow.values().forEach(o -> player.getWorld().dropItemNaturally(player.getLocation(), o));
    }

    /**
     * Flush de desligamento/reload: no shutdown os listeners são desregistrados ANTES de
     * os jogadores desconectarem, então o onClose não dispara e o shulker aberto sumiria.
     * Chamado no onDisable, devolve todos antes do save final.
     */
    public static void saveAllOpen() {
        for (Map.Entry<UUID, PortableShulkerHolder> e : new HashMap<>(OPEN).entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) {
                returnShulker(p, e.getValue(), e.getValue().inventory);
            } else {
                OPEN.remove(e.getKey(), e.getValue());   // sem jogador online: nada a devolver
            }
        }
    }

    private static void loadContents(ItemStack item, Inventory inventory) {
        if (!(item.getItemMeta() instanceof BlockStateMeta meta)) return;
        if (!(meta.getBlockState() instanceof ShulkerBox box)) return;
        inventory.setContents(box.getInventory().getContents());
    }

    private static void saveContents(ItemStack item, Inventory inventory) {
        if (!(item.getItemMeta() instanceof BlockStateMeta meta)) return;
        if (!(meta.getBlockState() instanceof ShulkerBox box)) return;
        box.getInventory().setContents(inventory.getContents());
        meta.setBlockState(box);
        item.setItemMeta(meta);
    }

    private static void removeOneFromHand(Player player, EquipmentSlot hand, ItemStack item) {
        ItemStack remaining = item.clone();
        remaining.setAmount(item.getAmount() - 1);
        if (remaining.getAmount() <= 0) remaining = null;

        if (hand == EquipmentSlot.OFF_HAND) {
            player.getInventory().setItemInOffHand(remaining);
        } else {
            player.getInventory().setItemInMainHand(remaining);
        }
    }

    private static Component title(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().displayName();
        }
        return MM.deserialize("<#a4a4a4>Shulker");
    }

    private static boolean isShulker(ItemStack item) {
        return item != null && item.getType() != Material.AIR && item.getType().name().endsWith("SHULKER_BOX");
    }

    private static final class PortableShulkerHolder implements InventoryHolder {
        private final UUID owner;
        private final ItemStack item;
        private Inventory inventory;
        private boolean closed;   // anti-dupe: devolução única mesmo com 2 caminhos no mesmo tick

        private PortableShulkerHolder(UUID owner, ItemStack item) {
            this.owner = owner;
            this.item = item;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
