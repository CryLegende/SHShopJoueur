package org.Cry_Legende.sHShopJoueur.echanges;

import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.prix.Lots;

import java.util.function.IntToLongFunction;

/**
 * Décide ce qu'un échange peut faire, sans rien toucher : combien d'objets passent et pour quel prix, ou pourquoi
 * rien ne passe. Un achat est limité par le stock, la place du client et son argent ; une vente au shop par les objets
 * du client, la place du shop et l'argent du propriétaire. Sans vente partielle, seuls des lots complets passent ; avec,
 * une vente au shop doit rapporter au moins un centime. Le prix et le lot sont lus sous le verrou du shop : l'appelant
 * qui tient déjà ce verrou (ServiceEchanges) décide et exécute avec les mêmes valeurs.
 */
public final class CalculEchange {

    public enum Raison {
        OK, NE_VEND_PAS, NE_RACHETE_PAS, EN_PAUSE, RUPTURE, PLEIN, ARGENT_CLIENT, ARGENT_PROPRIETAIRE, INVENTAIRE_PLEIN,
        OBJETS_MANQUANTS, PROPRE_SHOP, ECONOMIE_ABSENTE, QUANTITE_INVALIDE, SHOP_FERME, PRIX_CHANGE,
        /** La réserve du shop est illisible : rien n'y passe. */
        SHOP_BLOQUE,
        /** La limite de rachat fixée par le propriétaire est atteinte. */
        LIMITE,
        /** Le porte-monnaie du client ne peut pas recevoir l'argent de sa vente (plafond d'argent). */
        VERSEMENT_REFUSE
    }

    public record Decision(boolean ok, Raison raison, int objets, long prix) {

        static Decision refus(Raison raison) {
            return new Decision(false, raison, 0, 0);
        }
    }

    private CalculEchange() {
    }

    /**
     * Le client achète « objetsDemandes » objets : tout s'échange à l'unité, le prix suit celui du shop au prorata (le
     * centime entamé à la charge du client, voir {@link Lots}). Le lot d'un shop repris d'une pancarte ne sert plus qu'à
     * garder son prix exact.
     */
    public static Decision achatObjets(Shop shop, int objetsDemandes, int stockObjets, int placeClient, long argentClient) {
        if (objetsDemandes <= 0) {
            return Decision.refus(Raison.QUANTITE_INVALIDE);
        }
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
        return decider(1, objetsDemandes, 1, true, new int[]{stockObjets, placeClient}, new Raison[]{Raison.RUPTURE, Raison.INVENTAIRE_PLEIN},
                argentClient, Raison.ARGENT_CLIENT, n -> Lots.prixAchat(prixLot, lot, n));
    }

    /** Le client vend au shop « objetsDemandes » objets, à l'unité ; une vente doit rapporter au moins un centime. */
    public static Decision venteObjets(Shop shop, int objetsDemandes, int objetsClient, int placeShop, long argentProprietaire) {
        if (objetsDemandes <= 0) {
            return Decision.refus(Raison.QUANTITE_INVALIDE);
        }
        int lot;
        long prixLot;
        int limite;
        synchronized (shop) {
            if (!shop.rachete()) {
                return Decision.refus(Raison.NE_RACHETE_PAS);
            }
            if (shop.enPause()) {
                return Decision.refus(Raison.EN_PAUSE);
            }
            lot = shop.lot();
            prixLot = shop.prixRachat();
            limite = shop.limiteRachat() < 0 ? Integer.MAX_VALUE : shop.limiteRachat();
        }
        return decider(1, objetsDemandes, Lots.minimumPaye(prixLot, lot), true, new int[]{objetsClient, limite, placeShop},
                new Raison[]{Raison.OBJETS_MANQUANTS, Raison.LIMITE, Raison.PLEIN}, argentProprietaire, Raison.ARGENT_PROPRIETAIRE,
                n -> Lots.prixRachat(prixLot, lot, n));
    }

    /** Objets que le shop peut encore racheter à l'unité (0 si rien ne passe, -1 s'il ne rachète pas). */
    public static int rachatsPossibles(Shop shop, int placeShop, long argentProprietaire) {
        synchronized (shop) {
            if (!shop.rachete()) {
                return -1;
            }
        }
        Decision d = venteObjets(shop, Integer.MAX_VALUE, Integer.MAX_VALUE, placeShop, argentProprietaire);
        return d.ok() ? d.objets() : 0;
    }

    /** Le client achète au shop « lotsDemandes » lots. */
    public static Decision achat(Shop shop, int lotsDemandes, int stockObjets, int placeClient, long argentClient,
                                 boolean partiel) {
        if (lotsDemandes <= 0) {
            return Decision.refus(Raison.QUANTITE_INVALIDE);
        }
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
        return decider(lot, lotsDemandes, partiel ? 1 : lot, partiel,
                new int[]{stockObjets, placeClient}, new Raison[]{Raison.RUPTURE, Raison.INVENTAIRE_PLEIN},
                argentClient, Raison.ARGENT_CLIENT, n -> Lots.prixAchat(prixLot, lot, n));
    }

    /** Le client vend au shop « lotsDemandes » lots. */
    public static Decision vente(Shop shop, int lotsDemandes, int objetsClient, int placeShop, long argentProprietaire,
                                 boolean partiel) {
        if (lotsDemandes <= 0) {
            return Decision.refus(Raison.QUANTITE_INVALIDE);
        }
        int lot;
        long prixLot;
        int limite;
        synchronized (shop) {
            if (!shop.rachete()) {
                return Decision.refus(Raison.NE_RACHETE_PAS);
            }
            if (shop.enPause()) {
                return Decision.refus(Raison.EN_PAUSE);
            }
            lot = shop.lot();
            prixLot = shop.prixRachat();
            limite = shop.limiteRachat() < 0 ? Integer.MAX_VALUE : shop.limiteRachat();
        }
        return decider(lot, lotsDemandes, partiel ? Lots.minimumPaye(prixLot, lot) : lot, partiel,
                new int[]{objetsClient, limite, placeShop}, new Raison[]{Raison.OBJETS_MANQUANTS, Raison.LIMITE, Raison.PLEIN},
                argentProprietaire, Raison.ARGENT_PROPRIETAIRE, n -> Lots.prixRachat(prixLot, lot, n));
    }

    /** Ce que le shop rachète encore, et ce qui l'arrête là : LIMITE, PLEIN (place de la réserve) ou ARGENT_PROPRIETAIRE. */
    public record Rachats(int objets, Raison cause) {
    }

    /**
     * Comme {@link #rachatsPossibles}, avec la limite qui décide : la limite fixée, la place de la réserve ou les SHCoins
     * du propriétaire (à égalité, dans cet ordre). Objets -1 si le shop ne rachète pas.
     */
    public static Rachats rachats(Shop shop, int placeShop, long argentProprietaire) {
        int lot;
        long prixLot;
        int limite;
        synchronized (shop) {
            if (!shop.rachete()) {
                return new Rachats(-1, Raison.NE_RACHETE_PAS);
            }
            lot = shop.lot();
            prixLot = shop.prixRachat();
            limite = shop.limiteRachat() < 0 ? Integer.MAX_VALUE : shop.limiteRachat();
        }
        int objets = rachatsPossibles(shop, placeShop, argentProprietaire);
        long parArgent = abordables(n -> Lots.prixRachat(prixLot, lot, n), argentProprietaire, Integer.MAX_VALUE);
        Raison cause;
        if (limite <= placeShop && limite <= parArgent) {
            cause = Raison.LIMITE;
        } else if (placeShop <= parArgent) {
            cause = Raison.PLEIN;
        } else {
            cause = Raison.ARGENT_PROPRIETAIRE;
        }
        return new Rachats(Math.max(0, objets), cause);
    }

    /**
     * Les limites sont rangées par ordre de priorité du message de refus : la première qui empêche tout échange
     * donne la raison. « minimum » : le moins d'objets qu'un échange peut faire passer.
     */
    private static Decision decider(int lot, int lotsDemandes, int minimum, boolean partiel, int[] limites,
                                    Raison[] raisons, long argent, Raison raisonArgent, IntToLongFunction prixDe) {
        long objets = (long) lotsDemandes * lot;
        for (int limite : limites) {
            objets = Math.min(objets, Math.max(0, limite));
        }
        objets = Math.min(objets, abordables(prixDe, argent, objets));
        if (!partiel) {
            objets = objets / lot * lot;
        }
        if (objets < minimum) {
            for (int i = 0; i < limites.length; i++) {
                if (limites[i] < minimum) {
                    return Decision.refus(raisons[i]);
                }
            }
            return Decision.refus(raisonArgent);
        }
        int n = (int) objets;
        return new Decision(true, Raison.OK, n, prixDe.applyAsLong(n));
    }

    /** Le plus grand nombre d'objets (au plus « plafond ») que « argent » permet de payer, arrondi du prix compris. */
    private static long abordables(IntToLongFunction prixDe, long argent, long plafond) {
        long haut = Math.min(plafond, Integer.MAX_VALUE);
        if (haut <= 0 || prixDe.applyAsLong((int) haut) <= argent) {
            return Math.max(0, haut);
        }
        long bas = 0;
        while (bas < haut) {
            long milieu = (bas + haut + 1) >>> 1;
            if (prixDe.applyAsLong((int) milieu) <= argent) {
                bas = milieu;
            } else {
                haut = milieu - 1;
            }
        }
        return bas;
    }
}
