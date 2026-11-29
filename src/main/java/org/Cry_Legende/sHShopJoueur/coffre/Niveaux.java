package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.Settings;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Niveaux du Coffre boutique : chiffre romain, jauge de points, niveau suivant. */
public final class Niveaux {

    private static final String[] ROMAINS = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static final Map<String, Character> CODES = Map.ofEntries(Map.entry("black", '0'), Map.entry("dark_blue", '1'),
            Map.entry("dark_green", '2'), Map.entry("dark_aqua", '3'), Map.entry("dark_red", '4'),
            Map.entry("dark_purple", '5'), Map.entry("gold", '6'), Map.entry("gray", '7'), Map.entry("dark_gray", '8'),
            Map.entry("blue", '9'), Map.entry("green", 'a'), Map.entry("aqua", 'b'), Map.entry("red", 'c'),
            Map.entry("light_purple", 'd'), Map.entry("yellow", 'e'), Map.entry("white", 'f'));

    private Niveaux() {
    }

    public static String romain(int niveau) {
        return niveau > 0 && niveau < ROMAINS.length ? ROMAINS[niveau] : String.valueOf(niveau);
    }

    /** Jauge en codes & : un point plein par niveau atteint dans la couleur du niveau, des points vides ensuite. */
    public static String jauge(Settings.Niveau niveau, int maximum) {
        char code = CODES.getOrDefault(niveau.couleur(), '7');
        StringBuilder jauge = new StringBuilder().append('&').append(code).append("●".repeat(niveau.numero()));
        if (maximum > niveau.numero()) {
            jauge.append("&8").append("○".repeat(maximum - niveau.numero()));
        }
        return jauge.toString();
    }

    /** Le niveau qui suit, s'il existe. */
    public static Optional<Settings.Niveau> suivant(List<Settings.Niveau> niveaux, int actuel) {
        return actuel < niveaux.size() ? Optional.of(niveaux.get(actuel)) : Optional.empty();
    }
}
