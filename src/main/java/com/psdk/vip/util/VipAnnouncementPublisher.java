package com.psdk.vip.util;

import com.google.gson.Gson;
import com.psdk.PSDK;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.JedisPooled;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class VipAnnouncementPublisher implements AutoCloseable {
    private final PSDK plugin;
    private final Gson gson = new Gson();
    private final JedisPooled jedis;
    private final String channel;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "psdk-vip-redis");
        thread.setDaemon(true);
        return thread;
    });

    public VipAnnouncementPublisher(PSDK plugin) {
        this.plugin = plugin;
        var config = plugin.getConfig();
        channel = config.getString("redis.channel", "suitecore:network");
        var client = DefaultJedisClientConfig.builder()
                .database(config.getInt("redis.database", 0))
                .ssl(config.getBoolean("redis.ssl", false));
        String username = config.getString("redis.username", "");
        String password = config.getString("redis.password", "");
        if (!username.isBlank()) client.user(username);
        if (!password.isBlank()) client.password(password);
        jedis = new JedisPooled(new HostAndPort(
                config.getString("redis.host", "127.0.0.1"), config.getInt("redis.port", 6379)), client.build());
    }

    public boolean publish(String player, String category, String rank, String prefix, String suffix, String duration) {
        if (executor.isShutdown()) return false;
        try {
            executor.execute(() -> {
                Map<String, Object> event = new LinkedHashMap<>();
                event.put("type", "vip_announce");
                event.put("player", player);
                event.put("category", category);
                event.put("rank", rank);
                event.put("prefix", prefix);
                event.put("suffix", suffix);
                event.put("duration", duration);
                event.put("silent", false);
                event.put("timestamp", System.currentTimeMillis());
                try {
                    jedis.publish(channel, gson.toJson(event));
                } catch (Exception error) {
                    plugin.getLogger().warning("Falha ao publicar anúncio VIP no Redis: " + error.getMessage());
                }
            });
            return true;
        } catch (RuntimeException error) {
            plugin.getLogger().warning("Fila Redis indisponível: " + error.getMessage());
            return false;
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
        jedis.close();
    }
}
