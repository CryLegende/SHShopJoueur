package org.Cry_Legende.sHShopJoueur.migration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Partage du contenu d'un coffre converti : les objets du shop vont à sa réserve (les deux moitiés d'un coffre double
 * l'une après l'autre) tant qu'elle a de la place, comptée à l'unité ; le surplus et tout le reste vont aux objets à
 * récupérer du propriétaire. Rien n'est jeté.
 */
public final class Repartition {

    public record Resultat<T>(List<T> stock, List<T> retours) {
    }

    private Repartition() {
    }

    /**
     * « quantite » lit le nombre d'objets d'une case, « avecQuantite » en fait une copie à un autre nombre (une pile
     * coupée entre la réserve et les retours).
     */
    public static <T> Resultat<T> repartir(List<T> cases, Predicate<T> duShop, int capacite, ToIntFunction<T> quantite,
                                           BiFunction<T, Integer, T> avecQuantite) {
        List<T> stock = new ArrayList<>();
        List<T> retours = new ArrayList<>();
        int place = Math.max(0, capacite);
        for (T objet : cases) {
            if (objet == null) {
                continue;
            }
            if (!duShop.test(objet) || place == 0) {
                retours.add(objet);
                continue;
            }
            int n = quantite.applyAsInt(objet);
            if (n <= place) {
                stock.add(objet);
                place -= n;
            } else {
                stock.add(avecQuantite.apply(objet, place));
                retours.add(avecQuantite.apply(objet, n - place));
                place = 0;
            }
        }
        return new Resultat<>(stock, retours);
    }
}
