package org.Cry_Legende.sHShopJoueur.menus;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertEquals(10_000, LimiteRachat.lire("10k"));
        assertEquals(1_000_000, LimiteRachat.lire("1M"));
    }

    /** Avec k ou m le point est une décimale, comme la virgule ; sans suffixe il sépare les milliers. */
    @Test
    void unPointAvecSuffixeEstUneDecimale() {
        assertEquals(2500, LimiteRachat.lire("2.5k"));
        assertEquals(1_500_000, LimiteRachat.lire("1.5m"));
        assertEquals(1_500_000, LimiteRachat.lire("1,5 M"));
        assertEquals(1000, LimiteRachat.lire("1.000"));
        assertEquals(1000, LimiteRachat.lire("1 000"));
        assertEquals(1000, LimiteRachat.lire("1\u00a0000"));
        assertEquals(1000, LimiteRachat.lire("1\u202f000"));
        assertEquals(1_250_000, LimiteRachat.lire("1.250.000"));
        assertNull(LimiteRachat.lire("1.2.5k"));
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

    @Test
    void monterOuRetirerLaLimiteRachetePlus() {
        assertTrue(LimiteRachat.plusGrande(0, 10));
        assertTrue(LimiteRachat.plusGrande(100, -1));
        assertFalse(LimiteRachat.plusGrande(100, 50));
        assertFalse(LimiteRachat.plusGrande(100, 100));
        assertFalse(LimiteRachat.plusGrande(-1, 10));
        assertFalse(LimiteRachat.plusGrande(-1, -1));
    }
}
