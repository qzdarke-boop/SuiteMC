package com.psdk.clan;

import com.psdk.PSDK;
import org.bukkit.Bukkit;

import java.sql.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class ClanManager {

    private final PSDK plugin;
    private final Map<UUID, Clan> playerClanCache = new ConcurrentHashMap<>();

    public ClanManager(PSDK plugin) {
        this.plugin = plugin;
        ensureTables();
    }

    private void ensureTables() {
        try (Statement stmt = plugin.getDatabaseManager().getConnection().createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS clans (id INTEGER PRIMARY KEY AUTOINCREMENT, tag TEXT NOT NULL UNIQUE, name TEXT NOT NULL, leader TEXT NOT NULL, color TEXT NOT NULL DEFAULT '#FFFFFF', public INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL DEFAULT 0)");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_members (clan_id INTEGER NOT NULL, player_uuid TEXT NOT NULL, player_name TEXT NOT NULL, role TEXT NOT NULL DEFAULT 'membro', joined_at INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (clan_id, player_uuid))");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_invites (clan_id INTEGER NOT NULL, player_uuid TEXT NOT NULL, invited_at INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (clan_id, player_uuid))");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_permissions (clan_id INTEGER NOT NULL, player_uuid TEXT NOT NULL, perm_invite INTEGER NOT NULL DEFAULT 0, perm_kick INTEGER NOT NULL DEFAULT 0, perm_chest INTEGER NOT NULL DEFAULT 1, perm_market INTEGER NOT NULL DEFAULT 1, PRIMARY KEY (clan_id, player_uuid))");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_chest (clan_id INTEGER PRIMARY KEY, inventory TEXT NOT NULL DEFAULT '')");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_market_items (id INTEGER PRIMARY KEY AUTOINCREMENT, clan_id INTEGER NOT NULL, seller TEXT NOT NULL, item_data TEXT NOT NULL, price REAL NOT NULL, listed_at INTEGER NOT NULL DEFAULT 0)");
            stmt.execute("CREATE TABLE IF NOT EXISTS clan_allies (clan_id INTEGER NOT NULL, ally_clan_id INTEGER NOT NULL, PRIMARY KEY (clan_id, ally_clan_id))");
            try { stmt.execute("ALTER TABLE clans ADD COLUMN public INTEGER NOT NULL DEFAULT 0"); } catch (SQLException ignored) {}
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Erro ao criar tabelas de clan", e);
        }
    }

    public Clan createClan(UUID leader, String tag, String name, boolean bypassTagLimit) {
        if (!bypassTagLimit) tag = tag.toUpperCase();
        if (!bypassTagLimit && !tag.matches("[A-Z0-9]+")) return null;
        if (!bypassTagLimit && (tag.length() < 3 || tag.length() > 4)) return null;
        if (bypassTagLimit && tag.length() < 2) return null;
        if (name.length() < 3 || name.length() > 16) return null;
        if (getClanByTag(tag) != null) return null;
        if (getClanByPlayer(leader) != null) return null;

        long now = System.currentTimeMillis();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT INTO clans (tag, name, leader, color, created) VALUES (?, ?, ?, '#FFFFFF', ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, tag);
            ps.setString(2, name);
            ps.setString(3, leader.toString());
            ps.setLong(4, now);
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (!keys.next()) return null;
            int clanId = keys.getInt(1);

            String leaderName = Bukkit.getOfflinePlayer(leader).getName();
            if (leaderName == null) leaderName = "???";

            try (PreparedStatement ps2 = plugin.getDatabaseManager().getConnection().prepareStatement(
                    "INSERT INTO clan_members (clan_id, player_uuid, player_name, role, joined_at) VALUES (?, ?, ?, 'lider', ?)")) {
                ps2.setInt(1, clanId);
                ps2.setString(2, leader.toString());
                ps2.setString(3, leaderName);
                ps2.setLong(4, now);
                ps2.executeUpdate();
            }

            Clan clan = new Clan(clanId, tag, name, leader, "#FFFFFF", now, false);
            clan.setMembers(List.of(new ClanMember(leader, leaderName, "lider", now)));
            invalidateCache();
            return clan;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao criar clan", e);
            return null;
        }
    }

    public boolean deleteClan(int clanId) {
        try (Connection conn = plugin.getDatabaseManager().getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM clan_invites WHERE clan_id = ?")) {
                ps.setInt(1, clanId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM clan_members WHERE clan_id = ?")) {
                ps.setInt(1, clanId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM clans WHERE id = ?")) {
                ps.setInt(1, clanId);
                ps.executeUpdate();
            }
            invalidateCache();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao deletar clan", e);
            return false;
        }
    }

    public Clan getClanByPlayer(UUID player) {
        Clan cached = playerClanCache.get(player);
        if (cached != null) return cached;

        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT c.id, c.tag, c.name, c.leader, c.color, c.public, c.created FROM clans c " +
                "JOIN clan_members m ON c.id = m.clan_id WHERE m.player_uuid = ?")) {
            ps.setString(1, player.toString());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Clan clan = buildClanFromResultSet(rs);
                clan.setMembers(getMembers(clan.getId()));
                playerClanCache.put(player, clan);
                return clan;
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar clan do jogador", e);
        }
        return null;
    }

    public Clan getClanByTag(String tag) {
        Clan clan = fetchClanByTagExact(tag);
        if (clan == null && !tag.equals(tag.toUpperCase())) {
            clan = fetchClanByTagExact(tag.toUpperCase());
        }
        return clan;
    }

    private Clan fetchClanByTagExact(String tag) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT id, tag, name, leader, color, public, created FROM clans WHERE tag = ?")) {
            ps.setString(1, tag);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Clan clan = buildClanFromResultSet(rs);
                clan.setMembers(getMembers(clan.getId()));
                return clan;
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar clan por tag", e);
        }
        return null;
    }

    public List<Clan> getAllClans() {
        List<Clan> clans = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT id, tag, name, leader, color, public, created FROM clans")) {
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Clan clan = buildClanFromResultSet(rs);
                clan.setMembers(getMembers(clan.getId()));
                clans.add(clan);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao listar clans", e);
        }
        return clans;
    }

    public List<Clan> getOnlineClans() {
        return getPublicOnlineClans();
    }

    public List<Clan> getPublicOnlineClans() {
        List<Clan> all = getAllClans();
        List<Clan> online = new ArrayList<>();
        for (Clan clan : all) {
            if (!clan.isPublic()) continue;
            for (ClanMember member : clan.getMembers()) {
                if (Bukkit.getPlayer(member.uuid()) != null) {
                    online.add(clan);
                    break;
                }
            }
        }
        return online;
    }

    public boolean setClanPublic(int clanId, boolean isPublic) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "UPDATE clans SET public = ? WHERE id = ?")) {
            ps.setInt(1, isPublic ? 1 : 0);
            ps.setInt(2, clanId);
            ps.executeUpdate();
            invalidateCache();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao alterar visibilidade do clan", e);
            return false;
        }
    }

    public boolean addAlly(int clanId, int allyClanId) {
        if (clanId == allyClanId) return false;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT OR IGNORE INTO clan_allies (clan_id, ally_clan_id) VALUES (?, ?)")) {
            ps.setInt(1, clanId);
            ps.setInt(2, allyClanId);
            ps.executeUpdate();
            try (PreparedStatement ps2 = plugin.getDatabaseManager().getConnection().prepareStatement(
                    "INSERT OR IGNORE INTO clan_allies (clan_id, ally_clan_id) VALUES (?, ?)")) {
                ps2.setInt(1, allyClanId);
                ps2.setInt(2, clanId);
                ps2.executeUpdate();
            }
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao adicionar aliado", e);
            return false;
        }
    }

    public boolean removeAlly(int clanId, int allyClanId) {
        try (Connection conn = plugin.getDatabaseManager().getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM clan_allies WHERE clan_id = ? AND ally_clan_id = ?")) {
                ps.setInt(1, clanId);
                ps.setInt(2, allyClanId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM clan_allies WHERE clan_id = ? AND ally_clan_id = ?")) {
                ps.setInt(1, allyClanId);
                ps.setInt(2, clanId);
                ps.executeUpdate();
            }
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover aliado", e);
            return false;
        }
    }

    public List<Clan> getAllies(int clanId) {
        List<Clan> allies = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT c.id, c.tag, c.name, c.leader, c.color, c.public, c.created FROM clan_allies a JOIN clans c ON c.id = a.ally_clan_id WHERE a.clan_id = ?")) {
            ps.setInt(1, clanId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                allies.add(buildClanFromResultSet(rs));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar aliados", e);
        }
        return allies;
    }

    public boolean areAllied(int clanId, int otherClanId) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT 1 FROM clan_allies WHERE clan_id = ? AND ally_clan_id = ?")) {
            ps.setInt(1, clanId);
            ps.setInt(2, otherClanId);
            return ps.executeQuery().next();
        } catch (SQLException e) {
            return false;
        }
    }

    public boolean invitePlayer(int clanId, UUID target) {
        if (getClanByPlayer(target) != null) return false;
        long now = System.currentTimeMillis();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT OR REPLACE INTO clan_invites (clan_id, player_uuid, invited_at) VALUES (?, ?, ?)")) {
            ps.setInt(1, clanId);
            ps.setString(2, target.toString());
            ps.setLong(3, now);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao convidar jogador", e);
            return false;
        }
    }

    public List<Clan> getInvitesFor(UUID player) {
        List<Clan> invites = new ArrayList<>();
        long cutoff = System.currentTimeMillis() - (24 * 60 * 60 * 1000L);
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT c.id, c.tag, c.name, c.leader, c.color, c.public, c.created FROM clan_invites i " +
                "JOIN clans c ON i.clan_id = c.id WHERE i.player_uuid = ? AND i.invited_at > ?")) {
            ps.setString(1, player.toString());
            ps.setLong(2, cutoff);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                invites.add(buildClanFromResultSet(rs));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar convites", e);
        }
        cleanExpiredInvites();
        return invites;
    }

    public boolean acceptInvite(UUID player, String tag) {
        Clan clan = getClanByTag(tag);
        if (clan == null) return false;
        if (getClanByPlayer(player) != null) return false;
        if (clan.getMembers().size() >= 15) return false;

        try (PreparedStatement check = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT 1 FROM clan_invites WHERE clan_id = ? AND player_uuid = ?")) {
            check.setInt(1, clan.getId());
            check.setString(2, player.toString());
            if (!check.executeQuery().next()) return false;
        } catch (SQLException e) {
            return false;
        }

        String playerName = Bukkit.getOfflinePlayer(player).getName();
        if (playerName == null) playerName = "???";
        long now = System.currentTimeMillis();

        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT INTO clan_members (clan_id, player_uuid, player_name, role, joined_at) VALUES (?, ?, ?, 'membro', ?)")) {
            ps.setInt(1, clan.getId());
            ps.setString(2, player.toString());
            ps.setString(3, playerName);
            ps.setLong(4, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao aceitar convite", e);
            return false;
        }

        removeInvite(player, tag);
        invalidateCache();
        return true;
    }

    public void removeInvite(UUID player, String tag) {
        Clan clan = getClanByTag(tag);
        if (clan == null) return;
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "DELETE FROM clan_invites WHERE clan_id = ? AND player_uuid = ?")) {
            ps.setInt(1, clan.getId());
            ps.setString(2, player.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover convite", e);
        }
    }

    public boolean removeMember(int clanId, UUID player) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "DELETE FROM clan_members WHERE clan_id = ? AND player_uuid = ?")) {
            ps.setInt(1, clanId);
            ps.setString(2, player.toString());
            ps.executeUpdate();
            invalidateCache();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover membro", e);
            return false;
        }
    }

    public List<ClanMember> getMembers(int clanId) {
        List<ClanMember> members = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT player_uuid, player_name, role, joined_at FROM clan_members WHERE clan_id = ?")) {
            ps.setInt(1, clanId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                members.add(new ClanMember(
                        UUID.fromString(rs.getString("player_uuid")),
                        rs.getString("player_name"),
                        rs.getString("role"),
                        rs.getLong("joined_at")
                ));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar membros", e);
        }
        return members;
    }

    public void invalidateCache() {
        playerClanCache.clear();
    }

    public void setClanColor(int clanId, String hex) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "UPDATE clans SET color = ? WHERE id = ?")) {
            ps.setString(1, hex);
            ps.setInt(2, clanId);
            ps.executeUpdate();
            invalidateCache();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao alterar cor do clan", e);
        }
    }

    private void cleanExpiredInvites() {
        long cutoff = System.currentTimeMillis() - (24 * 60 * 60 * 1000L);
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "DELETE FROM clan_invites WHERE invited_at < ?")) {
            ps.setLong(1, cutoff);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    private Clan buildClanFromResultSet(ResultSet rs) throws SQLException {
        boolean isPublic = false;
        try { isPublic = rs.getInt("public") == 1; } catch (SQLException ignored) {}
        return new Clan(
                rs.getInt("id"),
                rs.getString("tag"),
                rs.getString("name"),
                UUID.fromString(rs.getString("leader")),
                rs.getString("color"),
                rs.getLong("created"),
                isPublic
        );
    }

    // ===== PERMISSIONS =====

    public record ClanPerm(boolean invite, boolean kick, boolean chest, boolean market) {}

    public ClanPerm getPermissions(int clanId, UUID player) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT perm_invite, perm_kick, perm_chest, perm_market FROM clan_permissions WHERE clan_id = ? AND player_uuid = ?")) {
            ps.setInt(1, clanId);
            ps.setString(2, player.toString());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new ClanPerm(rs.getInt("perm_invite") == 1, rs.getInt("perm_kick") == 1,
                        rs.getInt("perm_chest") == 1, rs.getInt("perm_market") == 1);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar permissões", e);
        }
        return new ClanPerm(false, false, true, true);
    }

    public void setPermission(int clanId, UUID player, String perm, boolean value) {
        String col = switch (perm) {
            case "invite" -> "perm_invite";
            case "kick" -> "perm_kick";
            case "chest" -> "perm_chest";
            case "market" -> "perm_market";
            default -> null;
        };
        if (col == null) return;

        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT INTO clan_permissions (clan_id, player_uuid, " + col + ") VALUES (?, ?, ?) " +
                "ON CONFLICT(clan_id, player_uuid) DO UPDATE SET " + col + " = ?")) {
            ps.setInt(1, clanId);
            ps.setString(2, player.toString());
            ps.setInt(3, value ? 1 : 0);
            ps.setInt(4, value ? 1 : 0);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao alterar permissão", e);
        }
    }

    public boolean hasPermission(int clanId, UUID player, String perm) {
        ClanPerm perms = getPermissions(clanId, player);
        return switch (perm) {
            case "invite" -> perms.invite();
            case "kick" -> perms.kick();
            case "chest" -> perms.chest();
            case "market" -> perms.market();
            default -> false;
        };
    }

    // ===== CLAN CHEST =====

    public String getChestData(int clanId) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT inventory FROM clan_chest WHERE clan_id = ?")) {
            ps.setInt(1, clanId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("inventory");
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar baú do clan", e);
        }
        return "";
    }

    public void saveChestData(int clanId, String data) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT OR REPLACE INTO clan_chest (clan_id, inventory) VALUES (?, ?)")) {
            ps.setInt(1, clanId);
            ps.setString(2, data);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao salvar baú do clan", e);
        }
    }

    // ===== CLAN MARKET =====

    public record MarketItem(int id, int clanId, UUID seller, String sellerName, String itemData, double price, long listedAt) {}

    public boolean listMarketItem(int clanId, UUID seller, String itemData, double price) {
        long now = System.currentTimeMillis();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "INSERT INTO clan_market_items (clan_id, seller, item_data, price, listed_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, clanId);
            ps.setString(2, seller.toString());
            ps.setString(3, itemData);
            ps.setDouble(4, price);
            ps.setLong(5, now);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao listar item no mercado", e);
            return false;
        }
    }

    public List<MarketItem> getMarketItems(int clanId) {
        List<MarketItem> items = new ArrayList<>();
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT id, clan_id, seller, item_data, price, listed_at FROM clan_market_items WHERE clan_id = ? ORDER BY listed_at DESC")) {
            ps.setInt(1, clanId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                String sellerUuid = rs.getString("seller");
                String sellerName = Bukkit.getOfflinePlayer(UUID.fromString(sellerUuid)).getName();
                if (sellerName == null) sellerName = "???";
                items.add(new MarketItem(rs.getInt("id"), rs.getInt("clan_id"),
                        UUID.fromString(sellerUuid), sellerName, rs.getString("item_data"),
                        rs.getDouble("price"), rs.getLong("listed_at")));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar itens do mercado", e);
        }
        return items;
    }

    public MarketItem getMarketItem(int itemId) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "SELECT id, clan_id, seller, item_data, price, listed_at FROM clan_market_items WHERE id = ?")) {
            ps.setInt(1, itemId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                String sellerUuid = rs.getString("seller");
                String sellerName = Bukkit.getOfflinePlayer(UUID.fromString(sellerUuid)).getName();
                if (sellerName == null) sellerName = "???";
                return new MarketItem(rs.getInt("id"), rs.getInt("clan_id"),
                        UUID.fromString(sellerUuid), sellerName, rs.getString("item_data"),
                        rs.getDouble("price"), rs.getLong("listed_at"));
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao buscar item do mercado", e);
        }
        return null;
    }

    public boolean removeMarketItem(int itemId) {
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(
                "DELETE FROM clan_market_items WHERE id = ?")) {
            ps.setInt(1, itemId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Erro ao remover item do mercado", e);
            return false;
        }
    }
}
