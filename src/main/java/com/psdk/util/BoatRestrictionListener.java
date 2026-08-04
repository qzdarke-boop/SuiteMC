package com.psdk.util;

import com.psdk.cage.CageListener;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Remoção GLOBAL de barcos (todas as madeiras, balsa de bambu e versões com baú):
 *
 * <ul>
 *   <li><b>Craft</b>: as receitas são removidas no onEnable ({@link #removeBoatRecipes})
 *       e, por segurança, o resultado é esvaziado/cancelado em
 *       {@link PrepareItemCraftEvent}/{@link CraftItemEvent} caso alguma receita escape
 *       (ex.: re-registro por outro plugin);</li>
 *   <li><b>Uso</b>: entrar/sentar em QUALQUER barco é bloqueado em todo o servidor
 *       ({@link VehicleEnterEvent}), com aviso PT-BR e anti-spam.</li>
 * </ul>
 *
 * <p>A COLOCAÇÃO de barcos continua permitida fora da Jaula (só o uso é bloqueado); o
 * bloqueio de colocação dentro da Jaula segue no {@link CageListener}. Reutiliza o helper
 * central {@link CageListener#isBoatItem(org.bukkit.Material)} para não duplicar a lógica.
 */
public class BoatRestrictionListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String BOAT_MSG = "<#e22c27>Barcos estão desativados neste servidor!";
    private static final long MSG_COOLDOWN_MS = 1500L;

    private final Map<UUID, Long> enterMsgCooldown = new HashMap<>();

    /**
     * Remove TODAS as receitas cujo resultado é um barco. Chamado no onEnable (após o
     * servidor já ter registrado as receitas vanilla). Idempotente.
     *
     * @return quantidade de receitas removidas (para log).
     */
    public static int removeBoatRecipes() {
        int removed = 0;
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe recipe = it.next();
            ItemStack result = (recipe == null) ? null : recipe.getResult();
            if (result != null && CageListener.isBoatItem(result.getType())) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    // Esvazia o resultado do craft de barco na bancada (o item nem aparece pronto).
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result != null && CageListener.isBoatItem(result.getType())) {
            event.getInventory().setResult(null);
        }
    }

    // Rede de segurança: cancela a retirada do barco caso alguma receita escape.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack result = (event.getRecipe() == null) ? null : event.getRecipe().getResult();
        if (result != null && CageListener.isBoatItem(result.getType())) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player p) {
                p.sendActionBar(MM.deserialize(BOAT_MSG));
            }
        }
    }

    // Sentar/entrar em qualquer barco está bloqueado em TODO o servidor (inclui chest boat
    // e balsa de bambu — ChestBoat estende Boat). Colocar o barco continua permitido.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoatEnter(VehicleEnterEvent event) {
        if (!(event.getVehicle() instanceof Boat)) return;
        if (!(event.getEntered() instanceof Player p)) return;

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long last = enterMsgCooldown.get(p.getUniqueId());
        if (last == null || now - last > MSG_COOLDOWN_MS) {
            enterMsgCooldown.put(p.getUniqueId(), now);
            p.sendActionBar(MM.deserialize(BOAT_MSG));
        }
    }
}
