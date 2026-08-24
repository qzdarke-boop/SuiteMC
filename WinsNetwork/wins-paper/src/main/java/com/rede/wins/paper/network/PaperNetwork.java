package com.rede.wins.paper.network;

import com.rede.wins.common.BroadcastPayload;
import com.rede.wins.common.CommandPayload;
import com.rede.wins.common.CommandReplyPayload;
import com.rede.wins.common.MessageType;
import com.rede.wins.common.MigratePayload;
import com.rede.wins.common.NetworkEnvelope;
import com.rede.wins.common.PlayerWinsData;
import com.rede.wins.common.Protocol;
import com.rede.wins.common.SnapshotPayload;
import com.rede.wins.paper.WinsPaper;
import com.rede.wins.paper.event.WinsUpdateEvent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class PaperNetwork implements PluginMessageListener {
    private final WinsPaper plugin;
    private PaperRedisBridge redis;
    private final Map<String, Consumer<CommandReplyPayload>> pending = new ConcurrentHashMap<>();

    public PaperNetwork(WinsPaper plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, Protocol.CHANNEL);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, Protocol.CHANNEL, this);
        if (plugin.getConfig().getBoolean("redis.enabled", true)) {
            redis = new PaperRedisBridge(plugin, this::handleIncoming);
            redis.start();
        }
        requestSnapshot();
    }

    public void shutdown() {
        if (redis != null) redis.close();
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, Protocol.CHANNEL);
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, Protocol.CHANNEL);
    }

    public void requestSnapshot() {
        send(new NetworkEnvelope(source(), Protocol.TARGET_PROXY, MessageType.REQUEST_SNAPSHOT, null));
    }

    public void sendCommand(CommandPayload payload, Consumer<CommandReplyPayload> callback) {
        if (callback != null && payload.requestId != null) {
            pending.put(payload.requestId, callback);
        }
        send(new NetworkEnvelope(source(), Protocol.TARGET_PROXY, MessageType.COMMAND, NetworkEnvelope.object(payload)));
    }

    public void sendMigration(MigratePayload payload) {
        send(new NetworkEnvelope(source(), Protocol.TARGET_PROXY, MessageType.MIGRATE, NetworkEnvelope.object(payload)));
    }

    private void send(NetworkEnvelope envelope) {
        boolean published = redis != null && redis.publish(envelope);
        if (published) return;
        Player messenger = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (messenger == null) {
            plugin.getLogger().warning("Sem Redis e sem jogador online para falar com a Proxy.");
            return;
        }
        messenger.sendPluginMessage(plugin, Protocol.CHANNEL, envelope.toBytes());
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte[] message) {
        if (!Protocol.CHANNEL.equals(channel)) return;
        try {
            handleIncoming(NetworkEnvelope.fromBytes(message));
        } catch (Exception e) {
            plugin.getLogger().warning("Mensagem da Proxy invalida: " + e.getMessage());
        }
    }

    public void handleIncoming(NetworkEnvelope envelope) {
        if (envelope == null || envelope.messageType() == null) return;
        if (source().equalsIgnoreCase(envelope.source)) return;
        switch (envelope.messageType()) {
            case PLAYER_UPDATE -> applyUpdate(envelope.payload(PlayerWinsData.class));
            case SNAPSHOT -> applySnapshot(envelope.payload(SnapshotPayload.class));
            case RESET_ALL -> applyReset();
            case BROADCAST -> showBroadcast(envelope.payload(BroadcastPayload.class));
            case COMMAND_REPLY -> handleReply(envelope.payload(CommandReplyPayload.class));
            default -> {
            }
        }
    }

    private void applyUpdate(PlayerWinsData data) {
        if (data == null) return;
        plugin.getCache().applyUpdate(data);
        Bukkit.getPluginManager().callEvent(new WinsUpdateEvent(data.uuid(), data.name, data.wins, false));
        plugin.getNametagRefresher().refresh(data.uuid());
    }

    private void applySnapshot(SnapshotPayload snapshot) {
        plugin.getCache().applySnapshot(snapshot);
        Bukkit.getPluginManager().callEvent(new WinsUpdateEvent(null, null, 0, snapshot != null && snapshot.reset));
        plugin.getNametagRefresher().refreshAll();
    }

    private void applyReset() {
        plugin.getCache().resetAll();
        Bukkit.getPluginManager().callEvent(new WinsUpdateEvent(null, null, 0, true));
        plugin.getNametagRefresher().refreshAll();
    }

    private void showBroadcast(BroadcastPayload payload) {
        if (payload == null || !plugin.getConfig().getBoolean("broadcast.enabled", true)) return;
        if (payload.amount <= 0) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            String name = payload.player == null ? "Desconhecido" : payload.player;
            String plural = payload.amount == 1 ? "" : "s";
            String chat = color(strip(replace(plugin.getConfig().getString("broadcast.chat", ""), name, payload)));
            String title = color(strip(replace(plugin.getConfig().getString("broadcast.title", ""), name, payload)));
            String subtitle = color(strip(replace(plugin.getConfig().getString("broadcast.subtitle", ""), name, payload)));
            int fadeIn = plugin.getConfig().getInt("broadcast.title-fade-in", 10);
            int stay = plugin.getConfig().getInt("broadcast.title-stay", 70);
            int fadeOut = plugin.getConfig().getInt("broadcast.title-fade-out", 20);
            boolean hasTitle = !title.isEmpty() || !subtitle.isEmpty();
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.sendMessage(chat.replace("{s}", plural));
                if (hasTitle) {
                    online.sendTitle(title.replace("{s}", plural), subtitle.replace("{s}", plural), fadeIn, stay, fadeOut);
                }
            }
        });
    }

    private void handleReply(CommandReplyPayload payload) {
        if (payload == null) return;
        Consumer<CommandReplyPayload> callback = payload.requestId == null ? null : pending.remove(payload.requestId);
        if (callback != null) {
            callback.accept(payload);
            return;
        }
        if (payload.sender == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayerExact(payload.sender);
            if (player == null) return;
            for (String message : payload.messages) {
                player.sendMessage(message);
            }
        });
    }

    private String source() {
        return "paper:" + plugin.getConfig().getString("server-id", "paper");
    }

    private static String replace(String format, String name, BroadcastPayload payload) {
        if (format == null) return "";
        return format
                .replace("{player}", name)
                .replace("{amount}", String.valueOf(payload.amount))
                .replace("{total}", String.valueOf(payload.total));
    }

    private static String strip(String text) {
        return text.replaceAll("%[^%]+%", "").replaceAll(" {2,}", " ").trim();
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
