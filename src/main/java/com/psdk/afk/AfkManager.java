package com.psdk.afk;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class AfkManager {

    public static final String AFK_WORLD = "afk";
    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final long FARM_INTERVAL_SECONDS = 60;

    private static final int[] COIN_TIERS = {25, 20, 15, 10, 5};
    private static final String[] TIER_PERMS = {
            "psdk.afkcoins25", "psdk.afkcoins20", "psdk.afkcoins15",
            "psdk.afkcoins10", "psdk.afkcoins5"
    };

    private final PSDK plugin;
    private final Set<UUID> afkPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> secondsElapsed = new ConcurrentHashMap<>();
    private Location afkSpawn;

    public AfkManager(PSDK plugin) {
        this.plugin = plugin;
        loadAfkSpawn();
        startFarmTask();
    }

    public boolean isAfk(Player player) {
        return player != null && afkPlayers.contains(player.getUniqueId());
    }

    public boolean isAfk(UUID uuid) {
        return afkPlayers.contains(uuid);
    }

    public void setAfk(Player player) {
        afkPlayers.add(player.getUniqueId());
        secondsElapsed.put(player.getUniqueId(), 0);
    }

    public void removeAfk(Player player) {
        afkPlayers.remove(player.getUniqueId());
        secondsElapsed.remove(player.getUniqueId());
    }

    public void removeAfk(UUID uuid) {
        afkPlayers.remove(uuid);
        secondsElapsed.remove(uuid);
    }

    public Location getAfkSpawn() {
        return afkSpawn;
    }

    public void setAfkSpawn(Location loc) {
        this.afkSpawn = loc;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT OR REPLACE INTO settings (key, value) VALUES ('afk_spawn', ?)")) {
            ps.setString(1, loc.getWorld().getName() + "," + loc.getX() + "," + loc.getY() + "," +
                    loc.getZ() + "," + loc.getYaw() + "," + loc.getPitch());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao salvar afk spawn", e);
        }
    }

    public int getCoinsPerCycle(Player player) {
        for (int i = 0; i < TIER_PERMS.length; i++) {
            if (player.hasPermission(TIER_PERMS[i])) return COIN_TIERS[i];
        }
        return 1;
    }

    private void startFarmTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    UUID uuid = player.getUniqueId();
                    if (!afkPlayers.contains(uuid)) continue;
                    if (!isInAfkWorld(player)) continue;

                    int elapsed = secondsElapsed.getOrDefault(uuid, 0) + 1;
                    int coins = getCoinsPerCycle(player);
                    int remaining = (int) (FARM_INTERVAL_SECONDS - (elapsed % FARM_INTERVAL_SECONDS));

                    if (elapsed % FARM_INTERVAL_SECONDS == 0) {
                        plugin.getEconomyManager().addCoins(uuid, player.getName(), coins);
                        player.sendActionBar(mm.deserialize(
                                "<#efa600>Farmando Coins... <#a4a4a4>[<#fcc850><bold>+</bold>" + coins +
                                " coin" + (coins > 1 ? "s" : "") + "<#a4a4a4>]"));
                    } else {
                        player.sendActionBar(mm.deserialize(
                                "<#efa600>Farmando Coins... <#a4a4a4>[<#fcc850><bold>+</bold>" + coins +
                                " coin" + (coins > 1 ? "s" : "") +
                                " em " + remaining + "s<#a4a4a4>]"));
                    }

                    secondsElapsed.put(uuid, elapsed);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    public static boolean isInAfkWorld(Player player) {
        return player.getWorld().getName().equalsIgnoreCase(AFK_WORLD);
    }

    private void loadAfkSpawn() {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT value FROM settings WHERE key = 'afk_spawn'")) {
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String[] p = rs.getString("value").split(",");
                if (p.length >= 6) {
                    World w = Bukkit.getWorld(p[0]);
                    if (w != null) {
                        afkSpawn = new Location(w,
                                Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                                Float.parseFloat(p[4]), Float.parseFloat(p[5]));
                    }
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao carregar afk spawn", e);
        }
    }
}
