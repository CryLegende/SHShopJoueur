package org.Cry_Legende.sHShopJoueur.boutique;

import org.Cry_Legende.sHShopJoueur.prix.Lots;

/**
 * État d'un côté du shop (vente aux joueurs ou rachat aux joueurs), pour l'étiquette, les menus et la liste. Avec les
 * ventes partielles, un côté reste ouvert tant qu'une partie de lot peut passer.
 */
public enum EtatShop {
    OUVERT, RUPTURE, PLEIN, SANS_ARGENT, PAUSE, ABSENT,
    /** Côté rachat : la limite fixée par le propriétaire est atteinte. */
    LIMITE;

    /** Côté vente : ABSENT si le shop ne vend pas, RUPTURE s'il ne reste pas de quoi vendre (un lot sans partiel). */
    public static EtatShop vente(Shop shop, int stockObjets, boolean partiel) {
        synchronized (shop) {
            if (!shop.vend()) {
                return ABSENT;
            }
            if (shop.enPause()) {
                return PAUSE;
            }
            return stockObjets >= (partiel ? 1 : shop.lot()) ? OUVERT : RUPTURE;
        }
    }

    /**
     * Côté rachat : PLEIN s'il manque la place du plus petit échange possible, SANS_ARGENT si le propriétaire ne peut
     * pas le payer.
     */
    public static EtatShop rachat(Shop shop, int placeObjets, long argentProprietaire, boolean partiel) {
        synchronized (shop) {
            if (!shop.rachete()) {
                return ABSENT;
            }
            if (shop.enPause()) {
                return PAUSE;
            }
            int minimum = partiel ? Lots.minimumPaye(shop.prixRachat(), shop.lot()) : shop.lot();
            if (shop.limiteRachat() >= 0 && shop.limiteRachat() < minimum) {
                return LIMITE;
            }
            if (placeObjets < minimum) {
                return PLEIN;
            }
            return argentProprietaire >= Lots.prixRachat(shop.prixRachat(), shop.lot(), minimum) ? OUVERT : SANS_ARGENT;
        }
    }
}
