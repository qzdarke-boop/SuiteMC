package com.psdk.ec;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class EnderChestSeeCommand implements CommandExecutor, TabCompleter {

    public static final String PERMISSION = "psdk.enderchestsee";

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public EnderChestSeeCommand(PSDK plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player staff)) {
            sender.sendMessage(mm.deserialize("<#FF0000>Apenas jogadores podem usar este comando."));
            return true;
        }
        if (!staff.hasPermission(PERMISSION)) {
            staff.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para isso."));
            return true;
        }
        if (args.length < 1) {
            staff.sendMessage(mm.deserialize("<#fcc850>Uso: /ecsee <jogador>"));
            return true;
        }

        Resolved target = resolve(args[0]);
        if (target == null) {
            staff.sendMessage(mm.deserialize("<#FF0000>Jogador <#fcc850>" + args[0] + " <#FF0000>não encontrado."));
            return true;
        }

        staff.sendMessage(mm.deserialize("<#9b59b6>Abrindo ender chest de <#fcc850>" + target.name
                + "<#9b59b6> — você pode tirar e colocar itens."));
        EnderChestGUIListener.openOther(plugin, staff, target.uuid, target.name);
        return true;
    }

    private record Resolved(UUID uuid, String name) {}

    private Resolved resolve(String name) {
        Player online = Bukkit.getPlayer(name);
        if (online != null) return new Resolved(online.getUniqueId(), online.getName());

        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null && (cached.hasPlayedBefore() || cached.isOnline()) && cached.getUniqueId() != null) {
            String n = cached.getName() != null ? cached.getName() : name;
            return new Resolved(cached.getUniqueId(), n);
        }

        for (OfflinePlayer off : Bukkit.getOfflinePlayers()) {
            if (off.getName() != null && off.getName().equalsIgnoreCase(name) && off.getUniqueId() != null) {
                return new Resolved(off.getUniqueId(), off.getName());
            }
        }

        UUID fromDb = uuidFromDatabase(name);
        if (fromDb != null) return new Resolved(fromDb, name);

        @SuppressWarnings("deprecation")
        OfflinePlayer off = Bukkit.getOfflinePlayer(name);
        if (off.hasPlayedBefore() && off.getUniqueId() != null) {
            String n = off.getName() != null ? off.getName() : name;
            return new Resolved(off.getUniqueId(), n);
        }
        return null;
    }

    private UUID uuidFromDatabase(String name) {
        String sql = "SELECT uuid FROM player_economy WHERE name = ? COLLATE NOCASE LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String raw = rs.getString(1);
                    if (raw != null && !raw.isBlank()) return UUID.fromString(raw);
                }
            }
        } catch (Exception ignored) {}
        sql = "SELECT uuid FROM player_data WHERE name = ? COLLATE NOCASE LIMIT 1";
        try (PreparedStatement ps = plugin.getDatabaseManager().getConnection().prepareStatement(sql)) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String raw = rs.getString(1);
                    if (raw != null && !raw.isBlank()) return UUID.fromString(raw);
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !sender.hasPermission(PERMISSION)) return List.of();
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(p.getName());
        }
        return out;
    }
}
