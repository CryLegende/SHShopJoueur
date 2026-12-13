package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Casser un shop : seul qui peut le retirer (gérant de l'île avec le droit de casser, ou staff), et seulement vide. */
class CasseTest {

    @Test
    void videEtPermisLeShopSeFerme() {
        assertEquals(Casse.Issue.FERMER, Casse.decider(true, true));
    }

    @Test
    void pleinIlFautLeViderDAbord() {
        assertEquals(Casse.Issue.VIDER_D_ABORD, Casse.decider(true, false));
    }

    @Test
    void sansLeDroitDeRetirerRefus() {
        assertEquals(Casse.Issue.REFUS, Casse.decider(false, true));
        assertEquals(Casse.Issue.REFUS, Casse.decider(false, false));
    }
}
