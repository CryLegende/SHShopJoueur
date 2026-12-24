package org.Cry_Legende.sHShopJoueur.objets;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * La police et les icônes que le plugin refait à chaque version du jeu, d'après un client installé sur ce poste (sauté s'il
 * n'y en a pas). Avec le client de la version livrée, les fichiers sont ceux du jar ; avec le précédent, tout ce qu'il
 * donne est encore dans les fichiers livrés : une version du jeu ajoute des objets.
 */
class FichiersDuClientTest {

    private static String livre(String fichier) throws IOException {
        try (InputStream in = FichiersDuClientTest.class.getResourceAsStream("/assets/" + fichier)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<String> corps(String texte) {
        return texte.lines().filter(l -> !l.startsWith("#")).toList();
    }

    /** Les fichiers propres au plugin et les noms du socle sont ceux de la même version du jeu. */
    @Test
    void uneSeuleVersionLivree() throws IOException {
        String version = livre("version").strip();
        for (String f : FichiersDuClient.FICHIERS) {
            assertTrue(livre(f).lines().findFirst().orElse("").contains("(" + version + ")"), f + " : une autre version que " + version);
        }
    }

    @Test
    void memesFichiersQueCeuxDuJar() throws IOException {
        String appdata = System.getenv("APPDATA");
        assumeTrue(appdata != null);
        Path versions = Path.of(appdata, ".minecraft", "versions");
        String livree = livre("version").strip();
        for (String version : List.of(livree, "26.3")) {
            Path jar = versions.resolve(version).resolve(version + ".jar");
            if (!Files.exists(jar)) {
                continue;
            }
            try (ZipFile client = new ZipFile(jar.toFile())) {
                for (Map.Entry<String, String> f : FichiersDuClient.policeEtIcones(version, client).entrySet()) {
                    List<String> dansLeJar = corps(livre(f.getKey()));
                    List<String> refait = corps(f.getValue());
                    if (version.equals(livree)) {
                        assertEquals(dansLeJar, refait, f.getKey());
                    } else {
                        assertTrue(refait.size() > 10, f.getKey());
                        assertTrue(dansLeJar.containsAll(refait), f.getKey());
                    }
                }
            }
            return;
        }
        assumeTrue(false, "aucun client du jeu sur ce poste");
    }
}
