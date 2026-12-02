package org.Cry_Legende.sHShopJoueur.menus;

import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;

import java.util.ArrayList;
import java.util.List;

/**
 * Les lignes de l'historique des shops. Les échanges qui se suivent avec le même client, au même shop, pour le même
 * objet et dans le même sens, à moins de l'écart donné l'un de l'autre, ne font qu'une ligne : un client qui achète
 * à l'unité accroupi, dix fois de suite, laisse une ligne « 10 objets en 10 fois ».
 */
public final class LignesHistorique {

    /** Ce que montre l'historique. */
    public enum Filtre {
        TOUT, VENTES, RACHATS;

        public Filtre suivant() {
            return values()[(ordinal() + 1) % values().length];
        }

        boolean garde(Ligne ligne) {
            return this == TOUT || (this == VENTES) == ligne.achat();
        }
    }

    /**
     * Une ligne : « achat » quand le client a acheté au shop (une vente du propriétaire). Prix en centimes. « dernier »
     * et « premier » : instants du plus récent et du plus ancien échange réunis.
     */
    public record Ligne(long shopId, String identite, String nom, String client, boolean achat, long objets, long prix,
                        int fois, long dernier, long premier) {

        /** Prix moyen d'un objet, en centimes arrondis. */
        public long prixUnitaire() {
            return this.objets <= 0 ? this.prix : Math.round((double) this.prix / this.objets);
        }
    }

    private LignesHistorique() {
    }

    /** Réunit les échanges (du plus récent au plus ancien) ; un écart nul ou négatif ne réunit rien. */
    public static List<Ligne> regrouper(List<DepotStats.Echange> echanges, long ecartMs) {
        List<Ligne> lignes = new ArrayList<>();
        Ligne courante = null;
        for (DepotStats.Echange e : echanges) {
            if (courante != null && ecartMs > 0 && memeSuite(courante, e) && courante.premier() - e.ts() <= ecartMs) {
                courante = new Ligne(courante.shopId(), courante.identite(), courante.nom(), courante.client(), courante.achat(),
                        courante.objets() + e.objets(), courante.prix() + e.prix(), courante.fois() + 1, courante.dernier(), e.ts());
                lignes.set(lignes.size() - 1, courante);
                continue;
            }
            courante = new Ligne(e.shopId(), e.identite(), e.nom(), e.client(), e.achat(), e.objets(), e.prix(), 1, e.ts(), e.ts());
            lignes.add(courante);
        }
        return lignes;
    }

    private static boolean memeSuite(Ligne ligne, DepotStats.Echange e) {
        return ligne.shopId() == e.shopId() && ligne.achat() == e.achat() && ligne.client().equals(e.client())
                && ligne.identite().equals(e.identite());
    }

    /** Les lignes que le filtre garde, dans le même ordre. */
    public static List<Ligne> filtrer(List<Ligne> lignes, Filtre filtre) {
        if (filtre == Filtre.TOUT) {
            return lignes;
        }
        List<Ligne> gardees = new ArrayList<>();
        for (Ligne ligne : lignes) {
            if (filtre.garde(ligne)) {
                gardees.add(ligne);
            }
        }
        return gardees;
    }
}
