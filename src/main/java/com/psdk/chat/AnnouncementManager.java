package com.psdk.chat;

import com.psdk.PSDK;
import com.psdk.social.SuiteStore;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Mensagens automáticas do Skill Pit. A cada {@link #INTERVAL_TICKS} envia UMA
 * mensagem da rotação, com espaço em branco em volta e som de notificação.
 * Anúncios da loja entram mais vezes na rotação do que os demais.
 */
public class AnnouncementManager extends BukkitRunnable {

    public static final boolean ENABLED = true;
    /** Uma mensagem automática a cada 1 minuto. */
    public static final long INTERVAL_TICKS = 60 * 20L;

    private static final Sound SOUND = Sound.BLOCK_NOTE_BLOCK_PLING;
    private static final float SOUND_VOL = 0.85f;
    private static final float SOUND_PITCH = 1.35f;

    private final MiniMessage mm = MiniMessage.miniMessage();
    private final List<Supplier<List<String>>> rotation = new ArrayList<>();
    private int index = 0;

    public AnnouncementManager(PSDK plugin) {
        // Loja (VIP + tokens) aparece mais vezes que o resto.
        rotation.add(this::storeVipLines);
        rotation.add(this::afkLines);
        rotation.add(this::storeTokenLines);
        rotation.add(this::kitsLines);
        rotation.add(this::storeVipLines);
        rotation.add(this::anvilLines);
        rotation.add(this::shopLines);
        rotation.add(this::storeTokenLines);
        rotation.add(this::chestLines);
        rotation.add(this::reportLines);
        rotation.add(this::storeVipLines);
        rotation.add(this::bountyLines);
        rotation.add(this::miningLines);
        rotation.add(this::colinaLines);
        rotation.add(this::storeTokenLines);
    }

    @Override
    public void run() {
        if (!ENABLED || rotation.isEmpty()) return;
        if (Bukkit.getOnlinePlayers().isEmpty()) return;

        for (int tries = 0; tries < rotation.size(); tries++) {
            Supplier<List<String>> ann = rotation.get(index);
            index = (index + 1) % rotation.size();
            List<String> lines = ann.get();
            if (lines != null && !lines.isEmpty()) {
                broadcast(lines);
                return;
            }
        }
    }

    private void broadcast(List<String> lines) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (String line : lines) {
                player.sendMessage(mm.deserialize(line));
            }
            player.playSound(player.getLocation(), SOUND, SOUND_VOL, SOUND_PITCH);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.55f, 1.15f);
        }
    }

    /** Uma linha vazia em cima e uma embaixo — destaca o bloco no chat. */
    private static List<String> spaced(String title, String body) {
        return List.of("", "   " + title, body, "");
    }

    private static String storeLink() {
        return "<#F5F528><hover:show_text:'<white>Clique para abrir a <#F5F528><bold>loja</bold>!'>"
                + "<click:open_url:'https://" + SuiteStore.STORE_URL + "'>" + SuiteStore.STORE_URL + "</click></hover>";
    }

    private static String couponLine() {
        String coupon = SuiteStore.getCurrentDailyCoupon();
        if (coupon == null) coupon = "SUITE";
        return "<#cbd1d7>Acesse " + storeLink() + " <#cbd1d7>e use o cupom <#F5F528><bold>" + coupon + "</bold> "
                + "<#cbd1d7>para <#10fc46>" + SuiteStore.DISCOUNT_PERCENT + "% de desconto<#cbd1d7>!";
    }

    private List<String> storeVipLines() {
        return spaced(
                "<#e22c27><bold>Seja VIP no Skill Pit!",
                couponLine());
    }

    private List<String> storeTokenLines() {
        return spaced(
                "<#e22c27><bold>Compre Tokens no Skill Pit!",
                couponLine());
    }

    private List<String> afkLines() {
        return spaced(
                "<#e22c27><bold>Farm AFK de Coins!",
                "<#cbd1d7>Use <#fcc850>/afk <#cbd1d7>para ficar AFK e ganhar <#fcc850>coins <#cbd1d7>enquanto estiver ausente!");
    }

    private List<String> anvilLines() {
        return spaced(
                "<#e22c27><bold>Bigorna exclusiva para VIPs!",
                "<#cbd1d7>O <#fcc850>/bigorna <#cbd1d7>é só para <#fcc850>VIPs<#cbd1d7>. Compre no site e " + couponLine().replace("Acesse ", "acesse "));
    }

    private List<String> shopLines() {
        return spaced(
                "<#e22c27><bold>Elimine e Gaste no Shop!",
                "<#cbd1d7>Elimine jogadores e ganhe <#fcc850>coins <#cbd1d7>para usar no <#fcc850>/shop<#cbd1d7>!");
    }

    private List<String> chestLines() {
        return spaced(
                "<#e22c27><bold>Baús caindo no Mapa!",
                "<#cbd1d7>Baús caem no mapa a cada <#fcc850>5 minutos<#cbd1d7>. Pegue antes dos outros!");
    }

    private List<String> reportLines() {
        return spaced(
                "<#e22c27><bold>Regras do Skill Pit!",
                "<#cbd1d7>Use <#6817ff>/report <#cbd1d7>para denunciar quem estiver infringindo as regras.");
    }

    private List<String> kitsLines() {
        return spaced(
                "<#e22c27><bold>Kits Gratuitos!",
                "<#cbd1d7>Não esqueça de usar <#fcc850>/kits <#cbd1d7>e resgatar seus kits gratuitos de tempos em tempos!");
    }

    private List<String> bountyLines() {
        return spaced(
                "<#e22c27><bold>Caçada por Recompensas!",
                "<#cbd1d7>Use <#fcc850>/bounty <#cbd1d7>para colocar recompensas e caçar os jogadores mais procurados por <#fcc850>coins<#cbd1d7>!");
    }

    private List<String> miningLines() {
        return spaced(
                "<#e22c27><bold>Minere por Coins!",
                "<#cbd1d7>Explore a arena e minere minérios para conquistar <#fcc850>coins <#cbd1d7>— quanto mais raro, mais vale!");
    }

    private List<String> colinaLines() {
        return spaced(
                "<#e22c27><bold>Domine a Colina!",
                "<#cbd1d7>Fique <#10fc46>sozinho <#cbd1d7>na colina para ganhar <#fcc850>coins <#cbd1d7>enquanto mantiver o controle!");
    }
}
