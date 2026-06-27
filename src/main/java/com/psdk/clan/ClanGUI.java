package com.psdk.clan;

import com.psdk.PSDK;
import com.psdk.util.ClanText;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class ClanGUI implements InventoryHolder {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private Inventory inventory;
    private String guiType = "";
    private int clanId = -1;

    /** Slots de armazenamento do baú do clan. */
    public static final int[] CHEST_SLOTS = {
            11, 12, 13, 14, 15,
            20, 21, 22, 23, 24,
            29, 30, 31, 32, 33};

    /** Anti-dupe: trava de uso do baú por clan — só 1 jogador por vez. clanId → jogador. */
    private static final Map<Integer, UUID> chestLocks = new java.util.concurrent.ConcurrentHashMap<>();

    // Construtor package-private para uso interno
    ClanGUI() {}

    @Override
    public Inventory getInventory() { return inventory; }

    public String getGuiType() { return guiType; }

    public int getClanId() { return clanId; }

    public static boolean isChestStorageSlot(int slot) {
        for (int s : CHEST_SLOTS) if (s == slot) return true;
        return false;
    }

    /** Libera a trava do baú, mas só se pertencer ao jogador informado. */
    public static void releaseChestLock(int clanId, UUID player) {
        UUID owner = chestLocks.get(clanId);
        if (owner != null && owner.equals(player)) chestLocks.remove(clanId);
    }

    /** Fecha qualquer GUI de clan aberta pelo jogador (ex.: ao ser expulso/clan desfeito). */
    public static void closeClanGuiFor(UUID playerId) {
        Player p = Bukkit.getPlayer(playerId);
        if (p == null) return;
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof ClanGUI) {
            p.closeInventory();
        }
    }

    // ─────────────────────────────────────────────
    //  Limite de membros (base 35, expansível por perm)
    // ─────────────────────────────────────────────
    public static final int MEMBERS_PER_PAGE = 28;

    /** Slots de conteúdo dos membros: 4 linhas × 7 colunas (28 cabeças por página). */
    public static final int[] MEMBER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public static int getMemberLimit(Player player) {
        for (int i = 50; i >= 36; i--) {
            if (player.hasPermission("clan.membros." + i)) return i;
        }
        return 35;
    }

    /** Limite do clan baseado na permissão do LÍDER (líder offline -> usa o máximo, não bloqueia injustamente). */
    public static int getClanMemberLimit(Clan clan) {
        Player leader = Bukkit.getPlayer(clan.getLeader());
        return leader != null ? getMemberLimit(leader) : 50;
    }

    // ─────────────────────────────────────────────
    //  Nick formatado via PlaceholderAPI + LuckPerms
    // ─────────────────────────────────────────────
    static Component resolveNick(Player player) {
        if (player == null) return mm.deserialize("???").decoration(TextDecoration.ITALIC, false);
        String prefixStr = PlaceholderAPI.setPlaceholders(player, "%luckperms_prefix%");
        String suffixStr = PlaceholderAPI.setPlaceholders(player, "%luckperms_suffix%");
        suffixStr = suffixStr.replace("%player_name%", player.getName());

        String raw = prefixStr + suffixStr;
        if (!raw.contains(player.getName())) {
            raw = prefixStr + player.getName() + suffixStr;
        }

        return LegacyComponentSerializer.legacyAmpersand()
                .deserialize(raw.replace("§", "&"))
                .decoration(TextDecoration.ITALIC, false);
    }

    private static void applyNickToItem(ItemStack item, Component nick, Component prefix) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty()
                    .decoration(TextDecoration.ITALIC, false)
                    .append(prefix)
                    .append(nick));
            item.setItemMeta(meta);
        }
    }

    // ─────────────────────────────────────────────
    //  Menu principal
    // ─────────────────────────────────────────────
    public static void openMainMenu(Player player, Clan clan) {
        if (clan == null) openPublicClans(player, 0);
        else openClanMenu(player, clan);
    }

    public static void openClanMenu(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "clan_menu";

        String titleColor = player.hasPermission("clan.manager") ? clan.getColorHex() : "dark_gray";

        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<" + titleColor + ">[" + clan.getTag() + "] <dark_gray>- <" + titleColor + ">" + clan.getName()));
        holder.inventory = inv;

        String joinDate = new SimpleDateFormat("dd/MM/yyyy - HH:mm").format(new Date(getJoinDate(player, clan)));
        int limit = getMemberLimit(player);

        // Slot 10 - Cabeça do jogador
        ItemStack selfHead = buildItem(player, "{player}", "", List.of(
                "<#848c94>Tag: <color:#a4a4a4>" + clan.getTag(),
                "<#848c94>",
                "<#848c94>Entrou em: <color:#a4a4a4>" + joinDate
        ));
        applyNickToItem(selfHead, resolveNick(player), mm.deserialize("<color:#ffd250>"));
        inv.setItem(10, selfHead);

        // Slot 11 - Informações
        inv.setItem(11, buildItem(null, "WHITE_BANNER", "<color:#ffd250>Informações do Clan", List.of(
                "<#cbd1d7>Nome: <color:#848c94>" + clan.getName(),
                "<#cbd1d7>Tag: <color:#484f56>" + clan.getTag(),
                "<#cbd1d7>Membros: <color:#484f56>" + clan.getMembers().size() + "/" + limit
        )));

        // Slot 12 - Membros
        inv.setItem(12, buildItem(null, "CHEST_MINECART", "<color:#10fc46>Membros & Solicitações", List.of(
                "<#848c94>Veja membros e solicitações",
                "<#848c94>de entrada do clan.",
                "",
                "<color:#10fc46>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ɢᴇʀᴇɴᴄɪᴀʀ"
        )));

        // Slot 13 - Privacidade (líder)
        boolean isLeader = clan.getLeader().equals(player.getUniqueId());
        boolean pub = clan.isPublic();
        inv.setItem(37, buildItem(null, pub ? "SPRUCE_FENCE_GATE" : "OAK_FENCE_GATE",
                pub ? "<#10fc46>Privacidade <bold>[PÚBLICO]</bold>" : "<#e22c27>Privacidade <bold>[PRIVADO]</bold>",
                isLeader ? List.of(
                        "<#848c94>Decida se os jogadores",
                        "<#848c94>podem entrar sem convite.",
                        "",
                        pub ? "<#10fc46>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀʟᴛᴇʀᴀʀ" : "<#e22c27>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀʟᴛᴇʀᴀʀ"
                ) : List.of("<#848c94>Apenas o líder pode alterar.")));

        // Slot 14 - Cor do clan
        String colorHex = clan.getColorHex();
        String colorLabel = colorHex == null ? "" : colorHex.replace("<", "\\<");
        inv.setItem(43, buildItem(null, "WHITE_DYE", "<color:#E6CFFE>Cor do Clan", List.of(
                "<#848c94>Altere a cor da tag do seu clan.",
                "",
                "<#848c94>Cor atual: " + ClanText.colorize(colorHex, "■") + " <#848c94>",
                "",
                isLeader ? "<color:#E6CFFE>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ɢᴇʀᴇɴᴄɪᴀʀ" : "<#848c94>Apenas o líder pode alterar."
        )));

        // Slot 15 - Relações
        inv.setItem(15, buildItem(null, "LEATHER_CHESTPLATE", "<color:#76BCFF>Relações", List.of(
                "<#848c94>Veja as relações",
                "<#848c94>do seu clan.",
                "",
                "<color:#76BCFF>ᴇᴍ ʙʀᴇᴠᴇ"
        )));

        // Slot 16 - Permissões
        inv.setItem(16, buildItem(null, "COMMAND_BLOCK", "<color:#FFA500>Permissões", List.of(
                "<color:#848c94>Gerencie as permissões",
                "<color:#848c94>dos membros do clan.",
                "",
                isLeader ? "<color:#FFA500>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ɢᴇʀᴇɴᴄɪᴀʀ" : "<#848c94>Apenas o líder pode alterar."
        )));

        // Slot 28 - Baú
        inv.setItem(28, buildItem(null, "CHEST", "<color:#af83ff>Baú do clan", List.of(
                "<#848c94>Guarde itens compartilhados",
                "<#848c94>entre os membros do clan.",
                "",
                "<color:#af83ff>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀʙʀɪʀ"
        )));

        // Slot 29 - Mercado
        inv.setItem(29, buildItem(null, "ENCHANTED_GOLDEN_APPLE", "<#ffd250>Mercado do Clan", List.of(
                "<#848c94>Compre e venda itens",
                "<#848c94>entre os membros.",
                "",
                "<#ffd250>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀᴄᴇssᴀʀ"
        )));

        // Slot 30 - PvP entre membros
        boolean ff = clan.isFriendlyFire();
        boolean canTogglePvp = isLeader || PSDK.getInstance().getClanManager()
                .hasPermission(clan.getId(), player.getUniqueId(), "pvp_toggle");
        inv.setItem(30, buildItem(null, ff ? "FIRE_CHARGE" : "FLINT_AND_STEEL",
                ff ? "<#FF6B6B>PvP Aliado <bold>[ATIVO]</bold>" : "<#848c94>PvP Aliado <bold>[INATIVO]</bold>",
                canTogglePvp ? List.of(
                        "<#848c94>Permite que membros do clan",
                        "<#848c94>se ataquem entre si.",
                        "",
                        ff ? "<#e22c27>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴅᴇsᴀᴛɪᴠᴀʀ" : "<#10fc46>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀᴛɪᴠᴀʀ"
                ) : List.of(
                        "<#848c94>Permite que membros do clan",
                        "<#848c94>se ataquem entre si.",
                        "",
                        "<#848c94>Apenas o líder ou membros autorizados",
                        "<#848c94>podem alterar esta opção."
                )));

        // Slot 30 - Convites recebidos
        inv.setItem(38, buildItem(null, "MAP", "<color:#76BCFF>Convites Recebidos", List.of(
                "<#848c94>Veja e aceite convites",
                "<#848c94>de outros clans.",
                "",
                "<color:#76BCFF>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀᴄᴇssᴀʀ"
        )));

        // Slot 32 - Tops (em breve)
        inv.setItem(42, buildItem(null, "EMERALD", "<color:#008DFF>Tops", List.of(
                "<#848c94>Clique para ver",
                "<#848c94>os melhores clans.",
                "",
                "<color:#008DFF>ᴇᴍ ʙʀᴇᴠᴇ"
        )));

        // Slot 33 - Tesouro (em breve)
        inv.setItem(33, buildItem(null, "RECOVERY_COMPASS", "<color:#fc782c>Tesouro do clan", List.of(
                "<#848c94>Gerencie o dinheiro que seu clan",
                "<#848c94>irá utilizar em conjunto.",
                "",
                "<color:#fc782c>ᴇᴍ ʙʀᴇᴠᴇ"
        )));

        // Slot 34 - Sair / Desfazer
        inv.setItem(34, buildItem(null, "RED_DYE",
                isLeader ? "<color:#EF2E2E>Desfazer o clan" : "<color:#EF2E2E>Sair do clan",
                List.of(
                        "",
                        isLeader ? "<#848c94>Isso irá apagar o clan permanentemente!" : "<#848c94>Você sairá do clan.",
                        "",
                        "<#e22c27>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴄᴏɴꜰɪʀᴍᴀʀ"
                )));

        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────
    //  Menu: Membros + Solicitações
    // ─────────────────────────────────────────────
    /** Wrapper de compatibilidade: legacyPage 0 = membros, 1 = solicitações. */
    public static void openMembersAndRequestsGUI(Player player, Clan clan, int legacyPage) {
        if (legacyPage == 0) openMembersGUI(player, clan, 0);
        else openRequestsGUI(player, clan);
    }

    /** Abre a página de membros do clan com 28 cabeças por página (4 linhas × 7). */
    public static void openMembersGUI(Player player, Clan clan, int page) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "members_page_" + page;

        List<ClanMember> members = clan.getMembers();
        int limit = getMemberLimit(player);
        int totalPages = Math.max(1, (int) Math.ceil(members.size() / (double) MEMBERS_PER_PAGE));

        String pageLabel = totalPages > 1 ? " <gray>(" + (page + 1) + "/" + totalPages + ")" : "";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<dark_gray>Membros — " + clan.getTag() + pageLabel));
        holder.inventory = inv;

        boolean isLeader = clan.getLeader().equals(player.getUniqueId());
        int start = page * MEMBERS_PER_PAGE;

        for (int i = 0; i < MEMBER_SLOTS.length; i++) {
            int memberIdx = start + i;
            if (memberIdx < members.size()) {
                ClanMember member = members.get(memberIdx);
                Player mp = Bukkit.getPlayer(member.uuid());
                String status = mp != null ? "<#10fc46>Online" : "<#e22c27>Offline";
                String roleDisplay = member.role().equals("lider") ? "<#ff9008>Líder" : "<gray>Membro";

                ItemStack head = buildItem(mp, "{player}", "", List.of(
                        "<#848c94>Cargo: " + roleDisplay,
                        "<#848c94>Status: " + status
                ));
                Component nick = mp != null
                        ? resolveNick(mp)
                        : mm.deserialize("<#cbd1d7>" + member.name());
                applyNickToItem(head, nick, mm.deserialize("<#cbd1d7>"));
                inv.setItem(MEMBER_SLOTS[i], head);
            } else if (memberIdx < limit) {
                inv.setItem(MEMBER_SLOTS[i], buildVacantSlot(memberIdx + 1, limit));
            }
        }

        // Linha 6 — navegação
        if (page > 0) {
            inv.setItem(45, buildItem(null, "ARROW", "<#b1fcb6>← Anterior", List.of("<#848c94>Página anterior de membros")));
        }
        inv.setItem(48, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        if (isLeader && members.size() < limit) {
            inv.setItem(50, buildItem(null, "MAP", "<#ef323d>Enviar convite", List.of(
                    "<#848c94>Clique para convidar",
                    "<#848c94>um jogador para o clan.",
                    "",
                    "<#ef323d>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴄᴏɴᴠɪᴅᴀʀ"
            )));
        }
        if (page + 1 < totalPages) {
            inv.setItem(53, buildItem(null, "ARROW", "<#b1fcb6>Próxima →", List.of("<#848c94>Próxima página de membros")));
        } else {
            inv.setItem(53, buildItem(null, "ARROW", "<#767AFF>Solicitações →", List.of("<#848c94>Ver solicitações de entrada")));
        }

        player.openInventory(inv);
    }

    /** Abre a página de solicitações pendentes do clan. */
    public static void openRequestsGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "requests";

        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<dark_gray>Solicitações — " + clan.getTag()));
        holder.inventory = inv;

        int[] slots = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

        List<ClanMember> pending = PSDK.getInstance().getClanManager().getPendingRequests(clan.getId());
        for (int i = 0; i < slots.length; i++) {
            if (i < pending.size()) {
                ClanMember req = pending.get(i);
                Player rp = Bukkit.getPlayer(req.uuid());
                ItemStack head = buildItem(rp, "{player}", "", List.of(
                        "<#10fc46>Clique para aceitar",
                        "<#e22c27>Shift+Clique para recusar"
                ));
                Component nick = rp != null
                        ? resolveNick(rp)
                        : mm.deserialize("<#cbd1d7>" + req.name());
                applyNickToItem(head, nick, mm.deserialize("<#cbd1d7>"));
                inv.setItem(slots[i], head);
            } else {
                inv.setItem(slots[i], buildVacantSlot(i + 1, -1));
            }
        }

        inv.setItem(45, buildItem(null, "ARROW", "<#b1fcb6>← Membros", List.of("<#848c94>Voltar à lista de membros")));
        inv.setItem(48, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    private static ItemStack buildVacantSlot(int index, int limit) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = skull.getItemMeta();
        if (meta != null) {
            meta.displayName(mm.deserialize("<#848c94>Vaga Livre").decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of());
            skull.setItemMeta(meta);
        }
        return skull;
    }

    // ─────────────────────────────────────────────
    //  Menu: Aliados & Rivais
    // ─────────────────────────────────────────────
    public static void openAlliesAndRivalsGUI(Player player, Clan clan, int page) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "allies_page_" + page;

        String title = page == 0
                ? "<dark_gray>Aliados — " + clan.getTag()
                : "<dark_gray>Rivais — " + clan.getTag();
        Inventory inv = Bukkit.createInventory(holder, 54, mm.deserialize(title));
        holder.inventory = inv;

        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34};

        ClanManager cm = PSDK.getInstance().getClanManager();
        List<Clan> list = page == 0 ? cm.getAllies(clan.getId()) : cm.getRivals(clan.getId());

        for (int i = 0; i < slots.length; i++) {
            if (i < list.size()) {
                Clan other = list.get(i);
                Player leader = Bukkit.getPlayer(other.getLeader());
                String color = page == 0 ? "<#76BCFF>" : "<#e22c27>";

                ItemStack head = buildItem(leader, leader != null ? "{player}" : "PLAYER_HEAD", "", List.of());
                Component displayName = mm.deserialize(
                        ClanText.formatClanTag(other.getColorHex(), other.getTag()) + " <#cbd1d7>" + other.getName())
                        .decoration(TextDecoration.ITALIC, false);
                ItemMeta meta = head.getItemMeta();
                if (meta != null) {
                    meta.displayName(displayName);
                    Component leaderNick = leader != null
                            ? resolveNick(leader)
                            : mm.deserialize("<#cbd1d7>" +
                                             (Bukkit.getOfflinePlayer(other.getLeader()).getName() != null
                                              ? Bukkit.getOfflinePlayer(other.getLeader()).getName() : "???"))
                                    .decoration(TextDecoration.ITALIC, false);
                    meta.lore(List.of(
                            mm.deserialize("<#848c94>Membros: <#cbd1d7>" + other.getMembers().size()).decoration(TextDecoration.ITALIC, false),
                            Component.empty().decoration(TextDecoration.ITALIC, false).append(mm.deserialize("<#848c94>Líder: ")).append(leaderNick),
                            Component.empty(),
                            mm.deserialize(color + (page == 0 ? "ᴀʟɪᴀᴅᴏ" : "ʀɪᴠᴀʟ")).decoration(TextDecoration.ITALIC, false)
                    ));
                    head.setItemMeta(meta);
                }
                inv.setItem(slots[i], head);
            } else {
                inv.setItem(slots[i], buildVacantSlot(i + 1, -1));
            }
        }

        if (page > 0) {
            inv.setItem(18, buildItem(null, "ARROW", "<#76BCFF>Aliados", List.of("<#848c94>Ver clans aliados")));
        }
        if (page == 0) {
            inv.setItem(26, buildItem(null, "ARROW", "<#e22c27>Rivais", List.of("<#848c94>Ver clans rivais")));
        }

        inv.setItem(49, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────
    //  Clans públicos
    // ─────────────────────────────────────────────
    public static void openPublicClans(Player player, int page) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "public_clans_" + page;
        Inventory inv = Bukkit.createInventory(holder, 54, mm.deserialize("<dark_gray>Clans Públicos"));
        holder.inventory = inv;

        List<Clan> clans = PSDK.getInstance().getClanManager().getOnlineClans();
        int[] slots = {11, 12, 13, 14, 15,
                20, 21, 22, 23, 24,
                29, 30, 31, 32, 33};
        int perPage = slots.length;
        int start = page * perPage;
        int end = Math.min(start + perPage, clans.size());

        for (int i = start; i < end && (i - start) < slots.length; i++) {
            Clan clan = clans.get(i);
            Player leader = Bukkit.getPlayer(clan.getLeader());

            ItemStack head = buildItem(leader, leader != null ? "{player}" : "PLAYER_HEAD", "", List.of());
            Component displayName = mm.deserialize(
                    ClanText.formatClanTag(clan.getColorHex(), clan.getTag()) + " <#cbd1d7>" + clan.getName())
                    .decoration(TextDecoration.ITALIC, false);
            ItemMeta meta = head.getItemMeta();
            if (meta != null) {
                meta.displayName(displayName);
                Component leaderNick = leader != null
                        ? resolveNick(leader)
                        : mm.deserialize("<#cbd1d7>" +
                                         (Bukkit.getOfflinePlayer(clan.getLeader()).getName() != null
                                          ? Bukkit.getOfflinePlayer(clan.getLeader()).getName() : "???"))
                                .decoration(TextDecoration.ITALIC, false);
                boolean pub = clan.isPublic();
                meta.lore(List.of(
                        mm.deserialize("<#cbd1d7>Membros: <color:#777777>" + clan.getMembers().size() + "/" + getMemberLimit(player)).decoration(TextDecoration.ITALIC, false),
                        Component.empty().decoration(TextDecoration.ITALIC, false).append(mm.deserialize("<#cbd1d7>Líder:<reset> ")).append(leaderNick),
                        Component.empty(),
                        mm.deserialize(pub ? "<#10fc46>Acesso: <bold>PÚBLICO" : "<#e22c27>Acesso: <bold>PRIVADO").decoration(TextDecoration.ITALIC, false),
                        mm.deserialize(pub ? "<#ffd250>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴇɴᴛʀᴀʀ" : "<#ffd250>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ sᴏʟɪᴄɪᴛᴀʀ").decoration(TextDecoration.ITALIC, false)
                ));
                head.setItemMeta(meta);
            }
            inv.setItem(slots[i - start], head);
        }

        if (page > 0) inv.setItem(18, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        if (end < clans.size()) inv.setItem(26, buildItem(null, "ARROW", "<#b1fcb6>Avançar", List.of()));
        inv.setItem(49, buildItem(null, "RED_DYE", "<color:#EF2E2E>Fechar", List.of()));

        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────
    //  Convites recebidos
    // ─────────────────────────────────────────────
    public static void openInvitesGUI(Player player) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "invites";
        Inventory inv = Bukkit.createInventory(holder, 54, mm.deserialize("<dark_gray>Convites Recebidos"));
        holder.inventory = inv;

        List<Clan> invites = PSDK.getInstance().getClanManager().getInvitesFor(player.getUniqueId());
        int[] slots = {11, 12, 13, 14, 15,
                20, 21, 22, 23, 24,
                29, 30, 31, 32, 33};

        for (int i = 0; i < invites.size() && i < slots.length; i++) {
            Clan clan = invites.get(i);
            inv.setItem(slots[i], buildItem(null, "MAP",
                    ClanText.formatClanTag(clan.getColorHex(), clan.getTag()) + " <#cbd1d7>" + clan.getName(),
                    List.of(
                            "<#cbd1d7>Membros: <color:#777777>" + clan.getMembers().size() + "/" + getClanMemberLimit(clan),
                            "",
                            "<#10fc46>Clique para aceitar",
                            "<#e22c27>Shift+Clique para recusar"
                    )));
        }

        inv.setItem(49, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────
    //  Cor do clan — com paginação
    // ─────────────────────────────────────────────
    public static void openColorGUI(Player player, Clan clan, int page) {
        PSDK plugin = PSDK.getInstance();
        ClanColorManager colorManager = plugin.getClanColorManager();
        // Usar LinkedHashMap ou lista para ordem consistente
        List<ClanColorManager.ClanColorEntry> allColors = new ArrayList<>(colorManager.getAll().values());

        int[] slots = {11, 12, 13, 14, 15,
                20, 21, 22, 23, 24,
                29, 30, 31, 32, 33};

        int perPage = slots.length; // 21 por página
        int start = page * perPage;
        int end = Math.min(start + perPage, allColors.size());
        int totalPages = (int) Math.ceil((double) allColors.size() / perPage);

        ClanGUI holder = new ClanGUI();
        holder.guiType = "color_menu_" + page;
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<dark_gray>Cores do Clan" + (totalPages > 1 ? " — Pág. " + (page + 1) + "/" + totalPages : "")));
        holder.inventory = inv;

        for (int i = start; i < end; i++) {
            ClanColorManager.ClanColorEntry entry = allColors.get(i);
            int slot = slots[i - start];

            boolean isActive = clan.getColorHex().equals(entry.gradiente());
            boolean hasPerm  = player.hasPermission(entry.permissao()) || player.isOp();

            String mat = "PAPER";
            String displayName = entry.displayName();
            List<String> lore;

            if (isActive) {
                lore = List.of("<#10fc46>Selecionado!");
            } else if (hasPerm) {
                lore = List.of("", "<color:#E6CFFE>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀᴛɪᴠᴀʀ");
            } else {
                lore = List.of("", "<#848c94>Utilize um item", "<#848c94>de cor para", "<#848c94>liberar essa tag!");
            }

            inv.setItem(slot, buildItem(null, mat, displayName, lore));
        }

        // Navegação
        if (page > 0) {
            inv.setItem(18, buildItem(null, "ARROW", "<#b1fcb6>← Página anterior", List.of()));
        }
        if (end < allColors.size()) {
            inv.setItem(26, buildItem(null, "ARROW", "<#b1fcb6>Próxima página →", List.of()));
        }
        inv.setItem(45, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of("<#848c94>Voltar ao menu do clan")));
        inv.setItem(49, buildItem(null, "RED_DYE", "<#EF2E2E>Fechar", List.of()));
        player.openInventory(inv);
    }

    /** Sobrecarga para abrir a página 0 por padrão */
    public static void openColorGUI(Player player, Clan clan) {
        openColorGUI(player, clan, 0);
    }

    // ─────────────────────────────────────────────
    //  Permissões
    // ─────────────────────────────────────────────
    public static void openPermissionsGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "permissions";
        Inventory inv = Bukkit.createInventory(holder, 54, mm.deserialize("<dark_gray>Permissões do Clan"));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        List<ClanMember> members = clan.getMembers();
        int[] slots = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

        int idx = 0;
        for (ClanMember member : members) {
            if (idx >= slots.length) break;
            ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), member.uuid());
            boolean isLeaderMember = member.role().equals("lider");
            Player mp = Bukkit.getPlayer(member.uuid());

            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty());
            lore.add(mm.deserialize(permLine("Convidar", perms.invite())).decoration(TextDecoration.ITALIC, false));
            lore.add(mm.deserialize(permLine("Expulsar", perms.kick())).decoration(TextDecoration.ITALIC, false));
            lore.add(mm.deserialize(permLine("Baú", perms.chest())).decoration(TextDecoration.ITALIC, false));
            lore.add(mm.deserialize(permLine("Mercado", perms.market())).decoration(TextDecoration.ITALIC, false));
            lore.add(Component.empty());
            lore.add(mm.deserialize(isLeaderMember
                    ? "<#ff9008>Líder — permissões totais"
                    : "<#ffd250>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ɢᴇʀᴇɴᴄɪᴀʀ").decoration(TextDecoration.ITALIC, false));

            ItemStack head = buildItem(mp, "{player}", "", List.of());
            ItemMeta meta = head.getItemMeta();
            if (meta != null) {
                Component nick = mp != null ? resolveNick(mp) : mm.deserialize("<#cbd1d7>" + member.name());
                Component namePrefix = isLeaderMember
                        ? mm.deserialize("<reset>")
                        : mm.deserialize("<#cbd1d7>");
                meta.displayName(Component.empty().decoration(TextDecoration.ITALIC, false).append(namePrefix).append(nick));
                meta.lore(lore);
                head.setItemMeta(meta);
            }

            inv.setItem(slots[idx], head);
            idx++;
        }

        inv.setItem(49, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    public static void openPermissionEditGUI(Player player, ClanMember target, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "perm_edit";
        Inventory inv = Bukkit.createInventory(holder, 36,
                mm.deserialize("<dark_gray>Permissões - " + target.name()));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), target.uuid());

        inv.setItem(10, buildPermToggle("NETHER_STAR", "Convidar", perms.invite(), "Permitir convidar jogadores"));
        inv.setItem(12, buildPermToggle("IRON_SWORD", "Expulsar", perms.kick(), "Permitir expulsar membros"));
        inv.setItem(14, buildPermToggle("CHEST", "Baú", perms.chest(), "Permitir usar o baú do clan"));
        inv.setItem(16, buildPermToggle("EMERALD", "Mercado", perms.market(), "Permitir usar o mercado"));
        inv.setItem(22, buildPermToggle("FLINT_AND_STEEL", "Toggle PvP", perms.pvpToggle(), "Permitir ativar/desativar PvP aliado"));

        inv.setItem(31, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    private static ItemStack buildPermToggle(String material, String name, boolean enabled, String desc) {
        return buildItem(null, material, "<color:#FFA500>" + name, List.of(
                "<#cbd1d7>" + desc,
                "",
                "<#cbd1d7>Status: " + (enabled ? "<#10fc46>Ativa" : "<#e22c27>Desativada"),
                "",
                enabled ? "<#e22c27>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴅᴇsᴀᴛɪᴠᴀʀ" : "<#10fc46>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴀᴛɪᴠᴀʀ"
        ));
    }

    public static void openClanChest(Player player, Clan clan) {
        // Anti-dupe: impede que dois jogadores abram o mesmo baú ao mesmo tempo.
        // ATÔMICO (putIfAbsent): dois jogadores no mesmo tick não conseguem abrir os dois.
        UUID current = chestLocks.putIfAbsent(clan.getId(), player.getUniqueId());
        if (current != null && !current.equals(player.getUniqueId())) {
            Player using = Bukkit.getPlayer(current);
            if (using != null && using.isOnline()) {
                player.sendMessage(mm.deserialize("<#FF0000>O baú do clan já está sendo usado por <#fcc850>" + using.getName() + "<#FF0000>. Aguarde ele fechar."));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f);
                return;
            }
            chestLocks.put(clan.getId(), player.getUniqueId());   // trava órfã (dono offline): assume
        }

        ClanGUI holder = new ClanGUI();
        holder.guiType = "chest";
        holder.clanId = clan.getId();
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<dark_gray>Baú do Clan - " + clan.getTag()));
        holder.inventory = inv;

        // Preenche o "vidro" decorativo nos slots que NÃO são de armazenamento nem o botão Fechar,
        // evitando que itens sejam largados em slots que não são salvos.
        ItemStack pane = buildItem(null, "GRAY_STAINED_GLASS_PANE", " ", List.of());
        for (int i = 0; i < 54; i++) {
            if (!isChestStorageSlot(i) && i != 49) inv.setItem(i, pane);
        }

        ClanManager cm = PSDK.getInstance().getClanManager();
        String data = cm.getChestData(clan.getId());
        if (data != null && !data.isEmpty()) {
            ItemStack[] contents = deserializeInventory(data);
            if (contents != null) {
                for (int i = 0; i < CHEST_SLOTS.length && i < contents.length; i++) {
                    if (contents[i] != null) inv.setItem(CHEST_SLOTS[i], contents[i]);
                }
            }
        }

        inv.setItem(49, buildItem(null, "RED_DYE", "<#EF2E2E>Fechar", List.of()));

        player.openInventory(inv);
    }

    public static void saveClanChest(Inventory inv, int clanId) {
        ItemStack[] items = new ItemStack[CHEST_SLOTS.length];
        for (int i = 0; i < CHEST_SLOTS.length; i++) items[i] = inv.getItem(CHEST_SLOTS[i]);
        PSDK.getInstance().getClanManager().saveChestData(clanId, serializeInventory(items));
    }

    // ─────────────────────────────────────────────
    //  Mercado
    // ─────────────────────────────────────────────
    public static void openMarketGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "market";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<dark_gray>Mercado - " + clan.getTag()));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        List<ClanManager.MarketItem> items = cm.getMarketItems(clan.getId());
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34};

        for (int i = 0; i < items.size() && i < slots.length; i++) {
            ClanManager.MarketItem mi = items.get(i);
            ItemStack display = deserializeItem(mi.itemData());
            if (display == null) display = new ItemStack(Material.BARRIER);

            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<Component> lore = new ArrayList<>();
                if (meta.lore() != null) lore.addAll(meta.lore());
                lore.add(Component.empty());

                Player sellerPlayer = Bukkit.getPlayer(mi.seller());
                Component sellerNick = sellerPlayer != null
                        ? resolveNick(sellerPlayer)
                        : mm.deserialize("<#cbd1d7>" + mi.sellerName()).decoration(TextDecoration.ITALIC, false);

                lore.add(mm.deserialize("<#fc782c>Informações"));
                lore.add(Component.empty().decoration(TextDecoration.ITALIC, false)
                        .append(mm.deserialize("<#fc782c><bold>|</bold> <#cbd1d7>Vendedor: "))
                        .append(sellerNick));
                lore.add(mm.deserialize("<#fc782c><bold>|</bold> <#cbd1d7>Valor: <#00b231>$<#cbd1d7>" + String.format("%.0f", mi.price()) + " coins").decoration(TextDecoration.ITALIC, false));
                lore.add(Component.empty());
                lore.add(mm.deserialize(mi.seller().equals(player.getUniqueId())
                        ? "<#e22c27>Você é o vendedor"
                        : "<#10fc46>Clique para comprar").decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(slots[i], display);
        }

        // Slot 50 - Vender item
        inv.setItem(50, buildItem(null, "GOLD_INGOT", "<#ffd250>Vender", List.of(
                "<#848c94>Segure o item na mão principal",
                "<#848c94>e clique aqui para listar.",
                "",
                "<#ffd250>ᴄʟɪǫᴜᴇ ᴘᴀʀᴀ ᴠᴇɴᴅᴇʀ"
        )));
        // Slot 48 - Voltar
        inv.setItem(48, buildItem(null, "ARROW", "<#b1fcb6>Voltar", List.of()));
        player.openInventory(inv);
    }

    // ─────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────
    private static String permLine(String name, boolean enabled) {
        return "<#cbd1d7>" + name + ": " + (enabled ? "<#10fc46>✔" : "<red>✘");
    }

    public static ItemStack buildItem(Player owner, String materialName, String name, List<String> lore) {
        ItemStack item;
        if (materialName.equalsIgnoreCase("{player}")) {
            item = new ItemStack(Material.PLAYER_HEAD);
            if (owner != null) {
                SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
                if (skullMeta != null) {
                    skullMeta.setOwningPlayer(owner);
                    item.setItemMeta(skullMeta);
                }
            }
        } else {
            Material mat;
            try { mat = Material.valueOf(materialName.toUpperCase()); }
            catch (Exception e) { mat = Material.BARRIER; }
            item = new ItemStack(mat);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (!name.isEmpty()) {
                meta.displayName(mm.deserialize(name).decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lore.stream()
                    .map(line -> mm.deserialize("<gray>" + line).decoration(TextDecoration.ITALIC, false))
                    .collect(Collectors.toList()));
            item.setItemMeta(meta);
        }
        return item;
    }

    // ─────────────────────────────────────────────
    //  Serialização
    // ─────────────────────────────────────────────
    public static String serializeInventory(ItemStack[] items) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             BukkitObjectOutputStream oos = new BukkitObjectOutputStream(baos)) {
            oos.writeInt(items.length);
            for (ItemStack item : items) oos.writeObject(item);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) { return ""; }
    }

    public static ItemStack[] deserializeInventory(String data) {
        if (data == null || data.isEmpty()) return null;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(Base64.getDecoder().decode(data));
             BukkitObjectInputStream ois = new BukkitObjectInputStream(bais)) {
            int size = ois.readInt();
            ItemStack[] items = new ItemStack[size];
            for (int i = 0; i < size; i++) items[i] = (ItemStack) ois.readObject();
            return items;
        } catch (Exception e) { return null; }
    }

    public static String serializeItem(ItemStack item) { return serializeInventory(new ItemStack[]{item}); }

    public static ItemStack deserializeItem(String data) {
        ItemStack[] items = deserializeInventory(data);
        return (items != null && items.length > 0) ? items[0] : null;
    }

    private static long getJoinDate(Player player, Clan clan) {
        for (ClanMember m : clan.getMembers()) {
            if (m.uuid().equals(player.getUniqueId())) return m.joinedAt();
        }
        return System.currentTimeMillis();
    }
}
