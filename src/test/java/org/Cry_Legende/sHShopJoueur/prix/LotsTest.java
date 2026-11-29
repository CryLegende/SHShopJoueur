package org.Cry_Legende.sHShopJoueur.prix;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LotsTest {

    @Test
    void prixAuProrata() {
        assertEquals(15_625, Lots.prix(100_000, 64, 10));
        assertEquals(100_000, Lots.prix(100_000, 64, 64));
        assertEquals(200_000, Lots.prix(100_000, 64, 128));
    }

    @Test
    void arrondiAuCentimeLePlusProche() {
        assertEquals(1, Lots.prix(1, 3, 2));
        assertEquals(33_333, Lots.prix(100_000, 3, 1));
    }

    @Test
    void lotsComplets() {
        assertEquals(2, Lots.lotsComplets(130, 64));
        assertEquals(0, Lots.lotsComplets(63, 64));
        assertEquals(5, Lots.lotsComplets(5, 1));
    }
}
