package org.Cry_Legende.sHShopJoueur.stock;

import java.util.ArrayList;
import java.util.List;

/**
 * La réserve d'un shop : ses objets comptés à l'unité, une ligne par variante exacte dans l'ordre où elles sont
 * arrivées, sous une capacité en objets qui ne dépend pas de la taille des piles (192 épées comme 192 blocs de terre).
 * Les retraits prennent les dernières variantes arrivées d'abord. Une réserve relue au-delà de sa capacité garde tout
 * et ne prend plus rien tant qu'elle n'est pas redescendue. Pas de verrou ici : le stock qui l'enveloppe la garde.
 *
 * @param <T> l'exemplaire d'une variante (un objet du jeu, une chaîne dans les tests)
 */
public final class Reserve<T> {

    /** Une variante : son exemplaire, sa clé exacte, son identité pour le shop, sa quantité et la taille d'une pile pleine. */
    public record Ligne<T>(T exemplaire, String exacte, String identite, int quantite, int max) {

        Ligne<T> avec(int nouvelle) {
            return new Ligne<>(this.exemplaire, this.exacte, this.identite, nouvelle, this.max);
        }
    }

    private final List<Ligne<T>> lignes = new ArrayList<>();
    private int capacite;
    private int total;

    public Reserve(int capacite) {
        this.capacite = Math.max(0, capacite);
    }

    public int capacite() {
        return this.capacite;
    }

    /** Nouvelle capacité (amélioration du Coffre boutique) ; rien de ce qui est déjà là ne sort. */
    public void capacite(int capacite) {
        this.capacite = Math.max(0, capacite);
    }

    public int total() {
        return this.total;
    }

    /** Objets que la réserve peut encore recevoir (0 si elle est pleine ou au-delà). */
    public int place() {
        return Math.max(0, this.capacite - this.total);
    }

    public boolean vide() {
        return this.total == 0;
    }

    public int compter(String identite) {
        int n = 0;
        for (Ligne<T> ligne : this.lignes) {
            if (ligne.identite().equals(identite)) {
                n += ligne.quantite();
            }
        }
        return n;
    }

    public List<Ligne<T>> lignes() {
        return List.copyOf(this.lignes);
    }

    /** Range jusqu'à « quantite » objets de cette variante dans la place qui reste ; rend le nombre rangé. */
    public int ajouter(T exemplaire, String exacte, String identite, int max, int quantite) {
        int ranges = Math.min(quantite, place());
        if (ranges <= 0) {
            return 0;
        }
        poser(exemplaire, exacte, identite, max, ranges);
        return ranges;
    }

    /** Range sans regarder la capacité (stock relu en base : rien n'est jamais perdu). */
    public void charger(T exemplaire, String exacte, String identite, int max, int quantite) {
        if (quantite > 0) {
            poser(exemplaire, exacte, identite, max, quantite);
        }
    }

    private void poser(T exemplaire, String exacte, String identite, int max, int quantite) {
        for (int i = 0; i < this.lignes.size(); i++) {
            Ligne<T> ligne = this.lignes.get(i);
            if (ligne.exacte().equals(exacte)) {
                this.lignes.set(i, ligne.avec(ligne.quantite() + quantite));
                this.total += quantite;
                return;
            }
        }
        this.lignes.add(new Ligne<>(exemplaire, exacte, identite, quantite, Math.max(1, max)));
        this.total += quantite;
    }

    /** Retire jusqu'à « quantite » objets de cette identité (null : toutes), dernières variantes arrivées d'abord. */
    public List<Ligne<T>> retirer(String identite, int quantite) {
        return prendre(quantite, ligne -> identite == null || ligne.identite().equals(identite));
    }

    /** Retire jusqu'à « quantite » objets de cette variante précise. */
    public List<Ligne<T>> retirerExacte(String exacte, int quantite) {
        return prendre(quantite, ligne -> ligne.exacte().equals(exacte));
    }

    private List<Ligne<T>> prendre(int quantite, java.util.function.Predicate<Ligne<T>> laquelle) {
        List<Ligne<T>> pris = new ArrayList<>();
        int reste = quantite;
        for (int i = this.lignes.size() - 1; i >= 0 && reste > 0; i--) {
            Ligne<T> ligne = this.lignes.get(i);
            if (!laquelle.test(ligne)) {
                continue;
            }
            int n = Math.min(reste, ligne.quantite());
            pris.add(ligne.avec(n));
            reste -= n;
            this.total -= n;
            if (n == ligne.quantite()) {
                this.lignes.remove(i);
            } else {
                this.lignes.set(i, ligne.avec(ligne.quantite() - n));
            }
        }
        return pris;
    }

    /** Les variantes de cette identité (null : toutes) dans l'ordre où « retirer » les prend, pour les calculs de place. */
    public List<Pile> ordreDeRetrait(String identite) {
        List<Pile> ordre = new ArrayList<>();
        for (int i = this.lignes.size() - 1; i >= 0; i--) {
            Ligne<T> ligne = this.lignes.get(i);
            if (identite == null || ligne.identite().equals(identite)) {
                ordre.add(new Pile(ligne.exacte(), ligne.identite(), ligne.quantite(), ligne.max()));
            }
        }
        return ordre;
    }

    /**
     * Règles d'objets relues : chaque variante reprend sa clé exacte et son identité depuis son exemplaire, dans le même
     * ordre ; deux variantes devenues la même se regroupent. Rien n'entre ni ne sort.
     */
    public void reidentifier(java.util.function.Function<T, String> exacte, java.util.function.Function<T, String> identite) {
        List<Ligne<T>> avant = List.copyOf(this.lignes);
        this.lignes.clear();
        this.total = 0;
        for (Ligne<T> ligne : avant) {
            poser(ligne.exemplaire(), exacte.apply(ligne.exemplaire()), identite.apply(ligne.exemplaire()), ligne.max(), ligne.quantite());
        }
    }

    /** Sort tout (fermeture du shop) et laisse la réserve vide. */
    public List<Ligne<T>> vider() {
        List<Ligne<T>> tout = List.copyOf(this.lignes);
        this.lignes.clear();
        this.total = 0;
        return tout;
    }
}
