package com.rede.wins.paper.command;

import com.rede.wins.common.CommandPayload;
import com.rede.wins.paper.WinsPaper;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class WinsForwardCommand implements CommandExecutor, TabCompleter {
    private static final Map<String, String> PERMISSIONS = Map.ofEntries(
            Map.entry("set", "wins.set"),
            Map.entry("add", "wins.add"),
            Map.entry("remove", "wins.remove"),
            Map.entry("reset", "wins.reset"),
            Map.entry("resetall", "wins.reset"),
            Map.entry("list", "wins.list"),
            Map.entry("refresh", "wins.list"),
            Map.entry("sync", "wins.list"),
            Map.entry("broadcast", "wins.broadcast"),
            Map.entry("reload", "wins.reload"),
            Map.entry("import", "wins.admin")
    );

    private final WinsPaper plugin;

    public WinsForwardCommand(WinsPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String prefix = color(plugin.getConfig().getString("messages.prefix", "&7[&eWins&7] &r"));
        if (args.length == 0) {
            sender.sendMessage(color("""
                    &eUso:
                    &7/wins set <player> <amount> &8- Definir wins
                    &7/wins add <player> <amount> &8- Adicionar wins
                    &7/wins remove <player> <amount> &8- Remover wins
                    &7/wins reset <player> &8- Resetar wins de um jogador
                    &7/wins resetall &8- Resetar TODAS as wins da rede
                    &7/wins list &8- Ver lista atualizada de wins
                    &7/wins refresh &8- Forcar sincronizacao com a Proxy
                    &7/wins broadcast <on|off> &8- Ativar/desativar anuncios
                    &7/wins import &8- Importar data.yml/wins.db legado
                    &7/wins reload &8- Recarregar config
                    """));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        String permission = PERMISSIONS.getOrDefault(sub, "wins.admin");
        if (!sender.hasPermission(permission) && !sender.hasPermission("wins.admin")) {
            sender.sendMessage(prefix + color(plugin.getConfig().getString("messages.no-permission", "")));
            return true;
        }

        if (sub.equals("list")) {
            handleLocalList(sender);
            return true;
        }
        if (sub.equals("refresh") || sub.equals("sync")) {
            plugin.getNetwork().requestSnapshot();
            sender.sendMessage(prefix + color(plugin.getConfig().getString("messages.refresh-success",
                    "&aSincronizacao pedida. Lista e hologramas serao atualizados.")));
            return true;
        }

        CommandPayload payload = new CommandPayload();
        payload.requestId = UUID.randomUUID().toString();
        payload.sender = sender instanceof Player player ? player.getName() : "CONSOLE";
        payload.console = sender instanceof ConsoleCommandSender;
        payload.permissionContext = permission;
        payload.args.addAll(List.of(args));

        plugin.getNetwork().sendCommand(payload, reply ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (reply.messages == null || reply.messages.isEmpty()) {
                        sender.sendMessage(prefix + color(plugin.getConfig().getString("messages.forwarded", "")));
                        return;
                    }
                    for (String message : reply.messages) {
                        sender.sendMessage(message);
                    }
                }));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            String input = args[0].toLowerCase(Locale.ROOT);
            for (String sub : List.of("set", "add", "remove", "reset", "resetall", "list", "refresh", "broadcast", "import", "reload")) {
                if (sub.startsWith(input)) completions.add(sub);
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            String input = args[1].toLowerCase(Locale.ROOT);
            if (List.of("set", "add", "remove", "reset").contains(sub)) {
                if (sub.equals("reset")) {
                    for (String all : List.of("@a", "all", "todos")) {
                        if (all.startsWith(input)) completions.add(all);
                    }
                }
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    if (player.getName().toLowerCase(Locale.ROOT).startsWith(input)) {
                        completions.add(player.getName());
                    }
                }
            } else if (sub.equals("broadcast")) {
                if ("on".startsWith(input)) completions.add("on");
                if ("off".startsWith(input)) completions.add("off");
            }
        }
        return completions;
    }

    private void handleLocalList(CommandSender sender) {
        var sorted = plugin.getCache().listAll();
        sender.sendMessage("");
        sender.sendMessage(ChatColor.YELLOW + "========== " + ChatColor.GOLD + "Lista de Wins" + ChatColor.YELLOW + " ==========");
        sender.sendMessage("");
        if (sorted.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "  Nenhum jogador com wins registrado.");
        } else {
            int rank = 1;
            for (var entry : sorted) {
                ChatColor rc = switch (rank) {
                    case 1 -> ChatColor.GOLD;
                    case 2 -> ChatColor.GRAY;
                    case 3 -> ChatColor.DARK_RED;
                    default -> ChatColor.WHITE;
                };
                sender.sendMessage("  " + rc + "#" + rank + " " +
                        ChatColor.WHITE + entry.name + " " +
                        ChatColor.GRAY + "- " +
                        ChatColor.YELLOW + entry.wins + " wins");
                rank++;
            }
        }
        sender.sendMessage("");
        sender.sendMessage(ChatColor.GRAY + "  Total: " + ChatColor.WHITE + sorted.size() + " jogadores");
        sender.sendMessage(ChatColor.YELLOW + "======================================");
        sender.sendMessage("");
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
