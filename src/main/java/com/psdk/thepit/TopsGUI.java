package com.psdk.thepit;

import com.psdk.PSDK;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Menu de tops do The Pit.
 *
 * <p>Cada categoria é um único item cujo lore exibe o ranking top-10 (linha por
 * posição, negrito nos três primeiros e "Vago" nas posições não preenchidas).</p>
 */
public final class TopsGUI implements InventoryHolder {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final int TOP_LIMIT = 10;
    private static final int INV_SIZE = 27;

    /** Slots onde as categorias são posicionadas (uma por categoria). */
    private static final int[] CATEGORY_SLOTS = {10, 11, 12, 13, 14, 15, 16};
    public static final int CLOSE_SLOT = 22;

    /** Categorias disponíveis. Tabela/coluna são constantes internas (sem injeção). */
    public enum TopType {
        KILLS(Material.DIAMOND_SWORD, "<#ff5555>", "Kills", "abates", "player_data", "kills"),
        DEATHS(Material.WITHER_SKELETON_SKULL, "<#a4a4a4>", "Deaths", "mortes", "player_data", "deaths"),
        LEVEL(Material.EXPERIENCE_BOTTLE, "<#10fc46>", "Level", "nível", "player_data", "level"),
        COINS(Material.GOLD_INGOT, "<#fcc850>", "Coins", "coins", "player_economy", "coins"),
        TOKENS(Material.SUNFLOWER, "<#efa600>", "Tokens", "tokens", "player_economy", "tokens"),
        BLOCKS_BROKEN(Material.DIAMOND_PICKAXE, "<#55ffff>", "Blocos Quebrados", "blocos quebrados", "player_data", "blocks_broken"),
        BLOCKS_PLACED(Material.BRICKS, "<#efa600>", "Blocos Colocados", "blocos colocados", "player_data", "blocks_placed");

        private final Material icon;
        private final String color;
        private final String displayName;
        private final String subtitle;
        private final String table;
        private final String column;

        TopType(Material icon, String color, String displayName, String subtitle, String table, String column) {
            this.icon = icon;
            this.color = color;
            this.displayName = displayName;
            this.subtitle = subtitle;
            this.table = table;
            this.column = column;
        }

        public Material getIcon() { return icon; }
        public String getColor() { return color; }
        public String getDisplayName() { return displayName; }
        public String getSubtitle() { return subtitle; }
    }

    private final Inventory inventory;

    private TopsGUI() {
        this.inventory = Bukkit.createInventory(this, INV_SIZE, MM.deserialize("<gray>Top Jogadores"));
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public static void open(@NotNull Player player) {
        TopsGUI holder = new TopsGUI();

        TopType[] types = TopType.values();
        for (int i = 0; i < types.length && i < CATEGORY_SLOTS.length; i++) {
            holder.inventory.setItem(CATEGORY_SLOTS[i], build(types[i]));
        }
        holder.inventory.setItem(CLOSE_SLOT, closeButton());

        player.openInventory(holder.inventory);
    }

    // ==================== Construção dos itens ====================

    private static @NotNull ItemStack build(@NotNull TopType category) {
        ItemStack item = new ItemStack(category.getIcon());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        meta.displayName(MM.deserialize("<!italic>" + category.getColor() + "<bold>" + category.getDisplayName()));

        List<Component> lore = new ArrayList<>();
        lore.add(MM.deserialize("<!italic><#848c94>Veja abaixo os destaques"));
        lore.add(MM.deserialize("<!italic><#848c94>da categoria <#cbd1d7>" + category.getSubtitle() + "."));
        lore.add(Component.empty());

        List<TopEntry> entries = fetchTop(category);
        for (int i = 1; i <= TOP_LIMIT; i++) {
            if (i <= entries.size()) {
                TopEntry entry = entries.get(i - 1);
                lore.add(buildRankLine(i, playerTag(entry.name()), formatValue(entry.value())));
            } else {
                lore.add(buildEmptyLine(i));
            }
        }

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static @NotNull ItemStack closeButton() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MM.deserialize("<!italic><red>Fechar"));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static @NotNull Component buildRankLine(int position, @NotNull String playerTag, @NotNull String value) {
        if (position <= 3) {
            return MM.deserialize("<!italic><bold><#848c94>" + position + "<!italic>º</bold> <white>" + playerTag
                    + "<#cbd1d7>: " + value);
        }
        return MM.deserialize("<!italic><#848c94>" + position + "º <white>" + playerTag + "<#cbd1d7>: " + value);
    }

    private static @NotNull Component buildEmptyLine(int position) {
        if (position <= 3) {
            return MM.deserialize("<!italic><bold><#848c94>" + position + "º</bold> <#848c94>Vago");
        }
        return MM.deserialize("<!italic><#848c94>" + position + "º <#848c94>Vago");
    }

    // ==================== Dados ====================

    private record TopEntry(@NotNull String name, double value) {}

    private static @NotNull List<TopEntry> fetchTop(@NotNull TopType type) {
        PSDK plugin = PSDK.getInstance();
        String sql = "SELECT name, " + type.column + " AS v FROM " + type.table
                + " ORDER BY " + type.column + " DESC LIMIT ?";
        List<TopEntry> list = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setInt(1, TOP_LIMIT);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString("name");
                    list.add(new TopEntry(name != null ? name : "Desconhecido", rs.getDouble("v")));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar top " + type, e);
        }
        return list;
    }

    // ==================== Formatação ====================

    private static @NotNull String formatValue(double value) {
        return String.format("%,d", (long) value).replace(",", ".");
    }

    private static @NotNull String playerTag(@NotNull String name) {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return name;
        }

        OfflinePlayer player = Bukkit.getOfflinePlayer(name);
        String prefix = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix%");
        String suffix = PlaceholderAPI.setPlaceholders(player, "%luckperms_suffix%");
        if (prefix == null) prefix = "";
        if (suffix == null) suffix = "";

        String raw = prefix + name + suffix;
        try {
            Component component = LegacyComponentSerializer.legacyAmpersand()
                    .deserialize(raw.replace('§', '&'));
            return MM.serialize(component)
                    .replace("\\<", "<")
                    .replace("\\>", ">")
                    .replace("\\/", "/");
        } catch (Exception ignored) {
            return name;
        }
    }
}
