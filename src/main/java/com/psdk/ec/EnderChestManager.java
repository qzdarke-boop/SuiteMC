package com.psdk.ec;

import com.psdk.PSDK;
import com.psdk.util.ItemSerializer;
import org.bukkit.inventory.ItemStack;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

/**
 * Persistência da Ender Chest customizada (54 slots) — fonte ÚNICA da verdade no banco.
 *
 * <p>Anti-dupe: TODOS os 54 slots ficam no banco. A ender chest vanilla do jogador é
 * mantida SEMPRE vazia (ver {@link EnderChestGUI}), para nunca existir uma segunda
 * cópia dos itens (que era explorável via autosave/troca de servidor/reabertura rápida).
 */
public class EnderChestManager {

    public static final int SLOTS = 54;

    private final PSDK plugin;

    public EnderChestManager(PSDK plugin) { this.plugin = plugin; }

    /** Carrega os 54 slots do jogador a partir do banco. */
    public ItemStack[] load(UUID uuid) {
        ItemStack[] items = new ItemStack[SLOTS];
        try (Connection c = plugin.getDatabaseManager().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT slot, item_data FROM player_ec_extended WHERE player_uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int slot = rs.getInt("slot");
                    if (slot >= 0 && slot < SLOTS)
                        items[slot] = ItemSerializer.fromBase64(rs.getString("item_data"));
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("[EC] Erro ao carregar: " + e.getMessage());
        }
        return items;
    }

    /**
     * Salva os 54 slots de forma ATÔMICA (uma transação): apaga os antigos e insere os
     * novos no mesmo commit. Se algo falhar, faz rollback (nunca deixa estado parcial).
     */
    public void save(UUID uuid, ItemStack[] contents) {
        try (Connection c = plugin.getDatabaseManager().getConnection()) {
            boolean prevAuto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement del = c.prepareStatement(
                        "DELETE FROM player_ec_extended WHERE player_uuid = ?")) {
                    del.setString(1, uuid.toString());
                    del.executeUpdate();
                }
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT OR REPLACE INTO player_ec_extended (player_uuid, slot, item_data) VALUES (?,?,?)")) {
                    int n = Math.min(SLOTS, contents.length);
                    for (int i = 0; i < n; i++) {
                        ItemStack it = contents[i];
                        if (it == null || it.getType().isAir()) continue;
                        String data = ItemSerializer.toBase64(it);
                        if (data == null) continue;
                        ins.setString(1, uuid.toString());
                        ins.setInt(2, i);
                        ins.setString(3, data);
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }
                c.commit();
            } catch (Exception ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(prevAuto);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("[EC] Erro ao salvar: " + e.getMessage());
        }
    }
}
