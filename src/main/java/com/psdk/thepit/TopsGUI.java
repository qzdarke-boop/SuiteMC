package com.psdk.thepit;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class TopsGUI implements InventoryHolder {

    public enum TopType { KILLS, DEATHS, LEVEL, COINS, BLOCKS_BROKEN, BLOCKS_PLACED }

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final TopType[] TYPES = TopType.values();

    private Inventory inventory;
    private TopType currentType = TopType.KILLS;
    private int page;

    private TopsGUI() {}

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public TopType getCurrentType() { return currentType; }
    public int getPage() { return page; }

    public static void open(Player player, int page) {
        open(player, TopType.KILLS, page);
    }

    public static void open(Player player, TopType type, int page) {
        TopsGUI holder = new TopsGUI();
        holder.currentType = type;
        holder.page = page;
        holder.inventory = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Top Jogadores - " + label(type)));

        List<TopEntry> entries = fetchTop(type, 100);
        int perPage = 28;
        int start = page * perPage;
        int end = Math.min(start + perPage, entries.size());
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

        for (int i = start; i < end && (i - start) < slots.length; i++) {
            TopEntry e = entries.get(i);
            int rank = i + 1;
            holder.inventory.setItem(slots[i - start], skull(e.name(), "<#fcc850>#" + rank + " <white>" + e.name(),
                    List.of("<gray>Valor: <#dea114>" + formatValue(type, e.value()))));
        }

        int typeIdx = type.ordinal();
        if (typeIdx > 0) {
            TopType prev = TYPES[typeIdx - 1];
            holder.inventory.setItem(45, item(Material.ARROW, "<yellow>← " + label(prev), List.of()));
        }
        if (typeIdx < TYPES.length - 1) {
            TopType next = TYPES[typeIdx + 1];
            holder.inventory.setItem(53, item(Material.ARROW, "<yellow>" + label(next) + " →", List.of()));
        }
        if (page > 0) {
            holder.inventory.setItem(48, item(Material.SPECTRAL_ARROW, "<yellow>Página anterior", List.of()));
        }
        if (end < entries.size()) {
            holder.inventory.setItem(50, item(Material.SPECTRAL_ARROW, "<yellow>Próxima página", List.of()));
        }
        holder.inventory.setItem(49, item(Material.BARRIER, "<red>Fechar", List.of()));

        player.openInventory(holder.inventory);
    }

    private static String label(TopType type) {
        return switch (type) {
            case KILLS -> "Kills";
            case DEATHS -> "Deaths";
            case LEVEL -> "Level";
            case COINS -> "Coins";
            case BLOCKS_BROKEN -> "Blocos Quebrados";
            case BLOCKS_PLACED -> "Blocos Colocados";
        };
    }

    private static String formatValue(TopType type, double value) {
        if (type == TopType.COINS) return String.format("%,.0f", value);
        return String.format("%,.0f", value);
    }

    private record TopEntry(String name, double value) {}

    private static List<TopEntry> fetchTop(TopType type, int limit) {
        PSDK plugin = PSDK.getInstance();
        String sql = switch (type) {
            case KILLS -> "SELECT name, kills AS v FROM player_data ORDER BY kills DESC LIMIT ?";
            case DEATHS -> "SELECT name, deaths AS v FROM player_data ORDER BY deaths DESC LIMIT ?";
            case LEVEL -> "SELECT name, level AS v FROM player_data ORDER BY level DESC LIMIT ?";
            case BLOCKS_BROKEN -> "SELECT name, blocks_broken AS v FROM player_data ORDER BY blocks_broken DESC LIMIT ?";
            case BLOCKS_PLACED -> "SELECT name, blocks_placed AS v FROM player_data ORDER BY blocks_placed DESC LIMIT ?";
            case COINS -> "SELECT name, coins AS v FROM player_economy ORDER BY coins DESC LIMIT ?";
        };
        List<TopEntry> list = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new TopEntry(rs.getString("name"), rs.getDouble("v")));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar top " + type, e);
        }
        return list;
    }

    private static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(mm.deserialize(name));
        meta.lore(lore.stream().map(mm::deserialize).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack skull(String owner, String name, List<String> lore) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
        meta.displayName(mm.deserialize(name));
        meta.lore(lore.stream().map(mm::deserialize).toList());
        stack.setItemMeta(meta);
        return stack;
    }
}
