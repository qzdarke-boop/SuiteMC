package com.psdk.colina;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class DonoColinaCommand implements CommandExecutor {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public DonoColinaCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        ColinaManager cm = plugin.getColinaManager();

        if (args.length >= 1 && cm.isValidId(args[0])) {
            sendDono(sender, cm, args[0]);
            return true;
        }

        if (!cm.isActive("1") && !cm.isActive("2")) {
            sender.sendMessage(mm.deserialize("<#cbd1d7>Nenhuma colina configurada."));
            return true;
        }

        sendDono(sender, cm, "1");
        sendDono(sender, cm, "2");
        return true;
    }

    private void sendDono(CommandSender sender, ColinaManager cm, String id) {
        if (!cm.isActive(id)) {
            sender.sendMessage(mm.deserialize("<#cbd1d7>Colina <#fcc850>" + id + "<#cbd1d7>: nenhuma configurada."));
            return;
        }
        String dono = cm.getDono(id);
        if (dono.equalsIgnoreCase("Sem Dono")) {
            sender.sendMessage(mm.deserialize("<#cbd1d7>Colina <#fcc850>" + id + "<#cbd1d7>: ninguém está dominando."));
        } else if (dono.equalsIgnoreCase("Disputa!")) {
            sender.sendMessage(mm.deserialize("<#cbd1d7>Colina <#fcc850>" + id + "<#cbd1d7>: está tendo uma guerra! Vá até lá e seja o primeiro a eliminar os outros jogadores!"));
        } else {
            sender.sendMessage(mm.deserialize("<#cbd1d7>Colina <#fcc850>" + id + "<#cbd1d7> — Dono atual: <#efa600>" + dono));
        }
    }
}
