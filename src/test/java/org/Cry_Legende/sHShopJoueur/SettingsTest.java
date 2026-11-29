package org.Cry_Legende.sHShopJoueur;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsTest {

    static YamlConfiguration livre() throws Exception {
        try (InputStreamReader r = new InputStreamReader(SettingsTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    @Test
    void sonsDeLaCharte() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals("minecraft:entity.experience_orb.pickup", s.sonValidation().cle().asString());
        assertEquals(0.35f, s.sonValidation().volume());
        assertEquals("minecraft:entity.villager.no", s.sonRefus().cle().asString());
    }

    @Test
    void unSonSansNomEstCoupeEtUnNomInvalideNommeLaCle() throws Exception {
        YamlConfiguration c = livre();
        c.set("sons.clic.son", "");
        assertEquals(null, Settings.lire(c).sonClic().cle());
        c.set("sons.clic.son", "Pas Un Son!");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
        assertTrue(e.getMessage().startsWith("sons.clic.son"), e.getMessage());
    }

    @Test
    void lesSixNiveauxLivres() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals(6, s.niveaux().size());
        assertEquals(new Settings.Niveau(1, 1, 0, "gray"), s.niveau(1));
        assertEquals(new Settings.Niveau(6, 6, 100_000_000L, "red"), s.niveau(6));
    }

    @Test
    void prixDuCoffre() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals(1, s.prixCoffre().objets().get(Material.ECHO_SHARD));
        assertEquals(0, s.prixCoffre().centimes());
    }

    @Test
    void reglagesDeBase() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals("opale", s.serveur());
        assertEquals("shopjoueur_", s.base().prefixe());
        assertEquals(32, s.etiquettesDistance());
        assertEquals(100_000_000_000_000L, s.prixMaxCentimes());
        assertEquals(10_000_000L, s.confirmationCentimes());
        assertTrue(s.ventesPartielles());
        assertTrue(s.rachatPlafonne());
        assertEquals(2, s.ecritureSecondes());
        assertEquals(40, s.balayageTicks());
    }

    @Test
    void unFichierPartielReprendLesValeursLivrees() throws Exception {
        YamlConfiguration partiel = new YamlConfiguration();
        partiel.loadFromString("base-de-donnees:\n  nom: mc_test\n");
        Settings s = Settings.lire(SHShopJoueurConfig.avecDefauts(partiel, livre()));
        assertEquals("mc_test", s.base().nom());
        assertEquals(6, s.niveaux().size());
        assertEquals(new Settings.Niveau(3, 3, 3_000_000L, "aqua"), s.niveau(3));
        assertEquals(1, s.prixCoffre().objets().get(Material.ECHO_SHARD));
    }

    @Test
    void uneListeDuServeurRemplaceCelleDuJarSansMelange() throws Exception {
        YamlConfiguration partiel = new YamlConfiguration();
        partiel.loadFromString("niveaux:\n  1: {lignes: 1, cout: 0, couleur: gray}\n  2: {lignes: 3, cout: 5, couleur: green}\n"
                + "coffre:\n  prix:\n    objets:\n      DIAMOND: 2\n");
        Settings s = Settings.lire(SHShopJoueurConfig.avecDefauts(partiel, livre()));
        assertEquals(2, s.niveaux().size());
        assertEquals(1, s.prixCoffre().objets().size());
        assertEquals(2, s.prixCoffre().objets().get(Material.DIAMOND));
    }

    @Test
    void niveauAvecTropDeLignesRefuse() throws Exception {
        YamlConfiguration c = livre();
        c.set("niveaux.6.lignes", 7);
        assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
    }

    @Test
    void objetInconnuDansLePrixRefuse() throws Exception {
        YamlConfiguration c = livre();
        c.set("coffre.prix.objets.PAS_UN_OBJET", 1);
        assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
    }
}
