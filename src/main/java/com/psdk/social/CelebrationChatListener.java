package com.psdk.social;

import com.psdk.PSDK;
import com.psdk.vip.util.GGWaveManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.regex.Pattern;

/** Mantém somente ondas sociais; chat geral agora pertence ao PaperCore. */
public final class CelebrationChatListener implements Listener {
    private static final Pattern GG = Pattern.compile("^g+[!.]*$", Pattern.CASE_INSENSITIVE);
    private final PSDK plugin;

    public CelebrationChatListener(PSDK plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.getClanManager() != null) {
            plugin.getClanManager().syncMemberName(event.getPlayer().getUniqueId(), event.getPlayer().getName());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (!GG.matcher(message).matches()) return;
        Player player = event.getPlayer();
        if (plugin.getMarriageManager() != null) {
            GGWaveManager wave = plugin.getMarriageManager().getFWaveManager();
            if (wave != null && wave.isActive()) {
                event.setCancelled(true);
                Bukkit.getScheduler().runTask(plugin, () -> plugin.getMarriageManager().handleFWaveGG(player));
                return;
            }
        }
        if (plugin.getBirthdayManager() != null) {
            GGWaveManager wave = plugin.getBirthdayManager().getGgWaveManager();
            if (wave != null && wave.isActive()) {
                event.setCancelled(true);
                Bukkit.getScheduler().runTask(plugin, () -> plugin.getBirthdayManager().handleBirthdayGG(player));
            }
        }
    }
}
