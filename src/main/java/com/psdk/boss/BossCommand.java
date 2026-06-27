package com.psdk.boss;

import com.psdk.PSDK;
import com.psdk.thepit.CombatManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * {@code /boss} — teleporta para a arena do boss, no MESMO estilo do /spawn
 * (contagem de 3s, mesmos sons, cancela se mover ou entrar em combate).
 */
public class BossCommand implements CommandExecutor {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public BossCommand(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(mm.deserialize("<#FF0000>Esse comando é apenas para jogadores."));
            return true;
        }
        if (plugin.getBossManager().getArena() == null) {
            player.sendMessage(mm.deserialize("<#FF0000>A arena do boss ainda não foi definida."));
            return true;
        }
        CombatManager cm = plugin.getCombatManager();
        if (cm.isInCombat(player)) {
            player.sendMessage(mm.deserialize("<#FF0000>Você está em combate! Aguarde sair do combate."));
            return true;
        }
        // Informa (sem bloquear) se não há boss vivo no momento — o jogador ainda pode ir esperar.
        if (!plugin.getBossManager().isActive()) {
            player.sendMessage(mm.deserialize("<#fcc850>Não há nenhum boss vivo agora. <#a4a4a4>Você será levado até a arena para aguardar o próximo."));
        }
        startTeleport(player, cm);
        return true;
    }

    private void startTeleport(Player player, CombatManager cm) {
        final Location startPos = player.getLocation().clone();
        player.sendActionBar(mm.deserialize("<#fcc850>Teleportando em <#dea114><bold>3</bold>s"));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);

        new BukkitRunnable() {
            int seconds = 2;
            @Override
            public void run() {
                if (!player.isOnline()) { cancel(); return; }
                if (player.getLocation().distance(startPos) > 0.5) {
                    player.sendActionBar(mm.deserialize("<#e22c27>Cancelado! Você se moveu!"));
                    cancel(); return;
                }
                if (cm.isInCombat(player)) {
                    player.sendActionBar(mm.deserialize("<#e22c27>Cancelado! Você entrou em combate!"));
                    cancel(); return;
                }
                if (seconds <= 0) {
                    Location arena = plugin.getBossManager().getArena();
                    if (arena == null) {
                        player.sendActionBar(mm.deserialize("<#FF0000>A arena do boss não está mais definida."));
                        cancel(); return;
                    }
                    player.teleport(arena);
                    player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                    player.sendActionBar(mm.deserialize("<#10fc46>Você foi levado para a arena do boss!"));
                    cancel(); return;
                }
                player.sendActionBar(mm.deserialize("<#fcc850>Teleportando em <#dea114><bold>" + seconds + "</bold>s"));
                player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0f, 1.0f);
                seconds--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }
}
