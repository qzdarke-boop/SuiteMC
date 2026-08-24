package com.rede.wins.common;

import java.util.ArrayList;
import java.util.List;

public final class MigratePayload {
    public String origin;
    public List<PlayerWinsData> players = new ArrayList<>();

    public MigratePayload() {}
}
