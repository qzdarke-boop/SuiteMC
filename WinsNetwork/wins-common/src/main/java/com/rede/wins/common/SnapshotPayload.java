package com.rede.wins.common;

import java.util.ArrayList;
import java.util.List;

public final class SnapshotPayload {
    public List<PlayerWinsData> players = new ArrayList<>();
    public List<TopWinsEntry> top = new ArrayList<>();
    public int totalPlayers;
    public boolean reset;

    public SnapshotPayload() {}
}
