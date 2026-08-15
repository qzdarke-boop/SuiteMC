package com.psdk.clan;

import com.psdk.PSDK;
import com.psdk.util.ClanText;
import com.psdk.util.MessageFormatter;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * /ally — Gerencia alianças (com confirmação dos DOIS lados) e chat de aliança.
 *
 * Fluxo de aliança:
 *   1. O líder do clan A envia um PEDIDO: {@code /ally <tag>}.
 *   2. O clan B recebe a notificação e vê o pedido em {@code /ally solicitacoes}.
 *   3. O líder de B aceita ({@code /ally aceitar <tag>}) ou recusa ({@code /ally recusar <tag>}).
 *   Só quando B aceita a aliança é formada. Se ambos os líderes se pedem mutuamente,
 *   a aliança é firmada na hora (intenção dos dois lados já confirmada).
 *
 * Subcomandos:
 *   /ally <tag>               → enviar pedido de aliança (líder)
 *   /ally solicitacoes        → ver pedidos de aliança recebidos
 *   /ally aceitar <tag>       → aceitar um pedido (líder)
 *   /ally recusar <tag>       → recusar um pedido (líder)
 *   /ally remove <tag>        → desfazer uma aliança (líder)
 *   /ally list                → listar aliados do seu clan
 *   /ally chat <mensagem>     → chat de aliança
 *
 * Atalho: /a <mensagem> → /ally chat <mensagem>
 */
public class AllyCommand implements CommandExecutor, TabCompleter {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    /** Prefixo padrão das mensagens de aliança (mesmo estilo "<Sistema> ▸" do projeto). */
    private static final String PREFIX = "<#fcc850><bold>Aliança ▸ <reset>";

    private final PSDK plugin;

    public AllyCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#FF0000>Apenas jogadores."));
            return true;
        }

        if (args.length == 0) { showHelp(player); return true; }

        String sub = args[0].toLowerCase();

        // /ally chat <msg> ou /ally c <msg>
        if (sub.equals("chat") || sub.equals("c")) {
            if (args.length < 2) {
                player.sendMessage(mm.deserialize("<#FF0000>Uso: /ally chat <mensagem>"));
                return true;
            }
            String msg = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
            if (!player.hasPermission("psdk.chat.hexbypass")) {
                msg = com.psdk.util.TextUtil.stripAdvancedColors(msg);
            }
            if (!player.hasPermission("psdk.colors")) {
                msg = msg.replace("\\", "\\\\").replace("<", "\\<");
            }
            sendAllyChat(plugin, player, msg);
            return true;
        }

        // /ally list
        if (sub.equals("list") || sub.equals("lista")) {
            listAllies(player);
            return true;
        }

        // /ally solicitacoes → pedidos recebidos
        if (sub.equals("solicitacoes") || sub.equals("solicitações")
                || sub.equals("solic") || sub.equals("pedidos") || sub.equals("requests")) {
            listRequests(player);
            return true;
        }

        // /ally aceitar <tag>
        if (sub.equals("aceitar") || sub.equals("aceita") || sub.equals("accept")) {
            if (args.length < 2) {
                player.sendMessage(mm.deserialize("<#FF0000>Uso: /ally aceitar <tag>"));
                return true;
            }
            acceptAlly(player, args[1]);
            return true;
        }

        // /ally recusar <tag>
        if (sub.equals("recusar") || sub.equals("recusa") || sub.equals("negar") || sub.equals("deny")) {
            if (args.length < 2) {
                player.sendMessage(mm.deserialize("<#FF0000>Uso: /ally recusar <tag>"));
                return true;
            }
            declineAlly(player, args[1]);
            return true;
        }

        // /ally remove <tag>
        if (sub.equals("remove") || sub.equals("remover")) {
            if (args.length < 2) {
                player.sendMessage(mm.deserialize("<#FF0000>Uso: /ally remove <tag>"));
                return true;
            }
            removeAlly(player, args[1]);
            return true;
        }

        // /ally <tag>  → enviar pedido de aliança
        requestAlly(player, args[0]);
        return true;
    }

    // ════════════════════════════════════════════════════════
    //  SUBCOMANDOS
    // ════════════════════════════════════════════════════════

    /** Envia um pedido de aliança. A aliança só é firmada quando o outro líder aceita. */
    private void requestAlly(Player player, String tag) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode gerenciar aliados!")); return;
        }
        Clan target = cm.getClanByTag(tag.toUpperCase());
        if (target == null) { player.sendMessage(mm.deserialize("<#FF0000>Clan não encontrado.")); return; }
        if (target.getId() == clan.getId()) {
            player.sendMessage(mm.deserialize("<#FF0000>Não pode aliar ao próprio clan.")); return;
        }
        if (cm.areAllied(clan.getId(), target.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>Vocês já são aliados de "
                    + ClanText.formatClanTag(target.getColorHex(), target.getTag()) + "<#FF0000>.")); return;
        }
        if (cm.isAllyLimitReached(clan.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>Seu clan já atingiu o limite de "
                    + ClanManager.MAX_ALLIES + " aliancas. <#848c94>Desfaça uma com <white>/ally remove <tag> <#848c94>para poder aliar de novo.")); return;
        }
        if (cm.isAllyLimitReached(target.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>O clan "
                    + ClanText.formatClanTag(target.getColorHex(), target.getTag())
                    + " <#FF0000>já atingiu o limite de " + ClanManager.MAX_ALLIES + " aliancas.")); return;
        }
        if (cm.hasAllyRequest(clan.getId(), target.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#fcc850>Você já enviou um pedido para "
                    + ClanText.formatClanTag(target.getColorHex(), target.getTag())
                    + " <#fcc850>e está aguardando a resposta.")); return;
        }

        String result = cm.requestAlly(clan.getId(), target.getId());
        if (result == null) {
            player.sendMessage(mm.deserialize("<#FF0000>Não foi possível enviar o pedido de aliança."));
            return;
        }

        String targetTagFmt = ClanText.formatClanTag(target.getColorHex(), target.getTag());
        String myTagFmt = ClanText.formatClanTag(clan.getColorHex(), clan.getTag());

        if (result.equals("allied")) {
            // Ambos os líderes se pediram: intenção mútua confirmada, aliança na hora.
            notifyClan(clan, PREFIX + "<#10fc46>Aliança formada com " + targetTagFmt + "<#10fc46>!", true);
            notifyClan(target, PREFIX + "<#10fc46>Aliança formada com " + myTagFmt + "<#10fc46>!", true);
            return;
        }

        // Pedido novo enviado — aguarda o outro líder aceitar.
        ClanUI.successSound(player);
        player.sendMessage(mm.deserialize(PREFIX + "<#10fc46>Pedido de aliança enviado para "
                + targetTagFmt + "<#10fc46>! <#848c94>Aguardando o líder aceitar."));
        notifyClan(target, PREFIX + "<#fcc850>O clan " + myTagFmt
                + " <#fcc850>enviou um pedido de aliança! <#848c94>Use <white>/ally aceitar " + clan.getTag()
                + " <#848c94>ou <white>/ally recusar " + clan.getTag() + "<#848c94>.", false);
    }

    /** Aceita um pedido de aliança recebido (só o líder). */
    private void acceptAlly(Player player, String tag) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode gerenciar aliados!")); return;
        }
        Clan requester = cm.getClanByTag(tag.toUpperCase());
        if (requester == null) { player.sendMessage(mm.deserialize("<#FF0000>Clan não encontrado.")); return; }

        // Precisa existir um pedido do outro clan PARA o meu.
        if (!cm.hasAllyRequest(requester.getId(), clan.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>Não há pedido de aliança de "
                    + ClanText.formatClanTag(requester.getColorHex(), requester.getTag()) + "<#FF0000>.")); return;
        }

        // Revalida o limite no momento do aceite (a situação pode ter mudado desde o pedido).
        // O pedido fica pendente para poder ser aceito depois que houver espaço.
        if (cm.isAllyLimitReached(clan.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>Seu clan já atingiu o limite de "
                    + ClanManager.MAX_ALLIES + " aliancas. <#848c94>Desfaça uma com <white>/ally remove <tag> <#848c94>antes de aceitar.")); return;
        }
        if (cm.isAllyLimitReached(requester.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>O clan "
                    + ClanText.formatClanTag(requester.getColorHex(), requester.getTag())
                    + " <#FF0000>já atingiu o limite de " + ClanManager.MAX_ALLIES + " aliancas.")); return;
        }

        cm.removeAllyRequest(requester.getId(), clan.getId());
        if (!cm.addAlly(clan.getId(), requester.getId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Não foi possível formar a aliança."));
            return;
        }

        String requesterTagFmt = ClanText.formatClanTag(requester.getColorHex(), requester.getTag());
        String myTagFmt = ClanText.formatClanTag(clan.getColorHex(), clan.getTag());
        notifyClan(clan, PREFIX + "<#10fc46>Aliança formada com " + requesterTagFmt + "<#10fc46>!", true);
        notifyClan(requester, PREFIX + "<#10fc46>O clan " + myTagFmt
                + " <#10fc46>aceitou o pedido de aliança!", true);
    }

    /** Recusa um pedido de aliança recebido (só o líder). */
    private void declineAlly(Player player, String tag) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode gerenciar aliados!")); return;
        }
        Clan requester = cm.getClanByTag(tag.toUpperCase());
        if (requester == null) { player.sendMessage(mm.deserialize("<#FF0000>Clan não encontrado.")); return; }

        if (!cm.hasAllyRequest(requester.getId(), clan.getId())) {
            player.sendMessage(mm.deserialize(PREFIX + "<#FF0000>Não há pedido de aliança de "
                    + ClanText.formatClanTag(requester.getColorHex(), requester.getTag()) + "<#FF0000>.")); return;
        }

        cm.removeAllyRequest(requester.getId(), clan.getId());

        String requesterTagFmt = ClanText.formatClanTag(requester.getColorHex(), requester.getTag());
        String myTagFmt = ClanText.formatClanTag(clan.getColorHex(), clan.getTag());
        player.sendMessage(mm.deserialize(PREFIX + "<#848c94>Pedido de aliança de "
                + requesterTagFmt + " <#848c94>recusado."));
        notifyClan(requester, PREFIX + "<#848c94>O clan " + myTagFmt
                + " <#848c94>recusou o pedido de aliança.", false);
    }

    /** Lista os pedidos de aliança recebidos pelo clan do jogador. */
    private void listRequests(Player player) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }

        List<Clan> requests = cm.getIncomingAllyRequests(clan.getId());
        if (requests.isEmpty()) {
            player.sendMessage(mm.deserialize("<#848c94>Nenhum pedido de aliança pendente."));
            return;
        }
        player.sendMessage(mm.deserialize(PREFIX + "<#fcc850><bold>Pedidos de aliança recebidos:"));
        boolean isLeader = clan.getLeader().equals(player.getUniqueId());
        for (Clan req : requests) {
            long online = req.getMembers().stream()
                    .filter(m -> Bukkit.getPlayer(m.uuid()) != null).count();
            player.sendMessage(mm.deserialize("  " + ClanText.formatClanTag(req.getColorHex(), req.getTag())
                    + " <#848c94>" + req.getName() + " <dark_gray>(" + online + "/" + req.getMembers().size() + " online)"));
            if (isLeader) {
                player.sendMessage(mm.deserialize("    <#10fc46>▸ <white>/ally aceitar " + req.getTag()
                        + "   <#FF0000>▸ <white>/ally recusar " + req.getTag()));
            }
        }
        if (!isLeader) {
            player.sendMessage(mm.deserialize("<#848c94>Só o líder do clan pode aceitar ou recusar."));
        }
    }

    private void removeAlly(Player player, String tag) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }
        if (!clan.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(mm.deserialize("<#FF0000>Apenas o líder pode gerenciar aliados!")); return;
        }
        Clan target = cm.getClanByTag(tag.toUpperCase());
        if (target == null) { player.sendMessage(mm.deserialize("<#FF0000>Clan não encontrado.")); return; }

        if (cm.removeAlly(clan.getId(), target.getId())) {
            String targetTagFmt = ClanText.formatClanTag(target.getColorHex(), target.getTag());
            String myTagFmt = ClanText.formatClanTag(clan.getColorHex(), clan.getTag());
            player.sendMessage(mm.deserialize(PREFIX + "<#848c94>Aliança com " + targetTagFmt + " <#848c94>desfeita."));
            notifyClan(target, PREFIX + "<#848c94>O clan " + myTagFmt + " <#848c94>desfez a aliança.", false);
        } else {
            player.sendMessage(mm.deserialize("<#FF0000>Não foi possível remover aliança."));
        }
    }

    private void listAllies(Player player) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) { player.sendMessage(mm.deserialize("<#FF0000>Você não está em um clan!")); return; }

        List<Clan> allies = cm.getAllies(clan.getId());
        if (allies.isEmpty()) {
            player.sendMessage(mm.deserialize("<#848c94>Seu clan não tem aliados. Use <white>/ally <tag> <#848c94>para enviar um pedido."));
            return;
        }
        player.sendMessage(mm.deserialize("<#fcc850><bold>Aliados do seu clan:"));
        for (Clan ally : allies) {
            long online = ally.getMembers().stream()
                    .filter(m -> Bukkit.getPlayer(m.uuid()) != null).count();
            player.sendMessage(mm.deserialize("  " + ClanText.formatClanTag(ally.getColorHex(), ally.getTag())
                    + " <#848c94>" + ally.getName() + " <dark_gray>(" + online + "/" + ally.getMembers().size() + " online)"));
        }
    }

    // ════════════════════════════════════════════════════════
    //  NOTIFICAÇÕES
    // ════════════════════════════════════════════════════════

    /**
     * Envia uma mensagem a todos os membros ONLINE de um clan. {@code success=true} toca
     * o som de sucesso (aliança formada); {@code false} toca o som de aviso (pedido/recusa).
     */
    private void notifyClan(Clan clan, String miniMessage, boolean success) {
        for (ClanMember member : clan.getMembers()) {
            Player online = Bukkit.getPlayer(member.uuid());
            if (online == null) continue;
            online.sendMessage(mm.deserialize(miniMessage));
            if (success) ClanUI.successSound(online); else ClanUI.openSound(online);
        }
    }

    // ════════════════════════════════════════════════════════
    //  CHAT DE ALIANÇA (estático, chamado por /a também)
    // ════════════════════════════════════════════════════════

    public static void sendAllyChat(PSDK plugin, Player player, String message) {
        ClanManager cm = plugin.getClanManager();
        Clan clan = cm.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            player.sendMessage(MiniMessage.miniMessage().deserialize("<#FF0000>Você não está em um clan!"));
            return;
        }

        List<Clan> allies = cm.getAllies(clan.getId());
        if (allies.isEmpty()) {
            player.sendMessage(MiniMessage.miniMessage().deserialize("<#fcc850>Seu clan não tem aliados no momento."));
            return;
        }

        String playerTag = ClanText.resolvePlayerTag(player);
        String clanTag   = ClanText.formatClanTag(clan.getColorHex(), clan.getTag());
        String formatted = MessageFormatter.format(player,
                "<reset><gray>[ALIANÇA] <reset>" + clanTag + "<reset> " + playerTag + "<gray>: <white>" + message);

        // Próprio clan
        for (ClanMember member : clan.getMembers()) {
            Player online = Bukkit.getPlayer(member.uuid());
            if (online != null) online.sendMessage(MiniMessage.miniMessage().deserialize(formatted));
        }
        // Clans aliados
        for (Clan ally : allies) {
            for (ClanMember member : ally.getMembers()) {
                Player online = Bukkit.getPlayer(member.uuid());
                if (online != null) online.sendMessage(MiniMessage.miniMessage().deserialize(formatted));
            }
        }
    }

    // ════════════════════════════════════════════════════════
    //  TAB COMPLETE + HELP
    // ════════════════════════════════════════════════════════

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) return List.of();
        ClanManager cm = plugin.getClanManager();

        if (args.length == 1) {
            List<String> subs = List.of("solicitacoes", "aceitar", "recusar", "remove", "list", "chat");
            List<String> result = new ArrayList<>(subs.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).collect(Collectors.toList()));
            // Adiciona tags de clans para /ally <tag>
            cm.getAllClans().stream()
                    .map(Clan::getTag).filter(t -> t.toLowerCase().startsWith(args[0].toLowerCase()))
                    .forEach(result::add);
            return result;
        }
        if (args.length == 2) {
            Clan clan = cm.getClanByPlayer(player.getUniqueId());
            if (clan == null) return List.of();
            String sub = args[0].toLowerCase();

            if (sub.equals("remove") || sub.equals("remover")) {
                return cm.getAllies(clan.getId()).stream()
                        .map(Clan::getTag).filter(t -> t.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }
            if (sub.equals("aceitar") || sub.equals("aceita") || sub.equals("accept")
                    || sub.equals("recusar") || sub.equals("recusa") || sub.equals("negar") || sub.equals("deny")) {
                return cm.getIncomingAllyRequests(clan.getId()).stream()
                        .map(Clan::getTag).filter(t -> t.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }
        }
        return List.of();
    }

    private void showHelp(Player player) {
        player.sendMessage(mm.deserialize("<#fcc850><bold>Comandos de Aliança:"));
        player.sendMessage(mm.deserialize("  <white>/ally <tag>              <#848c94>Enviar pedido de aliança"));
        player.sendMessage(mm.deserialize("  <white>/ally solicitacoes       <#848c94>Ver pedidos recebidos"));
        player.sendMessage(mm.deserialize("  <white>/ally aceitar <tag>      <#848c94>Aceitar um pedido"));
        player.sendMessage(mm.deserialize("  <white>/ally recusar <tag>      <#848c94>Recusar um pedido"));
        player.sendMessage(mm.deserialize("  <white>/ally remove <tag>       <#848c94>Desfazer uma aliança"));
        player.sendMessage(mm.deserialize("  <white>/ally list               <#848c94>Ver aliados"));
        player.sendMessage(mm.deserialize("  <white>/ally chat <msg>         <#848c94>Chat de aliança"));
        player.sendMessage(mm.deserialize("  <white>/a <msg>                 <#848c94>Atalho para chat"));
    }
}
