package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonObject;
import org.Cry_Legende.socle.noms.FichiersDuJeu;
import org.Cry_Legende.socle.noms.JeuMojang;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Les quatre fichiers de plugins/SHShopJoueur/assets/ : les noms français et anglais des objets, comme les tient le socle
 * ({@link FichiersDuJeu}), et ce que seul le client du jeu sait, l'avance de chaque lettre de la police et l'icône de chaque
 * objet. Quand le serveur change de version du jeu, le plugin les refait tout seul en arrière-plan. On n'y touche pas : les
 * corrections du staff vont dans corrections.yml.
 */
public final class FichiersDuClient {

    private static final String LARGEURS = "largeurs.yml";
    private static final String ICONES = "icones.yml";
    public static final List<String> FICHIERS = List.of(FichiersDuJeu.FRANCAIS, FichiersDuJeu.ANGLAIS, LARGEURS, ICONES);

    private FichiersDuClient() {
    }

    /** Télécharge et refait les fichiers pour la version du serveur. Hors du fil du serveur (quelques secondes). */
    public static void refaire(JavaPlugin plugin) throws IOException, InterruptedException {
        String version = FichiersDuJeu.versionDuServeur();
        Path dossier = FichiersDuJeu.dossier(plugin);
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
                Map<String, String> fichiers = new LinkedHashMap<>(FichiersDuJeu.noms(version, francais, anglais));
                fichiers.putAll(policeEtIcones(version, zip));
                JeuMojang.ecrire(dossier, fichiers, version);
            }
        } finally {
            Files.deleteIfExists(client);
        }
    }

    /** Largeurs des lettres et icônes des objets, d'après le client du jeu. */
    static Map<String, String> policeEtIcones(String version, ZipFile client) throws IOException {
        return Map.of(LARGEURS, PoliceEtIcones.largeursYaml(client,
                        "# Avance en pixels de chaque lettre de la police du jeu (" + version + "), lettre comprise l'espace qui suit.\n"
                                + "# Une lettre absente compte pour « autre » (police unifont). En gras : un pixel de plus.\n"
                                + "# Refait par le plugin quand le serveur change de version du jeu : ne pas modifier ici.\n"),
                ICONES, PoliceEtIcones.iconesYaml(client,
                        "# Icône de chaque objet sur les étiquettes : atlas du jeu (items ou blocks) et sprite (" + version + ").\n"
                                + "# Refait par le plugin quand le serveur change de version du jeu : ne pas modifier ici, les corrections"
                                + " vont dans corrections.yml.\n"));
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
}
