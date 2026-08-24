package com.rede.wins.paper.topboard;

import com.rede.wins.common.TopWinsEntry;
import com.rede.wins.paper.WinsPaper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TopWinsManager {
    public static final String TAG = "wins_topboard";
    private static final float VIEW_RANGE = 64f;
    private static final double HOLO_RANGE_SQ = 48.0 * 48.0;
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final WinsPaper plugin;
    private final Map<String, TopWinsBoard> boards = new ConcurrentHashMap<>();
    private final Map<UUID, TopWinsBoard> byInteraction = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, UUID>> playerDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, TopWinsView>> playerViews = new ConcurrentHashMap<>();
    private File boardsFile;
    private YamlConfiguration boardsConfig;

    public TopWinsManager(WinsPaper plugin) {
        this.plugin = plugin;
    }

    public void start() {
        loadAll();
        spawnAll();
        startRefreshTask();
        startProximityTask();
    }

    public void shutdown() {
        despawnAll();
        saveAll();
    }

    public void loadAll() {
        boards.clear();
        byInteraction.clear();
        boardsFile = new File(plugin.getDataFolder(), "topboards.yml");
        boardsConfig = YamlConfiguration.loadConfiguration(boardsFile);
        if (boardsConfig.getConfigurationSection("boards") == null) return;
        for (String id : boardsConfig.getConfigurationSection("boards").getKeys(false)) {
            String path = "boards." + id + ".";
            TopWinsBoard board = new TopWinsBoard(
                    id,
                    boardsConfig.getString(path + "world", "world"),
                    boardsConfig.getDouble(path + "x"),
                    boardsConfig.getDouble(path + "y"),
                    boardsConfig.getDouble(path + "z"));
            String interaction = boardsConfig.getString(path + "interaction", "");
            if (interaction != null && !interaction.isBlank()) {
                try {
                    board.setInteractionUuid(UUID.fromString(interaction));
                } catch (IllegalArgumentException ignored) {
                }
            }
            boards.put(id, board);
            if (board.getInteractionUuid() != null) {
                byInteraction.put(board.getInteractionUuid(), board);
            }
        }
    }

    public void spawnAll() {
        clearOrphans();
        for (TopWinsBoard board : boards.values()) {
            spawnSharedInteraction(board);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayerHolograms(player);
        }
    }

    public void despawnAll() {
        for (Player player : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            removeAllPlayerHolograms(player);
        }
        for (TopWinsBoard board : boards.values()) {
            removeEntity(board.getInteractionUuid());
        }
    }

    public TopWinsBoard createBoard(Location loc) {
        String id = UUID.randomUUID().toString();
        TopWinsBoard board = new TopWinsBoard(id, loc);
        boards.put(id, board);
        spawnSharedInteraction(board);
        saveBoard(board);
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayerHolograms(player);
        }
        return board;
    }

    public boolean removeBoard(TopWinsBoard board) {
        if (board == null) return false;
        removeEntity(board.getInteractionUuid());
        if (board.getInteractionUuid() != null) byInteraction.remove(board.getInteractionUuid());
        for (Map<String, UUID> displays : playerDisplays.values()) {
            removeEntity(displays.remove(board.getId()));
        }
        for (Map<String, TopWinsView> views : playerViews.values()) {
            views.remove(board.getId());
        }
        boards.remove(board.getId());
        boardsConfig.set("boards." + board.getId(), null);
        saveAll();
        return true;
    }

    public TopWinsBoard findNearest(Location loc, double maxDistSq) {
        TopWinsBoard nearest = null;
        double best = maxDistSq;
        for (TopWinsBoard board : boards.values()) {
            Location bl = board.getLocation();
            if (bl == null || !bl.getWorld().equals(loc.getWorld())) continue;
            double d = bl.distanceSquared(loc);
            if (d <= best) {
                best = d;
                nearest = board;
            }
        }
        return nearest;
    }

    public TopWinsBoard getByInteraction(UUID interactionUuid) {
        return byInteraction.get(interactionUuid);
    }

    public TopWinsBoard getByPlayerDisplay(UUID playerUuid, UUID displayUuid) {
        Map<String, UUID> displays = playerDisplays.get(playerUuid);
        if (displays == null) return null;
        for (Map.Entry<String, UUID> entry : displays.entrySet()) {
            if (displayUuid.equals(entry.getValue())) {
                return boards.get(entry.getKey());
            }
        }
        return null;
    }

    public boolean isTopBoardEntity(Entity entity) {
        return entity.getScoreboardTags().contains(TAG);
    }

    public void nextPage(Player player, TopWinsBoard board) {
        getViewState(player, board).nextPage();
        refreshPlayerHologram(player, board);
    }

    public void updatePlayerHolograms(Player player) {
        if (!player.isOnline()) return;
        Location ploc = player.getLocation();
        for (TopWinsBoard board : boards.values()) {
            Location bloc = board.getLocation();
            if (bloc == null || !bloc.getWorld().equals(ploc.getWorld())
                    || ploc.distanceSquared(bloc) > HOLO_RANGE_SQ) {
                removePlayerHologram(player, board);
                continue;
            }
            ensurePlayerHologram(player, board);
        }
    }

    public void removeAllPlayerHolograms(Player player) {
        Map<String, UUID> displays = playerDisplays.remove(player.getUniqueId());
        if (displays != null) {
            for (UUID displayId : displays.values()) {
                removeEntity(displayId);
            }
        }
        playerViews.remove(player.getUniqueId());
    }

    public void refreshAllNow() {
        Bukkit.getScheduler().runTask(plugin, this::refreshAllPlayerHolograms);
    }

    public void reload() {
        despawnAll();
        loadAll();
        spawnAll();
    }

    private TopWinsView getViewState(Player player, TopWinsBoard board) {
        return playerViews
                .computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(board.getId(), k -> new TopWinsView());
    }

    private void saveBoard(TopWinsBoard board) {
        String path = "boards." + board.getId() + ".";
        boardsConfig.set(path + "world", board.worldName());
        boardsConfig.set(path + "x", board.x());
        boardsConfig.set(path + "y", board.y());
        boardsConfig.set(path + "z", board.z());
        boardsConfig.set(path + "interaction",
                board.getInteractionUuid() == null ? "" : board.getInteractionUuid().toString());
        saveAll();
    }

    private void saveAll() {
        try {
            boardsConfig.save(boardsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Falha ao salvar topboards.yml: " + e.getMessage());
        }
    }

    private void ensureBoardInteraction(TopWinsBoard board) {
        UUID uuid = board.getInteractionUuid();
        if (uuid != null) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity instanceof Interaction interaction && interaction.isValid()) {
                byInteraction.putIfAbsent(uuid, board);
                return;
            }
            byInteraction.remove(uuid);
        }
        spawnSharedInteraction(board);
    }

    private void spawnSharedInteraction(TopWinsBoard board) {
        Location loc = board.getLocation();
        if (loc == null || loc.getWorld() == null) return;
        removeEntity(board.getInteractionUuid());
        Location interactLoc = loc.clone().add(0, 1.2, 0);
        Interaction interaction = loc.getWorld().spawn(interactLoc, Interaction.class, e -> {
            e.setInteractionWidth(3.2f);
            e.setInteractionHeight(3.0f);
            e.setResponsive(true);
            e.setPersistent(false);
            e.setInvulnerable(true);
            e.addScoreboardTag(TAG);
        });
        board.setInteractionUuid(interaction.getUniqueId());
        byInteraction.put(interaction.getUniqueId(), board);
        saveBoard(board);
    }

    private void ensurePlayerHologram(Player player, TopWinsBoard board) {
        Map<String, UUID> displays = playerDisplays.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>());
        UUID existing = displays.get(board.getId());
        if (existing != null) {
            Entity entity = Bukkit.getEntity(existing);
            if (entity instanceof TextDisplay td && td.isValid()) {
                refreshPlayerHologram(player, board);
                return;
            }
            displays.remove(board.getId());
        }
        spawnPlayerHologram(player, board);
    }

    private void spawnPlayerHologram(Player player, TopWinsBoard board) {
        Location loc = board.getLocation();
        if (loc == null || loc.getWorld() == null) return;
        Location displayLoc = loc.clone().add(0, 1.8, 0);
        TextDisplay display = loc.getWorld().spawn(displayLoc, TextDisplay.class, e -> {
            e.text(Component.empty());
            e.setBillboard(Display.Billboard.VERTICAL);
            e.setAlignment(TextDisplay.TextAlignment.CENTER);
            e.setSeeThrough(false);
            e.setShadowed(true);
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setLineWidth(320);
            e.setViewRange(VIEW_RANGE);
            e.setPersistent(false);
            e.setInvulnerable(true);
            e.setVisibleByDefault(false);
            e.addScoreboardTag(TAG);
        });
        player.showEntity(plugin, display);
        playerDisplays.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>())
                .put(board.getId(), display.getUniqueId());
        refreshPlayerHologram(player, board);
    }

    private void removePlayerHologram(Player player, TopWinsBoard board) {
        Map<String, UUID> displays = playerDisplays.get(player.getUniqueId());
        if (displays == null) return;
        removeEntity(displays.remove(board.getId()));
    }

    private void refreshPlayerHologram(Player player, TopWinsBoard board) {
        TopWinsView view = getViewState(player, board);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<TopWinsEntry> page = plugin.getCache().getTopPage(view.getPage(), TopWinsView.PAGE_SIZE);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                applyPlayerDisplayText(player, board, buildDisplayText(view, page));
            });
        });
    }

    private void applyPlayerDisplayText(Player player, TopWinsBoard board, Component text) {
        Map<String, UUID> displays = playerDisplays.get(player.getUniqueId());
        if (displays == null) return;
        UUID displayId = displays.get(board.getId());
        if (displayId == null) return;
        Entity entity = Bukkit.getEntity(displayId);
        if (entity instanceof TextDisplay td && td.isValid()) {
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.text(text);
        }
    }

    private Component buildDisplayText(TopWinsView view, List<TopWinsEntry> entries) {
        Component result = MM.deserialize("<!italic>" + TopWinsFormat.COLOR + "<bold>" + TopWinsFormat.TITLE + "</bold><reset>\n")
                .append(MM.deserialize("<!italic><reset><#848c94>Global\n\n"));
        int startRank = view.rankStart();
        for (int i = 0; i < TopWinsView.PAGE_SIZE; i++) {
            int rank = startRank + i;
            if (i < entries.size() && entries.get(i).wins > 0) {
                result = result.append(TopWinsFormat.buildHologramRankLine(rank, entries.get(i)));
            } else {
                result = result.append(TopWinsFormat.buildHologramEmptyLine(rank));
            }
        }
        return result.append(MM.deserialize(
                "\n<!italic><reset><#848c94>" + view.rankStart() + "–" + view.rankEnd()
                        + "  <#cbd1d7>|  Global"));
    }

    private void refreshAllPlayerHolograms() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, UUID> displays = playerDisplays.get(player.getUniqueId());
            if (displays == null || displays.isEmpty()) continue;
            for (String boardId : displays.keySet()) {
                TopWinsBoard board = boards.get(boardId);
                if (board != null) refreshPlayerHologram(player, board);
            }
        }
    }

    private void startRefreshTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                refreshAllPlayerHolograms();
            }
        }.runTaskTimer(plugin, 300L, 300L);
    }

    private void startProximityTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (TopWinsBoard board : boards.values()) {
                    Location loc = board.getLocation();
                    if (loc == null || loc.getWorld() == null) continue;
                    if (!loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) continue;
                    ensureBoardInteraction(board);
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updatePlayerHolograms(player);
                }
            }
        }.runTaskTimer(plugin, 40L, 40L);
    }

    private void clearOrphans() {
        Set<UUID> owned = new HashSet<>();
        for (TopWinsBoard board : boards.values()) {
            if (board.getInteractionUuid() != null) owned.add(board.getInteractionUuid());
        }
        for (Map<String, UUID> map : playerDisplays.values()) {
            owned.addAll(map.values());
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!entity.getScoreboardTags().contains(TAG)) continue;
                if (!owned.contains(entity.getUniqueId())) {
                    entity.remove();
                }
            }
        }
    }

    private void removeEntity(UUID uuid) {
        if (uuid == null) return;
        Entity entity = Bukkit.getEntity(uuid);
        if (entity != null) entity.remove();
    }
}
