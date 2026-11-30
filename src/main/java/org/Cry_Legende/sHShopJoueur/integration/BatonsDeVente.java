package org.Cry_Legende.sHShopJoueur.integration;

import org.bukkit.inventory.ItemStack;

/** Le bâton de vente (SellStick) d'un autre plugin, vu sans charger ce plugin : null quand il n'est pas là. */
public interface BatonsDeVente {

    /** Cet objet est un bâton de vente : un clic droit sur la réserve la vend au lieu de l'ouvrir. */
    boolean estUnBatonDeVente(ItemStack objet);
}
