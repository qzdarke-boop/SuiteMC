package com.psdk.thepit;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class ThePitCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public ThePitCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("psdk.thepit")) {
            sender.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para isso."));
            return true;
        }
        if (args.length == 0) { sendHelp(sender); return true; }

        switch (args[0].toLowerCase()) {
            case "resetkillsall" -> handleResetKillsAll(sender);
            case "reset"         -> handleReset(sender);
            case "colocaritem"   -> handleColocarItem(sender, args);
            case "removeritem"   -> handleRemoverItem(sender, args);
            default              -> sendHelp(sender);
        }
        return true;
    }

    /**
     * Reset geral: zera o dinheiro de TODOS (online + offline), e nos jogadores
     * online limpa o inventário, a ender chest e dá de novo o kit aleatório.
     */
    private void handleReset(CommandSender sender) {
        // 1) Zera TUDO no banco para TODOS (online + offline): dinheiro e stats.
        try (Statement stmt = plugin.getDatabaseManager().getConnection().createStatement()) {
            stmt.executeUpdate("UPDATE player_economy SET coins = 0, tokens = 0");
            stmt.executeUpdate("UPDATE player_data SET kills = 0, deaths = 0, level = 1, xp = 0");
        } catch (Exception e) {
            sender.sendMessage(mm.deserialize("<#FF0000>Erro ao resetar: " + e.getMessage()));
            return;
        }
        plugin.getEconomyManager().clearCache();   // mexeu no banco direto -> invalida o cache de saldo

        int count = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            // 2) Limpa inventário (incl. armadura e off-hand) e ender chest.
            p.getInventory().clear();
            p.getInventory().setArmorContents(new ItemStack[4]);
            p.getInventory().setItemInOffHand(null);
            p.getEnderChest().clear();

            // 3) Zera saldo e stats no cache do jogador online também.
            plugin.getEconomyManager().setCoins(p.getUniqueId(), p.getName(), 0);
            plugin.getEconomyManager().setTokens(p.getUniqueId(), p.getName(), 0);
            PlayerData pd = plugin.getPlayerDataManager().getPlayerData(p);
            if (pd != null) { pd.setKills(0); pd.setDeaths(0); pd.setLevel(1); pd.setXp(0); }

            // 4) Dá novamente o kit aleatório (inventário já limpo -> passa a checagem do kit).
            plugin.getKitManager().give(p);
            count++;

            p.sendMessage(mm.deserialize(""));
            p.sendMessage(mm.deserialize("<#FF0000><bold>RESET GERAL!"));
            p.sendMessage(mm.deserialize("<#ffffff>Dinheiro, kills, level, ender chest e inventário foram zerados."));
            p.sendMessage(mm.deserialize("<#10fc46>Você recebeu um novo kit aleatório!"));
            p.sendMessage(mm.deserialize(""));
        }
        sender.sendMessage(mm.deserialize("<#10fc46>Reset geral concluído (online + offline)! <#fcc850>"
                + count + " <#10fc46>jogador(es) online resetado(s)."));
    }

    private void handleResetKillsAll(CommandSender sender) {
        // Reset GLOBAL: zera TODOS os jogadores no banco (online + OFFLINE), sem WHERE.
        try (Statement stmt = plugin.getDatabaseManager().getConnection().createStatement()) {
            stmt.executeUpdate("UPDATE player_data SET kills = 0, deaths = 0, level = 1, xp = 0");
        } catch (Exception e) {
            sender.sendMessage(mm.deserialize("<#FF0000>Erro ao resetar: " + e.getMessage()));
            return;
        }
        // Zera também o cache dos online (senão a próxima gravação do cache desfaz o reset deles).
        for (Player online : Bukkit.getOnlinePlayers()) {
            PlayerData pd = plugin.getPlayerDataManager().getPlayerData(online);
            if (pd != null) { pd.setKills(0); pd.setDeaths(0); pd.setLevel(1); pd.setXp(0); }
            online.sendMessage(mm.deserialize(""));
            online.sendMessage(mm.deserialize("<#FF0000><bold>RESET GLOBAL!"));
            online.sendMessage(mm.deserialize("<#ffffff>Todos os status do The Pit foram resetados."));
            online.sendMessage(mm.deserialize("<#a4a4a4>Kills, level e progresso foram zerados."));
            online.sendMessage(mm.deserialize("<#10fc46>Boa sorte farmando novamente!"));
            online.sendMessage(mm.deserialize(""));
        }
        sender.sendMessage(mm.deserialize("<#10fc46>Reset GLOBAL concluído (online + offline)!"));
    }

    private void handleColocarItem(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#FF0000>Este comando e apenas para jogadores."));
            return;
        }
        if (args.length < 4) {
            player.sendMessage(mm.deserialize("<#fcc850>Uso: /thepit colocaritem <slot> <qtd> <chance>"));
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            player.sendMessage(mm.deserialize("<#FF0000>Voce precisa estar segurando um item!"));
            return;
        }

        int slot, qtd, chance;
        try {
            slot   = Integer.parseInt(args[1]);
            qtd    = Integer.parseInt(args[2]);
            chance = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            player.sendMessage(mm.deserialize("<#FF0000>Valores invalidos!"));
            return;
        }
        if (slot < 0 || slot > 40) {
            player.sendMessage(mm.deserialize("<#FF0000>Slot invalido (0-40)!"));
            return;
        }

        plugin.getKitLootManager().addEntry(slot, hand.clone(), qtd, chance);
        player.sendMessage(mm.deserialize(
                "<#10fc46>Adicionado ao slot <#fcc850>" + slot
                + " <#10fc46>com sucesso! (qtd " + qtd + ", " + chance + "%)"));
    }

    private void handleRemoverItem(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(mm.deserialize("<#fcc850>Uso: /thepit removeritem <slot|all>"));
            return;
        }
        if (args[1].equalsIgnoreCase("all")) {
            plugin.getKitLootManager().clearAll();
            sender.sendMessage(mm.deserialize("<#10fc46>Loot do kit limpo (todos os slots)!"));
            return;
        }
        int slot;
        try { slot = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) {
            sender.sendMessage(mm.deserialize("<#FF0000>Slot invalido!"));
            return;
        }
        plugin.getKitLootManager().clearSlot(slot);
        sender.sendMessage(mm.deserialize(
                "<#10fc46>Slot <#fcc850>" + slot + " <#10fc46>limpo!"));
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(mm.deserialize("<#efa600><bold>ThePit Admin:"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/thepit reset <#a4a4a4>- Zera dinheiro/ender chest/inventario e da rekit"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/thepit resetkillsall <#a4a4a4>- Reseta kills/deaths de todos"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/thepit colocaritem <slot> <qtd> <chance> <#a4a4a4>- Adiciona item ao kit"));
        sender.sendMessage(mm.deserialize("  <#fcc850>/thepit removeritem <slot|all> <#a4a4a4>- Remove loot do kit"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("psdk.thepit")) return List.of();

        if (args.length == 1) {
            return List.of("reset", "resetkillsall", "colocaritem", "removeritem").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("removeritem")) {
            List<String> opts = new ArrayList<>();
            opts.add("all");
            for (int i = 0; i <= 40; i++) opts.add(String.valueOf(i));
            return opts.stream().filter(s -> s.startsWith(args[1])).toList();
        }
        return List.of();
    }
}
