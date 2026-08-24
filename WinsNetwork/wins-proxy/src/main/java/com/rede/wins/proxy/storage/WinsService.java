package com.rede.wins.proxy.storage;

import com.rede.wins.common.BroadcastPayload;
import com.rede.wins.common.PlayerWinsData;
import com.rede.wins.common.SnapshotPayload;
import com.rede.wins.common.TopWinsEntry;
import com.rede.wins.proxy.WinsProxy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WinsService {
    private final WinsProxy plugin;
    private final WinsRepository repository;
    private final Object lock = new Object();
    private final Map<UUID, WinsRecord> cache = new ConcurrentHashMap<>();
    private volatile List<WinsRecord> top = List.of();

    public WinsService(WinsProxy plugin, WinsRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public void load() {
        synchronized (lock) {
            cache.clear();
            for (WinsRecord record : repository.findAllPositive()) {
                cache.put(record.uuid(), record);
            }
            rebuildTop();
        }
        plugin.getLogger().info("Wins carregadas: {} jogadores.", cache.size());
    }

    public int getWins(UUID uuid) {
        synchronized (lock) {
            return getWinsLocked(uuid);
        }
    }

    public WinsRecord setWins(UUID uuid, String name, int amount) {
        synchronized (lock) {
            return setWinsLocked(uuid, name, amount);
        }
    }

    public WinsRecord addWins(UUID uuid, String name, int amount) {
        synchronized (lock) {
            return setWinsLocked(uuid, name, getWinsLocked(uuid) + amount);
        }
    }

    public WinsRecord removeWins(UUID uuid, String name, int amount) {
        synchronized (lock) {
            return setWinsLocked(uuid, name, getWinsLocked(uuid) - amount);
        }
    }

    public WinsRecord reset(UUID uuid, String name) {
        return setWins(uuid, name, 0);
    }

    public void resetAll() {
        synchronized (lock) {
            cache.clear();
            repository.resetAll();
            rebuildTop();
        }
    }

    public int importPreservingMax(List<WinsRecord> records) {
        synchronized (lock) {
            int imported = repository.importPreservingMax(records);
            cache.clear();
            for (WinsRecord record : repository.findAllPositive()) {
                cache.put(record.uuid(), record);
            }
            rebuildTop();
            return imported;
        }
    }

    public List<WinsRecord> listAll() {
        synchronized (lock) {
            rebuildTop();
            return new ArrayList<>(top);
        }
    }

    public SnapshotPayload snapshot() {
        SnapshotPayload payload = new SnapshotPayload();
        for (WinsRecord record : cache.values()) {
            payload.players.add(new PlayerWinsData(record.uuid(), record.name(), record.wins()));
        }
        int position = 1;
        for (WinsRecord record : top) {
            payload.top.add(new TopWinsEntry(record.uuid(), record.name(), record.wins(), position++));
        }
        payload.totalPlayers = payload.players.size();
        return payload;
    }

    public BroadcastPayload broadcastOf(WinsRecord record, int amount) {
        return new BroadcastPayload(record.name(), amount, record.wins());
    }

    public void rememberName(UUID uuid, String name) {
        synchronized (lock) {
            WinsRecord current = cache.get(uuid);
            if (current == null) return;
            if (name == null || name.isBlank() || name.equals(current.name())) return;
            WinsRecord updated = new WinsRecord(uuid, name, current.wins());
            cache.put(uuid, updated);
            repository.upsert(uuid, name, current.wins());
            rebuildTop();
        }
    }

    private int getWinsLocked(UUID uuid) {
        WinsRecord cached = cache.get(uuid);
        if (cached != null) return cached.wins();
        return repository.getWins(uuid);
    }

    private WinsRecord setWinsLocked(UUID uuid, String name, int amount) {
        int sanitized = Math.max(0, amount);
        if (sanitized <= 0) {
            cache.remove(uuid);
            repository.delete(uuid);
            rebuildTop();
            return new WinsRecord(uuid, safeName(name), 0);
        }
        WinsRecord record = new WinsRecord(uuid, safeName(name), sanitized);
        cache.put(uuid, record);
        repository.upsert(uuid, record.name(), sanitized);
        rebuildTop();
        return record;
    }

    private void rebuildTop() {
        top = cache.values().stream()
                .filter(record -> record.wins() > 0)
                .sorted(Comparator.comparingInt(WinsRecord::wins).reversed()
                        .thenComparing(WinsRecord::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String safeName(String name) {
        return name == null || name.isBlank() ? "Desconhecido" : name;
    }
}
