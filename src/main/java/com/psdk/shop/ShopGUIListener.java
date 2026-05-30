package com.psdk.shop;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ShopGUIListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private enum Screen { MAIN, ARMOR_MAT, CATEGORY, QUANTITY }
    private record ShopState(Screen screen, String category, int index, int page) {}

    private final PSDK plugin;
    private final Map<UUID, ShopState> states = new HashMap<>();
    private final java.util.Set<UUID> transitioning = new java.util.HashSet<>();

    public ShopGUIListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopGUI)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        int slot = event.getSlot();
        ShopState state = states.getOrDefault(player.getUniqueId(), new ShopState(Screen.MAIN, null, -1, 0));
        ShopManager sm = plugin.getShopManager();

        switch (state.screen) {
            case MAIN -> {
                if (slot == 31) { player.closeInventory(); return; }
                if (slot == 11) {
                    states.put(player.getUniqueId(), new ShopState(Screen.ARMOR_MAT, "armaduras", -1, 0));
                    transitioning.add(player.getUniqueId());
                    player.openInventory(ShopGUI.buildArmorMat(sm));
                    transitioning.remove(player.getUniqueId());
                    return;
                }
                String cat = getCategoryForSlot(slot);
                if (cat != null) {
                    states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, cat, -1, 0));
                    transitioning.add(player.getUniqueId());
                    player.openInventory(ShopGUI.buildCategory(sm, cat, 0));
                    transitioning.remove(player.getUniqueId());
                }
            }
            case ARMOR_MAT -> {
                if (slot == 31) {
                    states.put(player.getUniqueId(), new ShopState(Screen.MAIN, null, -1, 0));
                    transitioning.add(player.getUniqueId());
                    player.openInventory(ShopGUI.buildMain(sm));
                    transitioning.remove(player.getUniqueId());
                    return;
                }
                String armorCat = switch (slot) {
                    case 11 -> "armaduras_diamante";
                    case 15 -> "armaduras_netherite";
                    default -> null;
                };
                if (armorCat != null) {
                    states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, armorCat, -1, 0));
                    transitioning.add(player.getUniqueId());
                    player.openInventory(ShopGUI.buildArmorCategory(sm, armorCat));
                    transitioning.remove(player.getUniqueId());
                }
            }
            case CATEGORY -> {
                if (slot == 49) {
                    if (state.category != null && state.category.startsWith("armaduras_")) {
                        states.put(player.getUniqueId(), new ShopState(Screen.ARMOR_MAT, "armaduras", -1, 0));
                        transitioning.add(player.getUniqueId());
                        player.openInventory(ShopGUI.buildArmorMat(sm));
                        transitioning.remove(player.getUniqueId());
                    } else {
                        states.put(player.getUniqueId(), new ShopState(Screen.MAIN, null, -1, 0));
                        transitioning.add(player.getUniqueId());
                        player.openInventory(ShopGUI.buildMain(sm));
                        transitioning.remove(player.getUniqueId());
                    }
                    return;
                }

                boolean isArmor = state.category != null && state.category.startsWith("armaduras_");
                if (isArmor) {
                    int itemIndex = getArmorItemIndexForSlot(slot);
                    int totalItems = sm.getItems(state.category).size();
                    if (itemIndex >= 0 && itemIndex < totalItems) {
                        ShopManager.ShopEntry entry = sm.getEntry(state.category, itemIndex);
                        if (entry != null) {
                            states.put(player.getUniqueId(), new ShopState(Screen.QUANTITY, state.category, itemIndex, 0));
                            transitioning.add(player.getUniqueId());
                            player.openInventory(ShopGUI.buildQuantity(sm, state.category, itemIndex, player));
                            transitioning.remove(player.getUniqueId());
                        }
                    }
                    return;
                }

                if (slot == 48 && state.page > 0) {
                    int newPage = state.page - 1;
                    states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, state.category, -1, newPage));
                    transitioning.add(player.getUniqueId());
                    player.openInventory(ShopGUI.buildCategory(sm, state.category, newPage));
                    transitioning.remove(player.getUniqueId());
                    return;
                }
                if (slot == 50) {
                    int totalItems = sm.getItems(state.category).size();
                    int maxPage = (totalItems - 1) / 28;
                    if (state.page < maxPage) {
                        int newPage = state.page + 1;
                        states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, state.category, -1, newPage));
                        transitioning.add(player.getUniqueId());
                        player.openInventory(ShopGUI.buildCategory(sm, state.category, newPage));
                        transitioning.remove(player.getUniqueId());
                    }
                    return;
                }

                int itemIndex = getItemIndexForSlot(slot, state.page);
                int totalItems = sm.getItems(state.category).size();
                if (itemIndex >= 0 && itemIndex < totalItems) {
                    ShopManager.ShopEntry entry = sm.getEntry(state.category, itemIndex);
                    if (entry != null) {
                        states.put(player.getUniqueId(), new ShopState(Screen.QUANTITY, state.category, itemIndex, state.page));
                        transitioning.add(player.getUniqueId());
                        player.openInventory(ShopGUI.buildQuantity(sm, state.category, itemIndex, player));
                        transitioning.remove(player.getUniqueId());
                    }
                }
            }
            case QUANTITY -> {
                if (slot == 27) {
                    boolean isArmor = state.category != null && state.category.startsWith("armaduras_");
                    transitioning.add(player.getUniqueId());
                    if (isArmor) {
                        states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, state.category, -1, 0));
                        player.openInventory(ShopGUI.buildArmorCategory(sm, state.category));
                    } else {
                        states.put(player.getUniqueId(), new ShopState(Screen.CATEGORY, state.category, -1, state.page));
                        player.openInventory(ShopGUI.buildCategory(sm, state.category, state.page));
                    }
                    transitioning.remove(player.getUniqueId());
                    return;
                }
                int qty = switch (slot) {
                    case 12 -> 1;
                    case 13 -> 5;
                    case 14 -> 10;
                    case 15 -> 32;
                    default -> 0;
                };
                if (qty > 0) buy(player, state.category, state.index, qty);
            }
        }
    }

    private void buy(Player player, String category, int index, int qty) {
        ShopManager.ShopEntry entry = plugin.getShopManager().getEntry(category, index);
        if (entry == null) return;

        double total = qty * entry.price();
        if (!plugin.getEconomyManager().removeCoins(player.getUniqueId(), total)) {
            player.sendMessage(mm.deserialize("<#e22c27>Você não tem coins suficientes!"));
            return;
        }

        ItemStack item = new ItemStack(entry.material(), qty);
        if (!entry.enchantments().isEmpty()) {
            var meta = item.getItemMeta();
            if (meta != null) {
                for (Map.Entry<Enchantment, Integer> ench : entry.enchantments().entrySet()) {
                    meta.addEnchant(ench.getKey(), ench.getValue(), true);
                }
                item.setItemMeta(meta);
            }
        }

        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        for (ItemStack drop : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }

        player.sendMessage(mm.deserialize("<#10fc46>Compra realizada!"));

        ShopState state = states.get(player.getUniqueId());
        if (state != null) {
            transitioning.add(player.getUniqueId());
            player.openInventory(ShopGUI.buildQuantity(plugin.getShopManager(), category, index, player));
            transitioning.remove(player.getUniqueId());
        }
    }

    private String getCategoryForSlot(int slot) {
        return switch (slot) {
            case 10 -> "armas";
            case 11 -> "armaduras";
            case 12 -> "blocos";
            case 13 -> "pocoes";
            case 14 -> "comida";
            case 15 -> "utilitarios";
            case 16 -> "misto";
            default -> null;
        };
    }

    // Maps fixed armor layout slots → list index (piece × 4 + level)
    private int getArmorItemIndexForSlot(int slot) {
        return switch (slot) {
            case 10 -> 0;  case 11 -> 1;  case 12 -> 2;  case 13 -> 3;   // helmets
            case 19 -> 4;  case 20 -> 5;  case 21 -> 6;  case 22 -> 7;   // chestplates
            case 28 -> 8;  case 29 -> 9;  case 30 -> 10; case 31 -> 11;  // leggings
            case 37 -> 12; case 38 -> 13; case 39 -> 14; case 40 -> 15;  // boots
            default -> -1;
        };
    }

    private int getItemIndexForSlot(int slot, int page) {
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34,
                       37, 38, 39, 40, 41, 42, 43};
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) return (page * 28) + i;
        }
        return -1;
    }

    public void trackOpen(UUID uuid) {
        states.put(uuid, new ShopState(Screen.MAIN, null, -1, 0));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof ShopGUI) {
            UUID uuid = event.getPlayer().getUniqueId();
            if (!transitioning.contains(uuid)) {
                states.remove(uuid);
            }
        }
    }
}
