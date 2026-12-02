package org.Cry_Legende.sHShopJoueur.annuaire;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PremierCoffreTest {

    /** Offert seulement au premier coffre et avec la permission ; avant elle, le prix reste payable. */
    @Test
    void etat() {
        assertEquals(PremierCoffre.Etat.OFFERT, PremierCoffre.etat(true, true));
        assertEquals(PremierCoffre.Etat.PLUS_TARD, PremierCoffre.etat(true, false));
        assertEquals(PremierCoffre.Etat.PAYANT, PremierCoffre.etat(false, true));
        assertEquals(PremierCoffre.Etat.PAYANT, PremierCoffre.etat(false, false));
    }
}
