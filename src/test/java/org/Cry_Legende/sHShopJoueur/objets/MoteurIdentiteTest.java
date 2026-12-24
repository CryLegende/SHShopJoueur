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
            org.bukkit.configuration.file.YamlConfiguration objets = new org.bukkit.configuration.file.YamlConfiguration();
            objets.options().pathSeparator('|');
            objets.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return MoteurIdentite.lire(objets);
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
    void unBatonDeVenteGardeSonIdentiteEnPassantAuFormatDeLaBoutique() {
        FaitsObjet ancien = FaitsObjet.depuis(JsonParser.parseString("{\"id\":\"minecraft:golden_hoe\",\"count\":1,\"components\":"
                + "{\"minecraft:custom_data\":\"{\\\"tool-type\\\":\\\"sellstick_box2\\\",\\\"tool-uses\\\":25}\"}}").getAsJsonObject());
        FaitsObjet nouveau = FaitsObjet.depuis(JsonParser.parseString("{\"id\":\"minecraft:golden_hoe\",\"count\":1,\"components\":"
                + "{\"minecraft:custom_data\":\"{PublicBukkitValues:{\\\"shshop:apparence\\\":-12,\\\"shshop:baton\\\":\\\"sellstick_box2\\\","
                + "\\\"shshop:utilisations\\\":25}}\",\"minecraft:enchantment_glint_override\":true}}").getAsJsonObject());
        FaitsObjet entame = FaitsObjet.depuis(JsonParser.parseString("{\"id\":\"minecraft:golden_hoe\",\"count\":1,\"components\":"
                + "{\"minecraft:custom_data\":\"{PublicBukkitValues:{\\\"shshop:baton\\\":\\\"sellstick_box2\\\",\\\"shshop:utilisations\\\":24}}\"}}")
                .getAsJsonObject());
        Identite a = this.moteur.identifier(ancien);
        Identite n = this.moteur.identifier(nouveau);
        assertEquals("sellsticks", n.famille());
        assertEquals("sellsticks|minecraft:golden_hoe|sellstick_box2|25", n.cle());
        assertEquals(n.cle(), a.cle(), "l'ancien bâton et le bâton de la boutique sont le même objet pour un shop");
        assertNotEquals(n.cle(), this.moteur.identifier(entame).cle(), "les utilisations restantes comptent");
    }

    @Test
    void unCoffreBoutiqueSeReconnaitASonNiveau() {
        Identite trois = id("coffre-boutique-3");
        assertEquals("coffres-boutique", trois.famille());
        assertEquals("coffres-boutique|minecraft:chest|3", trois.cle());
        // les réglages gardés d'un shop ramassé et une description d'avant ne changent rien
        assertEquals(trois.cle(), id("coffre-boutique-3-reglages").cle());
        assertEquals(trois.cle(), id("coffre-boutique-3-ancienne-description").cle());
        assertNotEquals(trois.cle(), id("coffre-boutique-5").cle());
        // un coffre du jeu n'est pas un Coffre boutique
        assertNull(id("coffre-ordinaire").famille());
    }

    @Test
    void leCoffreBoutiquePasseAvantLesFamillesDuFichier() {
        MoteurIdentite sansFichier = new MoteurIdentite(java.util.List.of(), java.util.Set.of());
        assertEquals("coffres-boutique", sansFichier.familles().getFirst().id());
        assertEquals("coffres-boutique|minecraft:chest|5", sansFichier.identifier(f("coffre-boutique-5")).cle());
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
    void coffreAmelioreAncienEtActuelSontLeMemeObjet() {
        String petit = "coffres-ameliores|minecraft:chest|petit";
        assertEquals(petit, id("coffre-ameliore-petit-shcoffres").cle());
        assertEquals(petit, id("coffre-ameliore-petit").cle());
        assertEquals(petit, id("coffre-ameliore-petit-mixte").cle());
        assertEquals("coffres-ameliores|minecraft:chest|grand", id("coffre-ameliore-grand-shcoffres").cle());
        assertEquals(id("coffre-ameliore-grand").cle(), id("coffre-ameliore-grand-shcoffres").cle());
        assertNull(id("coffre-ordinaire").famille());
    }

    @Test
    void bonsAncienMixteEtActuelSontLeMemeObjet() {
        String spawner = "bons|minecraft:ender_chest|mysteryspawner1";
        // le bon actuel, sur la marque de SHVouchers
        assertEquals("bons", id("bon-mystere-1-shvouchers").famille());
        assertEquals(spawner, id("bon-mystere-1-shvouchers").cle());
        // les bons pas encore remplacés, sur leur marque d'avant : même objet
        assertEquals(spawner, id("bon-mystere-1-actuel").cle());
        assertEquals(spawner, id("bon-mystere-1").cle());
        assertEquals(spawner, id("bon-mystere-1-admin").cle());
        // un autre bon reste un autre objet
        assertEquals("bons|minecraft:ender_chest|mysteryspawner2", id("bon-mystere-2-shvouchers").cle());
        // la marque à la racine des données (bons les plus anciens) n'est plus lue : SHVouchers les convertit
        assertNull(id("bon-mystere-1-ancien").famille());
        assertNull(id("bon-mystere-2").famille());
    }

    /** rachat-interdit livré : il vise le bon actuel, et le bon pas encore remplacé avec lui. */
    @Test
    void rachatInterditViseLeBonActuelEtLAncien() throws Exception {
        org.bukkit.configuration.file.YamlConfiguration c;
        try (InputStream in = MoteurIdentiteTest.class.getResourceAsStream("/config.yml")) {
            c = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        org.Cry_Legende.sHShopJoueur.Settings s = org.Cry_Legende.sHShopJoueur.Settings.lire(c);
        assertTrue(s.rachatInterdit(id("bon-mystere-1-shvouchers").cle()));
        assertTrue(s.rachatInterdit(id("bon-mystere-1-actuel").cle()));
        assertTrue(s.rachatInterdit(id("bon-mystere-2-shvouchers").cle()));
    }

    @Test
    void ancresAncienneEtActuelleSontLeMemeObjet() {
        assertEquals("ancres|minecraft:respawn_anchor|1", id("ancre").cle());
        assertEquals(id("ancre").cle(), id("ancre-ancienne").cle());
        // une ancre du jeu n'est pas une ancre de téléportation
        assertNull(id("ancre-vanille").famille());
    }

    @Test
    void boulesDeNeigeParLaMarqueDuPlugin() {
        assertEquals("boules-de-neige|minecraft:snowball|1", id("boule-neige").cle());
        assertEquals(id("boule-neige").cle(), id("boule-neige-autre-texte").cle());
    }

    @Test
    void usureHeriteeRetireeDonneLaFeveNormale() {
        FaitsObjet normale = f("cacao");
        FaitsObjet usee = f("cacao-usure");
        assertNotEquals(this.moteur.identifier(normale).cle(), this.moteur.identifier(usee).cle());
        assertEquals(this.moteur.identifier(normale).cle(), this.moteur.identifier(usee.sansComposant("minecraft:damage")).cle());
        assertEquals("exact|minecraft:cocoa_beans|07b2f5900d4f9cb1d0991fb2bff126b2a869c775",
                this.moteur.identifier(usee.sansComposant("minecraft:damage")).cle());
        // sans le composant, l'objet est rendu tel quel
        assertTrue(normale.sansComposant("minecraft:damage") == normale);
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
        assertTrue(longue1.cle().startsWith("bons|minecraft:paper|"), longue1.cle());
        assertNotEquals(longue1.cle(), longue2.cle());
        assertEquals(longue1.cle(), this.moteur.identifier(bon("x".repeat(300))).cle());
        assertEquals("bons|minecraft:paper|court", this.moteur.identifier(bon("court")).cle());
    }

    /**
     * La ligne « 1000 Niv. d'île » que SHLoreValue affiche (et qu'un passage en créatif a parfois gardée pour de vrai)
     * ne fait pas un autre objet ; une autre ligne de description, si.
     */
    @Test
    void laLigneDeValeurDIleNeFaitPasUnAutreObjet() {
        String nu = this.moteur.identifier(oeuf()).cle();
        assertEquals(nu, this.moteur.identifier(oeuf("1000 Niv. d'île")).cle());
        assertEquals(nu, this.moteur.identifier(oeuf("1 500 Niv. d'île")).cle());
        assertNotEquals(nu, this.moteur.identifier(oeuf("Œuf du premier dragon")).cle());
        assertEquals(this.moteur.identifier(oeuf("Œuf du premier dragon")).cle(),
                this.moteur.identifier(oeuf("Œuf du premier dragon", "1000 Niv. d'île")).cle());
    }

    /** Un œuf de dragon, avec ces lignes de description (grises, comme celles de SHLoreValue). */
    static FaitsObjet oeuf(String... lignes) {
        StringBuilder lore = new StringBuilder();
        for (String ligne : lignes) {
            lore.append(lore.isEmpty() ? "" : ",").append("{\"text\":\"\",\"extra\":[{\"text\":\"").append(ligne)
                    .append("\",\"color\":\"dark_gray\",\"italic\":false}]}");
        }
        String json = "{\"id\":\"minecraft:dragon_egg\",\"count\":1" + (lignes.length == 0 ? "" : ",\"components\":{\"minecraft:lore\":[" + lore + "]}") + "}";
        return FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
    }

    static FaitsObjet bon(String valeur) {
        String json = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_data\":"
                + "\"{PublicBukkitValues:{\\\"crazyvouchers:crazyvouchers_voucher_item\\\":\\\"" + valeur + "\\\"}}\"}}";
        return FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
    }
}
