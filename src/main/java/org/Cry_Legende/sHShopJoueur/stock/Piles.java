package org.Cry_Legende.sHShopJoueur.stock;

import java.util.ArrayList;
import java.util.List;

/**
 * Calculs sur les cases d'un stock (une case vide vaut null). Les résultats sont des paires {case, quantité} que le
 * stock applique ensuite à son inventaire.
 */
public final class Piles {

    private Piles() {
    }

    /** Nombre d'objets de cette identité dans le stock. */
    public static int compter(Pile[] cases, String identite) {
        int total = 0;
        for (Pile pile : cases) {
            if (pile != null && pile.identite().equals(identite)) {
                total += pile.quantite();
            }
        }
        return total;
    }

    /** Combien d'objets identiques à « exacte » le stock peut encore recevoir. */
    public static int place(Pile[] cases, String exacte, int max) {
        int total = 0;
        for (Pile pile : cases) {
            if (pile == null) {
                total += max;
            } else if (pile.exacte().equals(exacte)) {
                total += Math.max(0, pile.max() - pile.quantite());
            }
        }
        return total;
    }

    /**
     * Combien des objets donnés, pris dans l'ordre (plusieurs variantes d'une même identité, comme une vente au shop
     * les prend dans l'inventaire du client), trouvent place dans le stock : le compte s'arrête au premier objet qui ne
     * rentre plus, comme le rangement réel.
     */
    public static int combienRentrent(Pile[] cases, List<Pile> objets) {
        Pile[] simulation = cases.clone();
        int ranges = 0;
        for (Pile objet : objets) {
            int reste = objet.quantite();
            for (int[] ajout : ajouts(simulation, objet.exacte(), objet.max(), reste)) {
                Pile present = simulation[ajout[0]];
                int avant = present == null ? 0 : present.quantite();
                simulation[ajout[0]] = new Pile(objet.exacte(), objet.identite(), avant + ajout[1], objet.max());
                reste -= ajout[1];
                ranges += ajout[1];
            }
            if (reste > 0) {
                break;
            }
        }
        return ranges;
    }

    /** Où prendre « quantite » objets de cette identité, en commençant par les dernières cases. */
    public static List<int[]> retraits(Pile[] cases, String identite, int quantite) {
        List<int[]> retraits = new ArrayList<>();
        int reste = quantite;
        for (int i = cases.length - 1; i >= 0 && reste > 0; i--) {
            Pile pile = cases[i];
            if (pile != null && pile.identite().equals(identite)) {
                int pris = Math.min(reste, pile.quantite());
                retraits.add(new int[]{i, pris});
                reste -= pris;
            }
        }
        return retraits;
    }

    /** Où poser « quantite » objets identiques : d'abord les piles du même objet, puis les cases vides, dans l'ordre. */
    public static List<int[]> ajouts(Pile[] cases, String exacte, int max, int quantite) {
        List<int[]> ajouts = new ArrayList<>();
        int reste = quantite;
        for (int i = 0; i < cases.length && reste > 0; i++) {
            Pile pile = cases[i];
            if (pile != null && pile.exacte().equals(exacte) && pile.quantite() < pile.max()) {
                int pose = Math.min(reste, pile.max() - pile.quantite());
                ajouts.add(new int[]{i, pose});
                reste -= pose;
            }
        }
        for (int i = 0; i < cases.length && reste > 0; i++) {
            if (cases[i] == null) {
                int pose = Math.min(reste, max);
                ajouts.add(new int[]{i, pose});
                reste -= pose;
            }
        }
        return ajouts;
    }
}
