package com.psdk.chat;

import com.psdk.PSDK;
import com.psdk.util.TextUtil;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class SayCommand implements CommandExecutor {

    private final PSDK plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public SayCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.say")) {
            sender.sendMessage(mm.deserialize("<#FF2C2C>Você não tem permissão!"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(mm.deserialize("<red>Uso: /say <mensagem> [-s]"));
            return true;
        }

        String fullMessage = String.join(" ", args);
        boolean silent = false;

        if (fullMessage.endsWith(" -s")) {
            silent = true;
            fullMessage = fullMessage.substring(0, fullMessage.length() - 3);
        }

        String content = "%luckperms_prefix%%luckperms_suffix%<white>: <reset>" + fullMessage;
        if (sender instanceof Player p && Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            content = PlaceholderAPI.setPlaceholders(p, content);
            content = content.replace("%player_name%", p.getName()).replace("%player%", p.getName());
        }

        Bukkit.broadcast(mm.deserialize(""));
        Bukkit.broadcast(mm.deserialize(""));
        Bukkit.broadcast(mm.deserialize(TextUtil.legacyToMiniMessage(content)));
        Bukkit.broadcast(mm.deserialize(""));
        Bukkit.broadcast(mm.deserialize(""));

        if (!silent) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
            }
        }
        return true;
    }
}
