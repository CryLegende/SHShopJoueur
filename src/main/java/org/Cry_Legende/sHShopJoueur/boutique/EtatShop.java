package org.Cry_Legende.sHShopJoueur.boutique;

/** État d'un côté du shop (vente aux joueurs ou rachat aux joueurs), pour l'étiquette, les menus et la liste. */
public enum EtatShop {
    OUVERT, RUPTURE, PLEIN, SANS_ARGENT, PAUSE, ABSENT;

    /** Côté vente : ABSENT si le shop ne vend pas, RUPTURE s'il manque un lot complet en stock. */
    public static EtatShop vente(Shop shop, int stockObjets) {
        synchronized (shop) {
            if (!shop.vend()) {
                return ABSENT;
            }
            if (shop.enPause()) {
                return PAUSE;
            }
            return stockObjets >= shop.lot() ? OUVERT : RUPTURE;
        }
    }

    /** Côté rachat : PLEIN s'il manque la place d'un lot, SANS_ARGENT si le propriétaire ne peut pas payer un lot. */
    public static EtatShop rachat(Shop shop, int placeObjets, boolean argentSuffisant) {
        synchronized (shop) {
            if (!shop.rachete()) {
                return ABSENT;
            }
            if (shop.enPause()) {
                return PAUSE;
            }
            if (placeObjets < shop.lot()) {
                return PLEIN;
            }
            return argentSuffisant ? OUVERT : SANS_ARGENT;
        }
    }
}
