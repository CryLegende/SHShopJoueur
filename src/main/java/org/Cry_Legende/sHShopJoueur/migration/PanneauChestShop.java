package org.Cry_Legende.sHShopJoueur.migration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;

/**
 * Ce qui se calcule sans ChestShop en lisant une de ses pancartes (les lignes elles-mêmes passent par son API, qui fait
 * foi) : prix en centimes, objets dont le nom a changé depuis la création du shop, niveau du Coffre boutique repris.
 */
public final class PanneauChestShop {

    /** Côté sans prix : le shop ne fait pas cet échange (même convention que {@code Shop}). */
    public static final long FERME = -1;

    /** Noms de la ligne d'objet que le jeu a changés depuis (Cocoa → Cocoa Beans, Scute → Turtle Scute). */
    private static final Map<String, String> RENOMMES = Map.of("cocoa", "Cocoa Beans", "scute", "Turtle Scute");

    private PanneauChestShop() {
    }

    /** Prix ChestShop → centimes, au plus proche ; pas de prix ou gratuit : côté fermé. */
    public static long centimes(BigDecimal prix) {
        if (prix == null || prix.signum() <= 0) {
            return FERME;
        }
        return prix.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** La ligne d'objet avec le nom d'aujourd'hui (la suite « :3 » ou « #code » est gardée). */
    public static String renommer(String ligne) {
        int fin = ligne.length();
        for (char separateur : new char[]{':', '#'}) {
            int i = ligne.indexOf(separateur);
            if (i >= 0 && i < fin) {
                fin = i;
            }
        }
        String nouveau = RENOMMES.get(ligne.substring(0, fin).trim().toLowerCase(Locale.ROOT));
        return nouveau == null ? ligne : nouveau + ligne.substring(fin);
    }

    /**
     * Un coffre double devient un Coffre boutique IV (réserve de 3 456 objets, ses 54 piles de 64), un coffre simple ou
     * un tonneau un III (1 728, ses 27 piles).
     */
    public static int niveau(boolean double_) {
        return double_ ? 4 : 3;
    }
}
