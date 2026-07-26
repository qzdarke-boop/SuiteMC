package com.psdk.vip.util;

import org.bukkit.Bukkit;
import org.bukkit.Sound;

/** Som compartilhado por celebrações sociais; anúncio VIP agora pertence ao PaperCore. */
public final class SoundUtil {
    private SoundUtil() {}

    public static void sendGlobalSound(String value) {
        if (value == null || value.isBlank()) return;
        try {
            String[] parts = value.split(";");
            Sound sound = Sound.valueOf(parts[0].toUpperCase().replace('.', '_'));
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1f;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1f;
            Bukkit.getOnlinePlayers().forEach(player -> player.playSound(player.getLocation(), sound, volume, pitch));
        } catch (Exception error) {
            Bukkit.getLogger().warning("Som inválido: " + value);
        }
    }
}
