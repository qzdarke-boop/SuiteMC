package com.psdk.bounty;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** GUI principal de recompensas por abate, sem Adventure direto. */
public class BountyGUI implements InventoryHolder {

    public static final String TITLE = "§7Recompensas por abate";

    static final int FIRST_HEAD_SLOT = 0;
    static final int LAST_HEAD_SLOT = 44;
    static final int PREV_SLOT = 45;
    static final int FILTER_SLOT = 48;
    static final int REFRESH_SLOT = 50;
    static final int NEXT_SLOT = 53;
    static final int PER_PAGE = 45;

    public enum SortMode {
        RECENT,
        VALUE_HIGH,
        VALUE_LOW;

        public SortMode next() {
            return switch (this) {
                case RECENT -> VALUE_HIGH;
                case VALUE_HIGH -> VALUE_LOW;
                case VALUE_LOW -> RECENT;
            };
        }
    }

    private final Inventory inventory;
    private final int page;
    private final int totalPages;
    private final SortMode sortMode;

    public BountyGUI(List<BountyManager.Bounty> source, int requestedPage) {
        this(source, requestedPage, SortMode.RECENT);
    }

    public BountyGUI(List<BountyManager.Bounty> source, int requestedPage, SortMode sortMode) {
        this.sortMode = sortMode == null ? SortMode.RECENT : sortMode;
        List<BountyManager.Bounty> sorted = sorted(source, this.sortMode);
        this.totalPages = Math.max(1, (int) Math.ceil(sorted.size() / (double) PER_PAGE));
        this.page = Math.max(0, Math.min(requestedPage, totalPages - 1));
        this.inventory = Bukkit.createInventory(this, 54, TITLE);
        build(sorted);
    }

    private static List<BountyManager.Bounty> sorted(List<BountyManager.Bounty> source, SortMode mode) {
        List<BountyManager.Bounty> sorted = new ArrayList<>(source == null ? List.of() : source);
        Comparator<BountyManager.Bounty> byName = Comparator.comparing(
                b -> b.name() == null ? "" : b.name(), String.CASE_INSENSITIVE_ORDER);

        Comparator<BountyManager.Bounty> comparator = switch (mode) {
            case RECENT -> Comparator.comparingLong(BountyManager.Bounty::updatedAt).reversed()
                    .thenComparing(Comparator.comparingDouble(BountyManager.Bounty::amount).reversed())
                    .thenComparing(byName);
            case VALUE_HIGH -> Comparator.comparingDouble(BountyManager.Bounty::amount).reversed()
                    .thenComparing(Comparator.comparingLong(BountyManager.Bounty::updatedAt).reversed())
                    .thenComparing(byName);
            case VALUE_LOW -> Comparator.comparingDouble(BountyManager.Bounty::amount)
                    .thenComparing(Comparator.comparingLong(BountyManager.Bounty::updatedAt).reversed())
                    .thenComparing(byName);
        };
        sorted.sort(comparator);
        return sorted;
    }

    private void build(List<BountyManager.Bounty> sorted) {
        int start = page * PER_PAGE;
        for (int slot = FIRST_HEAD_SLOT; slot <= LAST_HEAD_SLOT; slot++) {
            int idx = start + slot;
            if (idx >= sorted.size()) break;
            inventory.setItem(slot, buildHead(sorted.get(idx)));
        }

        inventory.setItem(PREV_SLOT, button(
                Material.RED_STAINED_GLASS_PANE,
                BountyText.color("#FF0000", "ᴠᴏʟᴛᴀʀ"),
                List.of(BountyText.RESET + BountyText.WHITE + "Clique para voltar a página anterior")
        ));

        inventory.setItem(FILTER_SLOT, buildFilter());

        inventory.setItem(REFRESH_SLOT, button(
                Material.BELL,
                BountyText.color("#FFF000", "ᴀᴛᴜᴀʟɪᴢᴀʀ"),
                List.of(
                        BountyText.RESET + BountyText.WHITE + "Clique para atualizar",
                        "",
                        BountyText.RESET + BountyText.GRAY + "Use o comando /bounty add <player> <quantidade>",
                        BountyText.RESET + BountyText.GRAY + "Pra aumentar a recompensa pela morte dele..."
                )
        ));

        inventory.setItem(NEXT_SLOT, button(
                Material.LIME_STAINED_GLASS_PANE,
                BountyText.color("#37FF00", "ᴘʀóхɪᴍᴏ"),
                List.of(BountyText.RESET + BountyText.WHITE + "Clique para avançar de página")
        ));
    }

    private ItemStack buildHead(BountyManager.Bounty bounty) {
        ItemStack head = BountyHeadFactory.head(bounty.target(), bounty.name());
        ItemMeta meta = head.getItemMeta();
        if (meta == null) return head;

        meta.setDisplayName(BountyText.RESET + BountyText.WHITE + bounty.name());
        meta.setLore(List.of(
                "",
                BountyText.RESET + BountyText.WHITE + "Recompensa pelo jogador: "
                        + BountyText.hex("#0EFF00") + BountyManager.fmt(bounty.amount())
        ));
        head.setItemMeta(meta);
        return head;
    }

    private ItemStack buildFilter() {
        List<String> lore = new ArrayList<>();
        lore.add(filterLine(SortMode.RECENT, "Mais recente"));
        lore.add(filterLine(SortMode.VALUE_HIGH, "Valor maior"));
        lore.add(filterLine(SortMode.VALUE_LOW, "Valor menor"));
        return button(Material.HOPPER_MINECART, BountyText.color("#FF9100", "ꜰɪʟᴛʀᴀʀ"), lore);
    }

    private String filterLine(SortMode mode, String text) {
        return BountyText.RESET + (sortMode == mode ? BountyText.hex("#FF9100") : BountyText.WHITE) + text;
    }

    private ItemStack button(Material material, String name, List<String> loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(loreLines);
            item.setItemMeta(meta);
        }
        return item;
    }

    public int getPage() { return page; }
    public int getTotalPages() { return totalPages; }
    public SortMode getSortMode() { return sortMode; }
    public boolean isPrevSlot(int slot) { return slot == PREV_SLOT; }
    public boolean isNextSlot(int slot) { return slot == NEXT_SLOT; }
    public boolean isFilterSlot(int slot) { return slot == FILTER_SLOT; }
    public boolean isRefreshSlot(int slot) { return slot == REFRESH_SLOT; }
    public boolean hasPreviousPage() { return page > 0; }
    public boolean hasNextPage() { return page < totalPages - 1; }

    @Override
    public Inventory getInventory() { return inventory; }
}
