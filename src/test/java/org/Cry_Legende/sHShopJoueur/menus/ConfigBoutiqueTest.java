package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigBoutiqueTest {

    static YamlConfiguration livre() throws Exception {
        try (InputStreamReader r = new InputStreamReader(ConfigBoutiqueTest.class.getResourceAsStream("/menus/boutique.yml"),
                StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    @Test
    void leMenuLivreSeLit() throws Exception {
        ConfigBoutique c = ConfigBoutique.lire(livre(), "menu", null);
        assertEquals(3, c.lignes());
        assertEquals(13, c.caseObjet());
        assertEquals(List.of(12, 11, 10, 9), c.acheter().cases());
        assertEquals(List.of(14, 15, 16, 17), c.vendre().cases());
        // à l'unité : 1, 64, un nombre précis tapé (bouton panneau), puis tout
        assertEquals(List.of(1, 64), c.acheter().quantites());
        assertEquals(List.of(1, 64), c.vendre().quantites());
        assertEquals(Material.OAK_SIGN, c.acheter().objetNombre());
        assertEquals(Material.LIME_CONCRETE, c.acheter().objet());
    }

    @Test
    void uneCaseHorsDuMenuNommeLaCle() throws Exception {
        YamlConfiguration y = livre();
        y.set("vendre.cases", List.of(14, 15, 16, 40));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigBoutique.lire(y, "menu", null));
        assertTrue(e.getMessage().startsWith("vendre.cases"), e.getMessage());
    }

    /** Faute de frappe, ou objet renommé par une mise à jour du jeu : l'objet livré le remplace, le menu s'ouvre. */
    @Test
    void unObjetInconnuPrendCeluiLivre() throws Exception {
        YamlConfiguration y = livre();
        y.set("acheter.objet", "BETON_VERT");
        assertEquals(Material.STONE, ConfigBoutique.lire(y, "menu", null).acheter().objet());
        y.setDefaults(livre());
        assertEquals(Material.LIME_CONCRETE, ConfigBoutique.lire(y, "menu", null).acheter().objet());
    }
}
