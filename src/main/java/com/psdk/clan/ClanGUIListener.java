package com.psdk.clan;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Listener da GUI de clan. Roteamento por {@link ClanGUI#getGuiType()} para acompanhar
 * o layout novo (slots dispersos, baú de página única com trava, membros & solicitações,
 * aliados & rivais).
 */
public class ClanGUIListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    /** Slots de conteúdo (5×3 central) compartilhados por vários menus. */
    private static final int[] GRID = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24, 29, 30, 31, 32, 33};
    /** Slots de itens do mercado / aliados-rivais (3 linhas de 7). */
    private static final int[] WIDE_GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final PSDK plugin;

    public ClanGUIListener(PSDK plugin) {
        this.plugin = plugin;
    }

    private static int indexOf(int[] slots, int slot) {
        for (int i = 0; i < slots.length; i++) if (slots[i] == slot) return i;
        return -1;
    }

    private static int pageSuffix(String guiType, String prefix) {
        if (guiType.startsWith(prefix)) {
            try { return Integer.parseInt(guiType.substring(prefix.length())); }
            catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ClanGUI gui)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        String type = gui.getGuiType();

        // ── Baú: tratamento especial (slots de armazenamento livres) ──
        if (type.equals("chest")) {
            handleChestClick(event, player, gui);
            return;
        }

        event.setCancelled(true);
        if (event.getClickedInventory() != event.getInventory()) return;

        int slot = event.getSlot();
        Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());

        if (type.equals("clan_menu")) {
            if (clan != null) handleClanMenu(player, clan, slot);
        } else if (type.startsWith("members_page_")) {
            if (clan != null) handleMembers(player, clan, slot, pageSuffix(type, "members_page_"), event.getClick());
        } else if (type.equals("requests")) {
            if (clan != null) handleRequests(player, clan, slot, event.getClick());
        } else if (type.startsWith("allies_page_")) {
            if (clan != null) handleAllies(player, clan, slot, pageSuffix(type, "allies_page_"));
        } else if (type.startsWith("public_clans_")) {
            handlePublicClans(player, slot, pageSuffix(type, "public_clans_"));
        } else if (type.equals("invites")) {
            handleInvites(player, slot, event.getClick());
        } else if (type.startsWith("color_menu_")) {
            if (clan != null) handleColor(player, clan, slot, pageSuffix(type, "color_menu_"));
        } else if (type.equals("permissions")) {
            if (clan != null) handlePermissions(player, clan, slot);
        } else if (type.equals("perm_edit")) {
            if (clan != null) handlePermEdit(player, clan, slot, event.getView().title());
        } else if (type.equals("market")) {
            if (clan != null) handleMarket(player, clan, slot, event.getClick());
        }
    }

    // ───────────────────────── Menu principal ─────────────────────────
    private void handleClanMenu(Player player, Clan clan, int slot) {
        ClanManager cm = plugin.getClanManager();
        boolean isLeader = clan.getLeader().equals(player.getUniqueId());

        switch (slot) {
            case 12 -> ClanGUI.openMembersAndRequestsGUI(player, clan, 0);
            case 38 -> ClanGUI.openInvitesGUI(player);
            case 43 -> {
                if (isLeader) ClanGUI.openColorGUI(player, clan);
                else player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode alterar a cor!"));
            }
            case 16 -> {
                if (isLeader) ClanGUI.openPermissionsGUI(player, clan);
                else player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode gerenciar permissões!"));
            }
            case 37 -> {
                if (isLeader) {
                    boolean next = !clan.isPublic();
                    cm.setClanPublic(clan.getId(), next);
                    clan.setPublic(next);
                    player.sendMessage(mm.deserialize(next
                            ? "<#10fc46>Seu clan agora é <bold>público<reset><#10fc46>!"
                            : "<#FF0000>Seu clan agora é <bold>privado<reset><#FF0000>."));
                    ClanGUI.openClanMenu(player, clan);
                }
            }
            case 28 -> {
                if (isLeader || cm.hasPermission(clan.getId(), player.getUniqueId(), "chest")) {
                    ClanGUI.openClanChest(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para usar o baú!"));
                }
            }
            case 29 -> {
                if (isLeader || cm.hasPermission(clan.getId(), player.getUniqueId(), "market")) {
                    ClanGUI.openMarketGUI(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para usar o mercado!"));
                }
            }
            case 30 -> {
                if (isLeader || cm.hasPermission(clan.getId(), player.getUniqueId(), "pvp_toggle")) {
                    boolean next = !clan.isFriendlyFire();
                    cm.setFriendlyFire(clan.getId(), next);
                    clan.setFriendlyFire(next);
                    player.sendMessage(mm.deserialize(next
                            ? "<#FF6B6B>PvP entre membros do clan foi <bold>ativado<reset><#FF6B6B>!"
                            : "<#10fc46>PvP entre membros do clan foi <bold>desativado<reset><#10fc46>."));
                    ClanGUI.openClanMenu(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para alterar o PvP aliado!"));
                }
            }
            case 34 -> {
                if (isLeader) {
                    cm.deleteClan(clan.getId());
                    player.closeInventory();
                    player.sendMessage(mm.deserialize("<#FF0000>Seu clan foi desfeito."));
                } else {
                    cm.removeMember(clan.getId(), player.getUniqueId());
                    player.closeInventory();
                    player.sendMessage(mm.deserialize("<#FF0000>Você saiu do clan."));
                }
            }
            case 15, 33, 42 ->
                    player.sendMessage(mm.deserialize("<#FF0000>Esta funcionalidade estará disponível em breve!"));
        }
    }

    // ───────────────────────── Membros (paginado) ─────────────────────
    private void handleMembers(Player player, Clan clan, int slot, int page, ClickType click) {
        boolean isLeader = clan.getLeader().equals(player.getUniqueId());

        if (slot == 48) { ClanGUI.openClanMenu(player, clan); return; }
        if (slot == 45 && page > 0) { ClanGUI.openMembersGUI(player, clan, page - 1); return; }
        if (slot == 53) {
            List<ClanMember> members = clan.getMembers();
            int totalPages = Math.max(1, (int) Math.ceil(members.size() / (double) ClanGUI.MEMBERS_PER_PAGE));
            if (page + 1 < totalPages) {
                ClanGUI.openMembersGUI(player, clan, page + 1);
            } else {
                ClanGUI.openRequestsGUI(player, clan);
            }
            return;
        }
        if (slot == 50 && isLeader) {
            player.closeInventory();
            plugin.getClanChatInputListener().startListening(player);
            player.sendMessage(mm.deserialize("<#10fc46>Digite o nick do jogador para convidar para o clan."));
            player.sendMessage(mm.deserialize("<gray>Para anular o processo, digite 'cancelar'."));
        }
    }

    // ───────────────────────── Solicitações ───────────────────────────
    private void handleRequests(Player player, Clan clan, int slot, ClickType click) {
        ClanManager cm = plugin.getClanManager();
        boolean isLeader = clan.getLeader().equals(player.getUniqueId());

        if (slot == 48) { ClanGUI.openClanMenu(player, clan); return; }
        if (slot == 45) { ClanGUI.openMembersGUI(player, clan, 0); return; }

        int idx = indexOf(GRID, slot);
        if (idx < 0) return;
        if (!isLeader && !cm.hasPermission(clan.getId(), player.getUniqueId(), "invite")) {
            player.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para gerenciar solicitações!"));
            return;
        }
        List<ClanMember> pending = cm.getPendingRequests(clan.getId());
        if (idx >= pending.size()) return;
        ClanMember req = pending.get(idx);

        if (click.isShiftClick()) {
            cm.denyRequest(clan.getId(), req.uuid());
            player.sendMessage(mm.deserialize("<#FF0000>Solicitação de <#cbd1d7>" + req.name() + " <#FF0000>recusada."));
        } else {
            if (cm.acceptRequest(clan.getId(), req.uuid())) {
                player.sendMessage(mm.deserialize("<#10fc46>" + req.name() + " entrou no clan!"));
                Player joined = Bukkit.getPlayer(req.uuid());
                if (joined != null) joined.sendMessage(mm.deserialize("<#10fc46>Sua solicitação para <white>[" + clan.getTag() + "]<#10fc46> foi aceita!"));
            } else {
                player.sendMessage(mm.deserialize("<#FF0000>Não foi possível aceitar (clan cheio ou jogador já em um clan)."));
            }
        }
        ClanGUI.openRequestsGUI(player, clan);
    }

    // ───────────────────────── Aliados & Rivais ───────────────────────
    private void handleAllies(Player player, Clan clan, int slot, int page) {
        if (slot == 49) { ClanGUI.openClanMenu(player, clan); return; }
        if (page == 0 && slot == 26) { ClanGUI.openAlliesAndRivalsGUI(player, clan, 1); return; }
        if (page > 0 && slot == 18) { ClanGUI.openAlliesAndRivalsGUI(player, clan, 0); return; }
    }

    // ───────────────────────── Clans públicos ─────────────────────────
    private void handlePublicClans(Player player, int slot, int page) {
        if (slot == 49) { player.closeInventory(); return; }
        if (slot == 18) { ClanGUI.openPublicClans(player, Math.max(0, page - 1)); return; }
        if (slot == 26) { ClanGUI.openPublicClans(player, page + 1); return; }

        ClanManager cm = plugin.getClanManager();
        int idx = indexOf(GRID, slot);
        if (idx < 0) return;

        List<Clan> clans = cm.getOnlineClans();
        int clanIndex = page * GRID.length + idx;
        if (clanIndex >= clans.size()) return;
        Clan clan = clans.get(clanIndex);

        if (cm.getClanByPlayer(player.getUniqueId()) != null) {
            player.sendMessage(mm.deserialize("<#FF0000>Você já está em um clan!"));
            return;
        }

        if (clan.isPublic()) {
            if (cm.joinPublicClan(player.getUniqueId(), clan.getId())) {
                Clan joined = cm.getClanByTag(clan.getTag());
                if (joined != null) {
                    for (ClanMember m : joined.getMembers()) {
                        Player online = Bukkit.getPlayer(m.uuid());
                        if (online != null && !online.getUniqueId().equals(player.getUniqueId())) {
                            online.sendMessage(mm.deserialize("<#10fc46>" + player.getName() + " entrou no clan!"));
                        }
                    }
                }
                player.sendMessage(mm.deserialize("<#10fc46>Você entrou no clan <white>[" + clan.getTag() + "]<#10fc46>!"));
                player.closeInventory();
            } else {
                player.sendMessage(mm.deserialize("<#FF0000>Não foi possível entrar no clan (cheio ou erro)."));
            }
        } else {
            // Clan privado — cria solicitação de entrada (aparece em Membros & Solicitações do líder).
            if (cm.requestJoin(clan.getId(), player.getUniqueId())) {
                player.sendMessage(mm.deserialize("<#10fc46>Solicitação enviada para <white>[" + clan.getTag() + "]<#10fc46>! Aguarde a aprovação do líder."));
                Player leader = Bukkit.getPlayer(clan.getLeader());
                if (leader != null) leader.sendMessage(mm.deserialize("<#ffd250>" + player.getName() + " solicitou entrada no clan! Veja em Membros & Solicitações."));
            } else {
                player.sendMessage(mm.deserialize("<gray>Você já solicitou entrada ou não pode entrar neste clan."));
            }
            player.closeInventory();
        }
    }

    // ───────────────────────── Convites recebidos ─────────────────────
    private void handleInvites(Player player, int slot, ClickType click) {
        ClanManager cm = plugin.getClanManager();
        if (slot == 49) {
            Clan clan = cm.getClanByPlayer(player.getUniqueId());
            if (clan != null) ClanGUI.openClanMenu(player, clan);
            else ClanGUI.openPublicClans(player, 0);
            return;
        }

        int idx = indexOf(GRID, slot);
        if (idx < 0) return;
        List<Clan> invites = cm.getInvitesFor(player.getUniqueId());
        if (idx >= invites.size()) return;
        Clan clan = invites.get(idx);

        if (click.isShiftClick()) {
            cm.removeInvite(player.getUniqueId(), clan.getTag());
            player.sendMessage(mm.deserialize("<#FF0000>Convite de <white>" + clan.getTag() + " <#FF0000>recusado."));
            ClanGUI.openInvitesGUI(player);
        } else {
            if (cm.acceptInvite(player.getUniqueId(), clan.getTag())) {
                Clan joined = cm.getClanByTag(clan.getTag());
                if (joined != null) {
                    for (ClanMember m : joined.getMembers()) {
                        Player online = Bukkit.getPlayer(m.uuid());
                        if (online != null && !online.getUniqueId().equals(player.getUniqueId())) {
                            online.sendMessage(mm.deserialize("<#10fc46>" + player.getName() + " entrou no clan!"));
                        }
                    }
                }
                player.sendMessage(mm.deserialize("<#10fc46>Você entrou no clan <white>[" + clan.getTag() + "]<#10fc46>!"));
                player.closeInventory();
            } else {
                player.sendMessage(mm.deserialize("<#FF0000>Não foi possível aceitar o convite."));
                ClanGUI.openInvitesGUI(player);
            }
        }
    }

    // ───────────────────────── Cores ──────────────────────────────────
    private void handleColor(Player player, Clan clan, int slot, int page) {
        if (slot == 45) { ClanGUI.openClanMenu(player, clan); return; }
        if (slot == 49) { player.closeInventory(); return; }
        if (slot == 18) { ClanGUI.openColorGUI(player, clan, Math.max(0, page - 1)); return; }
        if (slot == 26) { ClanGUI.openColorGUI(player, clan, page + 1); return; }

        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode alterar a cor!"));
            return;
        }

        int idx = indexOf(GRID, slot);
        if (idx < 0) return;

        List<ClanColorManager.ClanColorEntry> all =
                new ArrayList<>(plugin.getClanColorManager().getAll().values());
        int colorIndex = page * GRID.length + idx;
        if (colorIndex >= all.size()) return;
        ClanColorManager.ClanColorEntry entry = all.get(colorIndex);

        if (!(player.hasPermission(entry.permissao()) || player.isOp())) {
            player.sendMessage(mm.deserialize("<#FF0000>Você não tem permissão para esta cor!"));
            player.sendMessage(mm.deserialize("<dark_gray>Permissão: " + entry.permissao()));
            return;
        }

        ClanManager cm = plugin.getClanManager();
        cm.setClanColor(clan.getId(), entry.gradiente());
        player.sendMessage(mm.deserialize("<#10fc46>Cor do clan alterada!"));

        clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan != null) ClanGUI.openColorGUI(player, clan, page);
    }

    // ───────────────────────── Permissões ─────────────────────────────
    private void handlePermissions(Player player, Clan clan, int slot) {
        if (slot == 49) { ClanGUI.openClanMenu(player, clan); return; }
        int idx = indexOf(GRID, slot);
        if (idx < 0) return;
        List<ClanMember> members = clan.getMembers();
        if (idx >= members.size()) return;
        ClanMember target = members.get(idx);
        if (target.role().equals("lider")) return;
        ClanGUI.openPermissionEditGUI(player, target, clan);
    }

    private void handlePermEdit(Player player, Clan clan, int slot, net.kyori.adventure.text.Component titleComp) {
        if (slot == 31) { ClanGUI.openPermissionsGUI(player, clan); return; }

        String title = PlainTextComponentSerializer.plainText().serialize(titleComp);
        String memberName = title.replace("Permissões - ", "");

        ClanMember target = null;
        for (ClanMember m : clan.getMembers()) {
            if (m.name().equals(memberName)) { target = m; break; }
        }
        if (target == null) return;

        String perm = switch (slot) {
            case 10 -> "invite";
            case 12 -> "kick";
            case 14 -> "chest";
            case 16 -> "market";
            case 22 -> "pvp_toggle";
            default -> null;
        };
        if (perm == null) return;

        ClanManager cm = plugin.getClanManager();
        ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), target.uuid());
        boolean current = switch (perm) {
            case "invite"     -> perms.invite();
            case "kick"       -> perms.kick();
            case "chest"      -> perms.chest();
            case "market"     -> perms.market();
            case "pvp_toggle" -> perms.pvpToggle();
            default -> false;
        };
        cm.setPermission(clan.getId(), target.uuid(), perm, !current);
        player.sendMessage(mm.deserialize("<#10fc46>Permissão atualizada!"));
        ClanGUI.openPermissionEditGUI(player, target, clan);
    }

    // ───────────────────────── Mercado ────────────────────────────────
    private void handleMarket(Player player, Clan clan, int slot, ClickType click) {
        ClanManager cm = plugin.getClanManager();

        if (slot == 48) { ClanGUI.openClanMenu(player, clan); return; }
        if (slot == 50) {
            ItemStack handItem = player.getInventory().getItemInMainHand();
            if (handItem.getType().isAir()) {
                player.sendMessage(mm.deserialize("<#FF0000>Segure um item na mão principal para vender!"));
                return;
            }
            plugin.getClanChatInputListener().startMarketListing(player, handItem.clone());
            player.closeInventory();
            player.sendMessage(mm.deserialize("<#10fc46>Digite o preço em coins para vender o item:"));
            player.sendMessage(mm.deserialize("<gray>Para cancelar, digite 'cancelar'."));
            return;
        }

        int idx = indexOf(WIDE_GRID, slot);
        if (idx < 0) return;
        List<ClanManager.MarketItem> items = cm.getMarketItems(clan.getId());
        if (idx >= items.size()) return;
        ClanManager.MarketItem mi = items.get(idx);

        if (mi.seller().equals(player.getUniqueId())) {
            if (!cm.removeMarketItem(mi.id())) { ClanGUI.openMarketGUI(player, clan); return; }
            ItemStack returned = ClanGUI.deserializeItem(mi.itemData());
            if (returned != null) giveOrDrop(player, returned);
            player.sendMessage(mm.deserialize("<#10fc46>Item removido do mercado!"));
        } else {
            double price = mi.price();
            if (!cm.removeMarketItem(mi.id())) {
                player.sendMessage(mm.deserialize("<#FF0000>Este item não está mais disponível."));
                ClanGUI.openMarketGUI(player, clan);
                return;
            }
            if (!plugin.getEconomyManager().removeCoins(player.getUniqueId(), price)) {
                player.sendMessage(mm.deserialize("<#FF0000>Você não tem coins suficientes! Necessário: <white>" + String.format("%.0f", price)));
                cm.relistMarketItem(mi);
                ClanGUI.openMarketGUI(player, clan);
                return;
            }
            plugin.getEconomyManager().addCoins(mi.seller(), mi.sellerName(), price);
            ItemStack bought = ClanGUI.deserializeItem(mi.itemData());
            if (bought != null) giveOrDrop(player, bought);
            player.sendMessage(mm.deserialize("<#10fc46>Item comprado por <#fcc850>" + String.format("%.0f", price) + " coins<#10fc46>!"));

            Player seller = Bukkit.getPlayer(mi.seller());
            if (seller != null) {
                seller.sendMessage(mm.deserialize("<#10fc46>" + player.getName() + " comprou seu item por <#fcc850>" + String.format("%.0f", price) + " coins<#10fc46>!"));
            }
        }
        ClanGUI.openMarketGUI(player, clan);
    }

    /** Dá o item ao jogador; o que não couber no inventário é dropado no chão (nunca some). */
    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack left : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
    }

    // ───────────────────────── Baú ────────────────────────────────────
    private void handleChestClick(InventoryClickEvent event, Player player, ClanGUI gui) {
        Inventory top = event.getView().getTopInventory();
        boolean inTop = event.getRawSlot() < top.getSize();

        if (!inTop) {
            // shift-click do inventário do jogador iria pro 1º slot livre do topo (pode ser vidro -> item some).
            if (event.isShiftClick()) event.setCancelled(true);
            return;
        }

        int slot = event.getSlot();
        if (slot == 49) { event.setCancelled(true); player.closeInventory(); return; }
        if (!ClanGUI.isChestStorageSlot(slot)) { event.setCancelled(true); return; }
        // slot de armazenamento: interação livre
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof ClanGUI gui)) return;
        if (!gui.getGuiType().equals("chest")) {
            // Em menus normais, qualquer arrasto no inventário superior é bloqueado.
            int topSize = event.getView().getTopInventory().getSize();
            for (int raw : event.getRawSlots()) {
                if (raw < topSize) { event.setCancelled(true); return; }
            }
            return;
        }
        // No baú, só permite arrastar para slots de armazenamento.
        int topSize = event.getView().getTopInventory().getSize();
        for (int raw : event.getRawSlots()) {
            if (raw < topSize && !ClanGUI.isChestStorageSlot(raw)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ClanGUI gui)) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!gui.getGuiType().equals("chest")) return;

        int clanId = gui.getClanId();
        if (clanId < 0) return;
        ClanGUI.saveClanChest(event.getInventory(), clanId);
        ClanGUI.releaseChestLock(clanId, player.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // O InventoryCloseEvent é disparado pelo Bukkit ao desconectar e já libera a trava do baú.
    }
}
