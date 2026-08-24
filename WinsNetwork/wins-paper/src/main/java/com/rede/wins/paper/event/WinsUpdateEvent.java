package com.rede.wins.paper.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class WinsUpdateEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID uuid;
    private final String name;
    private final int wins;
    private final boolean resetAll;

    public WinsUpdateEvent(UUID uuid, String name, int wins, boolean resetAll) {
        super(true);
        this.uuid = uuid;
        this.name = name;
        this.wins = wins;
        this.resetAll = resetAll;
    }

    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public int getWins() { return wins; }
    public boolean isResetAll() { return resetAll; }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
