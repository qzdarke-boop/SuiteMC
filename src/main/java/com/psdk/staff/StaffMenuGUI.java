package com.psdk.staff;

import com.psdk.PSDK;
import com.psdk.thepit.ArenaManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.management.ManagementFactory;
import com.sun.management.OperatingSystemMXBean;
import java.util.List;

public class StaffMenuGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private Inventory inventory;

    private StaffMenuGUI() {}

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static void open(Player player) {
        StaffMenuGUI holder = new StaffMenuGUI();
        holder.inventory = Bukkit.createInventory(holder, 54, mm.deserialize("<red>Menu Staff"));
        Inventory inv = holder.inventory;

        double[] tps = Bukkit.getServer().getTPS();
        inv.setItem(10, item(Material.END_CRYSTAL, "<#fcc850>TPS do Servidor",
                List.of(
                        "<gray>1m: <white>" + String.format("%.2f", tps[0]),
                        "<gray>5m: <white>" + String.format("%.2f", tps[1]),
                        "<gray>15m: <white>" + String.format("%.2f", tps[2])
                )));

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        inv.setItem(12, item(Material.REDSTONE, "<#e22c27>RAM",
                List.of("<gray>Em uso: <white>" + usedMb + " MB", "<gray>Máximo: <white>" + maxMb + " MB")));

        String cpuLine = "<gray>N/D";
        try {
            OperatingSystemMXBean os = ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class);
            cpuLine = "<gray>CPU: <white>" + String.format("%.1f", os.getProcessCpuLoad() * 100) + "%";
        } catch (Exception ignored) {}
        inv.setItem(14, item(Material.COMPARATOR, "<#55ffff>CPU", List.of(cpuLine)));

        inv.setItem(28, item(Material.BARRIER, "<#e22c27>Limpar itens no chão",
                List.of("<gray>Remove todos os drops", "<yellow>Clique para limpar")));

        inv.setItem(30, item(Material.TNT, "<#fcc850>Resetar arena",
                List.of("<gray>Restaura a arena do The Pit", "<yellow>Clique para resetar")));

        inv.setItem(32, item(Material.IRON_SWORD, "<white>Invsee",
                List.of("<gray>Use <white>/staff invsee <nick>")));

        inv.setItem(49, item(Material.ARROW, "<yellow>Fechar", List.of()));

        player.openInventory(inv);
    }

    private static ItemStack item(Material mat, String name, List<String> loreLines) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(mm.deserialize(name));
        meta.lore(loreLines.stream().map(mm::deserialize).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    public static void handleClick(Player player, int slot) {
        PSDK plugin = PSDK.getInstance();
        switch (slot) {
            case 28 -> {
                plugin.getServer().getWorlds().forEach(w ->
                        w.getEntities().stream()
                                .filter(e -> e instanceof org.bukkit.entity.Item)
                                .forEach(org.bukkit.entity.Entity::remove));
                player.sendMessage(mm.deserialize("<green>Itens no chão removidos!"));
            }
            case 30 -> {
                ArenaManager am = plugin.getArenaManager();
                if (!am.getArenaData().isDefined()) {
                    player.sendMessage(mm.deserialize("<red>Arena não definida."));
                    return;
                }
                am.resetArena(() -> player.sendMessage(mm.deserialize("<green>Arena resetada!")));
                player.sendMessage(mm.deserialize("<#fcc850>Reset da arena iniciado..."));
            }
            default -> {}
        }
    }
}
