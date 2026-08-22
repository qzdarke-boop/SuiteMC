package com.psdk.ec;

import com.psdk.PSDK;
import com.psdk.crates.CrateDefaultItems;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class EnderChestGUI implements InventoryHolder {

    /** Quem está com o menu aberto (dono ou staff). */
    private final Player viewer;
    /** Dono da EC persistida no banco. */
    private final UUID ownerId;
    private final String ownerName;
    private final boolean staffView;
    private final Inventory inventory;
    private final PSDK plugin;
    private final org.bukkit.block.Block openedBlock;

    public EnderChestGUI(Player player, PSDK plugin, org.bukkit.block.Block openedBlock) {
        this(player, player.getUniqueId(), player.getName(), plugin, openedBlock, false);
    }

    public EnderChestGUI(Player viewer, UUID ownerId, String ownerName, PSDK plugin,
                         org.bukkit.block.Block openedBlock, boolean staffView) {
        this.viewer = viewer;
        this.ownerId = ownerId;
        this.ownerName = ownerName != null ? ownerName : "?";
        this.staffView = staffView;
        this.plugin = plugin;
        this.openedBlock = openedBlock;
        String title = staffView
                ? "<#9b59b6>EC de <#fcc850>" + this.ownerName
                : "<#9b59b6>Ender Chest";
        this.inventory = Bukkit.createInventory(this, 54, net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                .deserialize(title));
        load();
    }

    private void load() {
        ItemStack[] db = plugin.getEnderChestManager().load(ownerId);
        boolean dbHadItems = false;
        for (int i = 0; i < EnderChestManager.SLOTS; i++) {
            if (db[i] != null) {
                CrateDefaultItems.upgradeEyeLeggings(db[i]);
                inventory.setItem(i, db[i]);
                dbHadItems = true;
            }
        }

        // Dono e staff: puxa a vanilla (27 slots) do ALVO, online ou offline.
        // Sem isso o /ecsee via um baú vazio e tirar/colocar não afetava a pessoa.
        ItemStack[] vanilla = plugin.getEnderChestManager().loadVanilla(ownerId);
        boolean vanillaHad = hasItems(vanilla);
        if (vanillaHad) {
            if (!dbHadItems) {
                for (ItemStack it : vanilla) {
                    if (it == null || it.getType().isAir()) continue;
                    CrateDefaultItems.upgradeEyeLeggings(it);
                    int free = inventory.firstEmpty();
                    if (free >= 0 && free < EnderChestManager.SLOTS) {
                        inventory.setItem(free, it.clone());
                    }
                }
            } else {
                plugin.getLogger().warning("[EC] EC vanilla de " + ownerName
                        + " continha itens com o banco já populado — cópia descartada (anti-dupe).");
            }
            plugin.getEnderChestManager().clearVanilla(ownerId);
            if (!dbHadItems) save();
        }
    }

    /** Persiste os 54 slots no banco do DONO e mantém a vanilla vazia. */
    public void save() {
        ItemStack[] contents = new ItemStack[EnderChestManager.SLOTS];
        for (int i = 0; i < EnderChestManager.SLOTS; i++) {
            ItemStack it = inventory.getItem(i);
            contents[i] = (it != null && !it.getType().isAir()) ? it.clone() : null;
        }
        boolean ok = plugin.getEnderChestManager().save(ownerId, contents);
        if (openedBlock != null && openedBlock.getState() instanceof org.bukkit.block.EnderChest enderChestState) {
            enderChestState.close();
        }
        // Online: esvazia a vanilla ao vivo. Offline já foi limpa no load() — não reescreve
        // o playerdata a cada clique.
        plugin.getEnderChestManager().clearVanillaIfOnline(ownerId);

        if (ok) {
            Player owner = Bukkit.getPlayer(ownerId);
            if (owner != null && owner.isOnline()) {
                try { owner.saveData(); } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean hasItems(ItemStack[] items) {
        if (items == null) return false;
        for (ItemStack it : items) {
            if (it != null && !it.getType().isAir()) return true;
        }
        return false;
    }

    /** Quem está com o GUI aberto. */
    public Player getViewer() { return viewer; }

    /** @deprecated use {@link #getViewer()} — mantido para compat. */
    public Player getPlayer() { return viewer; }

    public UUID getOwnerId() { return ownerId; }

    public String getOwnerName() { return ownerName; }

    public boolean isStaffView() { return staffView; }

    @Override public Inventory getInventory() { return inventory; }
}
