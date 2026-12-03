package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Les fichiers de plugins/SHShopJoueur/assets/ : noms français et anglais des objets, avance de chaque lettre de la police
 * et icône de chaque objet, tirés des fichiers du jeu de la version du serveur (fichier « version » du dossier). Quand le
 * serveur change de version du jeu, le plugin les refait tout seul en arrière-plan : français et client du jeu téléchargés
 * chez Mojang, anglais lu dans le serveur. En attendant, ou si Mojang ne répond pas, il garde ceux qu'il a (nouvel essai au
 * démarrage suivant). Le jar en livre une copie pour le premier démarrage. On n'y touche pas : les corrections du staff vont
 * dans corrections.yml.
 */
public final class FichiersDuJeu {

    public static final List<String> FICHIERS = List.of("noms.yml", "noms-anglais.yml", "largeurs.yml", "icones.yml");
    private static final String NE_PAS_MODIFIER = "# Refait par le plugin quand le serveur change de version du jeu : ne pas modifier ici, les corrections"
            + " vont dans corrections.yml.\n";

    private FichiersDuJeu() {
    }

    public static Path dossier(JavaPlugin plugin) {
        return plugin.getDataFolder().toPath().resolve("assets");
    }

    /** Version du jeu du serveur (« 26.3 »). */
    public static String versionDuServeur() {
        return Bukkit.getMinecraftVersion();
    }

    /**
     * Au démarrage, avant la lecture : un dossier sans version (ou à qui il manque un fichier) reçoit les copies du jar et
     * leur version.
     */
    public static void preparer(JavaPlugin plugin) throws IOException {
        Path dossier = dossier(plugin);
        boolean manque = JeuMojang.versionEnPlace(dossier) == null;
        for (String f : FICHIERS) {
            manque |= !Files.exists(dossier.resolve(f));
        }
        if (!manque) {
            return;
        }
        Map<String, String> copies = new LinkedHashMap<>();
        for (String f : FICHIERS) {
            copies.put(f, ressource(plugin, "assets/" + f));
        }
        JeuMojang.ecrire(dossier, copies, ressource(plugin, "assets/" + JeuMojang.FICHIER_VERSION).trim());
    }

    /** Les fichiers en place viennent d'une autre version du jeu que celle du serveur. */
    public static boolean aRefaire(JavaPlugin plugin) {
        return !versionDuServeur().equals(JeuMojang.versionEnPlace(dossier(plugin)));
    }

    /** Télécharge et refait les fichiers pour la version du serveur. Hors du fil du serveur (quelques secondes). */
    public static void refaire(JavaPlugin plugin) throws IOException, InterruptedException {
        String version = versionDuServeur();
        Path dossier = dossier(plugin);
        JeuMojang mojang = new JeuMojang(plugin.getName());
        JsonObject description = mojang.version(version);
        byte[] francais = mojang.langue(description, "fr_fr");
        Path client = dossier.resolve(".client-" + version + ".jar");
        try {
            mojang.client(description, client);
            try (ZipFile zip = new ZipFile(client.toFile())) {
                byte[] anglais = JeuMojang.anglaisDuServeur();
                if (anglais == null) {
                    anglais = entree(zip, "assets/minecraft/lang/en_us.json");
                }
                JeuMojang.ecrire(dossier, generer(version, francais, anglais, zip), version);
            }
        } finally {
            Files.deleteIfExists(client);
        }
    }

    /** Le contenu des quatre fichiers, d'après les fichiers de langue et le client du jeu. */
    static Map<String, String> generer(String version, byte[] francais, byte[] anglais, ZipFile client) throws IOException {
        Map<String, String> fichiers = new LinkedHashMap<>();
        fichiers.put("noms.yml", JeuMojang.nomsYaml(francais,
                "# Noms français des objets du jeu (" + version + "), tirés des fichiers du jeu.\n" + NE_PAS_MODIFIER));
        fichiers.put("noms-anglais.yml", JeuMojang.nomsYaml(anglais,
                "# Noms anglais des objets du jeu (" + version + "), tirés des fichiers du jeu.\n" + NE_PAS_MODIFIER));
        fichiers.put("largeurs.yml", PoliceEtIcones.largeursYaml(client,
                "# Avance en pixels de chaque lettre de la police du jeu (" + version + "), lettre comprise l'espace qui suit.\n"
                        + "# Une lettre absente compte pour « autre » (police unifont). En gras : un pixel de plus.\n"
                        + "# Refait par le plugin quand le serveur change de version du jeu : ne pas modifier ici.\n"));
        fichiers.put("icones.yml", PoliceEtIcones.iconesYaml(client,
                "# Icône de chaque objet sur les étiquettes : atlas du jeu (items ou blocks) et sprite (" + version + ").\n"
                        + NE_PAS_MODIFIER));
        return fichiers;
    }

    private static byte[] entree(ZipFile zip, String chemin) throws IOException {
        ZipEntry e = zip.getEntry(chemin);
        if (e == null) {
            throw new IOException(chemin + " absent du client du jeu");
        }
        try (InputStream in = zip.getInputStream(e)) {
            return in.readAllBytes();
        }
    }

    private static String ressource(JavaPlugin plugin, String chemin) throws IOException {
        try (InputStream in = plugin.getResource(chemin)) {
            if (in == null) {
                throw new IOException(chemin + " absent du jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
