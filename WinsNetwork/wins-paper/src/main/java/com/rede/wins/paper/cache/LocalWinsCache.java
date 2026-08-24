package com.rede.wins.paper.cache;

import com.rede.wins.common.PlayerWinsData;
import com.rede.wins.common.SnapshotPayload;
import com.rede.wins.common.TopWinsEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LocalWinsCache {
    private final Map<UUID, PlayerWinsData> players = new ConcurrentHashMap<>();
    private volatile List<TopWinsEntry> top = List.of();

    public int getWins(UUID uuid) {
        PlayerWinsData data = players.get(uuid);
        return data == null ? 0 : Math.max(0, data.wins);
    }

    public void applyUpdate(PlayerWinsData data) {
        if (data == null || data.uuid == null) return;
        UUID uuid = data.uuid();
        if (data.wins <= 0) {
            players.remove(uuid);
        } else {
            players.put(uuid, data);
        }
        rebuildTop();
    }

    public void applySnapshot(SnapshotPayload snapshot) {
        if (snapshot == null) return;
        if (snapshot.reset) {
            resetAll();
            return;
        }
        players.clear();
        if (snapshot.players != null) {
            for (PlayerWinsData data : snapshot.players) {
                if (data == null || data.uuid == null || data.wins <= 0) continue;
                players.put(data.uuid(), data);
            }
        }
        if (snapshot.top != null && !snapshot.top.isEmpty()) {
            top = List.copyOf(snapshot.top);
        } else {
            rebuildTop();
        }
    }

    public void resetAll() {
        players.clear();
        top = List.of();
    }

    public TopWinsEntry getTop(int position) {
        List<TopWinsEntry> snapshot = top;
        if (position < 1 || position > snapshot.size()) return null;
        return snapshot.get(position - 1);
    }

    public List<TopWinsEntry> getTopPage(int page, int pageSize) {
        List<TopWinsEntry> snapshot = top;
        int from = page * pageSize;
        if (from >= snapshot.size()) return List.of();
        int to = Math.min(snapshot.size(), from + pageSize);
        return snapshot.subList(from, to);
    }

    public int totalPlayers() {
        return players.size();
    }

    public List<PlayerWinsData> allPlayers() {
        return new ArrayList<>(players.values());
    }

    public List<TopWinsEntry> listAll() {
        rebuildTop();
        return List.copyOf(top);
    }

    private void rebuildTop() {
        List<TopWinsEntry> rebuilt = new ArrayList<>();
        List<PlayerWinsData> sorted = players.values().stream()
                .filter(data -> data.wins > 0)
                .sorted((a, b) -> Integer.compare(b.wins, a.wins))
                .toList();
        int position = 1;
        for (PlayerWinsData data : sorted) {
            rebuilt.add(new TopWinsEntry(data.uuid(),
                    data.name == null || data.name.isBlank() ? "Desconhecido" : data.name,
                    data.wins, position++));
        }
        top = rebuilt;
    }
}
