package com.psdk.staff;

import com.psdk.PSDK;
import com.psdk.util.ClanText;
import com.psdk.util.MessageFormatter;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class StaffCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public StaffCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<color:#FF0000>Apenas jogadores."));
            return true;
        }

        if (args.length == 0) {
            if (!player.hasPermission("psdk.staff.menu")) {
                player.sendMessage(mm.deserialize("<color:#FF0000>Sem permissão!"));
                return true;
            }
            StaffMenuGUI.open(player);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "chat" -> handleStaffChat(player, args);
            case "lastcmd" -> handleLastCmd(player, args);
            case "invsee" -> handleInvsee(player, args);
            case "menu" -> {
                if (!player.hasPermission("psdk.staff.menu")) {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Sem permissão!"));
                    return true;
                }
                StaffMenuGUI.open(player);
            }
            default -> player.sendMessage(mm.deserialize(
                    "<color:#FF0000>Uso: /staff menu|chat|lastcmd|invsee"));
        }
        return true;
    }

    private void handleStaffChat(Player player, String[] args) {
        if (!player.hasPermission("psdk.staff.chat")) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Sem permissão."));
            return;
        }
        if (args.length < 2) {
            boolean on = plugin.getStaffManager().toggleStaffChat(player.getUniqueId());
            player.sendMessage(mm.deserialize(on
                    ? "<green>Chat staff <bold>ativado<reset><green>. Use /sc <msg> ou /staff chat <msg>"
                    : "<red>Chat staff <bold>desativado<reset><red>."));
            return;
        }
        StringBuilder msg = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) msg.append(" ");
            msg.append(args[i]);
        }
        broadcastStaffMessage(player, msg.toString());
    }

    public static void broadcastStaffMessage(Player sender, String message) {
        PSDK plugin = PSDK.getInstance();
        String tag = ClanText.resolvePlayerTag(sender);
        String formatted = MessageFormatter.format(sender, "<font:nexo:default>ꐡ</font> <reset>" + tag + "<gray>: <white>" + message);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("psdk.staff.chat")) {
                online.sendMessage(mm.deserialize(formatted));
            }
        }
    }

    private void handleLastCmd(Player player, String[] args) {
        if (!player.hasPermission("psdk.staff.lastcmd")) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Sem permissão."));
            return;
        }
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /staff lastcmd <nick>"));
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        List<String> cmds = plugin.getStaffManager().getLastCommands(target.getUniqueId());
        player.sendMessage(mm.deserialize("<#fcc850>Últimos comandos de <white>" + args[1] + "<#fcc850>:"));
        if (cmds.isEmpty()) {
            player.sendMessage(mm.deserialize("<gray>Nenhum comando registrado."));
            return;
        }
        for (String line : cmds) {
            player.sendMessage(mm.deserialize("<gray>" + line));
        }
    }

    private void handleInvsee(Player player, String[] args) {
        if (!player.hasPermission("psdk.staff.invsee")) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Sem permissão."));
            return;
        }
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /staff invsee <nick>"));
            return;
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Jogador offline."));
            return;
        }
        StaffInvseeGUI.open(player, target);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("menu", "chat", "lastcmd", "invsee")) {
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("lastcmd") || args[0].equalsIgnoreCase("invsee"))) {
            String p = args[1].toLowerCase();
            for (Player pl : Bukkit.getOnlinePlayers()) {
                if (pl.getName().toLowerCase().startsWith(p)) out.add(pl.getName());
            }
        }
        return out;
    }
}
