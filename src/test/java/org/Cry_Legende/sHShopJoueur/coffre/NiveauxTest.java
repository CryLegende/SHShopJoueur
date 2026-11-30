package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.Settings;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NiveauxTest {

    static final List<Settings.Niveau> SIX = List.of(new Settings.Niveau(1, 192, 0, "gray"), new Settings.Niveau(2, 576, 1_000_000, "green"),
            new Settings.Niveau(3, 1728, 3_000_000, "aqua"), new Settings.Niveau(4, 3456, 10_000_000, "light_purple"),
            new Settings.Niveau(5, 6912, 30_000_000, "gold"), new Settings.Niveau(6, 17280, 100_000_000, "red"));

    @Test
    void chiffresRomains() {
        assertEquals("I", Niveaux.romain(1));
        assertEquals("IV", Niveaux.romain(4));
        assertEquals("VI", Niveaux.romain(6));
        assertEquals("IX", Niveaux.romain(9));
    }

    @Test
    void jaugeEnCouleursEtCodes() {
        assertEquals("&b●●●&8○○○", Niveaux.jauge(SIX.get(2), 6));
        assertEquals("&c●●●●●●", Niveaux.jauge(SIX.get(5), 6));
    }

    @Test
    void niveauSuivant() {
        assertTrue(Niveaux.suivant(SIX, 3).isPresent());
        assertEquals(4, Niveaux.suivant(SIX, 3).orElseThrow().numero());
        assertEquals(10_000_000, Niveaux.suivant(SIX, 3).orElseThrow().coutCentimes());
        assertFalse(Niveaux.suivant(SIX, 6).isPresent());
    }
}
