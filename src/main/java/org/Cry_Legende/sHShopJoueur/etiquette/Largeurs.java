package org.Cry_Legende.sHShopJoueur.etiquette;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Avance en pixels de chaque lettre de la police du jeu (assets/largeurs.yml, mesurée sur les images de la police du
 * client), espace qui suit comprise. Une lettre en gras avance d'un pixel de plus ; une lettre inconnue compte pour la
 * valeur « autre » (police unifont).
 */
public final class Largeurs {

    private final Map<Integer, Integer> avances;
    private final int autre;

    private Largeurs(Map<Integer, Integer> avances, int autre) {
        this.avances = avances;
        this.autre = autre;
    }

    public static Largeurs charger(Reader lecteur) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('|');
        try {
            yaml.load(lecteur);
        } catch (Exception e) {
            throw new IllegalArgumentException("largeurs.yml illisible : " + e.getMessage(), e);
        }
        Map<Integer, Integer> avances = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("largeurs");
        if (section != null) {
            for (String largeur : section.getKeys(false)) {
                int valeur = Integer.parseInt(largeur.trim());
                String lettres = section.getString(largeur, "");
                lettres.codePoints().forEach(c -> avances.putIfAbsent(c, valeur));
            }
        }
        return new Largeurs(Map.copyOf(avances), yaml.getInt("autre", 9));
    }

    public int avance(int lettre, boolean gras) {
        int c = lettre == ' ' || lettre == ' ' ? ' ' : lettre;
        int base = this.avances.getOrDefault(c, this.autre);
        return gras ? base + 1 : base;
    }

    /** Largeur d'un texte d'une seule couleur et d'un seul style. */
    public int largeur(String texte, boolean gras) {
        int total = 0;
        for (int i = 0; i < texte.length(); ) {
            int c = texte.codePointAt(i);
            total += avance(c, gras);
            i += Character.charCount(c);
        }
        return total;
    }
}
