package com.psdk.colina;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import com.psdk.util.ClanText;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class ColinaManager {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;
    private String world;
    private double x, y, z;
    private String dono = "Sem Dono";
    private boolean active;

    public ColinaManager(PSDK plugin) {
        this.plugin = plugin;
        load();
        if (active) startTasks();
    }

    private void load() {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                .prepareStatement("SELECT * FROM colina WHERE id = 'main'");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                world = rs.getString("world");
                x = rs.getDouble("x");
                y = rs.getDouble("y");
                z = rs.getDouble("z");
                dono = rs.getString("dono");
                active = world != null && !world.isEmpty();
                if (active) plugin.getLogger().info("Colina carregada em " + world + " " + x + ", " + y + ", " + z);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao carregar colina", e);
        }
    }

    public void setLocation(Location loc) {
        this.world = loc.getWorld().getName();
        this.x = loc.getX();
        this.y = loc.getY();
        this.z = loc.getZ();
        this.dono = "Sem Dono";
        this.active = true;
        save();
        startTasks();
    }

    public void remove() {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                .prepareStatement("DELETE FROM colina WHERE id = 'main'")) {
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover colina", e);
        }
        this.active = false;
        this.world = null;
        this.dono = "Sem Dono";
    }

    private void save() {
        String sql = "INSERT OR REPLACE INTO colina (id, world, x, y, z, dono) VALUES ('main', ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, world);
            ps.setDouble(2, x);
            ps.setDouble(3, y);
            ps.setDouble(4, z);
            ps.setString(5, dono);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao salvar colina", e);
        }
    }

    private static final double RADIUS = 51.0;
    private static final double RADIUS_SQ = RADIUS * RADIUS;
    private static final double HEIGHT = 3.0;

    public boolean isInside(Location loc) {
        if (!active || loc.getWorld() == null) return false;
        if (!loc.getWorld().getName().equals(world)) return false;
        double lx = loc.getX(), ly = loc.getY(), lz = loc.getZ();
        double dx = lx - x, dz = lz - z;
        return (dx * dx + dz * dz) <= RADIUS_SQ
                && ly >= y && ly <= (y + HEIGHT);
    }

    private void startTasks() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!active) { cancel(); return; }
                checkPlayers();
            }
        }.runTaskTimer(plugin, 100L, 100L);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!active) { cancel(); return; }
                broadcastStatus();
            }
        }.runTaskTimer(plugin, 1200L, 1200L);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!active) { cancel(); return; }
                spawnParticles();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void checkPlayers() {
        List<Player> inside = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead()) continue;
            if (isInside(p.getLocation())) inside.add(p);
        }

        if (inside.size() == 1) {
            Player owner = inside.getFirst();
            dono = owner.getName();
            plugin.getEconomyManager().addCoins(owner.getUniqueId(), owner.getName(), 50);
            owner.sendActionBar(mm.deserialize("<#fcc850><bold>+50 coins</bold> <#a4a4a4>(Dono da Colina!)"));
        } else if (inside.size() > 1) {
            dono = "Disputa!";
            for (Player p : inside) {
                p.sendActionBar(mm.deserialize("<#e22c27>Disputa na colina! <#a4a4a4>Elimine os outros para ganhar coins!"));
            }
        } else {
            dono = "Sem Dono";
        }
    }

    private String resolveTag(String playerName) {
        Player online = Bukkit.getPlayerExact(playerName);
        if (online == null) return playerName;
        return ClanText.resolvePlayerTag(online);
    }

    private void broadcastStatus() {
        if (dono.equals("Sem Dono")) return;

        if (!dono.equals("Disputa!")) {
            String tag = resolveTag(dono);
            plugin.getServer().sendMessage(mm.deserialize(
                    "\n" +
                    "\n" +
                    "\n  <#cbd1d7>O jogador <reset>" + tag + " <#cbd1d7>está dominando!" +
                    "\n  <#cbd1d7>Vá à colina e <#e22c27>elimine <#cbd1d7>ele!" +
                    "\n" +
                    "\n"));
        } else {
            plugin.getServer().sendMessage(mm.deserialize(
                    "\n" +
                    "\n" +
                    "\n  <#cbd1d7>Há uma <#e22c27><bold>disputa</bold> <#cbd1d7>na colina!" +
                    "\n  <#cbd1d7>Batalhe e ganhe a disputa! <#e22c27>Elimine os outros jogadores para ganhar coins!" +
                    "\n" +
                    "\n"));
        }
    }

    private static final int PARTICLE_POINTS = 200;

    private void spawnParticles() {
        World w = Bukkit.getWorld(world);
        if (w == null) return;

        Location center = new Location(w, x, y, z);
        boolean hasNearby = false;
        double viewDistSq = (RADIUS + 32) * (RADIUS + 32);
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(center) < viewDistSq) {
                hasNearby = true;
                break;
            }
        }
        if (!hasNearby) return;

        double py = y + 1;
        Particle.DustOptions dust = new Particle.DustOptions(Color.RED, 1.0f);

        for (int i = 0; i < PARTICLE_POINTS; i++) {
            double angle = 2 * Math.PI * i / PARTICLE_POINTS;
            double px = x + RADIUS * Math.cos(angle);
            double pz = z + RADIUS * Math.sin(angle);
            w.spawnParticle(Particle.DUST, new Location(w, px, py, pz), 1, dust);
        }
    }

    public String getDono() { return dono; }
    public boolean isActive() { return active; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public String getWorldName() { return world; }
}