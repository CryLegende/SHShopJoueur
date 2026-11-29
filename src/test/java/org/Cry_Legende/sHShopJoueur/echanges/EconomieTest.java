package org.Cry_Legende.sHShopJoueur.echanges;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EconomieTest {

    @Test
    void centimesVersMontant() {
        assertEquals(1500.25, Economie.versMontant(150_025));
        assertEquals(0.01, Economie.versMontant(1));
        assertEquals(0.0, Economie.versMontant(0));
    }

    @Test
    void montantVersCentimesArrondiVersLeBas() {
        assertEquals(150_025, Economie.versCentimes(1500.25));
        assertEquals(30, Economie.versCentimes(0.1 + 0.2));
        assertEquals(99, Economie.versCentimes(0.999));
        assertEquals(0, Economie.versCentimes(-5));
    }

    @Test
    void grandsSoldes() {
        assertEquals(88_300_000_000L, Economie.versCentimes(883_000_000.0));
        assertEquals(883_000_000.0, Economie.versMontant(88_300_000_000L));
    }
}
