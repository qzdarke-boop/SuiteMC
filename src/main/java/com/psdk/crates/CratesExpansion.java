package com.psdk.crates;

import com.psdk.PSDK;
import com.psdk.crates.Crate;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class CratesExpansion extends PlaceholderExpansion {

    private final PSDK plugin;

    public CratesExpansion(PSDK plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "crates"; }
    @Override public @NotNull String getAuthor() { return "PSDK"; }
    @Override public @NotNull String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.equalsIgnoreCase("reais") && player != null) {
            return String.format("%.0f", plugin.getEconomyManager().getReais(player.getUniqueId()));
        }

        if (params.startsWith("saldo_") && player instanceof Player p) {
            String crateId = params.substring(6);
            int saldo = plugin.getCrateManager().getSaldo(p.getUniqueId(), crateId);
            Crate crate = plugin.getCrateManager().getCrate(crateId);
            if (crate != null) {
                return crate.getCor() + saldo;
            }
            return String.valueOf(saldo);
        }

        if (params.startsWith("restantes_")) {
            String crateId = params.substring(10);
            Crate crate = plugin.getCrateManager().getCrate(crateId);
            if (crate == null) return "0";
            int restantes = crate.getLimiteGlobal();
            return restantes < 0 ? "∞" : String.valueOf(Math.max(0, restantes));
        }

        if (params.startsWith("tipo_")) {
            String crateId = params.substring(5);
            Crate crate = plugin.getCrateManager().getCrate(crateId);
            if (crate == null || crate.getTipo() == null) return "?";
            return crate.getTipo().name();
        }

        return null;
    }
}
