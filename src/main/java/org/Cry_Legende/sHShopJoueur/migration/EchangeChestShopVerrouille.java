package org.Cry_Legende.sHShopJoueur.migration;

import com.Acrobot.ChestShop.Events.PreTransactionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Une pancarte ChestShop revenue avec le monde (arrêt brutal pendant la reprise) n'échange plus tant que son coffre est
 * verrouillé : la reprise au démarrage décide d'abord de ce qu'il devient. Chargée avec ChestShop.
 */
public final class EchangeChestShopVerrouille implements Listener {

    private final Verrous verrous;

    public EchangeChestShopVerrouille(Verrous verrous) {
        this.verrous = verrous;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void echange(PreTransactionEvent evenement) {
        boolean verrouille = this.verrous.contient(evenement.getSign().getBlock())
                || evenement.getOwnerInventory() != null && this.verrous.contient(evenement.getOwnerInventory().getHolder(false));
        if (verrouille) {
            evenement.setCancelled(PreTransactionEvent.TransactionOutcome.OTHER);
            if (evenement.getClient() != null) {
                this.verrous.refuser(evenement.getClient());
            }
        }
    }
}
