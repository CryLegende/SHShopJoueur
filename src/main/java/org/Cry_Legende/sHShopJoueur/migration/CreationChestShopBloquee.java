package org.Cry_Legende.sHShopJoueur.migration;

import com.Acrobot.ChestShop.Events.PreShopCreationEvent;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Tant que ChestShop reste installé (le jour de la bascule), plus aucun nouveau shop ChestShop : il ne serait pas repris
 * et sa pancarte ne marcherait plus le lendemain. Le joueur est envoyé vers le Coffre boutique. Chargée avec ChestShop.
 */
public final class CreationChestShopBloquee implements Listener {

    private final SHShopJoueur plugin;

    public CreationChestShopBloquee(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void creation(PreShopCreationEvent evenement) {
        evenement.setCancelled(true);
        if (evenement.getPlayer() != null) {
            this.plugin.messages().envoyer(evenement.getPlayer(), "info.migration.creation-chestshop");
            this.plugin.settings().sonRefus().jouer(evenement.getPlayer());
        }
    }
}
