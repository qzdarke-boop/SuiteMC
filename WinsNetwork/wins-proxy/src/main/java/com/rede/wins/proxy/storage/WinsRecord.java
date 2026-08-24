package com.rede.wins.proxy.storage;

import java.util.UUID;

public record WinsRecord(UUID uuid, String name, int wins) {
}
