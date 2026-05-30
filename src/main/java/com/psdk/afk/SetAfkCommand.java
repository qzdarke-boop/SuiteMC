package com.psdk.afk;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SetAfkCommand implements CommandExecutor {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public SetAfkCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#e22c27>Esse comando é apenas para jogadores."));
            return true;
        }
        if (!player.hasPermission("psdk.setafk")) {
            player.sendMessage(mm.deserialize("<#e22c27>Sem permissão."));
            return true;
        }
        if (!player.getWorld().getName().equalsIgnoreCase(AfkManager.AFK_WORLD)) {
            player.sendMessage(mm.deserialize("<#e22c27>Você precisa estar no mundo <#fcc850>" +
                    AfkManager.AFK_WORLD + " <#e22c27>para definir o local AFK."));
            return true;
        }

        plugin.getAfkManager().setAfkSpawn(player.getLocation());
        player.sendMessage(mm.deserialize("<#10fc46>✔ Local AFK definido em <#fcc850>" +
                String.format("%.0f, %.0f, %.0f", player.getLocation().getX(),
                        player.getLocation().getY(), player.getLocation().getZ()) + "<#10fc46>!"));
        return true;
    }
}
