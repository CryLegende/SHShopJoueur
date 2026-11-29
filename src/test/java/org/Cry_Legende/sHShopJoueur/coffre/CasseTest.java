package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Qui peut casser un shop (plan de la phase 2, tâche 6). */
class CasseTest {

    @Test
    void leProprietaireCasseUnShopVide() {
        assertEquals(Casse.Issue.FERMER, Casse.decider(true, true, false));
    }

    @Test
    void leProprietaireDoitDAbordViderLeStock() {
        assertEquals(Casse.Issue.VIDER_D_ABORD, Casse.decider(true, false, false));
    }

    @Test
    void leChefDIleRetireLeShopDUnAncienMembre() {
        assertEquals(Casse.Issue.RETIRER_POUR_LE_PROPRIETAIRE, Casse.decider(false, false, true));
        assertEquals(Casse.Issue.RETIRER_POUR_LE_PROPRIETAIRE, Casse.decider(false, true, true));
    }

    @Test
    void personneDAutre() {
        assertEquals(Casse.Issue.REFUS, Casse.decider(false, true, false));
        assertEquals(Casse.Issue.REFUS, Casse.decider(false, false, false));
    }
}
