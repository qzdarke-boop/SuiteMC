package com.rede.wins.paper;

import com.rede.wins.paper.cache.LocalWinsCache;
import com.rede.wins.paper.command.TopWinsCommand;
import com.rede.wins.paper.command.WinsForwardCommand;
import com.rede.wins.paper.display.NametagRefresher;
import com.rede.wins.paper.migrate.LegacyMigrator;
import com.rede.wins.paper.network.PaperNetwork;
import com.rede.wins.paper.placeholder.WinsExpansion;
import com.rede.wins.paper.topboard.TopWinsListener;
import com.rede.wins.paper.topboard.TopWinsManager;
import com.rede.wins.paper.topboard.TopWinsPlayerListener;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinsPaper extends JavaPlugin {
    private LocalWinsCache cache;
    private PaperNetwork network;
    private NametagRefresher nametagRefresher;
    private TopWinsManager topWinsManager;
    private WinsExpansion expansion;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        cache = new LocalWinsCache();
        nametagRefresher = new NametagRefresher(this);
        topWinsManager = new TopWinsManager(this);
        network = new PaperNetwork(this);

        WinsForwardCommand forward = new WinsForwardCommand(this);
        getCommand("wins").setExecutor(forward);
        getCommand("wins").setTabCompleter(forward);

        TopWinsCommand topCommand = new TopWinsCommand(this);
        getCommand("settopwins").setExecutor(topCommand);
        getCommand("removetopwins").setExecutor(topCommand);
        getCommand("topwins").setExecutor(topCommand);
        getCommand("topwins").setTabCompleter(topCommand);

        Bukkit.getPluginManager().registerEvents(new TopWinsListener(this), this);
        Bukkit.getPluginManager().registerEvents(new TopWinsPlayerListener(this), this);

        topWinsManager.start();
        network.start();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            expansion = new WinsExpansion(this);
            expansion.register();
        } else {
            getLogger().warning("PlaceholderAPI nao encontrado. %wins% nao sera registrado.");
        }

        Bukkit.getScheduler().runTaskLater(this, () -> new LegacyMigrator(this).tryMigrate(), 40L);
        getLogger().info("WinsPaper conectado ao sistema global de Wins.");
    }

    @Override
    public void onDisable() {
        if (expansion != null && expansion.isRegistered()) {
            expansion.unregister();
        }
        if (topWinsManager != null) topWinsManager.shutdown();
        if (network != null) network.shutdown();
    }

    public LocalWinsCache getCache() { return cache; }
    public PaperNetwork getNetwork() { return network; }
    public NametagRefresher getNametagRefresher() { return nametagRefresher; }
    public TopWinsManager getTopWinsManager() { return topWinsManager; }
}
