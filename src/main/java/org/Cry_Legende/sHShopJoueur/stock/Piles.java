package org.Cry_Legende.sHShopJoueur.stock;

import java.util.ArrayList;
import java.util.List;

/** Calculs sur les cases d'un inventaire (une case vide vaut null) : ce qui y rentre, et où, en paires {case, quantité}. */
public final class Piles {

    private Piles() {
    }

    /**
     * Combien des objets donnés, pris dans l'ordre (plusieurs variantes d'une même identité, comme un achat les sort de la
     * réserve), trouvent place dans ces cases : le compte s'arrête au premier objet qui ne rentre plus, comme le rangement
     * réel.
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
