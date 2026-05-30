package com.psdk.clan;

import com.psdk.PSDK;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class ClanGUIListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;

    public ClanGUIListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ClanGUI gui)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        String title = PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        int slot = event.getSlot();

        if (title.startsWith("Baú do Clan")) {
            handleChestClick(event, player, slot);
            return;
        }

        event.setCancelled(true);
        if (event.getClickedInventory() != event.getInventory()) return;

        if (title.equals("Clans Públicos")) {
            handlePublicClans(player, slot);
        } else if (title.startsWith("Membros - ")) {
            handleMembers(player, slot);
        } else if (title.equals("Convites Recebidos")) {
            handleInvites(player, slot, event.getClick());
        } else if (title.equals("Cores Sólidas") || title.equals("Gradientes")) {
            handleColorPicker(player, slot, title);
        } else if (title.equals("Permissões do Clan")) {
            handlePermissions(player, slot);
        } else if (title.startsWith("Permissões - ")) {
            handlePermEdit(player, slot, title);
        } else if (title.startsWith("Mercado - ")) {
            handleMarket(player, slot, event.getClick());
        } else {
            handleClanMenu(player, slot);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ClanGUI gui)) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        String title = PlainTextComponentSerializer.plainText().serialize(event.getView().title());
        if (title.startsWith("Baú do Clan")) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) {
                ClanGUI.saveClanChest(event.getInventory(), clan.getId());
            }
        }
    }

    private void handleClanMenu(Player player, int slot) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) return;

        switch (slot) {
            case 12 -> ClanGUI.openMembersGUI(player, clan);
            case 14 -> {
                if (clan.getLeader().equals(player.getUniqueId())) {
                    ClanGUI.openColorGUI(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode alterar a cor!"));
                }
            }
            case 13 -> {
                if (clan.getLeader().equals(player.getUniqueId())) {
                    boolean next = !clan.isPublic();
                    cm.setClanPublic(clan.getId(), next);
                    clan.setPublic(next);
                    player.sendMessage(mm.deserialize(next
                            ? "<green>Seu clan agora é <bold>público<reset><green>!"
                            : "<red>Seu clan agora é <bold>privado<reset><red>."));
                    ClanGUI.openClanMenu(player, clan);
                }
            }
            case 15 -> ClanGUI.openInvitesGUI(player);
            case 16 -> {
                if (clan.getLeader().equals(player.getUniqueId())) {
                    ClanGUI.openPermissionsGUI(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Apenas o líder pode gerenciar permissões!"));
                }
            }
            case 28 -> {
                boolean isLeader = clan.getLeader().equals(player.getUniqueId());
                if (isLeader || cm.hasPermission(clan.getId(), player.getUniqueId(), "chest")) {
                    ClanGUI.openClanChest(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Você não tem permissão para usar o baú!"));
                }
            }
            case 29 -> {
                boolean isLeader = clan.getLeader().equals(player.getUniqueId());
                if (isLeader || cm.hasPermission(clan.getId(), player.getUniqueId(), "market")) {
                    ClanGUI.openMarketGUI(player, clan);
                } else {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Você não tem permissão para usar o mercado!"));
                }
            }
            case 43 -> {
                boolean isLeader = clan.getLeader().equals(player.getUniqueId());
                if (isLeader) {
                    cm.deleteClan(clan.getId());
                    player.closeInventory();
                    player.sendMessage(mm.deserialize("<color:#EF2E2E>Seu clan foi desfeito."));
                } else {
                    cm.removeMember(clan.getId(), player.getUniqueId());
                    player.closeInventory();
                    player.sendMessage(mm.deserialize("<color:#EF2E2E>Você saiu do clan."));
                }
            }
            case 30, 33, 34 -> {
                player.sendMessage(mm.deserialize("<color:#FF0000>Esta funcionalidade estará disponível em breve!"));
            }
        }
    }

    private void handlePublicClans(Player player, int slot) {
        if (slot == 49) {
            player.closeInventory();
            return;
        }
        if (slot == 48) {
            ClanGUI.openPublicClans(player, 0);
            return;
        }
        if (slot == 50) {
            ClanGUI.openPublicClans(player, 1);
            return;
        }

        ClanManager cm = plugin.getClanManager();
        List<Clan> clans = cm.getOnlineClans();
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34,
                       37, 38, 39, 40, 41, 42, 43};

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot && i < clans.size()) {
                Clan clan = clans.get(i);
                if (cm.getClanByPlayer(player.getUniqueId()) != null) {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Você já está em um clan!"));
                    return;
                }
                player.sendMessage(mm.deserialize("<gray>Use <yellow>/clan aceitar " + clan.getTag() + "<gray> para solicitar entrada."));
                return;
            }
        }
    }

    private void handleMembers(Player player, int slot) {
        if (slot == 49) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) {
                ClanGUI.openClanMenu(player, clan);
            }
            return;
        }
        if (slot == 40) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null && clan.getLeader().equals(player.getUniqueId())) {
                player.closeInventory();
                plugin.getClanChatInputListener().startListening(player);
                player.sendMessage(mm.deserialize("<green>Digite o nick do jogador para convidar para o clan."));
                player.sendMessage(mm.deserialize("<gray>Para anular o processo, digite 'cancelar'."));
            }
        }
    }

    private void handleInvites(Player player, int slot, ClickType click) {
        if (slot == 49) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) {
                ClanGUI.openClanMenu(player, clan);
            } else {
                ClanGUI.openPublicClans(player, 0);
            }
            return;
        }

        ClanManager cm = plugin.getClanManager();
        List<Clan> invites = cm.getInvitesFor(player.getUniqueId());
        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot && i < invites.size()) {
                Clan clan = invites.get(i);
                if (click.isShiftClick()) {
                    cm.removeInvite(player.getUniqueId(), clan.getTag());
                    player.sendMessage(mm.deserialize("<color:#EF2E2E>Convite de <white>" + clan.getTag() + " <color:#EF2E2E>recusado."));
                } else {
                    if (cm.acceptInvite(player.getUniqueId(), clan.getTag())) {
                        player.sendMessage(mm.deserialize("<green>Você entrou no clan <white>" + clan.getTag() + "<green>!"));
                        player.closeInventory();
                    } else {
                        player.sendMessage(mm.deserialize("<color:#FF0000>Não foi possível aceitar o convite."));
                    }
                }
                ClanGUI.openInvitesGUI(player);
                return;
            }
        }
    }

    private void handleColorPicker(Player player, int slot, String title) {
        Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
        if (clan == null) return;

        int page = title.equals("Cores Sólidas") ? 0 : 1;

        // Voltar ao menu
        if (slot == 49) {
            ClanGUI.openClanMenu(player, clan);
            return;
        }

        // Navegação entre páginas
        if (slot == 50 && page == 0) {
            ClanGUI.openColorGUI(player, clan, 1);
            return;
        }
        if (slot == 48 && page == 1) {
            ClanGUI.openColorGUI(player, clan, 0);
            return;
        }

        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};
        List<ClanCommand.ClanColor> colors = page == 0 ? ClanCommand.CLAN_COLORS : ClanCommand.CLAN_GRADIENTS;

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot && i < colors.size()) {
                ClanCommand.ClanColor color = colors.get(i);
                if (!ClanCommand.hasColorPermission(player, color)) {
                    player.sendMessage(mm.deserialize("<color:#FF0000>Você não tem permissão para usar esta cor!"));
                    player.sendMessage(mm.deserialize("<dark_gray>Permissão necessária: " + color.permission()));
                    return;
                }
                ClanManager cm = plugin.getClanManager();

                cm.setClanColor(clan.getId(), color.hex());
                String displayColor = color.isGradient() ? color.hex() : "<color:" + color.hex() + ">";
                player.sendMessage(mm.deserialize("<green>Cor alterada para " + displayColor + "■ " + color.name().toUpperCase() + "<green>!"));
                clan = cm.getClanByPlayer(player.getUniqueId());
                ClanGUI.openColorGUI(player, clan, page);
                return;
            }
        }
    }

    private void handlePermissions(Player player, int slot) {
        if (slot == 49) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) ClanGUI.openClanMenu(player, clan);
            return;
        }

        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
        if (clan == null) return;

        List<ClanMember> members = clan.getMembers();

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot && i < members.size()) {
                ClanMember target = members.get(i);
                if (target.role().equals("lider")) return;
                ClanGUI.openPermissionEditGUI(player, target, clan);
                return;
            }
        }
    }

    private void handlePermEdit(Player player, int slot, String title) {
        if (slot == 31) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) ClanGUI.openPermissionsGUI(player, clan);
            return;
        }

        String memberName = title.replace("Permissões - ", "");
        Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
        if (clan == null) return;

        ClanMember target = null;
        for (ClanMember m : clan.getMembers()) {
            if (m.name().equals(memberName)) {
                target = m;
                break;
            }
        }
        if (target == null) return;

        ClanManager cm = plugin.getClanManager();
        ClanManager.ClanPerm perms = cm.getPermissions(clan.getId(), target.uuid());

        String perm = switch (slot) {
            case 10 -> "invite";
            case 12 -> "kick";
            case 14 -> "chest";
            case 16 -> "market";
            default -> null;
        };
        if (perm == null) return;

        boolean current = switch (perm) {
            case "invite" -> perms.invite();
            case "kick" -> perms.kick();
            case "chest" -> perms.chest();
            case "market" -> perms.market();
            default -> false;
        };

        cm.setPermission(clan.getId(), target.uuid(), perm, !current);
        player.sendMessage(mm.deserialize("<green>Permissão atualizada!"));
        ClanGUI.openPermissionEditGUI(player, target, clan);
    }

    private void handleChestClick(InventoryClickEvent event, Player player, int slot) {
        if (slot >= 45) {
            event.setCancelled(true);
            if (slot == 49) {
                player.closeInventory();
            }
        }
    }

    private void handleMarket(Player player, int slot, ClickType click) {
        if (slot == 49) {
            Clan clan = plugin.getClanManager().getClanByPlayer(player.getUniqueId());
            if (clan != null) ClanGUI.openClanMenu(player, clan);
            return;
        }

        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) return;

        if (slot == 45) {
            ItemStack handItem = player.getInventory().getItemInMainHand();
            if (handItem.getType().isAir()) {
                player.sendMessage(mm.deserialize("<color:#FF0000>Segure um item na mão principal para vender!"));
                return;
            }
            plugin.getClanChatInputListener().startMarketListing(player, handItem.clone());
            player.closeInventory();
            player.sendMessage(mm.deserialize("<green>Digite o preço em coins para vender o item:"));
            player.sendMessage(mm.deserialize("<gray>Para cancelar, digite 'cancelar'."));
            return;
        }

        int[] slots = {10, 11, 12, 13, 14, 15, 16,
                       19, 20, 21, 22, 23, 24, 25,
                       28, 29, 30, 31, 32, 33, 34};

        List<ClanManager.MarketItem> items = cm.getMarketItems(clan.getId());

        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot && i < items.size()) {
                ClanManager.MarketItem mi = items.get(i);
                if (mi.seller().equals(player.getUniqueId())) {
                    ItemStack returned = ClanGUI.deserializeItem(mi.itemData());
                    if (returned != null) {
                        player.getInventory().addItem(returned);
                    }
                    cm.removeMarketItem(mi.id());
                    player.sendMessage(mm.deserialize("<green>Item removido do mercado!"));
                } else {
                    double price = mi.price();
                    double balance = plugin.getEconomyManager().getCoins(player.getUniqueId());
                    if (balance < price) {
                        player.sendMessage(mm.deserialize("<color:#FF0000>Você não tem coins suficientes! Necessário: <white>" + String.format("%.0f", price)));
                        return;
                    }
                    plugin.getEconomyManager().removeCoins(player.getUniqueId(), price);
                    plugin.getEconomyManager().addCoins(mi.seller(), mi.sellerName(), price);
                    ItemStack bought = ClanGUI.deserializeItem(mi.itemData());
                    if (bought != null) {
                        player.getInventory().addItem(bought);
                    }
                    cm.removeMarketItem(mi.id());
                    player.sendMessage(mm.deserialize("<green>Item comprado por <#fcc850>" + String.format("%.0f", price) + " coins<green>!"));

                    org.bukkit.entity.Player seller = org.bukkit.Bukkit.getPlayer(mi.seller());
                    if (seller != null) {
                        seller.sendMessage(mm.deserialize("<green>" + player.getName() + " comprou seu item por <#fcc850>" + String.format("%.0f", price) + " coins<green>!"));
                    }
                }
                ClanGUI.openMarketGUI(player, clan);
                return;
            }
        }
    }
}
