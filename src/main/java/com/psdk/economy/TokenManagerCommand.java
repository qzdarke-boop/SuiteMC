package com.psdk.economy;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

public class TokenManagerCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public TokenManagerCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.tokenmanager")) {
            sender.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para isso."));
            return true;
        }
        
        // Ex: /tokenmanager <give|set|remove|giveall> <jogador|todos> <qtd>
        if (args.length < 3) {
            sendHelp(sender);
            return true;
        }

        String action = args[0].toLowerCase();
        String targetName = args[1];

        double amount;
        try { 
            amount = Double.parseDouble(args[2]); 
        } catch (NumberFormatException e) {
            sender.sendMessage(mm.deserialize("<#FF0000>Quantidade inválida!"));
            return true;
        }

        if (!Double.isFinite(amount) || amount <= 0) {
            sender.sendMessage(mm.deserialize("<#FF0000>A quantidade deve ser um número positivo!"));
            return true;
        }

        EconomyManager eco = plugin.getEconomyManager();

        if (action.equals("giveall") || targetName.equalsIgnoreCase("todos") || targetName.equalsIgnoreCase("@a")) {
            int count = 0;
            for (Player p : Bukkit.getOnlinePlayers()) {
                eco.addTokens(p.getUniqueId(), p.getName(), amount);
                p.sendMessage(mm.deserialize("<#10fc46>Você recebeu <#FF55FF>" + fmt(amount) + " tokens<#10fc46>!"));
                count++;
            }
            sender.sendMessage(mm.deserialize("<#10fc46>Foi dado <#FF55FF>" + fmt(amount) + " tokens<#10fc46> para <#efa600>" + count + " jogadores<#10fc46> online."));
            return true;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            sender.sendMessage(mm.deserialize("<#FF0000>Jogador não encontrado."));
            return true;
        }

        switch (action) {
            case "add":
            case "give":
                eco.addTokens(target.getUniqueId(), target.getName(), amount);
                double balAfterAdd = eco.getTokens(target.getUniqueId());
                sender.sendMessage(mm.deserialize("<#10fc46>+" + fmt(amount) +
                        " tokens para <#FF55FF>" + target.getName() + "<#10fc46>. Saldo: <#AA00AA>" + fmt(balAfterAdd)));
                break;
            case "set":
                eco.setTokens(target.getUniqueId(), target.getName(), amount);
                sender.sendMessage(mm.deserialize("<#10fc46>Tokens de <#FF55FF>" + target.getName() +
                        " <#10fc46>definidos para <#AA00AA>" + fmt(amount)));
                break;
            case "remove":
            case "take":
                if (eco.removeTokens(target.getUniqueId(), amount)) {
                    double balAfterRemove = eco.getTokens(target.getUniqueId());
                    sender.sendMessage(mm.deserialize("<#10fc46>-" + fmt(amount) +
                            " tokens de <#FF55FF>" + target.getName() + "<#10fc46>. Saldo: <#AA00AA>" + fmt(balAfterRemove)));
                } else {
                    sender.sendMessage(mm.deserialize("<#FF0000>Saldo insuficiente!"));
                }
                break;
            default:
                sendHelp(sender);
                break;
        }
        return true;
    }

    private String fmt(double v) { 
        return com.psdk.util.NumberUtil.abbrev(v); 
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(mm.deserialize("<#efa600><bold>Token Manager:"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/tokenmanager give <jogador> <qtd>"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/tokenmanager set <jogador> <qtd>"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/tokenmanager remove <jogador> <qtd>"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/tokenmanager giveall todos <qtd>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("psdk.tokenmanager")) return List.of();

        if (args.length == 1) {
            return List.of("give", "set", "remove", "giveall").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            List<String> results = Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
            if ("todos".startsWith(args[1].toLowerCase())) results.add("todos");
            return results;
        }
        return List.of();
    }
}
