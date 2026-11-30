package org.Cry_Legende.sHShopJoueur.migration;

import java.math.BigInteger;
import java.math.RoundingMode;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Plusieurs pancartes ChestShop du même objet sur un coffre deviennent un seul shop : celui du plus petit lot (le premier
 * à égalité, comme la reprise). S'il ne vend pas ou ne rachète pas, il prend ce côté d'une autre pancarte, celle dont le
 * lot est le plus proche, ramené à son lot : la vente arrondie au centime au-dessus, le rachat au-dessous (jamais moins
 * cher ni plus payé que ce que le propriétaire avait mis). Un rachat qui tombe à 0 ou dépasse la vente reste fermé.
 */
public final class FusionPancartes {

    /** Une pancarte lue : lot, prix de vente et de rachat en centimes ({@link PanneauChestShop#FERME} si fermé). */
    public record Offre(int lot, long vente, long rachat) {
    }

    private FusionPancartes() {
    }

    public static Offre fusionner(List<Offre> offres) {
        Offre gardee = offres.stream().min(Comparator.comparingInt(Offre::lot)).orElseThrow();
        long vente = gardee.vente();
        long rachat = gardee.rachat();
        if (vente == PanneauChestShop.FERME) {
            vente = plusProche(offres, gardee, true)
                    .map(o -> ramener(o.vente(), o.lot(), gardee.lot(), RoundingMode.CEILING)).orElse(PanneauChestShop.FERME);
        }
        if (rachat == PanneauChestShop.FERME) {
            rachat = plusProche(offres, gardee, false)
                    .map(o -> ramener(o.rachat(), o.lot(), gardee.lot(), RoundingMode.FLOOR)).orElse(PanneauChestShop.FERME);
        }
        if (rachat == 0 || (vente != PanneauChestShop.FERME && rachat > vente)) {
            rachat = PanneauChestShop.FERME;
        }
        return new Offre(gardee.lot(), vente, rachat);
    }

    private static java.util.Optional<Offre> plusProche(List<Offre> offres, Offre gardee, boolean vente) {
        return offres.stream()
                .filter(o -> o != gardee && (vente ? o.vente() : o.rachat()) != PanneauChestShop.FERME)
                .min(Comparator.comparingInt(o -> Math.abs(o.lot() - gardee.lot())));
    }

    /** prix pour {@code de} objets → prix pour {@code vers} objets, arrondi au centime dans le sens donné */
    private static long ramener(long prix, int de, int vers, RoundingMode sens) {
        BigDecimal ramene = new BigDecimal(BigInteger.valueOf(prix).multiply(BigInteger.valueOf(vers)))
                .divide(BigDecimal.valueOf(de), 0, sens);
        return ramene.min(BigDecimal.valueOf(Long.MAX_VALUE)).longValueExact();
    }
}
