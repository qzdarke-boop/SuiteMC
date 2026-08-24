package com.rede.wins.paper.topboard;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

public final class TopWinsBoard {
    private final String id;
    private final String worldName;
    private final double x;
    private final double y;
    private final double z;
    private UUID interactionUuid;

    public TopWinsBoard(String id, Location loc) {
        this.id = id;
        this.worldName = loc.getWorld().getName();
        this.x = loc.getX();
        this.y = loc.getY();
        this.z = loc.getZ();
    }

    public TopWinsBoard(String id, String worldName, double x, double y, double z) {
        this.id = id;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String getId() { return id; }
    public UUID getInteractionUuid() { return interactionUuid; }
    public void setInteractionUuid(UUID interactionUuid) { this.interactionUuid = interactionUuid; }

    public Location getLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world, x, y, z);
    }

    public String worldName() { return worldName; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
}
