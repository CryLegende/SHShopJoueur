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

class ConfigMenuTest {

    static YamlConfiguration livre() throws Exception {
        try (InputStreamReader r = new InputStreamReader(ConfigMenuTest.class.getResourceAsStream("/menus/mon-shop.yml"),
                StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    static final List<String> BOUTONS = List.of("infos", "prix", "echanges", "sortie-bas", "ameliorer", "fermer", "stock");

    @Test
    void leMenuMonShopLivreSeLit() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre(), BOUTONS);
        assertEquals(3, c.lignes());
        assertEquals(Material.LIME_DYE, c.objet("echanges", "objet-active"));
        assertEquals(Material.RED_DYE, c.objet("echanges", "objet-eteint"));
        assertTrue(c.caseDe("fermer") >= 0 && c.caseDe("fermer") < 27);
    }

    @Test
    void unBoutonAbsentNommeLaCle() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.fermer", null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS));
        assertTrue(e.getMessage().startsWith("boutons.fermer"), e.getMessage());
    }

    @Test
    void deuxBoutonsSurLaMemeCaseSontRefuses() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.stock.case", y.getInt("boutons.fermer.case"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS));
        assertTrue(e.getMessage().contains("même case"), e.getMessage());
    }
}
