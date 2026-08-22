package com.psdk.util;

import com.psdk.PSDK;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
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
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PortableShulkerListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static final String SHULKER_MSG = "<#FF0000>Você não pode colocar shulkers dentro de shulkers.";
    private static final String SLOT_MSG = "<#FF0000>Feche a shulker antes de usar esse slot.";

    // Enquanto o menu está aberto, o shulker vive SÓ na memória. O slot original
    // fica ocupado por um placeholder travado — sem isso, a tecla 1–9 da hotbar
    // joga um item no buraco e, com o inventário cheio, a shulker não volta.
    private static final Map<UUID, PortableShulkerHolder> OPEN = new ConcurrentHashMap<>();

    private static NamespacedKey placeholderKey() {
        return new NamespacedKey(PSDK.getInstance(), "open_shulker_slot");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() == null) return;

        ItemStack item = event.getItem();
        if (!isShulker(item)) return;

        Player player = event.getPlayer();
        event.setCancelled(true);

        if (OPEN.containsKey(player.getUniqueId())) return;

        ItemStack opened = item.clone();
        opened.setAmount(1);

        int originalSlot = event.getHand() == EquipmentSlot.OFF_HAND
                ? 40
                : player.getInventory().getHeldItemSlot();

        removeOneFromHand(player, event.getHand(), item);

        PortableShulkerHolder holder = new PortableShulkerHolder(player.getUniqueId(), opened, originalSlot);
        Inventory inventory = Bukkit.createInventory(holder, 27, title(opened));
        holder.inventory = inventory;
        loadContents(opened, inventory);

        ItemStack after = getSlot(player, originalSlot);
        if (after == null || after.getType().isAir()) {
            setSlot(player, originalSlot, createPlaceholder());
            holder.reserved = true;
        }

        OPEN.put(player.getUniqueId(), holder);
        player.openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof PortableShulkerHolder holder)) return;
        if (!holder.owner.equals(player.getUniqueId())) return;

        if (involvesReservedSlot(event, holder)) {
            event.setCancelled(true);
            player.sendActionBar(MM.deserialize(SLOT_MSG));
            return;
        }
        if (wouldInsertShulker(event, player)) {
            event.setCancelled(true);
            player.sendMessage(MM.deserialize(SHULKER_MSG));
        }
    }

    /**
     * A tecla 1–9 (e qualquer clique no slot da shulker aberta) não pode mexer no
     * placeholder — era assim que o item de dentro ia pro slot e a shulker sumia.
     */
    private static boolean involvesReservedSlot(InventoryClickEvent event, PortableShulkerHolder holder) {
        if (!holder.reserved) return false;
        int reserved = holder.originalSlot;
        Player player = (Player) event.getWhoClicked();

        if (event.getClickedInventory() != null
                && event.getClickedInventory().equals(player.getInventory())
                && event.getSlot() == reserved) {
            return true;
        }
        if (event.getClick() == ClickType.NUMBER_KEY
                && reserved >= 0 && reserved <= 8
                && event.getHotbarButton() == reserved) {
            return true;
        }
        if (event.getClick() == ClickType.SWAP_OFFHAND && reserved == 40) {
            return true;
        }
        return false;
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
                ItemStack hotbar = player.getInventory().getItem(event.getHotbarButton());
                return isShulker(hotbar) || isPlaceholder(hotbar);
            }
            case SWAP_OFFHAND -> {
                if (!clickedTop) return false;
                ItemStack off = player.getInventory().getItemInOffHand();
                return isShulker(off) || isPlaceholder(off);
            }
            case DOUBLE_CLICK -> {
                return isShulker(event.getCursor()) || isPlaceholder(event.getCursor());
            }
            default -> {
                if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                    return !clickedTop && (isShulker(event.getCurrentItem()) || isPlaceholder(event.getCurrentItem()));
                }
                return clickedTop && (isShulker(event.getCursor()) || isPlaceholder(event.getCursor()));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof PortableShulkerHolder holder)) return;

        if (holder.reserved) {
            Integer rawReserved = rawSlotForPlayerSlot(event.getView().getTopInventory().getSize(), holder.originalSlot);
            if (rawReserved != null && event.getRawSlots().contains(rawReserved)) {
                event.setCancelled(true);
                player.sendActionBar(MM.deserialize(SLOT_MSG));
                return;
            }
        }

        if (!isShulker(event.getOldCursor()) && !isPlaceholder(event.getOldCursor())) return;
        int topSize = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw >= 0 && raw < topSize) {
                event.setCancelled(true);
                player.sendMessage(MM.deserialize(SHULKER_MSG));
                return;
            }
        }
    }

    /** Inventário tipo baú (27): raw 27–53 = slots 9–35, raw 54–62 = hotbar 0–8. */
    private static Integer rawSlotForPlayerSlot(int topSize, int playerSlot) {
        if (playerSlot >= 0 && playerSlot <= 8) return topSize + 27 + playerSlot;
        if (playerSlot >= 9 && playerSlot <= 35) return topSize + (playerSlot - 9);
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!isPlaceholder(event.getItemDrop().getItemStack())) return;
        event.setCancelled(true);
        event.getPlayer().sendActionBar(MM.deserialize(SLOT_MSG));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        PortableShulkerHolder holder = OPEN.get(event.getPlayer().getUniqueId());
        if (holder == null || !holder.reserved) return;
        if (holder.originalSlot == 40
                || holder.originalSlot == event.getPlayer().getInventory().getHeldItemSlot()) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(MM.deserialize(SLOT_MSG));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PortableShulkerHolder holder)) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        returnShulker(player, holder, event.getInventory());
    }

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
        clearPlaceholder(player, holder);

        ItemStack updated = holder.item.clone();
        saveContents(updated, holder.inventory);

        if (event.getKeepInventory()) {
            restoreToSlot(player, holder, updated);
        } else {
            event.getDrops().add(updated);
        }
    }

    /**
     * Devolve o shulker (conteúdo atualizado) ao slot original. Idempotente: o flag
     * {@code closed} garante devolução ÚNICA mesmo se dois caminhos (ex.: close + quit)
     * dispararem no mesmo tick.
     */
    private static void returnShulker(Player player, PortableShulkerHolder holder, Inventory inv) {
        if (holder.closed) return;
        holder.closed = true;
        OPEN.remove(holder.owner, holder);
        ItemStack updated = holder.item.clone();
        saveContents(updated, inv);
        restoreToSlot(player, holder, updated);
    }

    private static void restoreToSlot(Player player, PortableShulkerHolder holder, ItemStack updated) {
        if (holder.reserved) {
            ItemStack inSlot = getSlot(player, holder.originalSlot);
            if (inSlot == null || inSlot.getType().isAir() || isPlaceholder(inSlot)) {
                setSlot(player, holder.originalSlot, updated);
                removeAllPlaceholders(player);
                return;
            }
        }
        removeAllPlaceholders(player);
        giveOrDrop(player, updated);
    }

    private static void clearPlaceholder(Player player, PortableShulkerHolder holder) {
        if (!holder.reserved) return;
        ItemStack inSlot = getSlot(player, holder.originalSlot);
        if (isPlaceholder(inSlot)) setSlot(player, holder.originalSlot, null);
        removeAllPlaceholders(player);
    }

    private static void removeAllPlaceholders(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isPlaceholder(inv.getItem(i))) inv.setItem(i, null);
        }
        if (isPlaceholder(inv.getItemInOffHand())) inv.setItemInOffHand(null);
    }

    private static ItemStack getSlot(Player player, int slot) {
        if (slot == 40) return player.getInventory().getItemInOffHand();
        return player.getInventory().getItem(slot);
    }

    private static void setSlot(Player player, int slot, ItemStack item) {
        if (slot == 40) player.getInventory().setItemInOffHand(item);
        else player.getInventory().setItem(slot, item);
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
                OPEN.remove(e.getKey(), e.getValue());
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

    private static ItemStack createPlaceholder() {
        ItemStack stack = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(MM.deserialize("<!italic><#9b59b6>Shulker aberta"));
            meta.lore(List.of(MM.deserialize("<!italic><#a4a4a4>Feche o menu para recuperá-la.")));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(placeholderKey(), PersistentDataType.BOOLEAN, true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static boolean isPlaceholder(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(placeholderKey(), PersistentDataType.BOOLEAN);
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
        private final int originalSlot;
        private boolean reserved;
        private Inventory inventory;
        private boolean closed;

        private PortableShulkerHolder(UUID owner, ItemStack item, int originalSlot) {
            this.owner = owner;
            this.item = item;
            this.originalSlot = originalSlot;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
