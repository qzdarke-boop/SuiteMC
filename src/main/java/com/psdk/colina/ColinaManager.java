package com.psdk.colina;

import com.psdk.PSDK;
import com.psdk.vip.VipBonus;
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

public class ColinaManager implements org.bukkit.event.Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final long DEATH_GRACE_MS = 3000;   // quem morre não conta na colina por 3s
    private static final long JOIN_GRACE_MS = 5000;    // quem acabou de entrar não conta por 5s
    private static final double DEFAULT_RADIUS = 12.0; // raio padrão
    private static final double HEIGHT = 3.0;
    private static final int PARTICLE_POINTS = 200;

    private final PSDK plugin;
    private final Colina[] colinas;   // índice 0 -> id "1", índice 1 -> id "2"

    public ColinaManager(PSDK plugin) {
        this.plugin = plugin;
        
        org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getColina();
        boolean save = false;
        if (!config.contains("RECOMPENSA_COINS")) { config.set("RECOMPENSA_COINS", 50); save = true; }
        if (!config.contains("INTERVALO_PAGAMENTO_TICKS")) { config.set("INTERVALO_PAGAMENTO_TICKS", 100); save = true; }
        if (!config.contains("INTERVALO_BROADCAST_TICKS")) { config.set("INTERVALO_BROADCAST_TICKS", 1200); save = true; }
        if (!config.contains("MENSAGENS.BROADCAST_DOMINANDO")) { 
            config.set("MENSAGENS.BROADCAST_DOMINANDO", "\n  <#cbd1d7>O jogador <reset>{dono} <#cbd1d7>está dominando a colina!\n  <#cbd1d7>Vá até a colina e <#FF0000>elimine <#cbd1d7>ele!\n"); 
            save = true; 
        }
        if (!config.contains("MENSAGENS.BROADCAST_DISPUTA")) { 
            config.set("MENSAGENS.BROADCAST_DISPUTA", "\n  <#cbd1d7>Há uma <#FF0000><bold>disputa</bold> <#cbd1d7>na colina!\n  <#cbd1d7>Batalhe e ganhe a disputa! <#FF0000>Elimine<#cbd1d7> outros jogadores para ganhar coins!\n"); 
            save = true; 
        }
        if (!config.contains("MENSAGENS.REWARD_ACTIONBAR")) { 
            config.set("MENSAGENS.REWARD_ACTIONBAR", "<#fcc850><bold>+</bold>{coins} coins <#a4a4a4>(Dono da Colina!)"); 
            save = true; 
        }
        if (!config.contains("MENSAGENS.REWARD_DISPUTA")) { 
            config.set("MENSAGENS.REWARD_DISPUTA", "<#FF0000>Disputa na colina! <#a4a4a4>Elimine os outros para ganhar coins!"); 
            save = true; 
        }
        if (save) {
            try { config.save(new java.io.File(plugin.getDataFolder(), "colina.yml")); } catch (Exception ignored) {}
        }

        this.colinas = new Colina[]{ new Colina("1"), new Colina("2") };
        for (Colina c : colinas) {
            c.load();
            if (c.active) c.startTasks();
        }
    }

    private Colina byId(String id) {
        if ("1".equals(id)) return colinas[0];
        if ("2".equals(id)) return colinas[1];
        return null;
    }

    public boolean isValidId(String id) { return byId(id) != null; }

    // ── API por id ─────────────────────────────────────────────────────────────
    public void setLocation(String id, Location loc, double raio) {
        Colina c = byId(id);
        if (c != null) c.setLocation(loc, raio);
    }

    public void remove(String id) {
        Colina c = byId(id);
        if (c != null) c.remove();
    }

    public double getRadius(String id) {
        Colina c = byId(id);
        return c != null ? c.radius : DEFAULT_RADIUS;
    }

    public String getDono(String id) {
        Colina c = byId(id);
        return c != null ? c.dono : "Sem Dono";
    }

    public boolean isActive(String id) {
        Colina c = byId(id);
        return c != null && c.active;
    }

    public double getX(String id) { Colina c = byId(id); return c != null ? c.x : 0; }
    public double getY(String id) { Colina c = byId(id); return c != null ? c.y : 0; }
    public double getZ(String id) { Colina c = byId(id); return c != null ? c.z : 0; }
    public String getWorldName(String id) { Colina c = byId(id); return c != null ? c.world : null; }

    // ── Compatibilidade: métodos sem id apontam para a colina 1 / qualquer ativa ─
    public boolean isAnyActive() {
        for (Colina c : colinas) if (c.active) return true;
        return false;
    }
    public boolean isActive()   { return isAnyActive(); }
    public String getDono()     { return getDono("1"); }
    public double getRadius()   { return getRadius("1"); }
    public double getX()        { return getX("1"); }
    public double getY()        { return getY("1"); }
    public double getZ()        { return getZ("1"); }
    public String getWorldName(){ return getWorldName("1"); }

    // ── Eventos globais: repassados para as duas colinas ────────────────────────
    /** Quem morreu perde a colina na hora (não fica "dono" morto). */
    @org.bukkit.event.EventHandler
    public void onPlayerDeath(org.bukkit.event.entity.PlayerDeathEvent event) {
        long now = System.currentTimeMillis();
        for (Colina c : colinas) {
            c.lastDeath.put(event.getEntity().getUniqueId(), now);
            if (c.active) c.updateDono();
        }
    }

    /** Quem acabou de entrar NÃO vira dono na hora (grace de 5s). */
    @org.bukkit.event.EventHandler
    public void onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        long now = System.currentTimeMillis();
        for (Colina c : colinas) {
            c.lastJoin.put(event.getPlayer().getUniqueId(), now);
        }
    }

    @org.bukkit.event.EventHandler
    public void onPlayerQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        for (Colina c : colinas) {
            c.lastJoin.remove(event.getPlayer().getUniqueId());
            c.lastDeath.remove(event.getPlayer().getUniqueId());
        }
    }

    private String resolveTag(String playerName) {
        Player online = Bukkit.getPlayerExact(playerName);
        if (online == null) return playerName;
        return ClanText.resolvePlayerTag(online);
    }

    // ════════════════════════════════════════════════════════════════════════════
    //  Estado e comportamento de UMA colina.
    // ════════════════════════════════════════════════════════════════════════════
    private class Colina {

        private final String id;
        private String world;
        private double x, y, z;
        private volatile String dono = "Sem Dono";   // volatile: placeholder lê o valor mais fresco
        private boolean active;
        private double radius = DEFAULT_RADIUS;
        private final java.util.Map<java.util.UUID, Long> lastDeath = new java.util.concurrent.ConcurrentHashMap<>();
        private final java.util.Map<java.util.UUID, Long> lastJoin = new java.util.concurrent.ConcurrentHashMap<>();
        private final java.util.List<org.bukkit.scheduler.BukkitTask> tasks = new java.util.ArrayList<>();

        Colina(String id) { this.id = id; }

        private void load() {
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                    .prepareStatement("SELECT * FROM colina WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        world = rs.getString("WORLD");
                        x = rs.getDouble("X");
                        y = rs.getDouble("Y");
                        z = rs.getDouble("Z");
                        dono = rs.getString("DONO");
                        active = world != null && !world.isEmpty();
                        if (active) plugin.getLogger().info("Colina " + id + " carregada em " + world + " " + x + ", " + y + ", " + z);
                    }
                }
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Erro ao carregar colina " + id, e);
            }
            // Raio (guardado na tabela settings — evita migração de schema).
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                    .prepareStatement("SELECT value FROM settings WHERE key = ?")) {
                ps.setString(1, "colina_radius_" + id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) radius = Double.parseDouble(rs.getString("VALUE"));
                }
            } catch (Exception ignored) { /* sem raio salvo -> usa o padrão */ }
        }

        private void setLocation(Location loc, double raio) {
            this.world = loc.getWorld().getName();
            this.x = loc.getX();
            this.y = loc.getY();
            this.z = loc.getZ();
            this.radius = Math.max(2.0, Math.min(100.0, raio));
            this.dono = "Sem Dono";
            this.active = true;
            save();
            startTasks();
        }

        private void remove() {
            for (org.bukkit.scheduler.BukkitTask t : tasks) t.cancel();   // para o pagamento/particulas na hora
            tasks.clear();
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                    .prepareStatement("DELETE FROM colina WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Erro ao remover colina " + id, e);
            }
            this.active = false;
            this.world = null;
            this.dono = "Sem Dono";
        }

        private void save() {
            String sql = "INSERT OR REPLACE INTO colina (id, world, x, y, z, dono) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, world);
                ps.setDouble(3, x);
                ps.setDouble(4, y);
                ps.setDouble(5, z);
                ps.setString(6, dono);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Erro ao salvar colina " + id, e);
            }
            try (PreparedStatement ps = plugin.getDatabaseManager().getConnection()
                    .prepareStatement("INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)")) {
                ps.setString(1, "colina_radius_" + id);
                ps.setString(2, String.valueOf(radius));
                ps.executeUpdate();
            } catch (SQLException ignored) {}
        }

        private boolean isInside(Location loc) {
            if (!active || loc.getWorld() == null) return false;
            if (!loc.getWorld().getName().equalsIgnoreCase(world)) return false;
            double lx = loc.getX(), ly = loc.getY(), lz = loc.getZ();
            double dx = lx - x, dz = lz - z;
            return (dx * dx + dz * dz) <= (radius * radius)
                    && ly >= (y - 5.0) && ly <= (y + 10.0);
        }

        private void startTasks() {
            // Cancela as tasks anteriores: sem isso, rodar /setarcolina (ou recarregar)
            // mais de uma vez empilhava timers -> o dono ganhava 50 coins POR timer/ciclo.
            for (org.bukkit.scheduler.BukkitTask t : tasks) t.cancel();
            tasks.clear();

            // IMPORTANTE: cada corpo roda dentro de safe(...) com try/catch. Uma exceção
            // não tratada em uma BukkitRunnable repetitiva faz o Bukkit CANCELAR aquela
            // task para sempre — era o que congelava o "dono" em "Sem Dono" (o placeholder
            // parava de atualizar) enquanto a task de pagamento continuava dando coins.

            // DONO em tempo real (pro placeholder): recalcula só o nome a cada 0.1s, SEM pagar.
            tasks.add(new BukkitRunnable() {
                @Override
                public void run() {
                    if (!active) { cancel(); return; }
                    safe(Colina.this::updateDono);
                }
            }.runTaskTimer(plugin, 2L, 2L));

            org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getColina();
            long rewardTicks = config.getLong("INTERVALO_PAGAMENTO_TICKS", 100L);
            long broadcastTicks = config.getLong("INTERVALO_BROADCAST_TICKS", 1200L);

            // Pagamento do dono (ciclo lido do YAML)
            tasks.add(new BukkitRunnable() {
                @Override
                public void run() {
                    if (!active) { cancel(); return; }
                    safe(Colina.this::rewardCycle);
                }
            }.runTaskTimer(plugin, rewardTicks, rewardTicks));

            tasks.add(new BukkitRunnable() {
                @Override
                public void run() {
                    if (!active) { cancel(); return; }
                    safe(Colina.this::broadcastStatus);
                }
            }.runTaskTimer(plugin, broadcastTicks, broadcastTicks));

            tasks.add(new BukkitRunnable() {
                @Override
                public void run() {
                    if (!active) { cancel(); return; }
                    safe(Colina.this::spawnParticles);
                }
            }.runTaskTimer(plugin, 20L, 20L));
        }

        /** Executa o corpo da task isolando exceções, pra que o timer nunca seja cancelado. */
        private void safe(Runnable body) {
            try {
                body.run();
            } catch (Throwable t) {
                plugin.getLogger().log(Level.WARNING, "Erro no ciclo da colina " + id, t);
            }
        }

        private List<Player> computeInside() {
            List<Player> inside = new ArrayList<>();
            long now = System.currentTimeMillis();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isDead() || p.getHealth() <= 0) continue;                         // morto/morrendo NÃO conta
                
                boolean inArea = isInside(p.getLocation());
                
                if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR
                        || p.getGameMode() == org.bukkit.GameMode.CREATIVE) {
                    if (inArea) {
                        p.sendActionBar(mm.deserialize("<#FF0000>Você não pode dominar a colina no modo Criativo/Espectador!"));
                    }
                    continue;   // staff/spec NÃO dominam
                }
                
                Long died = lastDeath.get(p.getUniqueId());
                if (died != null && now - died < DEATH_GRACE_MS) continue;              // morreu há <3s -> perde a colina
                Long joined = lastJoin.get(p.getUniqueId());
                if (joined != null && now - joined < JOIN_GRACE_MS) continue;           // acabou de ENTRAR -> não conta por 5s
                
                if (inArea) inside.add(p);
            }
            return inside;
        }

        /** Atualiza SÓ o dono (placeholder em tempo real) — sem coins, sem mensagens. */
        private void updateDono() {
            List<Player> inside = computeInside();
            if (inside.size() == 1) dono = inside.getFirst().getName();
            else if (inside.size() > 1) dono = "Disputa!";
            else dono = "Sem Dono";
        }

        /** Ciclo lento: paga base_coins + bônus VIP coins ao dono e manda os avisos de disputa. */
        private void rewardCycle() {
            List<Player> inside = computeInside();
            org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getColina();
            
            if (inside.size() == 1) {
                Player owner = inside.getFirst();
                dono = owner.getName();
                int baseReward = config.getInt("RECOMPENSA_COINS", 50);
                int reward = baseReward + VipBonus.getBonusCoins(owner);
                plugin.getEconomyManager().addCoins(owner.getUniqueId(), owner.getName(), reward);
                String msg = config.getString("MENSAGENS.REWARD_ACTIONBAR", "").replace("{coins}", String.valueOf(reward));
                if (!msg.isEmpty()) owner.sendActionBar(mm.deserialize(msg));
            } else if (inside.size() > 1) {
                dono = "Disputa!";
                String msg = config.getString("MENSAGENS.REWARD_DISPUTA", "");
                if (!msg.isEmpty()) {
                    for (Player p : inside) {
                        p.sendMessage(mm.deserialize(msg));
                    }
                }
            } else {
                dono = "Sem Dono";
            }
        }

        private void broadcastStatus() {
            if (dono.equals("Sem Dono")) return;
            org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getColina();

            if (!dono.equals("Disputa!")) {
                String tag = resolveTag(dono);
                String msg = config.getString("MENSAGENS.BROADCAST_DOMINANDO", "").replace("{dono}", tag);
                if (!msg.isEmpty()) plugin.getServer().sendMessage(mm.deserialize(msg));
            } else {
                String msg = config.getString("MENSAGENS.BROADCAST_DISPUTA", "");
                if (!msg.isEmpty()) plugin.getServer().sendMessage(mm.deserialize(msg));
            }
        }

        private void spawnParticles() {
            World w = Bukkit.getWorld(world);
            if (w == null) return;

            Location center = new Location(w, x, y, z);
            boolean hasNearby = false;
            double viewDistSq = (radius + 32) * (radius + 32);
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
                double px = x + radius * Math.cos(angle);
                double pz = z + radius * Math.sin(angle);
                w.spawnParticle(Particle.DUST, new Location(w, px, py, pz), 1, dust);
            }
        }
    }
}
