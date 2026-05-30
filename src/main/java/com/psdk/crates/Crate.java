package com.psdk.crates;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class Crate {

    public enum Tipo { NORMAL, EXCLUSIVA }
    public enum Visual { BAU, ENDERCHEST, CUSTOM }

    private final String nome;
    private Tipo tipo;
    private Visual visual;
    private ItemStack customHologramItem;
    private String cor = "<#fcc850>";
    private String tituloMenu;
    private int limiteGlobal;
    private Location local;
    private CrateKey itemChave;
    private List<ItemStack> itens;
    private String blockDisplayUUID;
    private String interactionUUID;

    public Crate(String nome) {
        this.nome = nome;
        this.itens = new ArrayList<>();
        this.limiteGlobal = -1;
    }

    public String getNome() { return nome; }

    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }

    public Visual getVisual() { return visual; }
    public void setVisual(Visual visual) { this.visual = visual; }

    public ItemStack getCustomHologramItem() { return customHologramItem; }
    public void setCustomHologramItem(ItemStack item) { this.customHologramItem = item; }

    public String getCor() { return cor; }
    public void setCor(String cor) { this.cor = cor != null ? cor : "<#fcc850>"; }

    public String getTituloMenu() { return tituloMenu; }
    public void setTituloMenu(String tituloMenu) { this.tituloMenu = tituloMenu; }

    public int getLimiteGlobal() { return limiteGlobal; }
    public void setLimiteGlobal(int limiteGlobal) { this.limiteGlobal = limiteGlobal; }

    public boolean isEsgotada() {
        return tipo == Tipo.EXCLUSIVA && limiteGlobal == 0;
    }

    public Location getLocal() { return local; }
    public void setLocal(Location local) { this.local = local; }

    public CrateKey getItemChave() { return itemChave; }
    public void setItemChave(CrateKey itemChave) { this.itemChave = itemChave; }

    public List<ItemStack> getItens() { return itens; }
    public void setItens(List<ItemStack> itens) { this.itens = itens; }
    public void addItem(ItemStack item) { this.itens.add(item); }

    public String getBlockDisplayUUID() { return blockDisplayUUID; }
    public void setBlockDisplayUUID(String uuid) { this.blockDisplayUUID = uuid; }

    public String getInteractionUUID() { return interactionUUID; }
    public void setInteractionUUID(String uuid) { this.interactionUUID = uuid; }
}
