package com.psdk.util;

import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Protege apenas o inventário superior de menus customizados, mantendo o
 * inventário do jogador (parte inferior) utilizável normalmente.
 */
public final class MenuInventoryGuard {

    private MenuInventoryGuard() {}

    /**
     * Retorna true somente quando o clique pode alterar o inventário superior.
     * Cliques normais no inventário do jogador continuam liberados.
     */
    public static boolean shouldCancelClick(InventoryClickEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        int rawSlot = event.getRawSlot();

        // Qualquer clique diretamente no menu superior fica protegido.
        if (rawSlot >= 0 && rawSlot < topSize) return true;

        // Shift-click embaixo tentaria mandar o item para o menu superior.
        if (rawSlot >= topSize && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            return true;
        }

        // Duplo clique pode coletar itens iguais de ambos os inventários, inclusive do menu.
        if (rawSlot >= topSize && event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && !cursor.getType().isAir()) {
                for (ItemStack item : event.getView().getTopInventory().getContents()) {
                    if (item != null && !item.getType().isAir() && item.isSimilar(cursor)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    /** Cancela apenas arrastos que alcançam algum slot do inventário superior. */
    public static boolean shouldCancelDrag(InventoryDragEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot >= 0 && rawSlot < topSize) return true;
        }
        return false;
    }
}
