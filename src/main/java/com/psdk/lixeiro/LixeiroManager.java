package com.psdk.lixeiro;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * "Lixeiro": a cada intervalo remove todos os itens dropados no chão (de todos os
 * mundos), avisando antes. O {@code /lixeiro} mostra quanto falta. Mensagens
 * hand-coded direto no código (concatenadas com +).
 */
public class LixeiroManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final PSDK plugin;
    private int secondsLeft;
    private int intervaloSegundos;
    private java.util.List<Integer> avisosSegundos;

    public LixeiroManager(PSDK plugin) {
        this.plugin = plugin;
        org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getLixeiro();
        this.intervaloSegundos = config.getInt("intervalo_segundos", 300);
        this.avisosSegundos = config.getIntegerList("avisos_segundos");
        
        boolean save = false;
        if (!config.contains("intervalo_segundos")) {
            config.set("intervalo_segundos", 300);
            save = true;
        }
        if (this.avisosSegundos == null || this.avisosSegundos.isEmpty()) {
            this.avisosSegundos = java.util.List.of(60, 30, 10, 5, 3, 2, 1);
            config.set("avisos_segundos", this.avisosSegundos);
            save = true;
        }
        if (!config.contains("mensagens.passou")) {
            config.set("mensagens.passou", "<#a4a4a4>O <#fcc850>lixeiro <#a4a4a4>passou e removeu <#fcc850>{removidos} <#a4a4a4>item(ns) do chão.");
            config.set("mensagens.status", "<#a4a4a4>O <#fcc850>lixeiro <#a4a4a4>passa em <#fcc850>{tempo}<#a4a4a4>.");
            config.set("mensagens.aviso_1", "<#a4a4a4>O <#fcc850>lixeiro <#a4a4a4>passa em <#FF0000>{tempo}<#a4a4a4>! Recolha seus itens do chão.");
            config.set("mensagens.aviso_2", "<#FF0000>Cuidado! <#a4a4a4>Você pode acabar perdendo seus itens...");
            save = true;
        }
        if (save) {
            try { config.save(new java.io.File(plugin.getDataFolder(), "lixeiro.yml")); } catch (Exception ignored) {}
        }
        this.secondsLeft = this.intervaloSegundos;
    }

    public void start() {
        secondsLeft = intervaloSegundos;
        new BukkitRunnable() {
            @Override public void run() {
                secondsLeft--;
                if (secondsLeft <= 0) {
                    clearGround();
                } else if (ehSegundoDeAviso(secondsLeft)) {
                    String tempo = formatarTempo(secondsLeft);
                    org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getLixeiro();
                    String msg1 = config.getString("mensagens.aviso_1", "").replace("{tempo}", tempo);
                    String msg2 = config.getString("mensagens.aviso_2", "");
                    
                    plugin.getServer().sendMessage(MM.deserialize(""));
                    if (!msg1.isEmpty()) plugin.getServer().sendMessage(MM.deserialize(msg1));
                    if (!msg2.isEmpty()) plugin.getServer().sendMessage(MM.deserialize(msg2));
                    plugin.getServer().sendMessage(MM.deserialize(""));
                }
            }
        }.runTaskTimer(plugin, 20L, 20L); // a cada 1s
    }

    /** Remove todos os itens dropados no chão de todos os mundos. */
    public void clearGround() {
        int removidos = 0;
        for (World w : Bukkit.getWorlds()) {
            for (Item item : w.getEntitiesByClass(Item.class)) {
                if (!item.isValid()) continue;
                item.remove();
                removidos++;
            }
        }
        // ── MENSAGEM AO PASSAR ──
        org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getLixeiro();
        String msg = config.getString("mensagens.passou", "").replace("{removidos}", String.valueOf(removidos));
        if (!msg.isEmpty()) plugin.getServer().sendMessage(MM.deserialize(msg));
        
        secondsLeft = intervaloSegundos;
    }

    /** Segundos até a próxima passada do lixeiro. */
    public int getSecondsLeft() {
        return secondsLeft;
    }

    /** Texto de status exibido pelo /lixeiro. */
    public String statusMessage() {
        org.bukkit.configuration.file.FileConfiguration config = plugin.getConfigManager().getLixeiro();
        return config.getString("mensagens.status", "").replace("{tempo}", formatarTempo(secondsLeft));
    }

    private boolean ehSegundoDeAviso(int segundos) {
        return avisosSegundos.contains(segundos);
    }

    /** Formata os segundos em "Xm Ys" / "Xm" / "Ys". */
    private static String formatarTempo(int totalSeg) {
        int m = totalSeg / 60, s = totalSeg % 60;
        if (m > 0 && s > 0) return m + "m " + s + "s";
        if (m > 0) return m + "m";
        return s + "s";
    }
}
