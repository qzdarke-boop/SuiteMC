package com.rede.wins.proxy.network;

import com.rede.wins.common.BroadcastPayload;
import com.rede.wins.common.CommandPayload;
import com.rede.wins.common.CommandReplyPayload;
import com.rede.wins.common.MessageType;
import com.rede.wins.common.MigratePayload;
import com.rede.wins.common.NetworkEnvelope;
import com.rede.wins.common.PlayerWinsData;
import com.rede.wins.common.Protocol;
import com.rede.wins.common.SnapshotPayload;
import com.rede.wins.proxy.WinsProxy;
import com.rede.wins.proxy.storage.WinsRecord;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;

import java.util.ArrayList;
import java.util.List;

public final class NetworkHub {
    public static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(Protocol.CHANNEL);

    private final WinsProxy plugin;
    private RedisBridge redis;

    public NetworkHub(WinsProxy plugin) {
        this.plugin = plugin;
    }

    public void start() {
        plugin.getProxy().getChannelRegistrar().register(CHANNEL);
        plugin.getProxy().getEventManager().register(plugin, this);
        if (plugin.getConfig().getBoolean("redis.enabled", true)) {
            redis = new RedisBridge(plugin, this::handleIncoming);
            redis.start();
        }
        publishSnapshot();
    }

    public void shutdown() {
        if (redis != null) {
            redis.close();
        }
    }

    public void publishPlayerUpdate(WinsRecord record) {
        NetworkEnvelope envelope = new NetworkEnvelope(
                Protocol.SOURCE_PROXY,
                Protocol.TARGET_ALL,
                MessageType.PLAYER_UPDATE,
                NetworkEnvelope.object(new PlayerWinsData(record.uuid(), record.name(), record.wins())));
        broadcast(envelope);
    }

    public void publishResetAll() {
        SnapshotPayload payload = new SnapshotPayload();
        payload.reset = true;
        NetworkEnvelope envelope = new NetworkEnvelope(
                Protocol.SOURCE_PROXY,
                Protocol.TARGET_ALL,
                MessageType.RESET_ALL,
                NetworkEnvelope.object(payload));
        broadcast(envelope);
    }

    public void publishSnapshot() {
        NetworkEnvelope envelope = new NetworkEnvelope(
                Protocol.SOURCE_PROXY,
                Protocol.TARGET_ALL,
                MessageType.SNAPSHOT,
                NetworkEnvelope.object(plugin.getService().snapshot()));
        broadcast(envelope);
    }

    public void publishBroadcast(BroadcastPayload payload) {
        if (!plugin.getConfig().getBoolean("broadcast.enabled", true)) return;
        NetworkEnvelope envelope = new NetworkEnvelope(
                Protocol.SOURCE_PROXY,
                Protocol.TARGET_ALL,
                MessageType.BROADCAST,
                NetworkEnvelope.object(payload));
        broadcast(envelope);
    }

    public void replyCommand(CommandReplyPayload payload) {
        NetworkEnvelope envelope = new NetworkEnvelope(
                Protocol.SOURCE_PROXY,
                Protocol.TARGET_PAPER,
                MessageType.COMMAND_REPLY,
                NetworkEnvelope.object(payload));
        broadcast(envelope);
    }

    private void broadcast(NetworkEnvelope envelope) {
        if (redis != null) {
            redis.publish(envelope);
        }
        byte[] bytes = envelope.toBytes();
        for (RegisteredServer server : plugin.getProxy().getAllServers()) {
            server.sendPluginMessage(CHANNEL, bytes);
        }
    }

    @Subscribe
    public void onLogin(PostLoginEvent event) {
        Player player = event.getPlayer();
        plugin.getService().rememberName(player.getUniqueId(), player.getUsername());
        plugin.getProxy().getScheduler().buildTask(plugin, this::publishSnapshot).schedule();
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!CHANNEL.equals(event.getIdentifier())) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        if (!(event.getSource() instanceof ServerConnection)) return;
        try {
            handleIncoming(NetworkEnvelope.fromBytes(event.getData()));
        } catch (Exception e) {
            plugin.getLogger().warn("Plugin message invalido: {}", e.getMessage());
        }
    }

    public void handleIncoming(NetworkEnvelope envelope) {
        if (envelope == null || envelope.messageType() == null) return;
        if (Protocol.SOURCE_PROXY.equalsIgnoreCase(envelope.source)) return;
        switch (envelope.messageType()) {
            case REQUEST_SNAPSHOT -> publishSnapshot();
            case COMMAND -> handleForwardedCommand(envelope.payload(CommandPayload.class));
            case MIGRATE -> handleMigrate(envelope.payload(MigratePayload.class));
            default -> {
            }
        }
    }

    private void handleForwardedCommand(CommandPayload payload) {
        if (payload == null || payload.args == null || payload.args.isEmpty()) return;
        plugin.getProxy().getScheduler().buildTask(plugin, () -> {
            List<String> replies = new ArrayList<>();
            plugin.getCommand().executeForwarded(payload, replies::add).whenComplete((ignored, error) -> {
                CommandReplyPayload reply = new CommandReplyPayload();
                reply.requestId = payload.requestId;
                reply.sender = payload.sender;
                reply.success = error == null;
                reply.messages.addAll(replies);
                if (error != null) {
                    reply.messages.add("&cFalha ao executar o comando na Proxy.");
                    plugin.getLogger().warn("Falha no comando encaminhado: {}", error.getMessage());
                }
                replyCommand(reply);
            });
        }).schedule();
    }

    private void handleMigrate(MigratePayload payload) {
        if (payload == null || payload.players == null || payload.players.isEmpty()) return;
        List<WinsRecord> records = new ArrayList<>();
        for (PlayerWinsData data : payload.players) {
            try {
                records.add(new WinsRecord(data.uuid(),
                        data.name == null || data.name.isBlank() ? "Desconhecido" : data.name,
                        data.wins));
            } catch (Exception ignored) {
            }
        }
        int imported = plugin.getService().importPreservingMax(records);
        plugin.getLogger().info("Migracao recebida de {}: {} registros aplicados.", payload.origin, imported);
        publishSnapshot();
    }
}
