package com.rede.wins.paper.command;

import com.rede.wins.paper.WinsPaper;
import com.rede.wins.paper.topboard.TopWinsBoard;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class TopWinsCommand implements CommandExecutor, TabCompleter {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final double REMOVE_RADIUS_SQ = 6 * 6;

    private final WinsPaper plugin;

    public TopWinsCommand(WinsPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("wins.settopboard")) {
            sender.sendMessage(MM.deserialize("<#ff5555>Sem permissao."));
            return true;
        }

        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("topwins")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                plugin.getTopWinsManager().reload();
                sender.sendMessage(MM.deserialize("<#10fc46>Top Wins recarregado."));
                return true;
            }
            sender.sendMessage(MM.deserialize("<#848c94>Uso: /topwins reload"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(MM.deserialize("<#ff5555>Apenas jogadores."));
            return true;
        }

        if (name.equals("removetopwins")) {
            TopWinsBoard board = plugin.getTopWinsManager().findNearest(player.getLocation(), REMOVE_RADIUS_SQ);
            if (board == null) {
                player.sendMessage(MM.deserialize("<#ff5555>Nenhum TOP WINS proximo."));
                return true;
            }
            plugin.getTopWinsManager().removeBoard(board);
            player.sendMessage(MM.deserialize("<#10fc46>TOP WINS removido."));
            return true;
        }

        plugin.getTopWinsManager().createBoard(player.getLocation());
        player.sendMessage(MM.deserialize("<#10fc46>Holograma <#fcc850>TOP WINS <#10fc46>criado."));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("topwins") && args.length == 1) {
            return List.of("reload");
        }
        return List.of();
    }
}
