package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigReserveTest {

    @Test
    void leMenuLivreSeLit() throws Exception {
        ConfigReserve c = ConfigReserve.lire(ConfigMenuTest.livre("/menus/reserve.yml"), "menu", null);
        assertEquals(List.of(10, 11, 12, 13, 14, 15, 16), c.variantes());
        assertEquals(3, c.menu().lignes());
        assertEquals(Material.HOPPER, c.menu().objet("deposer", "objet"));
        assertEquals(13, c.menu().caseDe("vide"));
    }

    /** Une variante sur la case d'un bouton cacherait le bouton (seule la case « vide » la partage, elle la remplace). */
    @Test
    void uneVarianteSurUnBoutonEstRefusee() throws Exception {
        YamlConfiguration y = ConfigMenuTest.livre("/menus/reserve.yml");
        y.set("variantes", List.of(10, 19));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigReserve.lire(y, "menu", null));
        assertTrue(e.getMessage().contains("deposer"), e.getMessage());
    }

    @Test
    void uneVarianteHorsDuMenuEstRefusee() throws Exception {
        YamlConfiguration y = ConfigMenuTest.livre("/menus/reserve.yml");
        y.set("variantes", List.of(10, 27));
        assertThrows(IllegalArgumentException.class, () -> ConfigReserve.lire(y, "menu", null));
    }

    @Test
    void ilFautAuMoinsUneVariante() throws Exception {
        YamlConfiguration y = ConfigMenuTest.livre("/menus/reserve.yml");
        y.set("variantes", List.of());
        assertThrows(IllegalArgumentException.class, () -> ConfigReserve.lire(y, "menu", null));
    }
}
