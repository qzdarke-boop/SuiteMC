package com.psdk.vip.util;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;

import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Recompensa genérica usada por celebrações sociais; onda VIP agora pertence ao PaperCore. */
public final class GGWaveRewards {
    private GGWaveRewards() {}

    public static BiConsumer<Set<UUID>, Integer> tokenReward(PSDK plugin) {
        return (participants, count) -> participants.forEach(uuid -> {
            var player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) return;
            plugin.getEconomyManager().addTokens(uuid, player.getName(), 1);
            player.sendMessage(MiniMessage.miniMessage().deserialize(
                    "<#10fc46>Comemoração finalizada! <#cbd1d7>(" + count + ") Você recebeu um token!"));
        });
    }
}
