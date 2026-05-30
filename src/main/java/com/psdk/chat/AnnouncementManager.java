package com.psdk.chat;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class AnnouncementManager extends BukkitRunnable {

    private final PSDK plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private int currentIndex = 0;

    public AnnouncementManager(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        if (Bukkit.getOnlinePlayers().isEmpty()) return;

        switch (currentIndex) {
            case 0 -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (!plugin.getSettingsManager().getSetting(player.getUniqueId(), "announcements")) continue;
                    player.sendMessage(mm.deserialize(""));
                    player.sendMessage(mm.deserialize("   <#626CFF><bold>Discord da Suite!"));
                    player.sendMessage(mm.deserialize("<reset>"));
                    player.sendMessage(mm.deserialize("<font:nexo:default>⛁</font> <hover:show_text:'<#626CFF>Clique para entrar no Discord!'><click:open_url:'https://discord.gg/suitemc'><#626CFF>discord.gg/suitemc</click></hover><reset>"));
                    player.sendMessage(mm.deserialize(""));
                }
            }
        }

        currentIndex++;
        if (currentIndex > 0) currentIndex = 0;
    }
}
