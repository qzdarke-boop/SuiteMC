package com.rede.wins.common;

import java.util.UUID;

public final class TopWinsEntry {
    public String uuid;
    public String name;
    public int wins;
    public int position;

    public TopWinsEntry() {}

    public TopWinsEntry(UUID uuid, String name, int wins, int position) {
        this.uuid = uuid.toString();
        this.name = name;
        this.wins = wins;
        this.position = position;
    }

    public UUID uuid() {
        return uuid == null || uuid.isBlank() ? null : UUID.fromString(uuid);
    }
}
