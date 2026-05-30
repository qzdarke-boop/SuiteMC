package com.psdk.colina;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SetarColinaCommand implements CommandExecutor {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public SetarColinaCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#e22c27>Apenas jogadores."));
            return true;
        }
        if (!player.hasPermission("psdk.setarcolina")) {
            player.sendMessage(mm.deserialize("<#e22c27>Sem permissão!"));
            return true;
        }

        plugin.getColinaManager().setLocation(player.getLocation());
        player.sendMessage(mm.deserialize("<#10fc46>✔ Colina setada em <#fcc850>" +
                String.format("%.0f, %.0f, %.0f", player.getLocation().getX(),
                        player.getLocation().getY(), player.getLocation().getZ()) + "<#10fc46>!"));
        return true;
    }
}
