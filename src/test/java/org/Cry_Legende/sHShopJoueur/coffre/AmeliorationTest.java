package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.coffre.NiveauxTest.SIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmeliorationTest {

    @Test
    void passeAuNiveauSuivantQuandLeProprietairePeutPayer() {
        Amelioration.Decision d = Amelioration.decider(SIX, 2, 3_000_000);
        assertTrue(d.ok());
        assertEquals(3, d.suivant().numero());
        assertEquals(1728, d.suivant().capacite());
    }

    @Test
    void ilManqueDesSHCoins() {
        Amelioration.Decision d = Amelioration.decider(SIX, 2, 2_999_999);
        assertFalse(d.ok());
        assertEquals(Amelioration.Raison.ARGENT, d.raison());
        assertEquals(3_000_000, d.suivant().coutCentimes());
    }

    @Test
    void niveauMaximumAtteint() {
        Amelioration.Decision d = Amelioration.decider(SIX, 6, Long.MAX_VALUE);
        assertFalse(d.ok());
        assertEquals(Amelioration.Raison.MAXIMUM, d.raison());
        assertNull(d.suivant());
    }
}
