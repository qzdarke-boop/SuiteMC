package com.psdk.economy;

import com.psdk.PSDK;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class TokensCommand implements CommandExecutor, TabCompleter {

    private static final String GRAY = "§7";
    private static final String TOKEN_COLOR = hex("#FFCF00");
    private static final String RED = hex("#FF0000");
    private static final String GOLD = hex("#fcc850");
    private static final String NAME_COLOR = hex("#efa600");
    private static final String VALUE_COLOR = hex("#10fc46");

    private final PSDK plugin;

    public TokensCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player target;

        if (args.length >= 1 && sender.hasPermission("psdk.eco")) {
            target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(RED + "Jogador nao encontrado.");
                return true;
            }
        } else if (sender instanceof Player p) {
            target = p;
        } else {
            sender.sendMessage(GOLD + "Uso: /" + label + " <jogador>");
            return true;
        }

        double bal = plugin.getEconomyManager().getTokens(target.getUniqueId());
        String amount = com.psdk.util.NumberUtil.abbrev(bal);

        if (target == sender) {
            sender.sendMessage(GRAY + "Seus tokens " + TOKEN_COLOR + "⬤" + amount);
        } else {
            // Mensagem de consulta de outro jogador mantida como estava;
            // o usuário definiu nesta etapa apenas o formato do próprio saldo.
            sender.sendMessage(GOLD + "TOKENS de " + NAME_COLOR + target.getName()
                    + GOLD + ": " + VALUE_COLOR + amount);
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("psdk.eco")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }

    private static String hex(String value) {
        String h = value == null ? "FFFFFF" : value.replace("#", "").replace("&", "");
        if (h.length() != 6) return "§f";
        StringBuilder out = new StringBuilder("§x");
        for (char c : h.toUpperCase(Locale.ROOT).toCharArray()) {
            out.append('§').append(c);
        }
        return out.toString();
    }
}
