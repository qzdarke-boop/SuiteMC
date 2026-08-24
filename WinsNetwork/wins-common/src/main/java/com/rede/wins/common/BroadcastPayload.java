package com.rede.wins.common;

public final class BroadcastPayload {
    public String player;
    public int amount;
    public int total;

    public BroadcastPayload() {}

    public BroadcastPayload(String player, int amount, int total) {
        this.player = player;
        this.amount = amount;
        this.total = total;
    }
}
