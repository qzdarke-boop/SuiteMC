package com.psdk.cage;

import com.psdk.PSDK;
import com.psdk.pitems.AbilityCooldownManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lógica de eventos da Jaula:
 * <ul>
 *   <li>Ativação por clique direito no chão (mão principal, clique único);</li>
 *   <li>Proteção total da estrutura (quebra, explosão, pistão, líquido, física,
 *       fogo, entidades, world events);</li>
 *   <li>Contador compartilhado de tentativas de quebra pelos presos;</li>
 *   <li>Interceptação de teleporte/movimento que atravesse a fronteira;</li>
 *   <li>Limpeza automática quando a Jaula fica sem presos.</li>
 * </ul>
 * Todas as regras de fronteira/estado ficam centralizadas no {@link CageManager}.
 */
public class CageListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();
    private static final long ACTIVATE_DEBOUNCE_MS = 300L;
    private static final long TP_MSG_COOLDOWN_MS = 1200L;

    private final PSDK plugin;
    private final Map<UUID, Long> activateDebounce = new HashMap<>();
    private final Map<UUID, Long> tpMsgCooldown = new HashMap<>();
    private final Map<UUID, Long> boatMsgCooldown = new HashMap<>();

    public CageListener(PSDK plugin) {
        this.plugin = plugin;
    }

    private CageManager mgr() {
        return plugin.getCageManager();
    }

    // ─────────────────────────────── Ativação ─────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onActivate(PlayerInteractEvent event) {
        // Só mão principal → evita o segundo evento da mão secundária.
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!CageItem.isCageItem(plugin, hand)) return;

        // Nunca colocar como bloco comum / não interagir com o bloco clicado.
        event.setCancelled(true);

        // Item temporário expirado: não cria a Jaula (o PSDKItemExpireTask remove em seguida).
        if (com.psdk.pitems.PSDKItems.isExpired(hand)) return;

        Block clicked = event.getClickedBlock();
        if (clicked == null) return;

        // Anti clique-duplicado do mesmo uso.
        long now = System.currentTimeMillis();
        Long last = activateDebounce.get(player.getUniqueId());
        if (last != null && now - last < ACTIVATE_DEBOUNCE_MS) return;
        activateDebounce.put(player.getUniqueId(), now);

        // Cooldown de 5 min (padrão visual do escudo). Enquanto recarrega, não faz nada
        // (a recarga já aparece no item) — não consome nem tenta criar.
        AbilityCooldownManager cd = plugin.getAbilityCooldownManager();
        if (!cd.isReady(player, AbilityCooldownManager.Ability.JAULA)) return;

        String error = mgr().tryCreateCage(player, clicked);
        if (error != null) {
            // Tentativa inválida: não consome o item nem inicia o cooldown.
            player.sendActionBar(mm.deserialize(error));
            return;
        }

        // Sucesso: consome exatamente uma unidade (criativo não consome) e inicia o cooldown.
        if (player.getGameMode() != GameMode.CREATIVE) {
            hand.setAmount(hand.getAmount() - 1);
        }
        cd.start(player, AbilityCooldownManager.Ability.JAULA);
    }

    // ─────────────────────── Bloqueio de barcos na Jaula ──────────────────────
    // Impede o uso de QUALQUER barco (todas as variantes de madeira, chest boat e
    // balsa de bambu) enquanto o jogador estiver dentro da Jaula — fecha o exploit de
    // colocar/entrar em barco para escapar ou subir na estrutura.

    /**
     * True se o material é um item de barco (…_BOAT, …_CHEST_BOAT, …_RAFT, …_CHEST_RAFT).
     * Helper CENTRAL reaproveitado pelo bloqueio global de barcos
     * ({@link com.psdk.util.BoatRestrictionListener}) para não duplicar a lógica.
     */
    public static boolean isBoatItem(Material m) {
        if (m == null) return false;
        String n = m.name();
        return n.endsWith("_BOAT") || n.endsWith("_RAFT");
    }

    // Colocar barco: cancela o clique com item de barco na mão enquanto estiver preso.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoatPlace(PlayerInteractEvent event) {
        Action a = event.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.RIGHT_CLICK_AIR) return;
        ItemStack item = event.getItem();
        if (item == null || !isBoatItem(item.getType())) return;

        Player p = event.getPlayer();
        if (mgr().getCageAt(p.getLocation()) == null) return; // fora da Jaula: normal

        event.setCancelled(true);
        p.updateInventory(); // anti-desync do item na mão
        warnBoat(p);
    }

    // Nota: entrar/sentar em barco é bloqueado GLOBALMENTE (todo o servidor) em
    // com.psdk.util.BoatRestrictionListener. Aqui mantemos apenas o bloqueio de
    // COLOCAÇÃO dentro da Jaula (acima), pois fora dela colocar barco é permitido.

    private void warnBoat(Player p) {
        long now = System.currentTimeMillis();
        Long last = boatMsgCooldown.get(p.getUniqueId());
        if (last == null || now - last > TP_MSG_COOLDOWN_MS) {
            boatMsgCooldown.put(p.getUniqueId(), now);
            p.sendActionBar(mm.deserialize("<#e22c27>Você não pode usar barcos dentro da Jaula!"));
        }
    }

    // ───────────────────────── Tentativas de quebra ───────────────────────────

    // Uma tentativa só conta quando o jogador CONCLUI a quebra do vidro (BlockBreakEvent),
    // não ao dar um tapa/iniciar a mineração (BlockDamageEvent). O evento é cancelado para
    // o vidro permanecer intacto (inquebrável, sem drop). Prioridade LOWEST + ignoreCancelled
    // = false para rodar antes das proteções de região/arena e ainda assim registrar a
    // tentativa legítima. Só conta quem está fisicamente dentro (validado no CageManager).
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockBreakEvent event) {
        Cage cage = mgr().getCageByBlock(event.getBlock());
        if (cage == null) return;

        // Vidro individualmente inquebrável: nunca some, nunca dropa, nunca vira ar.
        event.setCancelled(true);
        event.setDropItems(false);

        Player p = event.getPlayer();
        GameMode gm = p.getGameMode();
        if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) return; // não conta

        mgr().tryRegisterAttempt(cage, p);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> mgr().getCageByBlock(b) != null);
    }

    // ─────────────── Explosão contida pela estrutura da Jaula ──────────────────
    // A casca de vidro vermelho é um limite físico completo: uma explosão de um lado
    // NÃO pode atingir quem está do outro lado. Como os vidros são blocos temporários
    // do plugin, não confiamos só no ray tracing/lista de blocos sólidos da explosão
    // (que vaza dano/knockback pelas quinas) — consultamos o gerenciador real de Jaulas.
    //
    // Roda em LOW, ANTES das rotas de dano da TNT (multiplicador da arena em HIGH e
    // dano real da TNT da loja em HIGHEST, ambos ignoreCancelled=true). Quando a Jaula
    // separa explosão e jogador, cancela o evento e, com isso, de uma só vez:
    //   • zera o dano;                    • não desgasta armadura;
    //   • não desgasta/quebra o Escudo    • não aciona Combat Log;
    //     (a Jaula bloqueia ANTES de o    • (combinado com a neutralização de
    //      Escudo ser sequer avaliado);      velocidade abaixo) zera o knockback.
    // Fogo não se aplica: essas TNTs não são incendiárias, e a estrutura já não é
    // danificada (ver onEntityExplode). Quando explosão e jogador estão na MESMA Jaula
    // (ou ambos fora dela), este handler NÃO interfere: a lógica normal do Escudo,
    // idêntica à de fora da Jaula, é preservada integralmente.
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCagedExplosionDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) return;
        if (!(event.getEntity() instanceof Player player)) return;

        Location source = event.getDamager().getLocation();
        if (!mgr().isSeparatedByActiveCage(source, player)) return;

        // Explosão contida pela Jaula: bloqueio TOTAL (dano/armadura/Escudo/Combat Log).
        event.setCancelled(true);
        // O knockback da explosão é aplicado pelo servidor logo após este evento, à parte
        // do dano; neutraliza para que uma explosão bloqueada nunca arremesse o jogador.
        neutralizeExplosionKnockback(player);
    }

    /**
     * Neutraliza o empurrão da explosão que o servidor aplica logo depois do evento de
     * dano (o knockback vanilla é somado à velocidade independentemente do dano ter sido
     * cancelado). Restaura, no tick seguinte, a velocidade que o jogador tinha ANTES do
     * empurrão — garantindo que "dano zero" implique também "knockback zero".
     */
    private void neutralizeExplosionKnockback(Player player) {
        final Vector before = player.getVelocity();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.setVelocity(before);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> mgr().getCageByBlock(b) != null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block b : event.getBlocks()) {
            if (mgr().getCageByBlock(b) != null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block b : event.getBlocks()) {
            if (mgr().getCageByBlock(b) != null) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        if (mgr().getCageByBlock(event.getToBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent event) {
        if (mgr().getCageByBlock(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (mgr().getCageByBlock(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        if (mgr().getCageByBlock(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        if (mgr().getCageByBlock(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    // Endermen / outras entidades mexendo em blocos.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (mgr().getCageByBlock(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    // ───────────────────── Fronteira: teleporte e movimento ────────────────────

    /**
     * Preso na Jaula: não lança pérola. LOWEST + {@code setShouldConsume(false)}
     * para não gastar o item nem iniciar o cooldown de 6s. Quando a Jaula cai
     * (5 quebras ou 3 min), {@link CageManager#isPlayerInsideActiveCage} fica
     * falso na hora e a pérola volta a funcionar.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPearlThrowWhileCaged(PlayerLaunchProjectileEvent event) {
        if (!(event.getProjectile() instanceof org.bukkit.entity.EnderPearl)) return;
        Player player = event.getPlayer();
        if (!mgr().isPlayerInsideActiveCage(player)) return;
        event.setShouldConsume(false);
        event.setCancelled(true);
        warnCagedPearl(player);
    }

    /**
     * Rede de segurança se o lançamento passar do evento Paper. Não reembolsa
     * aqui para não duplicar com {@link #onPearlThrowWhileCaged}.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPearlLaunchWhileCaged(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.EnderPearl pearl)) return;
        if (!(pearl.getShooter() instanceof Player player)) return;
        if (!mgr().isPlayerInsideActiveCage(player)) return;
        event.setCancelled(true);
        pearl.remove();
        warnCagedPearl(player);
    }

    /** Arremesso válido (não preso): marca a pérola consumida para reembolso se anular depois. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPearlLaunched(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.EnderPearl)) return;
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        if (mgr().isPlayerInsideActiveCage(player)) return;
        mgr().notePearlLaunched(player);
    }

    /**
     * Pérola no chão: preso → cancela, devolve (foi lançada antes de prender).
     * De fora no vidro da Jaula → cancela, devolve e avisa.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPearlHitCage(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.EnderPearl pearl)) return;
        if (!(pearl.getShooter() instanceof Player player)) return;

        if (mgr().isPlayerInsideActiveCage(player)) {
            event.setCancelled(true);
            pearl.remove();
            mgr().refundOneLaunchedPearl(player);
            warnCagedPearl(player);
            return;
        }

        Block hit = event.getHitBlock();
        if (hit == null) return;
        Cage cage = mgr().getCageByBlock(hit);
        if (cage == null || !cage.isActive()) return;

        event.setCancelled(true);
        pearl.remove();
        if (!mgr().refundOneLaunchedPearl(player)) {
            refundPearlOnce(player);
        }
        warnOutsidePearl(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;

        Player p = event.getPlayer();
        boolean pearl = event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL;

        // Preso: pérola nunca teleporta. Se foi lançada ANTES de prender, devolve.
        if (pearl && mgr().isPlayerInsideActiveCage(p)) {
            event.setCancelled(true);
            mgr().cancelInFlightPearls(p);
            // Se a entidade já tinha sumido, ainda devolve o arremesso pendente.
            mgr().refundOneLaunchedPearl(p);
            warnCagedPearl(p);
            return;
        }

        if (!mgr().wouldCrossCageBoundary(from, to)) return;

        event.setCancelled(true);
        if (pearl && !mgr().refundOneLaunchedPearl(p)) refundPearlOnce(p);
        long now = System.currentTimeMillis();
        Long last = tpMsgCooldown.get(p.getUniqueId());
        if (last == null || now - last > TP_MSG_COOLDOWN_MS) {
            tpMsgCooldown.put(p.getUniqueId(), now);
            p.sendActionBar(mm.deserialize(pearl
                    ? "<#e22c27>Você não pode usar Ender Pearl contra a Jaula por fora!"
                    : "<#e22c27>Você não pode atravessar a Jaula!"));
        }
    }

    private void warnCagedPearl(Player player) {
        long now = System.currentTimeMillis();
        Long last = tpMsgCooldown.get(player.getUniqueId());
        if (last != null && now - last <= TP_MSG_COOLDOWN_MS) return;
        tpMsgCooldown.put(player.getUniqueId(), now);
        player.sendActionBar(mm.deserialize(
                "<#e22c27>Você não pode usar Ender Pearl dentro da Jaula!"));
    }

    private final java.util.Set<UUID> pearlRefunded = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private void refundPearlOnce(Player player) {
        if (!pearlRefunded.add(player.getUniqueId())) return;
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> pearlRefunded.remove(player.getUniqueId()), 2L);
        java.util.Map<Integer, ItemStack> overflow =
                player.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, 1));
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    private void warnOutsidePearl(Player player) {
        long now = System.currentTimeMillis();
        Long last = tpMsgCooldown.get(player.getUniqueId());
        if (last != null && now - last <= TP_MSG_COOLDOWN_MS) return;
        tpMsgCooldown.put(player.getUniqueId(), now);
        player.sendActionBar(mm.deserialize(
                "<#e22c27>Você não pode usar Ender Pearl contra a Jaula por fora!"));
    }

    // Rede de segurança contra glitches: só processa jogadores rastreados como presos.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        if (to == null) return;
        Player p = event.getPlayer();
        UUID cageId = mgr().getTrackedCage(p);
        if (cageId == null) return; // caminho rápido para a esmagadora maioria

        Cage cage = mgr().getCage(cageId);
        if (cage == null || !cage.isActive()) {
            mgr().untrack(p);
            return;
        }
        // Se um preso saiu do interior (glitch/knockback), puxa de volta.
        if (!cage.isInsideInterior(to)) {
            event.setTo(event.getFrom());
        }
    }

    // ───────────────────── Saída de jogadores / limpeza ───────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        activateDebounce.remove(id);
        tpMsgCooldown.remove(id);
        boatMsgCooldown.remove(id);
        pearlRefunded.remove(id);
        mgr().handlePlayerRemoved(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        mgr().handlePlayerRemoved(event.getEntity());
    }
}
