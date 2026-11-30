package org.Cry_Legende.sHShopJoueur.annuaire;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Ordre des shops sur la page d'un objet. Pour acheter : ceux qui vendent, le moins cher d'abord, puis les autres. Pour
 * vendre : ceux qui rachètent, le meilleur prix d'abord, puis les autres.
 */
public final class OrdreShops {

    /** Prix à l'unité en centimes ; -1 quand le shop ne fait pas cet échange (ou ne peut pas le faire maintenant). */
    public record Offre(long shopId, long unitaireVente, long unitaireRachat) {
    }

    private OrdreShops() {
    }

    public static List<Long> trier(List<Offre> offres, boolean rachat) {
        List<Offre> premiers = new ArrayList<>();
        List<Offre> autres = new ArrayList<>();
        for (Offre o : offres) {
            boolean faitCetEchange = rachat ? o.unitaireRachat() >= 0 : o.unitaireVente() >= 0;
            (faitCetEchange ? premiers : autres).add(o);
        }
        Comparator<Offre> parVente = Comparator.comparingLong(Offre::unitaireVente);
        Comparator<Offre> parRachat = Comparator.comparingLong(Offre::unitaireRachat).reversed();
        premiers.sort(rachat ? parRachat : parVente);
        autres.sort(rachat ? parVente : parRachat);
        List<Long> ids = new ArrayList<>();
        premiers.forEach(o -> ids.add(o.shopId()));
        autres.forEach(o -> ids.add(o.shopId()));
        return ids;
    }
}
