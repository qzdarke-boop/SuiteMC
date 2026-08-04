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
            sender.sendMessage(mm.deserialize("<#FF0000>Esse comando é apenas para jogadores."));
            return true;
        }
        if (!player.hasPermission("psdk.setafk")) {
            player.sendMessage(mm.deserialize("<#FF0000>Sem permissão."));
            return true;
        }

        plugin.getAfkManager().setAfkSpawn(player.getLocation());
        String coords = String.format("%.0f, %.0f, %.0f",
                player.getLocation().getX(),
                player.getLocation().getY(),
                player.getLocation().getZ());
        player.sendMessage(mm.deserialize("<#10fc46>Local do <#fcc850>/afk <#10fc46>definido em <#fcc850>" + coords + "<#10fc46>!"));

        // O /afk só ativa o AFK se o destino estiver dentro de uma região com a flag AFK.
        if (!plugin.getAfkManager().isInAfkRegion(player)) {
            player.sendMessage(mm.deserialize("<#fcc850>Aviso: <#a4a4a4>você não está numa região com a flag <#fcc850>AFK<#a4a4a4>. "
                    + "Crie a região e ative a flag com <#fcc850>/regiao flag <nome> afk allow<#a4a4a4>."));
        }
        return true;
    }
}
