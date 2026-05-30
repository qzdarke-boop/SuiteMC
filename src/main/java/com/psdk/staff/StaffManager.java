package com.psdk.staff;

import com.psdk.PSDK;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class StaffManager {

    private final PSDK plugin;
    private final Set<UUID> staffChatEnabled = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Deque<String>> commandHistory = new ConcurrentHashMap<>();
    private static final int MAX_COMMAND_LOG = 15;

    public StaffManager(PSDK plugin) {
        this.plugin = plugin;
    }

    public void logCommand(Player player, String commandLine) {
        commandHistory.computeIfAbsent(player.getUniqueId(), u -> new ArrayDeque<>());
        Deque<String> deque = commandHistory.get(player.getUniqueId());
        synchronized (deque) {
            deque.addLast("[" + System.currentTimeMillis() + "] " + commandLine);
            while (deque.size() > MAX_COMMAND_LOG) deque.removeFirst();
        }
    }

    public List<String> getLastCommands(UUID uuid) {
        Deque<String> deque = commandHistory.get(uuid);
        if (deque == null) return List.of();
        synchronized (deque) {
            return new ArrayList<>(deque);
        }
    }

    public boolean toggleStaffChat(UUID uuid) {
        if (staffChatEnabled.contains(uuid)) {
            staffChatEnabled.remove(uuid);
            return false;
        }
        staffChatEnabled.add(uuid);
        return true;
    }

    public boolean isStaffChatEnabled(UUID uuid) {
        return staffChatEnabled.contains(uuid);
    }

    public Set<UUID> getStaffChatPlayers() {
        return Collections.unmodifiableSet(staffChatEnabled);
    }
}
