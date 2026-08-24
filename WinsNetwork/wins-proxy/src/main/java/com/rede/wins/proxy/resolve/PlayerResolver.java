package com.rede.wins.proxy.resolve;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rede.wins.proxy.WinsProxy;
import com.rede.wins.proxy.storage.WinsRecord;
import com.velocitypowered.api.proxy.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class PlayerResolver {
    private final WinsProxy plugin;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public PlayerResolver(WinsProxy plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Optional<ResolvedPlayer>> resolve(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        Optional<Player> online = plugin.getProxy().getPlayer(rawName);
        if (online.isPresent()) {
            Player player = online.get();
            return CompletableFuture.completedFuture(Optional.of(
                    new ResolvedPlayer(player.getUniqueId(), player.getUsername())));
        }

        Optional<WinsRecord> stored = plugin.getRepository().findByName(rawName);
        if (stored.isPresent()) {
            WinsRecord record = stored.get();
            return CompletableFuture.completedFuture(Optional.of(
                    new ResolvedPlayer(record.uuid(), record.name())));
        }

        return lookupMojang(rawName);
    }

    private CompletableFuture<Optional<ResolvedPlayer>> lookupMojang(String name) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                .timeout(Duration.ofSeconds(6))
                .GET()
                .build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .handle((response, error) -> {
                    if (error != null) {
                        plugin.getLogger().warn("Mojang indisponivel para {}: {}", name, error.getMessage());
                        return Optional.<ResolvedPlayer>empty();
                    }
                    if (response.statusCode() != 200) {
                        return Optional.<ResolvedPlayer>empty();
                    }
                    try {
                        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                        String id = json.get("id").getAsString();
                        String official = json.has("name") ? json.get("name").getAsString() : name;
                        return Optional.of(new ResolvedPlayer(fromUndashed(id), official));
                    } catch (Exception e) {
                        plugin.getLogger().warn("Falha ao resolver {} na Mojang: {}", name, e.getMessage());
                        return Optional.<ResolvedPlayer>empty();
                    }
                });
    }

    private static UUID fromUndashed(String id) {
        String dashed = id.toLowerCase(Locale.ROOT)
                .replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{12})",
                        "$1-$2-$3-$4-$5");
        return UUID.fromString(dashed);
    }

    public record ResolvedPlayer(UUID uuid, String name) {}
}
