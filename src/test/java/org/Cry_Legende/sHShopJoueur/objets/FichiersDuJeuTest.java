package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Les fichiers que le plugin refait à chaque version du jeu, d'après le client 26.3 installé sur ce poste (sauté s'il n'y
 * est pas) : police, icônes et anglais sont ceux livrés dans le jar ; le français suit la traduction que Mojang met à
 * jour à part, seule sa forme est vérifiée.
 */
class FichiersDuJeuTest {

    static String corps(String texte) {
        return texte.lines().filter(l -> !l.startsWith("#")).collect(Collectors.joining("\n"));
    }

    @Test
    void memesFichiersQueCeuxDuJar() throws Exception {
        String appdata = System.getenv("APPDATA");
        assumeTrue(appdata != null);
        Path mc = Path.of(appdata, ".minecraft");
        Path jar = mc.resolve("versions/26.3/26.3.jar");
        assumeTrue(Files.exists(jar));
        JsonObject version = JsonParser.parseString(Files.readString(mc.resolve("versions/26.3/26.3.json"))).getAsJsonObject();
        JsonObject index = JsonParser.parseString(Files.readString(mc.resolve("assets/indexes/"
                + version.getAsJsonObject("assetIndex").get("id").getAsString() + ".json"))).getAsJsonObject();
        String hash = index.getAsJsonObject("objects").getAsJsonObject("minecraft/lang/fr_fr.json").get("hash").getAsString();
        byte[] francais = Files.readAllBytes(mc.resolve("assets/objects/" + hash.substring(0, 2) + "/" + hash));
        try (ZipFile client = new ZipFile(jar.toFile())) {
            byte[] anglais;
            try (InputStream in = client.getInputStream(client.getEntry("assets/minecraft/lang/en_us.json"))) {
                anglais = in.readAllBytes();
            }
            Map<String, String> fichiers = FichiersDuJeu.generer("26.3", francais, anglais, client);
            for (String f : List.of("largeurs.yml", "icones.yml", "noms-anglais.yml")) {
                try (InputStream livre = getClass().getResourceAsStream("/assets/" + f)) {
                    assertEquals(corps(new String(livre.readAllBytes(), StandardCharsets.UTF_8)), corps(fichiers.get(f)), f);
                }
            }
            NomsObjets noms = NomsObjets.charger(new java.io.StringReader(fichiers.get("noms.yml")));
            assertEquals("Terre", noms.objet("dirt"));
            assertEquals("Raccommodage", noms.enchantement("mending"));
        }
    }
}
