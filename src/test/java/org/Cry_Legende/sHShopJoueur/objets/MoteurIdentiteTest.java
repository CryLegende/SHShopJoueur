package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoteurIdentiteTest {

    private final MoteurIdentite moteur = moteurLivre();

    static MoteurIdentite moteurLivre() {
        try (InputStream in = MoteurIdentiteTest.class.getResourceAsStream("/objets.yml")) {
            return MoteurIdentite.charger(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static FaitsObjet f(String nom) {
        try (InputStream in = MoteurIdentiteTest.class.getResourceAsStream("/objets/" + nom + ".json")) {
            return FaitsObjet.depuis(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception e) {
            throw new IllegalStateException(nom, e);
        }
    }

    Identite id(String nom) {
        return this.moteur.identifier(f(nom));
    }

    @Test
    void cleMalgreUneNouvelleDescription() {
        assertEquals(id("cle-legendaire").cle(), id("cle-legendaire-lore-modifiee").cle());
        assertEquals("cles", id("cle-legendaire").famille());
    }

    @Test
    void deuxClesDifferentes() {
        assertNotEquals(id("cle-legendaire").cle(), id("cle-autre").cle());
    }

    @Test
    void luckyBlocksParCouleur() {
        assertNotEquals(id("lucky-jaune").cle(), id("lucky-violet").cle());
        assertEquals("lucky-blocks", id("lucky-jaune").famille());
    }

    @Test
    void fiolesDeMemeValeurReunies() {
        assertEquals(id("fiole-1000-a").cle(), id("fiole-1000-b").cle());
    }

    @Test
    void chequesParValeur() {
        assertNotEquals(id("cheque-9595").cle(), id("cheque-969").cle());
    }

    @Test
    void spawnersParCreature() {
        assertEquals(id("spawner-blaze-a").cle(), id("spawner-blaze-b").cle());
        assertNotEquals(id("spawner-blaze-a").cle(), id("spawner-autre").cle());
    }

    @Test
    void coffresAmeliorsParType() {
        assertNotEquals(id("coffre-ameliore-petit").cle(), id("coffre-ameliore-grand").cle());
    }

    @Test
    void sellsticksParTypeEtUtilisations() {
        assertNotEquals(id("sellstick-box3-75").cle(), id("sellstick-box2-20").cle());
    }

    @Test
    void bonsParIdentifiant() {
        assertEquals(id("bon-mystere-1").cle(), id("bon-mystere-1-admin").cle());
        assertNotEquals(id("bon-mystere-1").cle(), id("bon-mystere-2").cle());
    }

    @Test
    void objetSimpleIdentiqueQuelleQueSoitLaQuantite() {
        assertEquals(id("terre").cle(), id("terre-64").cle());
        assertNull(id("terre").famille());
    }

    @Test
    void objetRenommeNEstPasLObjetSimple() {
        assertNotEquals(id("terre").cle(), id("terre-renommee").cle());
    }

    /** Un livre à 13 % de réussite ne passe pas pour le même livre à 87 %. */
    @Test
    void livresDEnchantementSelonLeursTaux() {
        assertNotEquals(id("livre-ae-a").cle(), id("livre-ae-b").cle());
        assertEquals("livres-enchantements", id("livre-ae-a").famille());
        assertEquals("livres-enchantements", id("livre-ae-b").famille());
    }

    /** Une identité tient toujours dans la colonne de la base (190 caractères), même avec une très longue valeur. */
    @Test
    void identiteTropLongueRaccourcieSansSeConfondre() {
        Identite longue1 = this.moteur.identifier(bon("x".repeat(300)));
        Identite longue2 = this.moteur.identifier(bon("x".repeat(299) + "y"));
        assertTrue(longue1.cle().length() <= 190, longue1.cle());
        assertTrue(longue1.cle().startsWith("bons-crazyvouchers|minecraft:paper|"), longue1.cle());
        assertNotEquals(longue1.cle(), longue2.cle());
        assertEquals(longue1.cle(), this.moteur.identifier(bon("x".repeat(300))).cle());
        assertEquals("bons-crazyvouchers|minecraft:paper|court", this.moteur.identifier(bon("court")).cle());
    }

    static FaitsObjet bon(String valeur) {
        String json = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_data\":"
                + "\"{PublicBukkitValues:{\\\"crazyvouchers:crazyvouchers_voucher_item\\\":\\\"" + valeur + "\\\"}}\"}}";
        return FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
    }
}
