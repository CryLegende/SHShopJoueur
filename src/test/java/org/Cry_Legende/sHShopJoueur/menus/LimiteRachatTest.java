package org.Cry_Legende.sHShopJoueur.menus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Ce que le propriétaire tape pour sa limite de rachat : un nombre d'objets, ou rien pour ne plus limiter. */
class LimiteRachatTest {

    @Test
    void unNombreDObjets() {
        assertEquals(500, LimiteRachat.lire("500"));
        assertEquals(1000, LimiteRachat.lire("1 000"));
        assertEquals(1000, LimiteRachat.lire("1.000"));
        assertEquals(0, LimiteRachat.lire("0"));
    }

    @Test
    void milliersEtMillions() {
        assertEquals(2000, LimiteRachat.lire("2k"));
        assertEquals(2500, LimiteRachat.lire("2,5k"));
        assertEquals(1_000_000, LimiteRachat.lire("1M"));
    }

    @Test
    void rienPourNePlusLimiter() {
        assertEquals(-1, LimiteRachat.lire(""));
        assertEquals(-1, LimiteRachat.lire("  "));
        assertEquals(-1, LimiteRachat.lire("aucune"));
        assertEquals(-1, LimiteRachat.lire("sans"));
    }

    @Test
    void refuseCeQuiNEstPasUnNombre() {
        assertNull(LimiteRachat.lire("-5"));
        assertNull(LimiteRachat.lire("beaucoup"));
        assertNull(LimiteRachat.lire("99999999999"));
    }
}
