package com.psdk;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import net.kyori.adventure.text.minimessage.MiniMessage;

public class PSDKCommand implements CommandExecutor {

    private final PSDK plugin;
    private static final MiniMessage mm = MiniMessage.miniMessage();

    public PSDKCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.admin")) {
            sender.sendMessage(mm.deserialize("<#e22c27>Você não tem permissão para fazer isso!"));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            plugin.getConfigManager().carregarConfigs();
            sender.sendMessage(mm.deserialize("<#10fc46>Configurações do PSDK recarregadas com sucesso!"));
            return true;
        }

        sender.sendMessage(mm.deserialize("<#e22c27>Uso: /psdk reload"));
        return true;
    }
}
