package com.rede.wins.paper.placeholder;

import com.rede.wins.common.TopWinsEntry;
import com.rede.wins.paper.WinsPaper;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WinsExpansion extends PlaceholderExpansion {
    private final WinsPaper plugin;

    public WinsExpansion(WinsPaper plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "wins";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Rede Eventos";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        return resolve(player, params);
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        return resolve(player, params);
    }

    private String resolve(OfflinePlayer player, String params) {
        if (player == null) return "";

        if (params == null || params.isEmpty() || params.equals("formatted") || params.equals("format") || params.equals("text")) {
            return formatWins(plugin.getCache().getWins(player.getUniqueId()));
        }

        if (params.equals("count")) {
            return String.valueOf(Math.max(0, plugin.getCache().getWins(player.getUniqueId())));
        }

        if (params.startsWith("top_")) {
            return resolveTop(params.substring(4));
        }

        if (params.equals("total_players")) {
            return String.valueOf(plugin.getCache().totalPlayers());
        }

        return null;
    }

    private String resolveTop(String arg) {
        try {
            int pos = Integer.parseInt(arg);
            TopWinsEntry entry = plugin.getCache().getTop(pos);
            if (entry == null) {
                String empty = plugin.getConfig().getString("top.empty-format", "&7#{position} --- &8- &70");
                return color(empty.replace("{position}", String.valueOf(pos)));
            }
            String format = plugin.getConfig().getString("top.format", "&e#{position} &f{player} &7- &e{wins} wins");
            return color(format
                    .replace("{position}", String.valueOf(pos))
                    .replace("{player}", entry.name)
                    .replace("{wins}", String.valueOf(entry.wins)));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String formatWins(int wins) {
        if (wins <= 0) {
            String noWins = plugin.getConfig().getString("placeholder.no-wins", "");
            if (noWins == null || noWins.isEmpty()) return "";
            return color(noWins);
        }
        String format = plugin.getConfig().getString("placeholder.has-wins", "&e{wins} Wins");
        return color(format.replace("{wins}", String.valueOf(wins)));
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
