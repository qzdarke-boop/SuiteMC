package com.psdk.bounty;

import com.psdk.util.SkullUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Cria a cabeça do jogador preservando a skin real sempre que o perfil estiver disponível. */
final class BountyHeadFactory {

    /** Cache de PlayerProfile visto nesta sessão, útil quando o jogador Bedrock fica offline. */
    private static final Map<UUID, Object> PROFILE_CACHE = new ConcurrentHashMap<>();

    private BountyHeadFactory() {}

    static ItemStack head(UUID uuid, String name) {
        // Fallback persistente para Java e perfis que já estejam no cache do servidor.
        ItemStack head = SkullUtils.createOwned(Bukkit.getOfflinePlayer(uuid));

        // Quando o alvo está online, guarda e usa exatamente o PlayerProfile que o servidor
        // já está mostrando. Geyser/Floodgate também injeta/apresenta a skin Bedrock nesse perfil.
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) cacheProfile(online);

        Object profile = PROFILE_CACHE.get(uuid);
        if (profile != null) applyProfile(head, profile);
        return head;
    }

    static void cacheProfile(Player player) {
        try {
            Object profile = player.getClass().getMethod("getPlayerProfile").invoke(player);
            if (profile != null) PROFILE_CACHE.put(player.getUniqueId(), profile);
        } catch (Throwable ignored) {
            // O fallback por OfflinePlayer continua disponível.
        }
    }

    /**
     * Usa reflection para continuar compatível entre as APIs Paper antigas/novas sem
     * adicionar Floodgate/Paper profile como dependência obrigatória do PSDK.
     */
    private static void applyProfile(ItemStack head, Object profile) {
        try {
            ItemMeta meta = head.getItemMeta();
            if (meta == null) return;

            for (Method method : meta.getClass().getMethods()) {
                if (!method.getName().equals("setPlayerProfile") || method.getParameterCount() != 1) continue;
                Class<?> parameter = method.getParameterTypes()[0];
                if (!parameter.isAssignableFrom(profile.getClass())) continue;
                method.invoke(meta, profile);
                head.setItemMeta(meta);
                return;
            }
        } catch (Throwable ignored) {
            // O setOwningPlayer feito acima continua como fallback seguro.
        }
    }
}
