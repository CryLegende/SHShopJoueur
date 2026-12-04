package org.Cry_Legende.sHShopJoueur.objets;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Donne à chaque objet la clé qui compte pour les shops. La première famille d'objets.yml qui reconnaît l'objet
 * fournit les valeurs de sa clé ; un objet qu'aucune famille ne reconnaît est comparé à l'identique (empreinte de
 * tout l'objet sauf la quantité et les chemins de « ignorer-partout »).
 */
public final class MoteurIdentite {

    /** Niveau d'un Coffre boutique, tel que le plugin l'écrit sur l'objet. */
    public static final String CHEMIN_NIVEAU_COFFRE = "components/minecraft:custom_data/PublicBukkitValues/shshopjoueur:niveau";

    /**
     * Le Coffre boutique, objet du plugin, toujours reconnu avant les familles d'objets.yml : deux coffres du même
     * niveau sont le même objet, quels que soient leur description et les réglages qu'ils gardent d'un shop ramassé.
     */
    public static final RegleFamille COFFRES_BOUTIQUE = new RegleFamille("coffres-boutique", "Coffre boutique",
            Set.of("minecraft:chest"), Map.of(CHEMIN_NIVEAU_COFFRE, "*"), List.of(CHEMIN_NIVEAU_COFFRE));

    private final List<RegleFamille> familles;
    private final Set<String> ignorerPartout;
    private final List<java.util.regex.Pattern> lignesIgnorees;

    public MoteurIdentite(List<RegleFamille> familles, Set<String> ignorerPartout) {
        this(familles, ignorerPartout, List.of());
    }

    public MoteurIdentite(List<RegleFamille> familles, Set<String> ignorerPartout, List<java.util.regex.Pattern> lignesIgnorees) {
        List<RegleFamille> toutes = new ArrayList<>();
        if (familles.stream().noneMatch(f -> f.id().equals(COFFRES_BOUTIQUE.id()))) {
            toutes.add(COFFRES_BOUTIQUE);
        }
        toutes.addAll(familles);
        this.familles = List.copyOf(toutes);
        this.ignorerPartout = Set.copyOf(ignorerPartout);
        this.lignesIgnorees = List.copyOf(lignesIgnorees);
    }

    /**
     * Lit objets.yml. Le séparateur de chemin du YAML devient « | » : les chemins d'objet des conditions peuvent
     * contenir des points (Bukkit.MaxEntities) sans être coupés en sous-sections.
     */
    public static MoteurIdentite charger(Reader lecteur) throws IOException, InvalidConfigurationException {
        YamlConfiguration fichier = new YamlConfiguration();
        fichier.options().pathSeparator('|');
        StringBuilder texte = new StringBuilder();
        try (BufferedReader tampon = new BufferedReader(lecteur)) {
            tampon.lines().forEach(ligne -> texte.append(ligne).append('\n'));
        }
        fichier.loadFromString(texte.toString());
        return lire(fichier);
    }

    /** Lit une configuration déjà chargée ; lève IllegalArgumentException avec la clé à corriger si une famille est incomplète. */
    public static MoteurIdentite lire(ConfigurationSection fichier) {
        List<RegleFamille> familles = new ArrayList<>();
        ConfigurationSection section = fichier.getConfigurationSection("familles");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection f = section.getConfigurationSection(id);
                if (f == null) {
                    throw new IllegalArgumentException("familles." + id + " : section attendue");
                }
                Set<String> materiaux = new LinkedHashSet<>();
                for (String m : f.getStringList("materiaux")) {
                    materiaux.add(m.contains(":") ? m.toLowerCase(Locale.ROOT) : "minecraft:" + m.toLowerCase(Locale.ROOT));
                }
                Map<String, String> conditions = new LinkedHashMap<>();
                ConfigurationSection si = f.getConfigurationSection("si");
                if (si != null) {
                    // Les chemins contiennent des « . » (Bukkit.MaxEntities) : on lit la section sans séparateur de chemin
                    for (Map.Entry<String, Object> entree : si.getValues(false).entrySet()) {
                        conditions.put(entree.getKey(), String.valueOf(entree.getValue()));
                    }
                }
                List<String> identite = f.getStringList("identite");
                if (identite.isEmpty()) {
                    throw new IllegalArgumentException("familles." + id + ".identite : au moins un chemin");
                }
                if (conditions.isEmpty() && materiaux.isEmpty()) {
                    throw new IllegalArgumentException("familles." + id + " : il faut « si » ou « materiaux »");
                }
                Map<String, String> anciens = new LinkedHashMap<>();
                ConfigurationSection anciensChemins = f.getConfigurationSection("anciens-chemins");
                if (anciensChemins != null) {
                    for (Map.Entry<String, Object> entree : anciensChemins.getValues(false).entrySet()) {
                        anciens.put(entree.getKey(), String.valueOf(entree.getValue()));
                    }
                }
                familles.add(new RegleFamille(id, f.getString("nom", id), materiaux, conditions, identite, Map.copyOf(anciens)));
            }
        }
        List<java.util.regex.Pattern> lignes = new ArrayList<>();
        for (String motif : fichier.getStringList("ignorer-lignes")) {
            try {
                lignes.add(java.util.regex.Pattern.compile(motif));
            } catch (java.util.regex.PatternSyntaxException e) {
                throw new IllegalArgumentException("ignorer-lignes : « " + motif + " » n'est pas une expression valable (" + e.getDescription() + ")");
            }
        }
        return new MoteurIdentite(familles, new LinkedHashSet<>(fichier.getStringList("ignorer-partout")), lignes);
    }

    /** Longueur maximale d'une identité (colonne de la base). */
    static final int LONGUEUR_MAX = 190;

    /** Une identité trop longue garde sa famille et son objet, et remplace ses valeurs par leur empreinte. */
    private static String raccourcir(String cle, String famille, String materiau) {
        if (cle.length() <= LONGUEUR_MAX) {
            return cle;
        }
        String debut = famille + '|' + materiau + '|';
        try {
            byte[] hache = java.security.MessageDigest.getInstance("SHA-1")
                    .digest(cle.substring(debut.length()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return debut + '#' + java.util.HexFormat.of().formatHex(hache);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public Identite identifier(FaitsObjet faits) {
        faits = faits.sansLignes(this.lignesIgnorees);
        for (RegleFamille famille : this.familles) {
            if (famille.reconnait(faits)) {
                StringBuilder cle = new StringBuilder(famille.id()).append('|').append(faits.materiau());
                for (String chemin : famille.identite()) {
                    String valeur = famille.valeur(faits, chemin);
                    cle.append('|').append(valeur == null ? "" : valeur);
                }
                return new Identite(raccourcir(cle.toString(), famille.id(), faits.materiau()), famille.id());
            }
        }
        return new Identite("exact|" + faits.materiau() + "|" + faits.empreinte(this.ignorerPartout), null);
    }

    public List<RegleFamille> familles() {
        return this.familles;
    }
}
