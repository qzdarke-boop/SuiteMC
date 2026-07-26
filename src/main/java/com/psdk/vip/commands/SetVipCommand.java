package com.psdk.vip.commands;

import com.psdk.PSDK;
import com.psdk.vip.VipConfig;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SetVipCommand implements CommandExecutor, TabCompleter {
    private final PSDK plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public SetVipCommand(PSDK plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("vip.admin")) {
            sender.sendMessage(mm.deserialize(VipConfig.MSG_NO_PERMISSION));
            return true;
        }
        if (args.length < 4) {
            sender.sendMessage(mm.deserialize("<#FF0000>Uso: /setvip <player> <categoria> <rank> <tempo> [-s]"));
            return true;
        }
        String target = args[0];
        String path = VipConfig.pathFromCategory(args[1]);
        String rankKey = args[2].toUpperCase();
        String duration = args[3].equalsIgnoreCase("Permanente") ? "perm" : args[3];
        boolean silent = args.length >= 5 && args[4].equalsIgnoreCase("-s");
        Map<String, VipConfig.Rank> ranks = VipConfig.getCategory(path);
        if (ranks == null || !ranks.containsKey(rankKey)) {
            sender.sendMessage(mm.deserialize("<#FF0000>Rank " + rankKey + " não encontrado na categoria " + path + "!"));
            return true;
        }
        VipConfig.Rank rank = ranks.get(rankKey);
        plugin.getVipManager().getLuckPermsHook().addVip(target, rank.luckpermsGroup(), duration);
        if (!silent && !plugin.getVipManager().publishAnnouncement(
                target, path, rankKey, rank.prefix(), rank.suffix(), duration)) {
            sender.sendMessage(mm.deserialize("<yellow>VIP aplicado, mas anúncio Redis não foi enfileirado."));
        }
        sender.sendMessage(mm.deserialize("<#10fc46>Sucesso! " + target + " agora é " + rankKey));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Bukkit.getOnlinePlayers().stream().map(p -> p.getName()).toList();
        if (args.length == 2) return List.of("Planos", "Equipe", "Outros", "Criadores");
        if (args.length == 3) {
            Map<String, VipConfig.Rank> ranks = VipConfig.getCategory(VipConfig.pathFromCategory(args[1]));
            return ranks == null ? List.of() : new ArrayList<>(ranks.keySet());
        }
        if (args.length == 4) return List.of("1s", "1m", "1h", "1d", "Permanente");
        if (args.length == 5) return List.of("-s");
        return List.of();
    }
}
