package com.rede.wins.proxy;

import com.google.inject.Inject;
import com.rede.wins.proxy.command.WinsCommand;
import com.rede.wins.proxy.config.ConfigManager;
import com.rede.wins.proxy.network.NetworkHub;
import com.rede.wins.proxy.resolve.PlayerResolver;
import com.rede.wins.proxy.storage.LegacyImporter;
import com.rede.wins.proxy.storage.WinsRepository;
import com.rede.wins.proxy.storage.WinsService;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.time.Duration;

@Plugin(
        id = "winsproxy",
        name = "WinsProxy",
        version = "1.0.0",
        description = "Sistema global de Wins da rede",
        authors = {"Rede"}
)
public final class WinsProxy {
    private final ProxyServer proxy;
    private final Logger logger;
    private final Path dataDirectory;

    private ConfigManager config;
    private WinsRepository repository;
    private WinsService service;
    private PlayerResolver resolver;
    private LegacyImporter importer;
    private NetworkHub network;
    private WinsCommand command;

    @Inject
    public WinsProxy(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onInit(ProxyInitializeEvent event) {
        logger.info("WinsProxy iniciando...");
        config = new ConfigManager(this);
        config.load();

        repository = new WinsRepository(this);
        repository.open();
        service = new WinsService(this, repository);
        service.load();

        resolver = new PlayerResolver(this);
        importer = new LegacyImporter(this);
        command = new WinsCommand(this);
        network = new NetworkHub(this);
        network.start();

        CommandManager commands = proxy.getCommandManager();
        commands.register(commands.metaBuilder("wins").plugin(this).build(), command);

        long saveSeconds = Math.max(30, config.getInt("storage.auto-save-interval", 300));
        proxy.getScheduler().buildTask(this, network::publishSnapshot)
                .repeat(Duration.ofSeconds(saveSeconds))
                .schedule();

        logger.info("WinsProxy pronto. {} jogadores com wins.", service.listAll().size());
    }

    @Subscribe
    public void onShutdown(ProxyShutdownEvent event) {
        if (network != null) network.shutdown();
        if (repository != null) repository.close();
    }

    public void reload() {
        config.load();
        network.publishSnapshot();
    }

    public ProxyServer getProxy() { return proxy; }
    public Logger getLogger() { return logger; }
    public Path getDataDirectory() { return dataDirectory; }
    public ConfigManager getConfig() { return config; }
    public WinsRepository getRepository() { return repository; }
    public WinsService getService() { return service; }
    public PlayerResolver getResolver() { return resolver; }
    public LegacyImporter getImporter() { return importer; }
    public NetworkHub getNetwork() { return network; }
    public WinsCommand getCommand() { return command; }
}
