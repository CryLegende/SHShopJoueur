package org.Cry_Legende.sHShopJoueur;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Vue figée de config.yml. Reconstruite à chaque rechargement ; une valeur incohérente lève une
 * IllegalArgumentException dont le message dit quelle clé corriger (l'ancienne vue reste alors en place).
 */
public record Settings(String serveur, BaseConfig base, long prixMaxCentimes, boolean ventesPartielles,
                       long confirmationCentimes, boolean rachatPlafonne, PrixCoffre prixCoffre, List<Niveau> niveaux,
                       int etiquettesDistance, double echelle, double echelleDouble, double echelleMinimum,
                       int lignesNom, int ecritureSecondes, int ticksParObjet, int balayageTicks) {

    /** Un niveau du Coffre boutique : lignes de stock, coût pour y passer (centimes), couleur de la jauge. */
    public record Niveau(int numero, int lignes, long coutCentimes, String couleur) {
    }

    /** Prix d'un Coffre boutique : objets à donner et SHCoins (centimes). */
    public record PrixCoffre(Map<Material, Integer> objets, long centimes) {
    }

    public record BaseConfig(String hote, int port, String nom, String utilisateur, String motDePasse, String prefixe) {
    }

    public Niveau niveau(int numero) {
        return this.niveaux.get(Math.max(1, Math.min(numero, this.niveaux.size())) - 1);
    }

    public int niveauMaximum() {
        return this.niveaux.size();
    }

    public static Settings lire(ConfigurationSection c) {
        BaseConfig base = new BaseConfig(texte(c, "base-de-donnees.hote"), c.getInt("base-de-donnees.port"),
                texte(c, "base-de-donnees.nom"), texte(c, "base-de-donnees.utilisateur"),
                texte(c, "base-de-donnees.mot-de-passe"), texte(c, "base-de-donnees.prefixe"));
        if (!base.prefixe().matches("[a-z0-9_]{0,32}")) {
            throw new IllegalArgumentException("base-de-donnees.prefixe : lettres minuscules, chiffres et _ seulement");
        }
        return new Settings(texte(c, "serveur"), base,
                centimes(c, "prix.maximum"),
                c.getBoolean("prix.ventes-partielles"),
                centimes(c, "prix.confirmation-au-dela"),
                c.getBoolean("prix.rachat-plafonne"),
                prixCoffre(c),
                niveaux(c),
                positif(c, "etiquettes.distance"),
                c.getDouble("etiquettes.echelle"),
                c.getDouble("etiquettes.echelle-double"),
                c.getDouble("etiquettes.echelle-minimum"),
                positif(c, "etiquettes.lignes-nom"),
                positif(c, "ecriture.secondes"),
                positif(c, "entonnoirs.ticks-par-objet"),
                positif(c, "entonnoirs.balayage-ticks"));
    }

    private static PrixCoffre prixCoffre(ConfigurationSection c) {
        Map<Material, Integer> objets = new EnumMap<>(Material.class);
        ConfigurationSection section = sectionEntiere(c, "coffre.prix.objets");
        if (section != null) {
            for (String cle : section.getKeys(false)) {
                Material materiau = Material.matchMaterial(cle);
                if (materiau == null) {
                    throw new IllegalArgumentException("coffre.prix.objets : objet inconnu « " + cle + " »");
                }
                int quantite = section.getInt(cle);
                if (quantite <= 0) {
                    throw new IllegalArgumentException("coffre.prix.objets." + cle + " doit être au moins 1");
                }
                objets.put(materiau, quantite);
            }
        }
        return new PrixCoffre(Collections.unmodifiableMap(objets), centimes(c, "coffre.prix.shcoins"));
    }

    private static List<Niveau> niveaux(ConfigurationSection c) {
        ConfigurationSection section = sectionEntiere(c, "niveaux");
        if (section == null) {
            throw new IllegalArgumentException("niveaux : section absente");
        }
        List<Niveau> niveaux = new ArrayList<>();
        for (int numero = 1; section.contains(String.valueOf(numero), true)
                && section.isConfigurationSection(String.valueOf(numero)); numero++) {
            ConfigurationSection n = section.getConfigurationSection(String.valueOf(numero));
            int lignes = n.getInt("lignes");
            if (lignes < 1 || lignes > 6) {
                throw new IllegalArgumentException("niveaux." + numero + ".lignes doit aller de 1 à 6");
            }
            if (!niveaux.isEmpty() && lignes < niveaux.getLast().lignes()) {
                throw new IllegalArgumentException("niveaux." + numero + ".lignes ne peut pas être plus petit que le niveau d'avant");
            }
            niveaux.add(new Niveau(numero, lignes, centimes(n, "cout"), texte(n, "couleur")));
        }
        if (niveaux.isEmpty()) {
            throw new IllegalArgumentException("niveaux : au moins le niveau 1");
        }
        return List.copyOf(niveaux);
    }

    /**
     * Une liste lue en entier depuis un seul fichier : celle du serveur si elle y est écrite, sinon celle du jar. Les
     * entrées ne se mélangent jamais (retirer un niveau ou un objet du prix dans le fichier du serveur le retire vraiment).
     */
    private static ConfigurationSection sectionEntiere(ConfigurationSection c, String cle) {
        if (c.contains(cle, true) || c.getRoot() == null || c.getRoot().getDefaults() == null) {
            return c.getConfigurationSection(cle);
        }
        return c.getRoot().getDefaults().getConfigurationSection(cle);
    }

    /** Les valeurs absentes du fichier du serveur viennent de la copie du jar (valeurs par défaut) : jamais de défaut ici. */
    private static String texte(ConfigurationSection c, String cle) {
        String valeur = c.getString(cle);
        if (valeur == null) {
            throw new IllegalArgumentException(cle + " : valeur absente");
        }
        return valeur;
    }

    private static long centimes(ConfigurationSection c, String cle) {
        String texte = texte(c, cle);
        try {
            BigDecimal valeur = new BigDecimal(texte.trim());
            if (valeur.signum() < 0) {
                throw new IllegalArgumentException(cle + " ne peut pas être négatif");
            }
            return valeur.movePointRight(2).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException(cle + " : nombre attendu, « " + texte + " » lu");
        }
    }

    private static int positif(ConfigurationSection c, String cle) {
        int valeur = c.getInt(cle);
        if (valeur <= 0) {
            throw new IllegalArgumentException(cle + " doit être plus grand que 0");
        }
        return valeur;
    }
}
