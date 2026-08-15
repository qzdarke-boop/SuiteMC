package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.util.NumberUtil;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StatsCommand implements CommandExecutor, TabCompleter {

    private static final boolean HAS_PAPI = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;

    private static final String GRAY = "§7";
    private static final String DARK_GRAY = "§8";
    private static final String WHITE = "§f";
    private static final String TITLE = hex("#FFCF00");
    private static final String ORANGE = hex("#FF9100");
    private static final String GREEN = hex("#37FF00");
    private static final String RED = hex("#FF0000");
    private static final String TOKEN = hex("#FFCF00");

    private static final Pattern AMP_HEX = Pattern.compile("(?i)&#([0-9a-f]{6})");
    private static final Pattern SECTION_HEX = Pattern.compile("(?i)§#([0-9a-f]{6})");
    private static final Pattern MM_HEX = Pattern.compile("(?i)<#([0-9a-f]{6})>");
    private static final Pattern MM_COLOR_HEX = Pattern.compile("(?i)<color:#([0-9a-f]{6})>");

    private final PSDK plugin;

    public StatsCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(RED + "Esse comando é apenas para jogadores.");
            return true;
        }

        Player target = player;
        if (args.length >= 1) {
            if (!player.hasPermission("psdk.thepit")) {
                player.sendMessage(RED + "Você não tem permissão para ver estatísticas de outros jogadores!");
                return true;
            }
            target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                player.sendMessage(RED + "O jogador não foi encontrado.");
                return true;
            }
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(target);
        if (data == null) {
            player.sendMessage(RED + "Dados não encontrados.");
            return true;
        }

        LevelManager lm = plugin.getLevelManager();
        int level = lm.getLevel(data.getKills());
        int nextKills = lm.killsForNextLevel(level);
        int currentLevelKills = lm.killsForLevel(level);
        int progressKills = Math.max(0, data.getKills() - currentLevelKills);
        int neededKills = Math.max(1, nextKills - currentLevelKills);
        double coins = plugin.getEconomyManager().getCoins(target.getUniqueId());
        double tokens = plugin.getEconomyManager().getTokens(target.getUniqueId());

        String coinAmount = NumberUtil.abbrev(coins);
        String tokenAmount = NumberUtil.abbrev(tokens);
        int percent = Math.max(0, Math.min(100, (int) Math.round((progressKills * 100.0) / neededKills)));

        // Máximo de 7 linhas: cabe inteiro no chat mostrado pelo jogador.
        player.sendMessage(DARK_GRAY + "§m────────" + "§r " + TITLE + "§lESTATÍSTICAS" + DARK_GRAY + " §m────────");
        player.sendMessage(DARK_GRAY + "» " + WHITE + resolvePlayerTag(target));
        player.sendMessage(ORANGE + "Combate " + DARK_GRAY + "• " + GRAY + "Level " + TITLE + level
                + DARK_GRAY + " • " + GRAY + "Kills " + GREEN + data.getKills()
                + DARK_GRAY + " • " + GRAY + "Mortes " + RED + data.getDeaths());
        player.sendMessage(ORANGE + "Economia " + DARK_GRAY + "• " + GRAY + "Coins " + GREEN + "$" + coinAmount
                + DARK_GRAY + " • " + GRAY + "Tokens " + TOKEN + "⬤" + tokenAmount);
        player.sendMessage(ORANGE + "Progresso " + DARK_GRAY + "• " + GRAY + progressKills + DARK_GRAY + "/" + TITLE + neededKills
                + GRAY + " kills para o próximo level");
        player.sendMessage(buildProgressBar(progressKills, neededKills) + DARK_GRAY + " • " + GRAY + percent + "%");
        player.sendMessage(DARK_GRAY + "§m────────────────────────────");
        return true;
    }

    private String buildProgressBar(int progress, int needed) {
        final int length = 12;
        int filled = (int) Math.round((double) progress * length / Math.max(1, needed));
        filled = Math.max(0, Math.min(length, filled));

        StringBuilder out = new StringBuilder(DARK_GRAY).append('[').append(GREEN);
        for (int i = 0; i < filled; i++) out.append('■');
        out.append(DARK_GRAY);
        for (int i = filled; i < length; i++) out.append('■');
        return out.append(DARK_GRAY).append(']').toString();
    }

    private String resolvePlayerTag(Player player) {
        if (!HAS_PAPI) return player.getName();

        String prefix = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix%");
        String suffix = PlaceholderAPI.setPlaceholders(player, "%luckperms_suffix%");
        String name = player.getName();
        if (prefix == null) prefix = "";
        if (suffix == null) suffix = "";

        suffix = suffix.replace("%player_name%", name).replace("%player%", name);
        prefix = prefix.replace("%player_name%", name).replace("%player%", name);

        String raw = prefix + suffix;
        if (!raw.contains(name)) raw = prefix + name + suffix;
        return toLegacy(raw);
    }

    private static String toLegacy(String input) {
        if (input == null || input.isEmpty()) return "";
        String text = replaceHex(input, AMP_HEX);
        text = replaceHex(text, SECTION_HEX);
        text = replaceHex(text, MM_HEX);
        text = replaceHex(text, MM_COLOR_HEX);

        text = text
                .replaceAll("(?i)</?color>", "")
                .replaceAll("(?i)<!italic>", "")
                .replaceAll("(?i)</?italic>", "")
                .replaceAll("(?i)<bold>", "§l")
                .replaceAll("(?i)</bold>", "§r")
                .replaceAll("(?i)<reset>", "§r")
                .replaceAll("(?i)<red>", "§c")
                .replaceAll("(?i)<gray>", "§7")
                .replaceAll("(?i)<dark_gray>", "§8")
                .replaceAll("(?i)<white>", "§f")
                .replaceAll("(?i)<yellow>", "§e")
                .replaceAll("(?i)<gold>", "§6")
                .replaceAll("(?i)<green>", "§a")
                .replaceAll("(?i)<dark_red>", "§4");

        return text.replaceAll("(?i)&([0-9A-FK-OR])", "§$1");
    }

    private static String replaceHex(String input, Pattern pattern) {
        Matcher matcher = pattern.matcher(input);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(hex("#" + matcher.group(1))));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String hex(String value) {
        String h = value == null ? "FFFFFF" : value.replace("#", "").replace("&", "");
        if (h.length() != 6) return "§f";
        StringBuilder out = new StringBuilder("§x");
        for (char c : h.toUpperCase(Locale.ROOT).toCharArray()) out.append('§').append(c);
        return out.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("psdk.thepit")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
