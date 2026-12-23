package org.Cry_Legende.sHShopJoueur.demandes;

import org.Cry_Legende.sHShopJoueur.objets.RechercheFloue;
import org.Cry_Legende.sHShopJoueur.objets.Reconnaissance;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vue figée de qui-vend.yml : quand répondre à une phrase du chat, et les mots qui servent à la lire. */
public record ConfigQuiVend(boolean actif, long attenteMs, int shopsMontres, int delaiTicks, PhraseVendeur phrases, int uneFaute,
                            int deuxFautes, int debutDeMot, Reconnaissance.Mots mots) {

    /** Lève une IllegalArgumentException qui nomme la clé à corriger. */
    public static ConfigQuiVend lire(ConfigurationSection c) {
        PhraseVendeur phrases;
        try {
            phrases = new PhraseVendeur(c.getStringList("phrases"), c.getStringList("qui"), c.getStringList("mots-ignores"),
                    c.getStringList("silences"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("phrases : " + e.getMessage());
        }
        return new ConfigQuiVend(c.getBoolean("actif"), entre(c, "attente-secondes", 0, 86_400) * 1000L, entre(c, "shops-montres", 1, 5),
                entre(c, "delai-ticks", 1, 200), phrases, entre(c, "fautes.une-faute", 1, 100), entre(c, "fautes.deux-fautes", 1, 100),
                entre(c, "fautes.debut-de-mot", 1, 100), new Reconnaissance.Mots(textes(c, "abreviations"), textes(c, "objets-courants"),
                List.copyOf(c.getStringList("trop-vagues"))));
    }

    private static int entre(ConfigurationSection c, String cle, int minimum, int maximum) {
        int valeur = c.getInt(cle);
        if (valeur < minimum || valeur > maximum) {
            throw new IllegalArgumentException(cle + " doit aller de " + minimum + " à " + maximum);
        }
        return valeur;
    }

    /** « mot: texte », ligne par ligne ; une section absente du fichier du serveur vient de la copie livrée. */
    private static Map<String, String> textes(ConfigurationSection c, String cle) {
        ConfigurationSection section = c.contains(cle, true) || c.getDefaultSection() == null ? c.getConfigurationSection(cle)
                : c.getDefaultSection().getConfigurationSection(cle);
        Map<String, String> textes = new HashMap<>();
        if (section != null) {
            for (String mot : section.getKeys(false)) {
                textes.put(mot, section.getString(mot, ""));
            }
        }
        return Map.copyOf(textes);
    }

    /** La reconnaissance des objets nommés dans une phrase, avec le vocabulaire de recherche.yml et les tolérances d'ici. */
    public <T> Reconnaissance<T> reconnaissance(RechercheFloue recherche, List<Reconnaissance.Connu<T>> connus) {
        // jamais un morceau de mot : « planteur » n'est pas une plante
        return new Reconnaissance<>(recherche.avec(this.uneFaute, this.deuxFautes, this.debutDeMot, Integer.MAX_VALUE), connus,
                this.mots);
    }
}
