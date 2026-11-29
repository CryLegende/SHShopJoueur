package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Fait suivre les clics vers les menus du plugin ; aucun objet ne bouge jamais dans un menu. */
public final class Menus implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(InventoryClickEvent evenement) {
        if (!(evenement.getView().getTopInventory().getHolder(false) instanceof Menu menu)) {
            return;
        }
        evenement.setCancelled(true);
        if (evenement.getClickedInventory() == null) {
            return;
        }
        if (evenement.getClickedInventory() == evenement.getView().getTopInventory()) {
            menu.clicEnHaut(evenement);
        } else {
            menu.clicEnBas(evenement);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void glisser(InventoryDragEvent evenement) {
        if (evenement.getView().getTopInventory().getHolder(false) instanceof Menu) {
            evenement.setCancelled(true);
        }
    }
}
