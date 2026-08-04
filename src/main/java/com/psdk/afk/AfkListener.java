package com.psdk.afk;

import com.psdk.PSDK;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class AfkListener implements Listener {

    private final PSDK plugin;

    public AfkListener(PSDK plugin) {
        this.plugin = plugin;
    }

    // Limpa o status ao sair para o jogador não voltar "preso" como AFK.
    // O restante (entrar/sair da zona, farm) é tratado pela flag AFK da região
    // no AfkManager; proteções (PvP, interação, etc.) ficam nas flags da região.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.getAfkManager().removeAfk(event.getPlayer());
    }
}
