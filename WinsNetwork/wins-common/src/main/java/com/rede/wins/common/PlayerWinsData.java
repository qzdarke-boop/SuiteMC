package com.rede.wins.common;

import java.util.UUID;

public final class PlayerWinsData {
    public String uuid;
    public String name;
    public int wins;

    public PlayerWinsData() {}

    public PlayerWinsData(UUID uuid, String name, int wins) {
        this.uuid = uuid.toString();
        this.name = name;
        this.wins = wins;
    }

    public UUID uuid() {
        return UUID.fromString(uuid);
    }
}
