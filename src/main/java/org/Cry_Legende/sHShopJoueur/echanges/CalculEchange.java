package org.Cry_Legende.sHShopJoueur.echanges;

import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.prix.Lots;

/**
 * Décide ce qu'un échange peut faire, sans rien toucher : combien d'objets passent et pour quel prix, ou pourquoi
 * rien ne passe. Un achat est limité par le stock, la place du client et son argent ; une vente au shop par les objets
 * du client, la place du shop et l'argent du propriétaire. Sans vente partielle, seuls des lots complets passent.
 */
public final class CalculEchange {

    public enum Raison {
        OK, NE_VEND_PAS, NE_RACHETE_PAS, EN_PAUSE, RUPTURE, PLEIN, ARGENT_CLIENT, ARGENT_PROPRIETAIRE, INVENTAIRE_PLEIN,
        OBJETS_MANQUANTS, PROPRE_SHOP, ECONOMIE_ABSENTE
    }

    public record Decision(boolean ok, Raison raison, int objets, long prix) {

        static Decision refus(Raison raison) {
            return new Decision(false, raison, 0, 0);
        }
    }

    private CalculEchange() {
    }

    /** Le client achète au shop « lotsDemandes » lots. */
    public static Decision achat(Shop shop, int lotsDemandes, int stockObjets, int placeClient, long argentClient,
                                 boolean partiel) {
        int lot;
        long prixLot;
        synchronized (shop) {
            if (!shop.vend()) {
                return Decision.refus(Raison.NE_VEND_PAS);
            }
            if (shop.enPause()) {
                return Decision.refus(Raison.EN_PAUSE);
            }
            lot = shop.lot();
            prixLot = shop.prixVente();
        }
        return decider(lot, prixLot, lotsDemandes, partiel,
                new int[]{stockObjets, placeClient}, new Raison[]{Raison.RUPTURE, Raison.INVENTAIRE_PLEIN},
                argentClient, Raison.ARGENT_CLIENT);
    }

    /** Le client vend au shop « lotsDemandes » lots. */
    public static Decision vente(Shop shop, int lotsDemandes, int objetsClient, int placeShop, long argentProprietaire,
                                 boolean partiel) {
        int lot;
        long prixLot;
        synchronized (shop) {
            if (!shop.rachete()) {
                return Decision.refus(Raison.NE_RACHETE_PAS);
            }
            if (shop.enPause()) {
                return Decision.refus(Raison.EN_PAUSE);
            }
            lot = shop.lot();
            prixLot = shop.prixRachat();
        }
        return decider(lot, prixLot, lotsDemandes, partiel,
                new int[]{objetsClient, placeShop}, new Raison[]{Raison.OBJETS_MANQUANTS, Raison.PLEIN},
                argentProprietaire, Raison.ARGENT_PROPRIETAIRE);
    }

    /**
     * Les limites sont rangées par ordre de priorité du message de refus : la première qui empêche tout échange
     * donne la raison.
     */
    private static Decision decider(int lot, long prixLot, int lotsDemandes, boolean partiel, int[] limites,
                                    Raison[] raisons, long argent, Raison raisonArgent) {
        long voulu = (long) Math.max(1, lotsDemandes) * lot;
        long objets = voulu;
        for (int limite : limites) {
            objets = Math.min(objets, Math.max(0, limite));
        }
        objets = Math.min(objets, abordables(prixLot, lot, argent));
        if (!partiel) {
            objets = objets / lot * lot;
        }
        if (objets <= 0) {
            int minimum = partiel ? 1 : lot;
            for (int i = 0; i < limites.length; i++) {
                if (limites[i] < minimum) {
                    return Decision.refus(raisons[i]);
                }
            }
            return Decision.refus(raisonArgent);
        }
        int n = (int) objets;
        return new Decision(true, Raison.OK, n, Lots.prix(prixLot, lot, n));
    }

    /** Le plus grand nombre d'objets que « argent » permet de payer, arrondi du prix compris. */
    private static long abordables(long prixLot, int lot, long argent) {
        if (prixLot <= 0) {
            return Long.MAX_VALUE;
        }
        long estimation = argent >= Long.MAX_VALUE / lot ? Long.MAX_VALUE : argent * lot / prixLot;
        if (estimation >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        long n = estimation + 1;
        while (n > 0 && Lots.prix(prixLot, lot, (int) n) > argent) {
            n--;
        }
        return n;
    }
}
