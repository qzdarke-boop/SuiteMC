package com.psdk.chat;

import com.psdk.PSDK;
import com.psdk.util.TextUtil;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class OpenCommand implements CommandExecutor {

    private final PSDK plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public OpenCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.openchat")) {
            sender.sendMessage(mm.deserialize("<#FF2C2C>Você não tem permissão!"));
            return true;
        }

        if (plugin.getChatManager().isChatEnabled()) {
            sender.sendMessage(mm.deserialize("<#00FF00>O chat já está aberto!"));
            return true;
        }

        plugin.getChatManager().setChatEnabled(true);

        String adminDisplay = sender.getName();
        if (sender instanceof Player player && Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            String raw = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix%%luckperms_suffix%");
            adminDisplay = TextUtil.legacyToMiniMessage(raw.replace("%player_name%", player.getName()).replace("%player%", player.getName()));
        }

        Bukkit.broadcast(mm.deserialize("<#00FF00>O chat foi aberto por:<reset> " + adminDisplay));
        return true;
    }
}
