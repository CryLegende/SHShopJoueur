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

    /**
     * Un fichier du serveur, la copie du jar en valeurs par défaut, comme les rend FichierConfig : dans une section de contenu,
     * l'entrée du jar que le serveur écrit aussi n'y est plus, celles qu'il n'a pas y restent.
     */
    static YamlConfiguration avecDefauts(YamlConfiguration serveur, YamlConfiguration livre) {
        for (String chemin : livre.getKeys(true)) {
            if ((chemin.startsWith("niveaux.") || chemin.startsWith("coffre.prix.")) && serveur.isSet(chemin)) {
                livre.set(chemin, null);
            }
        }
        serveur.setDefaults(livre);
        return serveur;
    }

    /** Limite de shops par île : éteinte dans le fichier livré, texte lu sans les espaces autour. */
    @Test
    void limiteDeShopsParIle() throws Exception {
        YamlConfiguration c = livre();
        assertEquals("", Settings.lire(c).limiteShopsParIle());
        c.set("limites.shops-par-ile", "  %example_value%  ");
        assertEquals("%example_value%", Settings.lire(c).limiteShopsParIle());
    }

    /** Un fichier du serveur d'avant ces réglages : 5 alertes de 30 jours, et le résumé d'absence reste dans le chat. */
    @Test
    void alertesEtResumeDAbsence() throws Exception {
        YamlConfiguration ancien = new YamlConfiguration();
        ancien.loadFromString("serveur: opale\n");
        Settings s = Settings.lire(avecDefauts(ancien, livre()));
        assertEquals(new Settings.Alertes(5, 30L * 24 * 3600 * 1000, 5), s.alertes());
        assertTrue(s.absenceMessage());
        ancien.set("absence.message", false);
        ancien.set("alertes-objets.maximum", 0);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(ancien));
        assertTrue(e.getMessage().startsWith("alertes-objets.maximum"), e.getMessage());
        ancien.set("alertes-objets.maximum", 2);
        assertEquals(false, Settings.lire(ancien).absenceMessage());
        assertEquals(2, Settings.lire(ancien).alertes().maximum());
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

    /** Les pancartes du stand : même format que ses blocs, une valeur fausse nomme sa clé. */
    @Test
    void pancartesDuStand() throws Exception {
        YamlConfiguration c = livre();
        assertTrue(Settings.lire(c).standPancartes().isEmpty());
        c.set("stand.pancartes", java.util.List.of("spawn, -52, -13, -6"));
        assertEquals(java.util.Set.of("spawn,-52,-13,-6"), Settings.lire(c).standPancartes());
        c.set("stand.pancartes", java.util.List.of("spawn, -52, -13"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
        assertTrue(e.getMessage().startsWith("stand.pancartes"), e.getMessage());
    }

    /** Le fond gris de la visée : opacité puis rouge, vert, bleu ; une valeur fausse nomme la clé. */
    @Test
    void fondDeLaViseeEnHexadecimal() throws Exception {
        YamlConfiguration c = livre();
        assertEquals(0x80000000, Settings.lire(c).fondVisee());
        c.set("etiquettes.fond-visee", "#00000000");
        assertEquals(0, Settings.lire(c).fondVisee());
        c.set("etiquettes.fond-visee", "C0101010");
        assertEquals(0xC0101010, Settings.lire(c).fondVisee());
        c.set("etiquettes.fond-visee", "gris");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
        assertTrue(e.getMessage().contains("etiquettes.fond-visee"), e.getMessage());
    }

    @Test
    void lesSixNiveauxLivres() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals(6, s.niveaux().size());
        assertEquals(new Settings.Niveau(1, 192, 0, "gray"), s.niveau(1));
        assertEquals(new Settings.Niveau(6, 17280, 100_000_000L, "red"), s.niveau(6));
    }

    /** Un Coffre boutique coûte 500 points d'expérience (Cry, 2026-11-30), plus d'éclat d'écho. */
    @Test
    void prixDuCoffre() throws Exception {
        Settings s = Settings.lire(livre());
        assertTrue(s.prixCoffre().objets().isEmpty());
        assertEquals(500, s.prixCoffre().xp());
        assertEquals(0, s.prixCoffre().centimes());
    }

    /** Le premier Coffre boutique est offert à 4 h de jeu, la permission des collections (Cry, 2026-12-02). */
    @Test
    void premierCoffreOffertApresQuatreHeures() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals(new Settings.PremierOffert(true, "thesearch.search.*"), s.premierOffert());
    }

    /** Un prix écrit par le serveur remplace tout le prix du jar : pas d'XP ajoutée à des objets demandés. */
    @Test
    void unPrixDuServeurNeSeMelangePasAuPrixLivre() throws Exception {
        YamlConfiguration partiel = new YamlConfiguration();
        partiel.loadFromString("coffre:\n  prix:\n    objets:\n      ECHO_SHARD: 1\n    shcoins: 0\n");
        Settings s = Settings.lire(avecDefauts(partiel, livre()));
        assertEquals(1, s.prixCoffre().objets().get(Material.ECHO_SHARD));
        assertEquals(0, s.prixCoffre().xp());
    }

    @Test
    void reglagesDeBase() throws Exception {
        Settings s = Settings.lire(livre());
        assertEquals("opale", s.serveur());
        assertEquals("shopjoueur_", s.base().prefixe());
        assertEquals(32, s.etiquettesDistance());
        assertEquals(100_000_000_000_000L, s.prixMaxCentimes());
        assertEquals(10_000_000L, s.confirmationCentimes());
        assertTrue(s.rachatPlafonne());
        assertEquals(2, s.ecritureSecondes());
        assertEquals(40, s.balayageTicks());
    }

    @Test
    void unFichierPartielReprendLesValeursLivrees() throws Exception {
        YamlConfiguration partiel = new YamlConfiguration();
        partiel.loadFromString("base-de-donnees:\n  nom: mc_test\n");
        Settings s = Settings.lire(avecDefauts(partiel, livre()));
        assertEquals("mc_test", s.base().nom());
        assertEquals(6, s.niveaux().size());
        assertEquals(new Settings.Niveau(3, 1728, 3_000_000L, "aqua"), s.niveau(3));
        assertEquals(192, s.niveau(1).capacite());
        assertEquals(3456, s.niveau(4).capacite());
        assertEquals(17280, s.niveau(6).capacite());
        assertEquals(500, s.prixCoffre().xp());
    }

    @Test
    void uneListeDuServeurRemplaceCelleDuJarSansMelange() throws Exception {
        YamlConfiguration partiel = new YamlConfiguration();
        partiel.loadFromString("niveaux:\n  1: {capacite: 100, cout: 0, couleur: gray}\n  2: {capacite: 300, cout: 5, couleur: green}\n"
                + "coffre:\n  prix:\n    objets:\n      DIAMOND: 2\n");
        Settings s = Settings.lire(avecDefauts(partiel, livre()));
        assertEquals(2, s.niveaux().size());
        assertEquals(1, s.prixCoffre().objets().size());
        assertEquals(2, s.prixCoffre().objets().get(Material.DIAMOND));
    }

    /** Un fichier du serveur écrit avant la réserve (niveaux en lignes) prend la capacité du jar pour chaque niveau. */
    @Test
    void unNiveauDuServeurSansCapacitePrendCelleDuJar() throws Exception {
        YamlConfiguration ancien = new YamlConfiguration();
        ancien.loadFromString("niveaux:\n  1: {lignes: 1, cout: 0, couleur: gray}\n  2: {lignes: 2, cout: 5, couleur: green}\n");
        Settings s = Settings.lire(avecDefauts(ancien, livre()));
        assertEquals(2, s.niveaux().size());
        assertEquals(192, s.niveau(1).capacite());
        assertEquals(576, s.niveau(2).capacite());
        assertEquals(500, s.niveau(2).coutCentimes());
    }

    @Test
    void uneCapaciteNulleEstRefusee() throws Exception {
        YamlConfiguration c = livre();
        c.set("niveaux.1.capacite", 0);
        assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
    }

    @Test
    void uneCapacitePlusPetiteQueLeNiveauDAvantEstRefusee() throws Exception {
        YamlConfiguration c = livre();
        c.set("niveaux.3.capacite", 100);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
        assertTrue(e.getMessage().contains("niveaux.3.capacite"), e.getMessage());
    }

    @Test
    void objetInconnuDansLePrixRefuse() throws Exception {
        YamlConfiguration c = livre();
        c.set("coffre.prix.objets.PAS_UN_OBJET", 1);
        assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
    }

    /** rachat-interdit : famille entière, identité exacte, début avec *, et la liste livrée. */
    @Test
    void rachatInterdit() throws Exception {
        YamlConfiguration c = livre();
        Settings s = Settings.lire(c);
        assertTrue(s.rachatInterdit("cles|minecraft:tripwire_hook|14660341-49c1-4ad0-a53f-c2e943292d4a"));
        assertTrue(s.rachatInterdit("lucky-blocks|minecraft:player_head|yellow"));
        assertTrue(s.rachatInterdit("bons|minecraft:ender_chest|mysteryspawner2"));
        assertTrue(s.rachatInterdit("bons|minecraft:ominous_trial_key|lot_mystere"));
        assertEquals(false, s.rachatInterdit("bons|minecraft:paper|autre"));
        assertTrue(s.rachatInterdit("spawners|minecraft:spawner|minecraft:pig"));
        assertTrue(s.rachatInterdit("exact|minecraft:redstone|22e49a941cfb64ea8710eeef77415f0340fa64ad"));
        assertTrue(s.rachatInterdit("exact|minecraft:resin_brick|bd4f0d9f647e362a890bce63dc429901d63a00d5"));
        assertEquals(false, s.rachatInterdit("exact|minecraft:redstone_block|0"));
        assertEquals(false, s.rachatInterdit("clesx|minecraft:tripwire_hook|a"));
        assertEquals(false, s.rachatInterdit("exact|minecraft:dirt|0"));
        assertEquals(false, s.rachatInterdit(null));
        c.set("rachat-interdit.objets", java.util.List.of("spawners|minecraft:spawner|*"));
        Settings t = Settings.lire(c);
        assertTrue(t.rachatInterdit("spawners|minecraft:spawner|minecraft:pig"));
        assertEquals(false, t.rachatInterdit("cles|minecraft:tripwire_hook|a"));
        c.set("rachat-interdit.objets", java.util.List.of(" * "));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Settings.lire(c));
        assertTrue(e.getMessage().startsWith("rachat-interdit.objets"), e.getMessage());
    }
}
