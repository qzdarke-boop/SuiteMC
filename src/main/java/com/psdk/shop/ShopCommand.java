package com.psdk.shop;

import com.psdk.PSDK;
import com.psdk.shop.ShopGUI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ShopCommand implements CommandExecutor {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public ShopCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#e22c27>Esse comando é apenas para jogadores."));
            return true;
        }
        plugin.getShopGUIListener().trackOpen(player.getUniqueId());
        player.openInventory(ShopGUI.buildMain(plugin.getShopManager()));
        return true;
    }
}
