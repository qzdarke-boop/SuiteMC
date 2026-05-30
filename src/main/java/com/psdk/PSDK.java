package com.psdk;

// database
import com.psdk.chat.*;
import com.psdk.database.DatabaseManager;
// economy
import com.psdk.economy.EconomyManager;
import com.psdk.economy.CoinsCommand;
import com.psdk.economy.ReaisCommand;
import com.psdk.economy.EcoCommand;
// crates
import com.psdk.crates.CrateManager;
import com.psdk.crates.KeyManager;
import com.psdk.crates.HologramManager;
import com.psdk.crates.CrateBlockListener;
import com.psdk.crates.CrateGUIListener;
import com.psdk.crates.HologramInteractListener;
import com.psdk.crates.KeyActivateListener;
import com.psdk.crates.CaixaCommand;
import com.psdk.crates.CaixasCommand;
import com.psdk.crates.SetCratesCommand;
import com.psdk.crates.CratesExpansion;
// thepit
import com.psdk.thepit.ArenaManager;
import com.psdk.thepit.PlayerDataManager;
import com.psdk.thepit.LevelManager;
import com.psdk.thepit.KitManager;
import com.psdk.thepit.KitLootManager;
import com.psdk.thepit.CombatManager;
import com.psdk.thepit.ArenaWandListener;
import com.psdk.thepit.BlockMineListener;
import com.psdk.thepit.CombatCommandListener;
import com.psdk.thepit.CombatListener;
import com.psdk.thepit.PlayerSessionListener;
import com.psdk.thepit.ArenaCommand;
import com.psdk.thepit.KillsCommand;
import com.psdk.thepit.SetSpawnCommand;
import com.psdk.thepit.SetDeathCommand;
import com.psdk.thepit.SpawnCommand;
import com.psdk.thepit.StatsCommand;
import com.psdk.thepit.ThePitCommand;
import com.psdk.thepit.TutorialCommand;
import com.psdk.thepit.TntListener;
import com.psdk.thepit.TutorialGUIListener;
import com.psdk.thepit.ThePitExpansion;
// region
import com.psdk.region.RegionManager;
import com.psdk.region.RegionCommand;
import com.psdk.region.RegionProtectionListener;
import com.psdk.region.RegionWandListener;
// shop
import com.psdk.shop.ShopManager;
import com.psdk.shop.ShopGUIListener;
import com.psdk.shop.ShopCommand;
// colina
import com.psdk.colina.ColinaManager;
import com.psdk.colina.DonoColinaCommand;
import com.psdk.colina.RemoverColinaCommand;
import com.psdk.colina.SetarColinaCommand;
// afk
import com.psdk.afk.AfkManager;
import com.psdk.afk.AfkCommand;
import com.psdk.afk.SetAfkCommand;
import com.psdk.afk.AfkListener;
// pitems
import com.psdk.pitems.PSDKItemExpireTask;
import com.psdk.pitems.PSDKItems;
import com.psdk.pitems.PSDKItemListener;
import com.psdk.pitems.PItemCommand;
// util
import com.psdk.util.WandUtils;
import com.psdk.util.EnderChestCommand;
// social
import com.psdk.social.SociasCommand;
import com.psdk.social.DiscordCommand;
// chat
import com.psdk.chat.AnnouncementManager;
// settings
import com.psdk.settings.SettingsManager;
import com.psdk.settings.SettingsCommand;
import com.psdk.settings.SettingsGUIListener;
// clan
import com.psdk.clan.ClanManager;
import com.psdk.clan.ClanCommand;
import com.psdk.clan.ClanGUIListener;
import com.psdk.clan.ClanChatInputListener;
import com.psdk.clan.ClanChatCommand;
// staff
import com.psdk.staff.StaffManager;
import com.psdk.staff.StaffCommand;
import com.psdk.staff.StaffChatCommand;
import com.psdk.staff.StaffCommandLogListener;
import com.psdk.staff.StaffMenuListener;
import com.psdk.staff.StaffInvseeListener;
// tops
import com.psdk.thepit.TopsCommand;
import com.psdk.thepit.TopsGUIListener;
import com.psdk.thepit.BlockStatsListener;
// vault
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.*;
import java.util.logging.Level;

public final class PSDK extends JavaPlugin {

    private static PSDK instance;

    private DatabaseManager databaseManager;
    private EconomyManager economyManager;
    private Economy economy;
    private CrateManager crateManager;
    private KeyManager keyManager;
    private HologramManager hologramManager;
    private PlayerDataManager playerDataManager;
    private KitLootManager kitLootManager;
    private LevelManager levelManager;
    private ArenaManager arenaManager;
    private KitManager kitManager;
    private CombatManager combatManager;
    private RegionManager regionManager;
    private ShopManager shopManager;
    private ColinaManager colinaManager;
    private AfkManager afkManager;
    private ShopGUIListener shopGUIListener;
    private ChatManager chatManager;
    private SpyCommand spyCommand;
    private SettingsManager settingsManager;
    private ClanManager clanManager;
    private ClanChatInputListener clanChatInputListener;
    private StaffManager staffManager;
    private Location cratesSpawn;
    private Location spawnLocation;
    private Location deathSpawnLocation;

    @Override
    public void onEnable() {
        instance = this;

        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            getLogger().severe("Falha ao inicializar banco de dados! Desabilitando plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        economyManager = new EconomyManager(this);
        setupEconomy();

        WandUtils.init(this);
        PSDKItems.init();

        crateManager = new CrateManager(this);
        crateManager.loadAll();

        keyManager = new KeyManager(this);

        hologramManager = new HologramManager(this, crateManager);
        hologramManager.spawnAll();

        playerDataManager = new PlayerDataManager(this);
        kitLootManager = new KitLootManager(this);
        levelManager = new LevelManager(this);
        arenaManager = new ArenaManager(this);
        kitManager = new KitManager(this);
        combatManager = new CombatManager(this);
        regionManager = new RegionManager(this);
        shopManager = new ShopManager();
        colinaManager = new ColinaManager(this);
        afkManager = new AfkManager(this);

        arenaManager.loadArena();
        loadCratesSpawn();
        loadSpawnLocation();
        loadDeathSpawnLocation();

        chatManager = new ChatManager();
        spyCommand = new SpyCommand();
        settingsManager = new SettingsManager(this);
        clanManager = new ClanManager(this);
        clanChatInputListener = new ClanChatInputListener(this);
        staffManager = new StaffManager(this);

        registerCommands();
        registerListeners();
        startTasks();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new CratesExpansion(this).register();
            new ThePitExpansion(this).register();
            getLogger().info("PlaceholderAPI integrado.");
        }

        getLogger().info("PSDK v" + getDescription().getVersion() + " iniciado com sucesso!");
    }

    @Override
    public void onDisable() {
        if (hologramManager != null) hologramManager.despawnAll();
        if (playerDataManager != null) playerDataManager.saveAllPlayers();
        if (arenaManager != null) arenaManager.saveArena();
        if (databaseManager != null) databaseManager.close();
    }

    private void registerCommands() {
        registerCmd("caixa",  new CaixaCommand(this));
        registerCmd("arena",  new ArenaCommand(this));
        registerCmd("thepit", new ThePitCommand(this));
        registerCmd("spawn",  new SpawnCommand(this));
        registerCmd("setspawn", new SetSpawnCommand(this));
        registerCmd("reais",  new ReaisCommand(this));
        registerCmd("coins",  new CoinsCommand(this));
        registerCmd("eco",    new EcoCommand(this));
        registerCmd("stats",  new StatsCommand(this));
        registerCmd("kills",  new KillsCommand(this));
        registerCmd("regiao", new RegionCommand(this));
        registerCmd("pitem",  new PItemCommand(this));
        registerCmd("shop",   new ShopCommand(this));
        registerCmd("setarcolina", new SetarColinaCommand(this));
        registerCmd("removercolina", new RemoverColinaCommand(this));
        registerCmd("donocolina", new DonoColinaCommand(this));
        registerCmd("caixas", new CaixasCommand(this));
        registerCmd("setcrates", new SetCratesCommand(this));
        registerCmd("tutorial", new TutorialCommand(this));
        registerCmd("afk", new AfkCommand(this));
        registerCmd("setafk", new SetAfkCommand(this));
        registerCmd("setdeath", new SetDeathCommand(this));
        registerCmd("tell", new TellCommand(spyCommand));
        registerCmd("reply", new TellCommand(spyCommand));
        registerCmd("say", new SayCommand(this));
        registerCmd("saytoggle", new SayToggleCommand(this));
        registerCmd("chatclear", new ChatClearCommand(this));
        registerCmd("lastmsg", new LastMsgCommand(this));
        registerCmd("lockchat", new LockCommand(this));
        registerCmd("openchat", new OpenCommand(this));
        registerCmd("spy", spyCommand);
        registerCmd("anunciar", new AnnounceCommand(this));
        registerCmd("settings", new SettingsCommand(this));
        registerCmd("clan", new ClanCommand(this));
        registerCmd("c", new ClanChatCommand(this));
        registerCmd("staff", new StaffCommand(this));
        registerCmd("sc", new StaffChatCommand());
        registerCmd("tops", new TopsCommand(this));
        registerCmd("ec", new EnderChestCommand());
        registerCmd("socias", new SociasCommand());
        registerCmd("discord", new DiscordCommand());
    }

    private void registerCmd(String name, Object handler) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) return;
        if (handler instanceof org.bukkit.command.CommandExecutor exec) cmd.setExecutor(exec);
        if (handler instanceof org.bukkit.command.TabCompleter tab) cmd.setTabCompleter(tab);
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new KeyActivateListener(this), this);
        getServer().getPluginManager().registerEvents(new CrateBlockListener(this), this);
        getServer().getPluginManager().registerEvents(new HologramInteractListener(this), this);
        getServer().getPluginManager().registerEvents(new CrateGUIListener(this), this);

        getServer().getPluginManager().registerEvents(new PlayerSessionListener(this), this);
        getServer().getPluginManager().registerEvents(new BlockMineListener(this), this);
        getServer().getPluginManager().registerEvents(new BlockStatsListener(this), this);
        getServer().getPluginManager().registerEvents(new TntListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatCommandListener(this), this);
        getServer().getPluginManager().registerEvents(new ArenaWandListener(this), this);
        getServer().getPluginManager().registerEvents(new TutorialGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new AfkListener(this), this);

        getServer().getPluginManager().registerEvents(new PSDKItemListener(this), this);
        getServer().getPluginManager().registerEvents(new RegionWandListener(this), this);
        getServer().getPluginManager().registerEvents(new RegionProtectionListener(this), this);

        shopGUIListener = new ShopGUIListener(this);
        getServer().getPluginManager().registerEvents(shopGUIListener, this);

        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(new JoinLeaveListener(this), this);
        getServer().getPluginManager().registerEvents(new SettingsGUIListener(this), this);
        getServer().getPluginManager().registerEvents(new ClanGUIListener(this), this);
        getServer().getPluginManager().registerEvents(clanChatInputListener, this);
        getServer().getPluginManager().registerEvents(new StaffCommandLogListener(this), this);
        getServer().getPluginManager().registerEvents(new StaffMenuListener(), this);
        getServer().getPluginManager().registerEvents(new StaffInvseeListener(), this);
        getServer().getPluginManager().registerEvents(new TopsGUIListener(), this);
    }

    private void startTasks() {
        new PSDKItemExpireTask(this).start();
    }

    private void setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) return;
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) {
            economy = rsp.getProvider();
            if (economy != null) getLogger().info("Vault/Economy integrado.");
        }
    }

    public static PSDK getInstance() { return instance; }
    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public Economy getEconomy() { return economy; }
    public boolean hasEconomy() { return economy != null; }
    public CrateManager getCrateManager() { return crateManager; }
    public KeyManager getKeyManager() { return keyManager; }
    public HologramManager getHologramManager() { return hologramManager; }
    public ArenaManager getArenaManager() { return arenaManager; }
    public LevelManager getLevelManager() { return levelManager; }
    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }
    public KitManager getKitManager() { return kitManager; }
    public KitLootManager getKitLootManager() { return kitLootManager; }
    public CombatManager getCombatManager() { return combatManager; }
    public RegionManager getRegionManager() { return regionManager; }
    public ShopManager getShopManager() { return shopManager; }
    public ColinaManager getColinaManager() { return colinaManager; }
    public AfkManager getAfkManager() { return afkManager; }
    public ShopGUIListener getShopGUIListener() { return shopGUIListener; }
    public ChatManager getChatManager() { return chatManager; }
    public SettingsManager getSettingsManager() { return settingsManager; }
    public ClanManager getClanManager() { return clanManager; }
    public ClanChatInputListener getClanChatInputListener() { return clanChatInputListener; }
    public StaffManager getStaffManager() { return staffManager; }

    public Location getCratesSpawn() { return cratesSpawn; }

    public Location getSpawnLocation() { return spawnLocation; }

    public Location getDeathSpawnLocation() { return deathSpawnLocation; }

    public void setSpawnLocation(Location loc) {
        this.spawnLocation = loc;
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "INSERT OR REPLACE INTO settings (key, value) VALUES ('spawn_location', ?)")) {
            ps.setString(1, loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," +
                    loc.getZ() + "," + loc.getYaw() + "," + loc.getPitch());
            ps.executeUpdate();
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao salvar spawn location", e);
        }
    }

    public void setDeathSpawnLocation(Location loc) {
        this.deathSpawnLocation = loc;
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "INSERT OR REPLACE INTO settings (key, value) VALUES ('death_spawn_location', ?)")) {
            ps.setString(1, loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," +
                    loc.getZ() + "," + loc.getYaw() + "," + loc.getPitch());
            ps.executeUpdate();
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao salvar death spawn location", e);
        }
    }

    public void setCratesSpawn(Location loc) {
        this.cratesSpawn = loc;
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "INSERT OR REPLACE INTO settings (key, value) VALUES ('crates_spawn', ?)")) {
            ps.setString(1, loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," +
                    loc.getZ() + "," + loc.getYaw() + "," + loc.getPitch());
            ps.executeUpdate();
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao salvar crates spawn", e);
        }
    }

    private void loadCratesSpawn() {
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "SELECT value FROM settings WHERE key = 'crates_spawn'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String[] p = rs.getString("value").split(",");
                if (p.length >= 6) {
                    World w = Bukkit.getWorld(p[0]);
                    if (w != null) {
                        cratesSpawn = new Location(w,
                                Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                                Float.parseFloat(p[4]), Float.parseFloat(p[5]));
                    }
                }
            }
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao carregar crates spawn", e);
        }
    }

    private void loadSpawnLocation() {
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "SELECT value FROM settings WHERE key = 'spawn_location'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String[] p = rs.getString("value").split(",");
                if (p.length >= 6) {
                    World w = Bukkit.getWorld(p[0]);
                    if (w != null) {
                        spawnLocation = new Location(w,
                                Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                                Float.parseFloat(p[4]), Float.parseFloat(p[5]));
                    }
                }
            }
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao carregar spawn location", e);
        }
    }

    private void loadDeathSpawnLocation() {
        try (PreparedStatement ps = databaseManager.getConnection().prepareStatement(
                "SELECT value FROM settings WHERE key = 'death_spawn_location'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String[] p = rs.getString("value").split(",");
                if (p.length >= 6) {
                    World w = Bukkit.getWorld(p[0]);
                    if (w != null) {
                        deathSpawnLocation = new Location(w,
                                Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                                Float.parseFloat(p[4]), Float.parseFloat(p[5]));
                    }
                }
            }
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Erro ao carregar death spawn location", e);
        }
    }
}
