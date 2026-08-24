package com.rede.wins.proxy.network;

import com.rede.wins.common.NetworkEnvelope;
import com.rede.wins.proxy.WinsProxy;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.JedisPubSub;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class RedisBridge implements AutoCloseable {
    private final WinsProxy plugin;
    private final Consumer<NetworkEnvelope> handler;
    private final String channel;
    private final JedisPooled jedis;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final ExecutorService subscriberExecutor = Executors.newSingleThreadExecutor(r -> daemon(r, "wins-redis-sub"));
    private final ExecutorService publisherExecutor = Executors.newSingleThreadExecutor(r -> daemon(r, "wins-redis-pub"));
    private final JedisPubSub subscriber = new JedisPubSub() {
        @Override
        public void onMessage(String ignored, String json) {
            try {
                handler.accept(NetworkEnvelope.fromJson(json));
            } catch (Exception error) {
                plugin.getLogger().warn("Evento Redis de wins invalido: {}", error.getMessage());
            }
        }
    };

    public RedisBridge(WinsProxy plugin, Consumer<NetworkEnvelope> handler) {
        this.plugin = plugin;
        this.handler = handler;
        var config = plugin.getConfig();
        this.channel = config.getString("redis.channel", "wins:network");
        var client = DefaultJedisClientConfig.builder()
                .database(config.getInt("redis.database", 0))
                .ssl(config.getBoolean("redis.ssl", false));
        String username = config.getString("redis.username", "default");
        String password = config.getString("redis.password", "");
        if (!password.isBlank()) {
            client.user(username.isBlank() ? "default" : username);
            client.password(password);
        }
        this.jedis = new JedisPooled(
                new HostAndPort(config.getString("redis.host", "127.0.0.1"), config.getInt("redis.port", 6379)),
                client.build());
    }

    public void start() {
        subscriberExecutor.execute(() -> {
            while (!closed.get()) {
                try {
                    jedis.subscribe(subscriber, channel);
                } catch (Exception error) {
                    if (!closed.get()) {
                        plugin.getLogger().warn("Redis de wins indisponivel; reconectando em 3s: {}", error.getMessage());
                        try {
                            Thread.sleep(3000);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                }
            }
        });
        plugin.getLogger().info("Redis de wins conectado no canal {}", channel);
    }

    public void publish(NetworkEnvelope envelope) {
        if (closed.get()) return;
        publisherExecutor.execute(() -> {
            try {
                jedis.publish(channel, envelope.toJson());
            } catch (Exception error) {
                plugin.getLogger().warn("Falha ao publicar wins no Redis: {}", error.getMessage());
            }
        });
    }

    @Override
    public void close() {
        closed.set(true);
        try {
            subscriber.unsubscribe();
        } catch (Exception ignored) {
        }
        subscriberExecutor.shutdownNow();
        publisherExecutor.shutdownNow();
        jedis.close();
    }

    private static Thread daemon(Runnable runnable, String name) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        return thread;
    }
}
