package com.psdk.clan;

import com.psdk.PSDK;
import com.psdk.util.ClanText;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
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

    private ClanGUI() {}

    @Override
    public Inventory getInventory() { return inventory; }

    public String getGuiType() { return guiType; }

    public static void openMainMenu(Player player, Clan clan) {
        if (clan == null) {
            openPublicClans(player, 0);
        } else {
            openClanMenu(player, clan);
        }
    }

    public static void openClanMenu(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "clan_menu";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>" + clan.getTag() + " - " + clan.getName()));
        holder.inventory = inv;

        String joinDate = new SimpleDateFormat("dd/MM/yyyy - HH:mm").format(new Date(getJoinDate(player, clan)));

        inv.setItem(10, buildItem(player, "{player}", "<color:#F0C039>Informações", List.of(
                "<#848c94>Nome: <color:#777777>" + player.getName(),
                "<#848c94>Tag: <color:#777777>" + clan.getTag(),
                "<#848c94>",
                "<#848c94>Entrou em: <color:#777777>" + joinDate
        )));

        inv.setItem(11, buildItem(null, "WHITE_BANNER", "<color:#F0C039>Informações do Clan", List.of(
                "<#848c94>Nome: <color:#777777>" + clan.getName(),
                "<#848c94>Tag: <color:#777777>" + clan.getTag(),
                "<#848c94>Membros: <color:#777777>" + clan.getMembers().size() + "/15"
        )));

        inv.setItem(12, buildItem(null, "LIME_GLAZED_TERRACOTTA", "<color:#42FF00>Membros", List.of(
                "<#848c94>Convide jogadores para juntar-se",
                "<#848c94>ao seu clan.",
                "",
                "<color:#42FF00>Clique para gerenciar"
        )));

        inv.setItem(14, buildItem(null, "WHITE_DYE", "<color:#E6CFFE>Cor do Clan", List.of(
                "<#848c94>Altere a cor da tag",
                "<#848c94>do seu clan.",
                "",
                "<#848c94>Cor atual: " + ClanText.applyColor(clan.getColorHex(), "■") + " <gray>" + clan.getColorHex(),
                "",
                "<color:#E6CFFE>Clique para alterar"
        )));

        inv.setItem(15, buildItem(null, "MAP", "<color:#767AFF>Solicitações", List.of(
                "<#848c94>Veja as solicitações de entrada",
                "<#848c94>que o seu clan recebeu.",
                "",
                "<color:#767AFF>Clique para gerenciar"
        )));

        inv.setItem(16, buildItem(null, "COMMAND_BLOCK", "<color:#FFA500>Permissões", List.of(
                "<color:#9D9D9D>Gerencie as permissões",
                "<color:#9D9D9D>dos membros do clan.",
                "",
                "<color:#FFA500>Clique para gerenciar"
        )));

        inv.setItem(28, buildItem(null, "CHEST", "<color:#FFDB3F>Baú do clan", List.of(
                "<#848c94>Guarde itens compartilhados",
                "<#848c94>entre os membros do clan.",
                "",
                "<color:#FFDB3F>Clique para abrir"
        )));

        inv.setItem(29, buildItem(null, "ENCHANTED_GOLDEN_APPLE", "<yellow>Mercado do Clan", List.of(
                "<#848c94>Compre e venda itens",
                "<#848c94>entre os membros.",
                "",
                "<yellow>Clique para abrir"
        )));

        inv.setItem(30, buildItem(null, "EMERALD", "<color:#008DFF>Clan Leaderboard", List.of(
                "<#848c94>Clique para ver",
                "<#848c94>os melhores clans.",
                "",
                "<color:#FF0000>Em breve!"
        )));

        inv.setItem(33, buildItem(null, "RECOVERY_COMPASS", "<color:#FF5D00>Tesouro do clan", List.of(
                "<#848c94>Gerencie o dinheiro que seu clan",
                "<#848c94>irá utilizar em conjunto.",
                "",
                "<color:#FF0000>Em breve!"
        )));

        boolean isLeader = clan.getLeader().equals(player.getUniqueId());
        boolean pub = clan.isPublic();
        if (isLeader) {
            inv.setItem(13, buildItem(null, pub ? "LIME_DYE" : "GRAY_DYE",
                    pub ? "<green>Clan Público" : "<red>Clan Privado",
                    List.of(
                            "<white>Clans públicos aparecem na",
                            "<white>lista para novos membros.",
                            "",
                            pub ? "<green>Clique para tornar privado" : "<yellow>Clique para tornar público"
                    )));
        }

        inv.setItem(34, buildItem(null, "LEATHER_CHESTPLATE", "<color:#76BCFF>Aliados",
                List.of("<#848c94>Use <yellow>/clan ally <tag>",
                        "<#848c94>/clan unally <tag>")));

        boolean isLeader2 = clan.getLeader().equals(player.getUniqueId());
        String leaveName = isLeader2 ? "<color:#EF2E2E>Desfazer o clan" : "<color:#EF2E2E>Sair do clan";
        inv.setItem(43, buildItem(null, "RED_DYE", leaveName, List.of()));

        player.openInventory(inv);
    }

    public static void openPublicClans(Player player, int page) {
        ClanGUI holder = new ClanGUI();
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Clans Públicos"));
        holder.inventory = inv;

        List<Clan> clans = com.psdk.PSDK.getInstance().getClanManager().getOnlineClans();
        int perPage = 28;
        int start = page * perPage;
        int end = Math.min(start + perPage, clans.size());

        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34,
                       37, 38, 39, 40, 41, 42, 43};

        for (int i = start; i < end && (i - start) < slots.length; i++) {
            Clan clan = clans.get(i);
            Player leader = Bukkit.getPlayer(clan.getLeader());
            inv.setItem(slots[i - start], buildItem(leader, leader != null ? "{player}" : "PLAYER_HEAD",
                    ClanText.formatClanTag(clan.getColorHex(), clan.getTag()) + " <white>" + clan.getName(),
                    List.of(
                            "<white>Membros: <color:#777777>" + clan.getMembers().size() + "/15",
                            "<white>Líder: <color:#777777>" + Bukkit.getOfflinePlayer(clan.getLeader()).getName(),
                            "",
                            "<#848c94>Clique para solicitar entrada"
                    )));
        }

        if (page > 0) {
            inv.setItem(48, buildItem(null, "ARROW", "<yellow>Página anterior", List.of()));
        }
        if (end < clans.size()) {
            inv.setItem(50, buildItem(null, "ARROW", "<yellow>Próxima página", List.of()));
        }

        ItemStack close = buildItem(null, "BARRIER", "<color:#EF2E2E>Fechar", List.of());
        inv.setItem(49, close);

        player.openInventory(inv);
    }

    public static void openMembersGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Membros - " + clan.getTag()));
        holder.inventory = inv;

        List<ClanMember> members = clan.getMembers();
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};

        for (int i = 0; i < members.size() && i < slots.length; i++) {
            ClanMember member = members.get(i);
            Player memberPlayer = Bukkit.getPlayer(member.uuid());
            String status = memberPlayer != null ? "<green>Online" : "<red>Offline";
            String roleDisplay = member.role().equals("lider") ? "<gold>Líder" : "<gray>Membro";
            inv.setItem(slots[i], buildItem(memberPlayer, "{player}",
                    "<white>" + member.name(),
                    List.of(
                            "<#848c94>Cargo: " + roleDisplay,
                            "<#848c94>Status: " + status
                    )));
        }

        boolean isLeader = clan.getLeader().equals(player.getUniqueId());
        if (isLeader && members.size() < 15) {
            inv.setItem(40, buildItem(null, "NETHER_STAR", "<green>Convidar Jogadores", List.of(
                    "<#848c94>Clique para convidar",
                    "<#848c94>um jogador para o clan."
            )));
        }

        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Voltar", List.of()));

        player.openInventory(inv);
    }

    public static void openInvitesGUI(Player player) {
        ClanGUI holder = new ClanGUI();
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Convites Recebidos"));
        holder.inventory = inv;

        List<Clan> invites = com.psdk.PSDK.getInstance().getClanManager().getInvitesFor(player.getUniqueId());
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};

        for (int i = 0; i < invites.size() && i < slots.length; i++) {
            Clan clan = invites.get(i);
            inv.setItem(slots[i], buildItem(null, "MAP", ClanText.formatClanTag(clan.getColorHex(), clan.getTag()) + " <white>" + clan.getName(), List.of(
                    "<white>Membros: <color:#777777>" + clan.getMembers().size() + "/15",
                    "",
                    "<green>Clique para aceitar",
                    "<red>Shift+Clique para recusar"
            )));
        }

        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Voltar", List.of()));

        player.openInventory(inv);
    }

    public static void openColorGUI(Player player, Clan clan) {
        openColorGUI(player, clan, 0);
    }

    public static void openColorGUI(Player player, Clan clan, int page) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "color_" + page;
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize(page == 0 ? "<gray>Cores Sólidas" : "<gray>Gradientes"));
        holder.inventory = inv;

        List<ClanCommand.ClanColor> colors = page == 0 ? ClanCommand.CLAN_COLORS : ClanCommand.CLAN_GRADIENTS;
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};

        for (int i = 0; i < colors.size() && i < slots.length; i++) {
            ClanCommand.ClanColor color = colors.get(i);
            boolean hasPerm = ClanCommand.hasColorPermission(player, color);
            boolean isActive = clan.getColorHex().equals(color.hex());

            String displayName;
            List<String> lore;

            if (color.isGradient()) {
                displayName = color.hex() + color.name().toUpperCase();
            } else {
                displayName = "<color:" + color.hex() + ">" + color.name().toUpperCase();
            }

            if (hasPerm) {
                if (isActive) {
                    lore = List.of("", "<green>✔ Selecionado!");
                } else {
                    lore = List.of("", "<gray>Clique para selecionar");
                }
            } else {
                displayName = "<dark_gray><strikethrough>" + color.name().toUpperCase();
                lore = List.of("", "<color:#FF0000>✘ Sem permissão", "<dark_gray>" + color.permission());
            }

            String mat;
            if (isActive) {
                mat = "LIME_DYE";
            } else if (hasPerm) {
                mat = color.material();
            } else {
                mat = "GRAY_DYE";
            }

            inv.setItem(slots[i], buildItem(null, mat, displayName, lore));
        }

        // Navegação entre páginas
        if (page == 0) {
            inv.setItem(50, buildItem(null, "SPECTRAL_ARROW", "Gradients →", List.of("<#848c94>Clique para ver a lista de gradientes")));
        } else {
            inv.setItem(48, buildItem(null, "SPECTRAL_ARROW", "<#848c94>← Cores Sólidas", List.of("<#848c94>Clique para ver cores")));
        }

        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Voltar ao Menu", List.of()));

        player.openInventory(inv);
    }

    public static void openPermissionsGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "permissions";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Permissões do Clan"));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        List<ClanMember> members = clan.getMembers();
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25};

        int idx = 0;
        if (members.stream().noneMatch(m -> !m.role().equals("lider"))) {
            inv.setItem(22, buildItem(null, "BOOK", "<yellow>Sem outros membros", List.of(
                    "<gray>Convide jogadores para",
                    "<gray>configurar permissões individuais."
            )));
        }

        for (ClanMember member : members) {
            if (idx >= slots.length) break;

            ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), member.uuid());
            boolean isLeaderMember = member.role().equals("lider");
            Player memberPlayer = Bukkit.getPlayer(member.uuid());

            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add(permLine("Convidar", perms.invite()));
            lore.add(permLine("Expulsar", perms.kick()));
            lore.add(permLine("Baú", perms.chest()));
            lore.add(permLine("Mercado", perms.market()));
            lore.add("");
            if (isLeaderMember) {
                lore.add("<gold>Líder — permissões totais");
            } else {
                lore.add("<yellow>Clique para editar");
            }

            inv.setItem(slots[idx], buildItem(memberPlayer, "{player}",
                    (isLeaderMember ? "<gold>" : "<white>") + member.name(), lore));
            idx++;
        }

        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Voltar", List.of()));
        player.openInventory(inv);
    }

    public static void openPermissionEditGUI(Player player, ClanMember target, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "perm_edit";
        Inventory inv = Bukkit.createInventory(holder, 36,
                mm.deserialize("<gray>Permissões - " + target.name()));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), target.uuid());

        inv.setItem(10, buildPermToggle("NETHER_STAR", "Convidar", "invite", perms.invite(),
                "Permitir convidar jogadores"));
        inv.setItem(12, buildPermToggle("IRON_SWORD", "Expulsar", "kick", perms.kick(),
                "Permitir expulsar membros"));
        inv.setItem(14, buildPermToggle("CHEST", "Baú", "chest", perms.chest(),
                "Permitir usar o baú do clan"));
        inv.setItem(16, buildPermToggle("EMERALD", "Mercado", "market", perms.market(),
                "Permitir usar o mercado"));

        inv.setItem(31, buildItem(null, "ARROW", "<yellow>Voltar", List.of()));
        player.openInventory(inv);
    }

    private static ItemStack buildPermToggle(String material, String name, String perm, boolean enabled, String desc) {
        String status = enabled ? "<green>ATIVADO" : "<red>DESATIVADO";
        String matName = enabled ? "LIME_DYE" : "RED_DYE";
        return buildItem(null, material, "<color:#FFA500>" + name, List.of(
                "<gray>" + desc,
                "",
                "<white>Status: " + status,
                "",
                "<yellow>Clique para " + (enabled ? "desativar" : "ativar")
        ));
    }

    public static void openClanChest(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "chest";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Baú do Clan - " + clan.getTag()));
        holder.inventory = inv;

        ClanManager cm = PSDK.getInstance().getClanManager();
        String data = cm.getChestData(clan.getId());
        if (data != null && !data.isEmpty()) {
            ItemStack[] contents = deserializeInventory(data);
            if (contents != null) {
                for (int i = 0; i < 45 && i < contents.length; i++) {
                    if (contents[i] != null) inv.setItem(i, contents[i]);
                }
            }
        }

        for (int i = 45; i < 54; i++) {
            inv.setItem(i, buildItem(null, "BLACK_STAINED_GLASS_PANE", " ", List.of()));
        }
        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Salvar e Voltar", List.of()));

        player.openInventory(inv);
    }

    public static void saveClanChest(Inventory inv, int clanId) {
        ItemStack[] items = new ItemStack[45];
        for (int i = 0; i < 45; i++) {
            items[i] = inv.getItem(i);
        }
        String data = serializeInventory(items);
        PSDK.getInstance().getClanManager().saveChestData(clanId, data);
    }

    public static void openMarketGUI(Player player, Clan clan) {
        ClanGUI holder = new ClanGUI();
        holder.guiType = "market";
        Inventory inv = Bukkit.createInventory(holder, 54,
                mm.deserialize("<gray>Mercado - " + clan.getTag()));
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
                List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
                if (meta.lore() != null) lore.addAll(meta.lore());
                lore.add(mm.deserialize("<i:false>"));
                lore.add(mm.deserialize("<i:false><gray>Vendedor: <white>" + mi.sellerName()));
                lore.add(mm.deserialize("<i:false><gray>Preço: <#fcc850>" + String.format("%.0f", mi.price()) + " coins"));
                lore.add(mm.deserialize("<i:false>"));
                if (mi.seller().equals(player.getUniqueId())) {
                    lore.add(mm.deserialize("<i:false><red>Clique para remover"));
                } else {
                    lore.add(mm.deserialize("<i:false><green>Clique para comprar"));
                }
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(slots[i], display);
        }

        inv.setItem(45, buildItem(null, "LIME_DYE", "<green>Vender item da mão", List.of(
                "<gray>Segure o item na mão principal",
                "<gray>e clique aqui para listar.",
                "",
                "<yellow>Clique para vender"
        )));

        inv.setItem(49, buildItem(null, "ARROW", "<yellow>Voltar", List.of()));
        player.openInventory(inv);
    }

    private static String permLine(String name, boolean enabled) {
        return "<white>" + name + ": " + (enabled ? "<green>✔" : "<red>✘");
    }

    public static ItemStack buildItem(Player owner, String materialName, String name, List<String> lore) {
        ItemStack item;

        if (materialName.equalsIgnoreCase("{player}")) {
            item = new ItemStack(Material.PLAYER_HEAD);
            if (owner != null) {
                SkullMeta skullMeta = (SkullMeta) item.getItemMeta();
                skullMeta.setOwningPlayer(owner);
                item.setItemMeta(skullMeta);
            }
        } else {
            Material mat;
            try {
                mat = Material.valueOf(materialName.toUpperCase());
            } catch (Exception e) {
                mat = Material.BARRIER;
            }
            item = new ItemStack(mat);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(mm.deserialize("<i:false>" + name));
            meta.lore(lore.stream()
                    .map(line -> mm.deserialize("<i:false><gray>" + line))
                    .collect(Collectors.toList()));
            item.setItemMeta(meta);
        }

        return item;
    }

    public static String serializeInventory(ItemStack[] items) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             BukkitObjectOutputStream oos = new BukkitObjectOutputStream(baos)) {
            oos.writeInt(items.length);
            for (ItemStack item : items) {
                oos.writeObject(item);
            }
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            return "";
        }
    }

    public static ItemStack[] deserializeInventory(String data) {
        if (data == null || data.isEmpty()) return null;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(Base64.getDecoder().decode(data));
             BukkitObjectInputStream ois = new BukkitObjectInputStream(bais)) {
            int size = ois.readInt();
            ItemStack[] items = new ItemStack[size];
            for (int i = 0; i < size; i++) {
                items[i] = (ItemStack) ois.readObject();
            }
            return items;
        } catch (Exception e) {
            return null;
        }
    }

    public static String serializeItem(ItemStack item) {
        return serializeInventory(new ItemStack[]{item});
    }

    public static ItemStack deserializeItem(String data) {
        ItemStack[] items = deserializeInventory(data);
        if (items != null && items.length > 0) return items[0];
        return null;
    }

    private static long getJoinDate(Player player, Clan clan) {
        for (ClanMember m : clan.getMembers()) {
            if (m.uuid().equals(player.getUniqueId())) return m.joinedAt();
        }
        return System.currentTimeMillis();
    }
}
