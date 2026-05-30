package com.psdk.clan;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class ClanCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public record ClanColor(String name, String hex, String permission, String material, boolean isGradient) {}

    public static final List<ClanColor> CLAN_COLORS = List.of(
            // Cores sólidas
            new ClanColor("branco", "#FFFFFF", "psdk.clan.cor.branco", "WHITE_DYE", false),
            new ClanColor("cinza", "#AAAAAA", "psdk.clan.cor.cinza", "LIGHT_GRAY_DYE", false),
            new ClanColor("preto", "#333333", "psdk.clan.cor.preto", "BLACK_DYE", false),
            new ClanColor("vermelho", "#FF4444", "psdk.clan.cor.vermelho", "RED_DYE", false),
            new ClanColor("laranja", "#FF8C00", "psdk.clan.cor.laranja", "ORANGE_DYE", false),
            new ClanColor("amarelo", "#FFD700", "psdk.clan.cor.amarelo", "YELLOW_DYE", false),
            new ClanColor("lima", "#32CD32", "psdk.clan.cor.lima", "LIME_DYE", false),
            new ClanColor("verde", "#228B22", "psdk.clan.cor.verde", "GREEN_DYE", false),
            new ClanColor("ciano", "#00CED1", "psdk.clan.cor.ciano", "CYAN_DYE", false),
            new ClanColor("azul", "#4169E1", "psdk.clan.cor.azul", "BLUE_DYE", false),
            new ClanColor("roxo", "#8A2BE2", "psdk.clan.cor.roxo", "PURPLE_DYE", false),
            new ClanColor("magenta", "#FF00FF", "psdk.clan.cor.magenta", "MAGENTA_DYE", false),
            new ClanColor("rosa", "#FF69B4", "psdk.clan.cor.rosa", "PINK_DYE", false),
            new ClanColor("marrom", "#8B4513", "psdk.clan.cor.marrom", "BROWN_DYE", false),
            new ClanColor("dourado", "#FFB800", "psdk.clan.cor.dourado", "GOLD_INGOT", false),
            new ClanColor("aqua", "#00FFFF", "psdk.clan.cor.aqua", "DIAMOND", false),
            new ClanColor("coral", "#FF7F50", "psdk.clan.cor.coral", "FIRE_CORAL", false),
            new ClanColor("turquesa", "#40E0D0", "psdk.clan.cor.turquesa", "PRISMARINE_SHARD", false),
            new ClanColor("violeta", "#EE82EE", "psdk.clan.cor.violeta", "ALLIUM", false)
    );

    public static final List<ClanColor> CLAN_GRADIENTS = List.of(
            // Gradientes
            new ClanColor("arcoiris", "<gradient:#FF4B4B:#FF8B2D:#FFD031:#DCFF39:#6DFF45:#3BFFC7:#58D0FF:#5489FF>", "psdk.clan.gradient.arcoiris", "NETHER_STAR", true),
            new ClanColor("fogo", "<gradient:#FF0000:#FF4500:#FFA500>", "psdk.clan.gradient.fogo", "BLAZE_POWDER", true),
            new ClanColor("oceano", "<gradient:#00CED1:#1E90FF:#0000CD>", "psdk.clan.gradient.oceano", "HEART_OF_THE_SEA", true),
            new ClanColor("floresta", "<gradient:#228B22:#32CD32:#90EE90>", "psdk.clan.gradient.floresta", "OAK_LEAVES", true),
            new ClanColor("anoitecer", "<gradient:#FF6B6B:#C44569:#6C5CE7>", "psdk.clan.gradient.anoitecer", "END_CRYSTAL", true),
            new ClanColor("amanhecer", "<gradient:#FF9A8B:#FECDA6:#FFF6B7>", "psdk.clan.gradient.amanhecer", "SUNFLOWER", true),
            new ClanColor("neon", "<gradient:#FF00FF:#00FFFF:#FF00FF>", "psdk.clan.gradient.neon", "GLOWSTONE_DUST", true),
            new ClanColor("galaxy", "<gradient:#0F0C29:#302B63:#24243E>", "psdk.clan.gradient.galaxy", "ENDER_EYE", true),
            new ClanColor("aurora", "<gradient:#00C9FF:#92FE9D>", "psdk.clan.gradient.aurora", "EMERALD", true),
            new ClanColor("sangue", "<gradient:#8B0000:#DC143C:#FF6347>", "psdk.clan.gradient.sangue", "REDSTONE", true),
            new ClanColor("gelo", "<gradient:#A5FECB:#20BDFF:#5433FF>", "psdk.clan.gradient.gelo", "BLUE_ICE", true),
            new ClanColor("ouro", "<gradient:#F7971E:#FFD200>", "psdk.clan.gradient.ouro", "GOLD_BLOCK", true),
            new ClanColor("rosa-quente", "<gradient:#FF0080:#FF8C00>", "psdk.clan.gradient.rosaquente", "PINK_TULIP", true),
            new ClanColor("menta", "<gradient:#00B09B:#96C93D>", "psdk.clan.gradient.menta", "VINE", true),
            new ClanColor("roxo-azul", "<gradient:#8E2DE2:#4A00E0>", "psdk.clan.gradient.roxoazul", "AMETHYST_SHARD", true),
            new ClanColor("pessego", "<gradient:#FFECD2:#FCB69F>", "psdk.clan.gradient.pessego", "PEONY", true),
            new ClanColor("eletrico", "<gradient:#00F260:#0575E6>", "psdk.clan.gradient.eletrico", "LIGHTNING_ROD", true),
            new ClanColor("lava", "<gradient:#F12711:#F5AF19>", "psdk.clan.gradient.lava", "LAVA_BUCKET", true),
            new ClanColor("noite", "<gradient:#141E30:#243B55>", "psdk.clan.gradient.noite", "BLACK_CONCRETE", true),
            new ClanColor("candy", "<gradient:#FF61D2:#FE9090:#FFCF86>", "psdk.clan.gradient.candy", "COOKIE", true),
            new ClanColor("toxic", "<gradient:#56AB2F:#A8E063>", "psdk.clan.gradient.toxic", "SLIME_BALL", true)
    );

    public static List<ClanColor> getAllColors() {
        List<ClanColor> all = new ArrayList<>();
        all.addAll(CLAN_COLORS);
        all.addAll(CLAN_GRADIENTS);
        return all;
    }

    public static boolean hasColorPermission(Player player, ClanColor color) {
        return player.isOp() || player.hasPermission(color.permission());
    }

    public ClanCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<color:#FF0000>Apenas jogadores podem usar este comando."));
            return true;
        }

        ClanManager cm = plugin.getClanManager();

        if (args.length == 0) {
            Clan clan = cm.getClanByPlayer(player.getUniqueId());
            ClanGUI.openMainMenu(player, clan);
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "criar" -> handleCriar(player, cm, args);
            case "deletar" -> handleDeletar(player, cm);
            case "aceitar" -> handleAceitar(player, cm, args);
            case "sair" -> handleSair(player, cm);
            case "convidar" -> handleConvidar(player, cm, args);
            case "info" -> handleInfo(player, cm, args);
            case "chat" -> handleChat(player, cm, args);
            case "ally" -> handleAlly(player, cm, args);
            case "unally" -> handleUnally(player, cm, args);
            default -> player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan [criar|deletar|aceitar|sair|convidar|info|chat|ally|unally]"));
        }

        return true;
    }

    private void handleCriar(Player player, ClanManager cm, String[] args) {
        if (args.length < 3) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan criar <tag> <nome>"));
            return;
        }
        if (cm.getClanByPlayer(player.getUniqueId()) != null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você já está em um clan!"));
            return;
        }

        boolean infiniteTag = player.hasPermission("psdk.infinitetag") || player.isOp();
        String tag = infiniteTag ? args[1] : args[1].toUpperCase();
        StringBuilder nameBuilder = new StringBuilder();
        for (int i = 2; i < args.length; i++) {
            if (i > 2) nameBuilder.append(" ");
            nameBuilder.append(args[i]);
        }
        String name = nameBuilder.toString();

        if (!infiniteTag && !tag.matches("[A-Z0-9]+")) {
            player.sendMessage(mm.deserialize("<color:#FF0000>A tag deve conter apenas letras e números!"));
            return;
        }
        if (!infiniteTag && (tag.length() < 3 || tag.length() > 4)) {
            player.sendMessage(mm.deserialize("<color:#FF0000>A tag deve ter 3-4 caracteres!"));
            return;
        }
        if (infiniteTag && tag.length() < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>A tag deve ter pelo menos 2 caracteres!"));
            return;
        }
        if (name.length() < 3 || name.length() > 16) {
            player.sendMessage(mm.deserialize("<color:#FF0000>O nome deve ter entre 3 e 16 caracteres!"));
            return;
        }

        Clan clan = cm.createClan(player.getUniqueId(), tag, name, infiniteTag);
        if (clan != null) {
            player.sendMessage(mm.deserialize("<green>Clan <white>[" + clan.getTag() + "] " + clan.getName() + " <green>criado com sucesso!"));
        } else {
            player.sendMessage(mm.deserialize("<color:#FF0000>Não foi possível criar o clan. Tag já existe ou dados inválidos."));
        }
    }

    private void handleDeletar(Player player, ClanManager cm) {
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você não está em um clan!"));
            return;
        }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode deletar o clan!"));
            return;
        }

        cm.deleteClan(clan.getId());
        player.sendMessage(mm.deserialize("<color:#EF2E2E>Seu clan foi desfeito."));
    }

    private void handleAceitar(Player player, ClanManager cm, String[] args) {
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan aceitar <tag>"));
            return;
        }
        if (cm.getClanByPlayer(player.getUniqueId()) != null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você já está em um clan!"));
            return;
        }

        String tag = args[1].toUpperCase();
        if (cm.acceptInvite(player.getUniqueId(), tag)) {
            Clan clan = cm.getClanByTag(tag);
            player.sendMessage(mm.deserialize("<green>Você entrou no clan <white>[" + tag + "]<green>!"));
            Player leader = Bukkit.getPlayer(clan.getLeader());
            if (leader != null) {
                leader.sendMessage(mm.deserialize("<green>" + player.getName() + " <green>entrou no clan!"));
            }
        } else {
            player.sendMessage(mm.deserialize("<color:#FF0000>Convite não encontrado, expirado, ou clan lotado."));
        }
    }

    private void handleSair(Player player, ClanManager cm) {
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você não está em um clan!"));
            return;
        }
        if (clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<color:#FF0000>O líder não pode sair do clan! Use /clan deletar para desfazer."));
            return;
        }

        cm.removeMember(clan.getId(), player.getUniqueId());
        player.sendMessage(mm.deserialize("<color:#EF2E2E>Você saiu do clan <white>" + clan.getTag() + "<color:#EF2E2E>."));
    }

    private void handleConvidar(Player player, ClanManager cm, String[] args) {
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan convidar <jogador>"));
            return;
        }
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você não está em um clan!"));
            return;
        }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode convidar jogadores!"));
            return;
        }
        if (clan.getMembers().size() >= 15) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Seu clan já atingiu o limite de 15 membros!"));
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Jogador não encontrado ou offline."));
            return;
        }
        if (target.equals(player)) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você não pode convidar a si mesmo!"));
            return;
        }
        if (cm.getClanByPlayer(target.getUniqueId()) != null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Este jogador já está em um clan!"));
            return;
        }

        if (cm.invitePlayer(clan.getId(), target.getUniqueId())) {
            player.sendMessage(mm.deserialize("<green>Convite enviado para <white>" + target.getName() + "<green>!"));
            target.sendMessage(mm.deserialize("<green>Você recebeu um convite do clan <white>[" + clan.getTag() + "] " + clan.getName() + "<green>!"));
            target.sendMessage(mm.deserialize("<gray>Use <yellow>/clan aceitar " + clan.getTag() + " <gray>para aceitar."));
        } else {
            player.sendMessage(mm.deserialize("<color:#FF0000>Não foi possível enviar o convite."));
        }
    }

    private void handleChat(Player player, ClanManager cm, String[] args) {
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan chat <mensagem>"));
            return;
        }
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Você não está em um clan!"));
            return;
        }
        StringBuilder msg = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            if (i > 1) msg.append(" ");
            msg.append(args[i]);
        }
        ClanChatCommand.broadcastClanMessage(plugin, clan, player, msg.toString());
    }

    private void handleAlly(Player player, ClanManager cm, String[] args) {
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan ally <tag>"));
            return;
        }
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null || !clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode gerenciar aliados!"));
            return;
        }
        Clan ally = cm.getClanByTag(args[1]);
        if (ally == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Clan não encontrado."));
            return;
        }
        if (cm.addAlly(clan.getId(), ally.getId())) {
            player.sendMessage(mm.deserialize("<green>Aliança formada com <white>[" + ally.getTag() + "]<green>!"));
        } else {
            player.sendMessage(mm.deserialize("<color:#FF0000>Não foi possível formar aliança."));
        }
    }

    private void handleUnally(Player player, ClanManager cm, String[] args) {
        if (args.length < 2) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Uso: /clan unally <tag>"));
            return;
        }
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null || !clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode gerenciar aliados!"));
            return;
        }
        Clan ally = cm.getClanByTag(args[1]);
        if (ally == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Clan não encontrado."));
            return;
        }
        if (cm.removeAlly(clan.getId(), ally.getId())) {
            player.sendMessage(mm.deserialize("<green>Aliança removida com <white>[" + ally.getTag() + "]<green>."));
        } else {
            player.sendMessage(mm.deserialize("<color:#FF0000>Não foi possível remover aliança."));
        }
    }

    private void handleInfo(Player player, ClanManager cm, String[] args) {
        Clan clan;
        if (args.length >= 2) {
            clan = cm.getClanByTag(args[1].toUpperCase());
        } else {
            clan = cm.getClanByPlayer(player.getUniqueId());
        }

        if (clan == null) {
            player.sendMessage(mm.deserialize("<color:#FF0000>Clan não encontrado."));
            return;
        }

        player.sendMessage(mm.deserialize(""));
        player.sendMessage(mm.deserialize(com.psdk.util.ClanText.formatClanTag(clan.getColorHex(), clan.getTag()) + " <white>" + clan.getName()));
        player.sendMessage(mm.deserialize("<gray>Líder: <white>" + Bukkit.getOfflinePlayer(clan.getLeader()).getName()));
        player.sendMessage(mm.deserialize("<gray>Membros: <white>" + clan.getMembers().size() + "/15"));
        player.sendMessage(mm.deserialize(""));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = List.of("criar", "deletar", "aceitar", "sair", "convidar", "info");
            String prefix = args[0].toLowerCase();
            for (String s : subs) {
                if (s.startsWith(prefix)) completions.add(s);
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase();
            if (sub.equals("convidar")) {
                String prefix = args[1].toLowerCase();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase().startsWith(prefix)) completions.add(p.getName());
                }
            } else if (sub.equals("aceitar") || sub.equals("info")) {
                String prefix = args[1].toUpperCase();
                for (Clan clan : plugin.getClanManager().getAllClans()) {
                    if (clan.getTag().startsWith(prefix)) completions.add(clan.getTag());
                }
            }
        }
        return completions;
    }
}
