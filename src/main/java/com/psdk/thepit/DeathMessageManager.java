package com.psdk.thepit;

import com.psdk.PSDK;
import com.psdk.util.TextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.io.File;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DeathMessageManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Pattern LEGACY_SHORT = Pattern.compile("(?i)[&§][0-9A-FK-OR]");
    private static final Pattern LEGACY_HEX = Pattern.compile("(?i)[&§]#([0-9a-f]{6})");
    private static final Pattern LEGACY_LONG_HEX = Pattern.compile("(?i)[&§]x(?:[&§][0-9a-f]){6}");
    private static final Pattern MINI_TAG = Pattern.compile("<[^>]+>");

    private final PSDK plugin;

    public DeathMessageManager(PSDK plugin) {
        this.plugin = plugin;
        removeOldColorOptions();
    }

    /**
     * As death-messages usam vermelho no corpo da mensagem e no nick do jogador/killer.
     * As opções antigas de cor são removidas para não voltar a contaminar prefixos/ranks.
     */
    private void removeOldColorOptions() {
        FileConfiguration config = plugin.getConfigManager().getDeathMessages();
        if (config == null) return;

        boolean changed = false;
        String[] oldKeys = {
                "MESSAGES.TEXT-COLOR",
                "MESSAGES.PLAYER-COLOR",
                "MESSAGES.KILLER-COLOR"
        };
        for (String key : oldKeys) {
            if (config.contains(key)) {
                config.set(key, null);
                changed = true;
            }
        }

        if (changed) {
            try {
                config.save(new File(plugin.getDataFolder(), "death-messages.yml"));
                plugin.getLogger().info("[DeathMessages] Cores customizadas antigas removidas; corpo da mensagem fixado em vermelho sem alterar o prefixo do LuckPerms.");
            } catch (IOException ex) {
                plugin.getLogger().warning("[DeathMessages] Não foi possível atualizar death-messages.yml: " + ex.getMessage());
            }
        }
    }

    public Component getDeathMessage(Player victim, Player killer, DamageCause cause) {
        FileConfiguration config = plugin.getConfigManager().getDeathMessages();
        if (config == null || !config.getBoolean("MESSAGES.ENABLED", true)) return null;

        String messageKey = getMessageKey(cause, killer != null);
        String rawMessage = config.getString(messageKey);
        if (rawMessage == null) {
            rawMessage = config.getString("MESSAGES.DEFAULT", "%luckperms_prefix% {player} ᴍᴏʀʀᴇᴜ");
        }

        boolean hasLuckPermsPrefix = rawMessage.contains("%luckperms_prefix%");
        String body = rawMessage.replace("%luckperms_prefix%", "");
        body = body.replace("{player}", victim.getName());
        body = body.replace("{killer}", killer != null ? killer.getName() : "");

        String luckPermsPrefix = "";
        String deathPrefix = config.getString("MESSAGES.PREFIX", "☠ ");
        boolean papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;

        if (papi) {
            try {
                if (hasLuckPermsPrefix) {
                    luckPermsPrefix = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, "%luckperms_prefix%");
                    if ("%luckperms_prefix%".equals(luckPermsPrefix)) luckPermsPrefix = "";
                }
                body = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, body);
                deathPrefix = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(victim, deathPrefix);
            } catch (Throwable ex) {
                plugin.getLogger().warning("[DeathMessages] Falha ao processar PlaceholderAPI: " + ex.getMessage());
            }
        }

        // Cada trecho é um Component irmão. Assim a cor do prefixo do LuckPerms nunca
        // herda para o nick/mensagem e a mensagem também nunca sobrescreve o rank.
        Component result = Component.empty();
        if (deathPrefix != null && !deathPrefix.isEmpty()) {
            result = result.append(Component.text(stripFormatting(deathPrefix), NamedTextColor.RED));
        }

        if (hasLuckPermsPrefix && luckPermsPrefix != null && !luckPermsPrefix.isBlank()) {
            result = result.append(parseStyled(luckPermsPrefix.stripTrailing()));
            result = result.append(Component.text(" "));
        }

        // Todo o conteúdo fora do prefixo do LuckPerms é vermelho.
        // O prefixo do LuckPerms é um Component irmão separado e mantém exatamente
        // as cores/estilos definidos no próprio LuckPerms, sem ser sobrescrito.
        result = result.append(Component.text(stripFormatting(body).stripLeading(), NamedTextColor.RED));
        return result;
    }

    /** Mantém APENAS a formatação do prefixo configurado/LuckPerms. */
    private Component parseStyled(String input) {
        if (input == null || input.isEmpty()) return Component.empty();
        String s = input;

        Matcher hex = LEGACY_HEX.matcher(s);
        StringBuffer hb = new StringBuffer();
        while (hex.find()) {
            hex.appendReplacement(hb, Matcher.quoteReplacement("<#" + hex.group(1) + ">"));
        }
        hex.appendTail(hb);
        s = hb.toString();

        try {
            return MM.deserialize(TextUtil.legacyToMiniMessage(s));
        } catch (Exception ex) {
            return Component.text(stripFormatting(input));
        }
    }

    private String stripFormatting(String input) {
        if (input == null || input.isEmpty()) return "";
        String s = LEGACY_LONG_HEX.matcher(input).replaceAll("");
        s = LEGACY_HEX.matcher(s).replaceAll("");
        s = LEGACY_SHORT.matcher(s).replaceAll("");
        s = MINI_TAG.matcher(s).replaceAll("");
        return s;
    }

    private String getMessageKey(DamageCause cause, boolean isPvp) {
        if (cause == null) return "MESSAGES.DEFAULT";
        String basePath = "MESSAGES.";
        return switch (cause) {
            case BLOCK_EXPLOSION -> basePath + "BLOCK-EXPLOSION";
            case CONTACT -> basePath + "CONTACT";
            case DROWNING -> basePath + "DROWNING." + (isPvp ? "PVP" : "NORMAL");
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK -> basePath + "ENTITY-ATTACK";
            case FALL -> basePath + "FALL." + (isPvp ? "PVP" : "NORMAL");
            case FALLING_BLOCK -> basePath + "FALLING-BLOCK";
            case FIRE -> basePath + "FIRE." + (isPvp ? "PVP" : "NORMAL");
            case FIRE_TICK -> basePath + "FIRE-TICK." + (isPvp ? "PVP" : "NORMAL");
            case LAVA -> basePath + "LAVA." + (isPvp ? "PVP" : "NORMAL");
            case LIGHTNING -> basePath + "LIGHTNING";
            case POISON -> basePath + "POISON";
            case PROJECTILE -> basePath + "PROJECTILE." + (isPvp ? "PVP" : "NORMAL");
            case STARVATION -> basePath + "STARVATION";
            case SUFFOCATION -> basePath + "SUFFOCATION";
            case SUICIDE -> basePath + "SUICIDE";
            case THORNS -> basePath + "THORNS";
            case VOID -> basePath + "VOID." + (isPvp ? "PVP" : "NORMAL");
            case WITHER -> basePath + "WITHER";
            case ENTITY_EXPLOSION -> basePath + "ENTITY-EXPLOSION." + (isPvp ? "PVP" : "NORMAL");
            default -> basePath + "DEFAULT";
        };
    }

    public void handleDeathMessageBroadcast(Player victim, Component message) {
        if (message == null) return;
        FileConfiguration config = plugin.getConfigManager().getDeathMessages();
        boolean useRadius = config.getBoolean("SETTINGS.RADIUS", true);

        if (useRadius) {
            int chunks = Math.max(0, config.getInt("SETTINGS.CHUNKS", 5));
            int blocksRadius = chunks * 16;
            int radiusSquared = blocksRadius * blocksRadius;
            for (Player p : victim.getWorld().getPlayers()) {
                if (p.getLocation().distanceSquared(victim.getLocation()) <= radiusSquared) {
                    p.sendMessage(message);
                }
            }
        } else {
            for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(message);
        }
    }
}
