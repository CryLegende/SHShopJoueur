package org.Cry_Legende.sHShopJoueur;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.Cry_Legende.socle.FichierYaml;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.IOException;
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
public record Settings(String serveur, BaseConfig base, long prixMaxCentimes,
                       long confirmationCentimes, boolean rachatPlafonne, PrixCoffre prixCoffre, PremierOffert premierOffert,
                       List<Niveau> niveaux,
                       int etiquettesDistance, double echelle, double echelleDouble, double echelleMinimum,
                       int fondVisee, boolean aveugler, int ecritureSecondes, int balayageTicks, Sons sons, java.util.Set<String> standBlocs,
                       java.util.Set<String> standPancartes, List<String> rachatInterdit, int historiqueRegroupementMinutes,
                       String limiteShopsParIle, Alertes alertes, boolean absenceMessage) {

    /** Un son de la charte SkyHand ; sans nom, il est coupé. */
    public record Son(Key cle, float volume, float hauteur) {

        public void jouer(Player joueur) {
            if (this.cle != null) {
                joueur.playSound(Sound.sound(this.cle, Sound.Source.MASTER, this.volume, this.hauteur), Sound.Emitter.self());
            }
        }
    }

    /** Échange réussi, refus, clic sur un bouton, page d'un menu. */
    public record Sons(Son validation, Son refus, Son clic, Son navigation) {
    }

    public Son sonValidation() {
        return this.sons.validation();
    }

    public Son sonRefus() {
        return this.sons.refus();
    }

    public Son sonClic() {
        return this.sons.clic();
    }

    public Son sonNavigation() {
        return this.sons.navigation();
    }

    /** Un niveau du Coffre boutique : objets que contient sa réserve, coût pour y passer (centimes), couleur de la jauge. */
    public record Niveau(int numero, int capacite, long coutCentimes, String couleur) {
    }

    /** Plus grande réserve possible (objets). */
    public static final int CAPACITE_MAXIMUM = 1_000_000;

    /** Prix d'un Coffre boutique : objets à donner, points d'expérience et SHCoins (centimes). */
    public record PrixCoffre(Map<Material, Integer> objets, int xp, long centimes) {
    }

    /**
     * Le premier Coffre boutique d'un joueur est offert (actif) une fois qu'il a la permission (vide = tout de suite) :
     * celle donnée à 4 h de jeu, comme pour les collections, pour que les doubles comptes n'en tirent rien.
     */
    public record PremierOffert(boolean actif, String permission) {
    }

    /** « Prévenez-moi » : objets qu'un joueur peut attendre, durée de vie d'une alerte, et tous les combien les shops sont regardés. */
    public record Alertes(int maximum, long dureeMs, int verificationSecondes) {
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
                centimes(c, "prix.confirmation-au-dela"),
                c.getBoolean("prix.rachat-plafonne"),
                prixCoffre(c),
                new PremierOffert(c.getBoolean("coffre.premier-offert.actif"), texte(c, "coffre.premier-offert.permission").trim()),
                niveaux(c),
                positif(c, "etiquettes.distance"),
                c.getDouble("etiquettes.echelle"),
                c.getDouble("etiquettes.echelle-double"),
                c.getDouble("etiquettes.echelle-minimum"),
                couleur(c, "etiquettes.fond-visee"),
                c.getBoolean("aveugler-pendant-dialogues"),
                positif(c, "ecriture.secondes"),
                positif(c, "entonnoirs.balayage-ticks"),
                new Sons(son(c, "validation"), son(c, "refus"), son(c, "clic"), son(c, "navigation")),
                standBlocs(c, "stand.blocs"), standBlocs(c, "stand.pancartes"), rachatInterdit(c, "rachat-interdit.objets"),
                zeroOuPlus(c, "historique.regroupement-minutes"),
                texte(c, "limites.shops-par-ile").trim(),
                new Alertes(positif(c, "alertes-objets.maximum"), positif(c, "alertes-objets.jours") * 86_400_000L,
                        positif(c, "alertes-objets.verification-secondes")),
                c.getBoolean("absence.message"));
    }

    /**
     * Vrai si aucun shop ne peut racheter cet objet (section rachat-interdit) : une ligne sans « | » nomme une famille
     * entière, une ligne finie par « * » un début d'identité, toute autre ligne une identité exacte.
     */
    public boolean rachatInterdit(String identite) {
        if (identite == null) {
            return false;
        }
        for (String regle : this.rachatInterdit) {
            boolean correspond = regle.endsWith("*") ? identite.startsWith(regle.substring(0, regle.length() - 1))
                    : regle.indexOf('|') >= 0 ? identite.equals(regle) : identite.startsWith(regle + "|");
            if (correspond) {
                return true;
            }
        }
        return false;
    }

    private static List<String> rachatInterdit(ConfigurationSection c, String cle) {
        List<String> regles = new ArrayList<>();
        for (String ligne : c.getStringList(cle)) {
            String regle = ligne == null ? "" : ligne.trim();
            if (regle.isEmpty() || regle.equals("*")) {
                throw new IllegalArgumentException(cle + " : ligne vide ou « * » seul (cela interdirait tout rachat)");
            }
            regles.add(regle);
        }
        return List.copyOf(regles);
    }

    /** Blocs du stand ou ses pancartes : « monde, x, y, z » (espaces facultatives). */
    private static java.util.Set<String> standBlocs(ConfigurationSection c, String cle) {
        java.util.Set<String> blocs = new java.util.HashSet<>();
        for (String bloc : c.getStringList(cle)) {
            String[] m = bloc.split(",");
            if (m.length != 4) {
                throw new IllegalArgumentException(cle + " : « monde, x, y, z » attendu, « " + bloc + " » lu");
            }
            try {
                blocs.add(m[0].trim() + "," + Integer.parseInt(m[1].trim()) + "," + Integer.parseInt(m[2].trim()) + ","
                        + Integer.parseInt(m[3].trim()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(cle + " : coordonnées entières attendues, « " + bloc + " » lu");
            }
        }
        return java.util.Set.copyOf(blocs);
    }

    private static Son son(ConfigurationSection c, String nom) {
        String cle = "sons." + nom;
        String texte = texte(c, cle + ".son").trim();
        float volume = (float) c.getDouble(cle + ".volume");
        float hauteur = (float) c.getDouble(cle + ".hauteur");
        if (texte.isEmpty()) {
            return new Son(null, volume, hauteur);
        }
        try {
            return new Son(Key.key(texte), volume, hauteur);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(cle + ".son : nom de son invalide « " + texte + " »");
        }
    }

    /** Le prix vient en entier du fichier du serveur s'il l'écrit, sinon du jar : jamais un mélange des deux. */
    private static PrixCoffre prixCoffre(ConfigurationSection c) {
        Map<Material, Integer> objets = new EnumMap<>(Material.class);
        ConfigurationSection prix = sectionEntiere(c, "coffre.prix");
        if (prix == null) {
            throw new IllegalArgumentException("coffre.prix : section absente");
        }
        ConfigurationSection section = prix.getConfigurationSection("objets");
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
        int xp = prix.getInt("xp", 0);
        if (xp < 0) {
            throw new IllegalArgumentException("coffre.prix.xp ne peut pas être négatif");
        }
        long centimes = prix.contains("shcoins", true) ? centimes(prix, "shcoins") : 0;
        return new PrixCoffre(Collections.unmodifiableMap(objets), xp, centimes);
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
            int capacite = capacite(n, numero);
            if (capacite < 1 || capacite > CAPACITE_MAXIMUM) {
                throw new IllegalArgumentException("niveaux." + numero + ".capacite doit aller de 1 à " + CAPACITE_MAXIMUM);
            }
            if (!niveaux.isEmpty() && capacite < niveaux.getLast().capacite()) {
                throw new IllegalArgumentException("niveaux." + numero + ".capacite ne peut pas être plus petite que celle du niveau d'avant");
            }
            niveaux.add(new Niveau(numero, capacite, centimes(n, "cout"), texte(n, "couleur")));
        }
        if (niveaux.isEmpty()) {
            throw new IllegalArgumentException("niveaux : au moins le niveau 1");
        }
        return List.copyOf(niveaux);
    }

    /**
     * Capacité d'un niveau ; un fichier du serveur écrit avant la réserve (niveaux en lignes) prend celle du même niveau
     * dans la copie du jar.
     */
    private static int capacite(ConfigurationSection niveau, int numero) {
        if (niveau.contains("capacite", true)) {
            return niveau.getInt("capacite");
        }
        String cle = "niveaux." + numero + ".capacite";
        try {
            // lue dans le jar même : le socle retire des valeurs par défaut le niveau livré que le serveur écrit aussi
            String livre = FichierYaml.duJar("config.yml");
            if (livre != null && FichierYaml.valeur(FichierYaml.lire("config.yml", livre), cle) instanceof Number capacite) {
                return capacite.intValue();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException(cle + " : valeur absente (copie du jar : " + e.getMessage() + ")", e);
        }
        throw new IllegalArgumentException(cle + " : valeur absente");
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

    /** Une couleur ARGB écrite en 8 chiffres hexadécimaux (opacité, rouge, vert, bleu), par exemple 80303030. */
    private static int couleur(ConfigurationSection c, String cle) {
        String texte = texte(c, cle).trim().replace("#", "");
        if (!texte.matches("[0-9a-fA-F]{8}")) {
            throw new IllegalArgumentException(cle + " : 8 chiffres hexadécimaux attendus (opacité, rouge, vert, bleu), « " + texte + " » lu");
        }
        return (int) Long.parseLong(texte, 16);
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

    private static int zeroOuPlus(ConfigurationSection c, String cle) {
        int valeur = c.getInt(cle);
        if (valeur < 0) {
            throw new IllegalArgumentException(cle + " ne peut pas être négatif");
        }
        return valeur;
    }

    private static int positif(ConfigurationSection c, String cle) {
        int valeur = c.getInt(cle);
        if (valeur <= 0) {
            throw new IllegalArgumentException(cle + " doit être plus grand que 0");
        }
        return valeur;
    }
}
