package org.Cry_Legende.sHShopJoueur.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Partage du contenu d'un coffre converti : les objets du shop gardent leur case dans le stock (les deux moitiés d'un
 * coffre double l'une après l'autre), tout le reste va aux objets à récupérer du propriétaire. Rien n'est jeté.
 */
public final class Repartition {

    public record Resultat<T>(List<T> stock, List<T> retours) {
    }

    private Repartition() {
    }

    public static <T> Resultat<T> repartir(List<T> cases, Predicate<T> duShop, int tailleStock) {
        List<T> stock = new ArrayList<>(Collections.nCopies(tailleStock, null));
        List<T> retours = new ArrayList<>();
        for (int i = 0; i < cases.size(); i++) {
            T objet = cases.get(i);
            if (objet == null) {
                continue;
            }
            if (i < tailleStock && duShop.test(objet)) {
                stock.set(i, objet);
            } else {
                retours.add(objet);
            }
        }
        return new Resultat<>(stock, retours);
    }
}
