package com.psdk.crates;

import com.psdk.PSDK;
import com.psdk.crates.Crate;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class KeyActivateListener implements Listener {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final PSDK plugin;

    public KeyActivateListener(PSDK plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack itemNaMao = player.getInventory().getItemInMainHand();
        if (itemNaMao.getType().isAir()) return;

        String crateName = plugin.getKeyManager().getCrateNameFromKey(itemNaMao);
        if (crateName == null) return;

        Crate crate = plugin.getCrateManager().getCrate(crateName);
        if (crate == null) return;
        if (!plugin.getKeyManager().isValidKey(itemNaMao, crate)) return;

        event.setCancelled(true);

        boolean isSneaking = player.isSneaking();
        int amountToActivate = isSneaking ? itemNaMao.getAmount() : 1;

        if (isSneaking || itemNaMao.getAmount() == 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            itemNaMao.setAmount(itemNaMao.getAmount() - 1);
        }

        plugin.getCrateManager().addSaldo(player.getUniqueId(), crateName, amountToActivate);
        int novoSaldo = plugin.getCrateManager().getSaldo(player.getUniqueId(), crateName);

        player.getWorld().spawnParticle(Particle.ENCHANT,
                player.getLocation().add(0, 1.2, 0), 20, 0.3, 0.3, 0.3, 0.5);

        player.sendActionBar(mm.deserialize(
                "<#10fc46>+" + amountToActivate + " chave(s) ativada(s)! " +
                "<#a4a4a4>Saldo: <#fcc850>" + novoSaldo +
                " <#a4a4a4>para <#efa600>" + crateName + "<#a4a4a4>."));
    }
}
