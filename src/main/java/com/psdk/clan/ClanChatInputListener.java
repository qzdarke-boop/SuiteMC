package com.psdk.clan;

import com.psdk.PSDK;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClanChatInputListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private final PSDK plugin;
    private final Map<UUID, InputMode> waitingForInput = new ConcurrentHashMap<>();
    private final Map<UUID, ItemStack> marketItems = new ConcurrentHashMap<>();

    private enum InputMode { INVITE, MARKET_PRICE }

    public ClanChatInputListener(PSDK plugin) {
        this.plugin = plugin;
    }

    public void startListening(Player player) {
        waitingForInput.put(player.getUniqueId(), InputMode.INVITE);
    }

    public void startMarketListing(Player player, ItemStack item) {
        waitingForInput.put(player.getUniqueId(), InputMode.MARKET_PRICE);
        marketItems.put(player.getUniqueId(), item);
    }

    public boolean isListening(UUID uuid) {
        return waitingForInput.containsKey(uuid);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        InputMode mode = waitingForInput.get(player.getUniqueId());
        if (mode == null) return;

        event.setCancelled(true);
        waitingForInput.remove(player.getUniqueId());

        String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();

        if (input.equalsIgnoreCase("cancelar")) {
            // O item NUNCA saiu do inventário (a GUI passa um clone) -> NÃO devolver, senão duplica.
            marketItems.remove(player.getUniqueId());
            player.sendMessage(mm.deserialize("<gray>Processo cancelado."));
            return;
        }

        if (mode == InputMode.INVITE) {
            handleInviteInput(player, input);
        } else if (mode == InputMode.MARKET_PRICE) {
            handleMarketPriceInput(player, input);
        }
    }

    private void handleInviteInput(Player player, String input) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            ClanManager cm = plugin.getClanManager();
            Clan clan = cm.getClanByPlayer(player.getUniqueId());
            if (clan == null) {
                player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!"));
                return;
            }
            if (!clan.getLeader().equals(player.getUniqueId())) {
                player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode convidar jogadores!"));
                return;
            }

            // Funciona com jogador ONLINE ou OFFLINE (busca o UUID mesmo offline).
            Player onlineTarget = Bukkit.getPlayer(input);
            UUID targetUuid;
            String targetName;
            if (onlineTarget != null) {
                targetUuid = onlineTarget.getUniqueId();
                targetName = onlineTarget.getName();
            } else {
                org.bukkit.OfflinePlayer off = Bukkit.getOfflinePlayer(input);
                if (!off.hasPlayedBefore()) {
                    player.sendMessage(mm.deserialize("<#FF0000>Jogador não encontrado (nunca entrou no servidor)."));
                    return;
                }
                targetUuid = off.getUniqueId();
                targetName = off.getName() != null ? off.getName() : input;
            }
            if (targetUuid.equals(player.getUniqueId())) {
                player.sendMessage(mm.deserialize("<#FF0000>Você não pode convidar a si mesmo!"));
                return;
            }
            if (cm.getClanByPlayer(targetUuid) != null) {
                player.sendMessage(mm.deserialize("<#FF0000>Este jogador já está em um clan!"));
                return;
            }
            int limite = ClanGUI.getMemberLimit(player);   // mesmo limite dinâmico do GUI
            if (clan.getMembers().size() >= limite) {
                player.sendMessage(mm.deserialize("<#FF0000>Seu clan já atingiu o limite de " + limite + " membros!"));
                return;
            }

            if (cm.invitePlayer(clan.getId(), targetUuid)) {
                player.sendMessage(mm.deserialize("<#10fc46>Convite enviado para <white>" + targetName + "<#10fc46>!"));
                if (onlineTarget != null) {
                    onlineTarget.sendMessage(mm.deserialize("<#10fc46>Você recebeu um convite do clan <white>[" + clan.getTag() + "] " + clan.getName() + "<#10fc46>!"));
                    onlineTarget.sendMessage(mm.deserialize("<gray>Use <yellow>/clan aceitar " + clan.getTag() + " <gray>para aceitar."));
                }
            } else {
                player.sendMessage(mm.deserialize("<#FF0000>Não foi possível enviar o convite."));
            }
        });
    }

    private void handleMarketPriceInput(Player player, String input) {
        double price;
        try {
            price = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            player.sendMessage(mm.deserialize("<#FF0000>Preço inválido! Digite um número."));
            marketItems.remove(player.getUniqueId());   // item segue no inventário — não devolver (evita dupe)
            return;
        }

        if (!Double.isFinite(price) || price <= 0 || price > 1000000) {
            player.sendMessage(mm.deserialize("<#FF0000>O preço deve ser entre 1 e 1.000.000 coins!"));
            marketItems.remove(player.getUniqueId());   // item segue no inventário — não devolver (evita dupe)
            return;
        }

        ItemStack item = marketItems.remove(player.getUniqueId());
        if (item == null) {
            player.sendMessage(mm.deserialize("<#FF0000>Erro: item não encontrado."));
            return;
        }

        final double finalPrice = price;
        Bukkit.getScheduler().runTask(plugin, () -> {
            ClanManager cm = plugin.getClanManager();
            Clan clan = cm.getClanByPlayer(player.getUniqueId());
            if (clan == null) {
                player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!"));
                return;   // item ainda NÃO foi removido aqui — não devolver (evita dupe)
            }

            // Só lista se o item REALMENTE saiu do inventário (senão duplica).
            ItemStack handItem = player.getInventory().getItemInMainHand();
            boolean removed;
            if (handItem.isSimilar(item)) {
                player.getInventory().setItemInMainHand(null);
                removed = true;
            } else {
                removed = player.getInventory().removeItem(item).isEmpty();   // map vazio = removeu tudo
            }
            if (!removed) {
                player.sendMessage(mm.deserialize("<#FF0000>O item não está mais na sua mão. Listagem cancelada."));
                return;
            }

            String serialized = ClanGUI.serializeItem(item);
            if (serialized.isEmpty()) {
                player.sendMessage(mm.deserialize("<#FF0000>Erro ao serializar o item."));
                player.getInventory().addItem(item);
                return;
            }

            if (cm.listMarketItem(clan.getId(), player.getUniqueId(), serialized, finalPrice)) {
                player.sendMessage(mm.deserialize("<#10fc46>Item listado no mercado por <#fcc850>" + String.format("%.0f", finalPrice) + " coins<#10fc46>!"));
            } else {
                player.sendMessage(mm.deserialize("<#FF0000>Erro ao listar item no mercado."));
                player.getInventory().addItem(item);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        waitingForInput.remove(uuid);
        marketItems.remove(uuid);   // item nunca saiu do inventário — só limpa o estado (não devolver = não duplica)
    }
}
