package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.util.ConfigItemUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** GUI de tutorial 100% alimentada por menu.yml (TUTORIAL-MENU). */
public class TutorialGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final Map<String, String> ITEM_COMMANDS = new LinkedHashMap<>();
    static {
        ITEM_COMMANDS.put("CAIXAS", "caixas");
        ITEM_COMMANDS.put("SHOP", "shop");
        ITEM_COMMANDS.put("COINS", "coins");
        ITEM_COMMANDS.put("COLINA", "donocolina");
        ITEM_COMMANDS.put("STATS", "tops");
        ITEM_COMMANDS.put("AFK", "afk");
        ITEM_COMMANDS.put("TOKENS", "tokens");
        ITEM_COMMANDS.put("SPAWN", "spawn");
    }

    private final Inventory inventory;
    private final Map<Integer, String> commandsBySlot = new HashMap<>();

    private TutorialGUI(int size, Component title) {
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @Override public Inventory getInventory() { return inventory; }
    public String getCommand(int slot) { return commandsBySlot.get(slot); }
    public boolean isClickable(int slot) { return commandsBySlot.containsKey(slot); }

    public static Inventory build() {
        ConfigurationSection root = PSDK.getInstance().getConfigManager().getMenus().getConfigurationSection("TUTORIAL-MENU");
        int requestedSize = root != null ? root.getInt("SIZE", 36) : 36;
        int size = normalizeSize(requestedSize);
        String titleRaw = root != null ? root.getString("TITLE", "<!italic><#a4a4a4>Locais e sistemas do servidor")
                : "<!italic><#a4a4a4>Locais e sistemas do servidor";
        TutorialGUI holder = new TutorialGUI(size, mm.deserialize(titleRaw));

        if (root != null) {
            for (Map.Entry<String, String> entry : ITEM_COMMANDS.entrySet()) {
                ConfigurationSection sec = root.getConfigurationSection(entry.getKey());
                if (sec == null) continue;
                int slot = ConfigItemUtil.getSlot(sec);
                if (slot < 0 || slot >= size) continue;
                ItemStack item = ConfigItemUtil.getItem(sec);
                if (item == null) continue;
                holder.inventory.setItem(slot, item);
                holder.commandsBySlot.put(slot, entry.getValue());
            }
        }
        return holder.inventory;
    }

    private static int normalizeSize(int size) {
        int rows = Math.max(1, Math.min(6, (int) Math.ceil(size / 9.0)));
        return rows * 9;
    }
}
