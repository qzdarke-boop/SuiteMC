package com.rede.wins.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class NetworkEnvelope {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public String id;
    public String source;
    public String target;
    public String type;
    public JsonObject data;
    public long timestamp;

    public NetworkEnvelope() {}

    public NetworkEnvelope(String source, String target, MessageType type, JsonObject data) {
        this.id = UUID.randomUUID().toString();
        this.source = source;
        this.target = target;
        this.type = type.name();
        this.data = data == null ? new JsonObject() : data;
        this.timestamp = System.currentTimeMillis();
    }

    public MessageType messageType() {
        try {
            return MessageType.valueOf(type);
        } catch (Exception ignored) {
            return null;
        }
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public byte[] toBytes() {
        return toJson().getBytes(StandardCharsets.UTF_8);
    }

    public static NetworkEnvelope fromJson(String json) {
        return GSON.fromJson(json, NetworkEnvelope.class);
    }

    public static NetworkEnvelope fromBytes(byte[] bytes) {
        return fromJson(new String(bytes, StandardCharsets.UTF_8));
    }

    public static Gson gson() {
        return GSON;
    }

    public <T> T payload(Class<T> type) {
        if (data == null) return null;
        return GSON.fromJson(data, type);
    }

    public static JsonObject object(Object payload) {
        JsonElement element = GSON.toJsonTree(payload);
        return element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }
}
