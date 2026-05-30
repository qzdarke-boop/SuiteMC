package com.psdk.chat;

import com.psdk.PSDK;
import com.psdk.clan.Clan;
import com.psdk.util.TextUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public class ChatListener implements Listener {

    private final PSDK plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();

    public ChatListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        // Cancel first so no other listener at NORMAL+ reprocesses this event
        event.setCancelled(true);
        event.viewers().clear();

        Player player = event.getPlayer();
        String originalMessage = PlainTextComponentSerializer.plainText().serialize(event.message());
        String messageText = originalMessage;

        ChatManager cm = plugin.getChatManager();

        if (cm.getSayTogglePlayers().contains(player.getUniqueId())) {
            String suffix = cm.getSaySilentPlayers().contains(player.getUniqueId()) ? " -s" : "";
            Bukkit.getScheduler().runTask(plugin, () -> player.performCommand("say " + originalMessage + suffix));
            return;
        }

        if (!cm.isChatEnabled() && !player.hasPermission("psdk.chatbypass")) {
            event.setCancelled(true);
            player.sendMessage(mm.deserialize("<#FF2C2C>O chat está desativado no momento."));
            return;
        }

        cm.addHistory(player.getUniqueId(), messageText);

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(player)) continue;
            if (messageText.toLowerCase().contains(target.getName().toLowerCase())) {
                if (plugin.getSettingsManager().getSetting(target.getUniqueId(), "mentions")) {
                    target.sendMessage(mm.deserialize("<#F0C039>Você foi mencionado no chat!"));
                    if (plugin.getSettingsManager().getSetting(target.getUniqueId(), "mention_sound")) {
                        try {
                            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
                messageText = messageText.replace(target.getName(), "<yellow>" + target.getName() + "<reset>");
            }
        }

        if (!player.hasPermission("psdk.antilink.bypass")) {
            String lower = messageText.toLowerCase();
            if (lower.contains(".com") || lower.contains(".br") || lower.contains(".net") ||
                    lower.contains(".org") || lower.contains("http://") || lower.contains("https://")) {
                event.setCancelled(true);
                player.sendMessage(mm.deserialize("<red>Você não pode enviar links no chat!"));
                return;
            }
        }

        if (!player.hasPermission("psdk.colors")) {
            messageText = messageText.replace("<", "\\<");
        }

        String clanTag = "";
        Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
        if (clan != null) {
            clanTag = "<" + clan.getColorHex() + ">[" + clan.getTag() + "]<reset> ";
        }

        String format = clanTag + "%luckperms_prefix%%luckperms_suffix%<white>: <reset>" + messageText;
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            format = PlaceholderAPI.setPlaceholders(player, format);
        }
        format = format.replace("%player_name%", player.getName()).replace("%player%", player.getName());

        Bukkit.broadcast(mm.deserialize(TextUtil.legacyToMiniMessage(format)));
    }
}
