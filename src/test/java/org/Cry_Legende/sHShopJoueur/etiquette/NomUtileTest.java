package org.Cry_Legende.sHShopJoueur.etiquette;

import com.google.gson.JsonParser;
import org.Cry_Legende.sHShopJoueur.objets.FaitsObjet;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le nom qu'affiche l'étiquette : nom du plugin avec ses couleurs, ou nom utile en français. */
class NomUtileTest {

    static FaitsObjet fixture(String nom) {
        try (InputStream in = NomUtileTest.class.getResourceAsStream("/objets/" + nom + ".json")) {
            return FaitsObjet.depuis(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception e) {
            throw new IllegalStateException(nom, e);
        }
    }

    static FaitsObjet json(String json) {
        return FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
    }

    static String texte(List<Segment> segments) {
        StringBuilder s = new StringBuilder();
        segments.forEach(seg -> s.append(seg.texte()));
        return s.toString();
    }

    static List<Segment> nom(FaitsObjet faits, boolean reconnu) {
        return NomUtile.de(faits, AssetsTest.NOMS, reconnu);
    }

    @Test
    void unCoffreBoutiqueDitSonNiveau() {
        List<Segment> segments = nom(fixture("coffre-boutique-3-reglages"), true);
        assertEquals("Coffre boutique III", texte(segments));
        assertEquals("gold", segments.getLast().couleur());
        assertEquals("Coffre boutique V", texte(nom(fixture("coffre-boutique-5"), true)));
        assertEquals("Coffre", texte(nom(fixture("coffre-ordinaire"), false)));
    }

    @Test
    void unObjetDuJeuPrendSonNomFrancais() {
        assertEquals("Terre", texte(nom(fixture("terre"), false)));
        assertEquals("white", nom(fixture("terre"), false).getFirst().couleur());
    }

    @Test
    void unNomDePluginGardeSesCouleurs() {
        List<Segment> spawner = nom(fixture("spawner-blaze-a"), true);
        assertEquals("Spawner à Blaze", texte(spawner));
        assertTrue(spawner.stream().anyMatch(s -> s.texte().equals("Blaze") && s.couleur().equals("yellow")));
        assertEquals("gold", nom(fixture("cle-legendaire"), true).getFirst().couleur());
    }

    @Test
    void unObjetRenommeParUnJoueurPorteUnCrayon() {
        assertEquals("Clé Légendaire ✎", texte(nom(fixture("terre-renommee"), false)));
        assertTrue(!texte(nom(fixture("cle-legendaire"), true)).contains("✎"));
    }

    @Test
    void unLivreEnchanteMontreSonEnchantement() {
        assertEquals("Raccommodage", texte(nom(json("{\"id\":\"minecraft:enchanted_book\",\"count\":1,\"components\":"
                + "{\"minecraft:stored_enchantments\":{\"minecraft:mending\":1}}}"), false)));
        assertEquals("Tranchant V", texte(nom(json("{\"id\":\"minecraft:enchanted_book\",\"count\":1,\"components\":"
                + "{\"minecraft:stored_enchantments\":{\"minecraft:sharpness\":5}}}"), false)));
    }

    @Test
    void unePotionMontreSonEffet() {
        assertEquals("Potion de rapidité", texte(nom(json("{\"id\":\"minecraft:potion\",\"count\":1,\"components\":"
                + "{\"minecraft:potion_contents\":{\"potion\":\"minecraft:swiftness\"}}}"), false)));
    }

    @Test
    void unSpawnerSansNomMontreSaCreature() {
        List<Segment> nom = nom(json("{\"id\":\"minecraft:spawner\",\"count\":1,\"components\":{\"minecraft:block_entity_data\":"
                + "\"{SpawnData:{entity:{id:\\\"minecraft:skeleton\\\"}},id:\\\"minecraft:mob_spawner\\\"}\"}}"), false);
        assertEquals("Spawner à Squelette", texte(nom));
        assertTrue(nom.stream().anyMatch(s -> s.texte().equals("Squelette") && s.couleur().equals("yellow")));
    }

    @Test
    void uneCouleurTropSombrePourLeBoisEstEclaircie() {
        List<Segment> nom = nom(json("{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_name\":"
                + "{\"text\":\"Bon noir\",\"color\":\"black\",\"italic\":false}}}"), true);
        assertEquals("gray", nom.getFirst().couleur());
    }
}
