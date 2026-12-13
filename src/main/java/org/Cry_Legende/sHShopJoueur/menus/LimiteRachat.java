package org.Cry_Legende.sHShopJoueur.menus;

import java.util.Locale;
import java.util.Set;

/** Lecture de la limite de rachat tapée par le propriétaire : un nombre d'objets (« 1 000 », « 2,5k », « 1M »), ou rien. */
public final class LimiteRachat {

    private static final Set<String> SANS_LIMITE = Set.of("", "aucune", "aucun", "sans", "sans limite", "illimite", "illimité", "non");
    private static final long MAXIMUM = Integer.MAX_VALUE;

    private LimiteRachat() {
    }

    /** La nouvelle limite laisse-t-elle racheter plus que l'ancienne ? (-1 : sans limite) */
    public static boolean plusGrande(int avant, int apres) {
        if (avant < 0) {
            return false;
        }
        return apres < 0 || apres > avant;
    }

    /** -1 pour ne plus limiter, le nombre d'objets sinon, null si le texte n'est pas un nombre utilisable. */
    public static Integer lire(String texte) {
        String t = texte == null ? "" : texte.trim().toLowerCase(Locale.ROOT);
        if (SANS_LIMITE.contains(t)) {
            return -1;
        }
        long multiple = 1;
        if (t.endsWith("k")) {
            multiple = 1_000;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("m")) {
            multiple = 1_000_000;
            t = t.substring(0, t.length() - 1);
        }
        // espaces (y compris insécables) et points séparent les milliers ; une virgule est la décimale
        t = t.replace(" ", "").replace(" ", "").replace(" ", "").replace(".", "").replace(',', '.');
        if (t.isEmpty() || t.startsWith("-")) {
            return null;
        }
        try {
            double valeur = Double.parseDouble(t) * multiple;
            if (Double.isNaN(valeur) || valeur < 0 || valeur > MAXIMUM) {
                return null;
            }
            return (int) Math.floor(valeur);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
