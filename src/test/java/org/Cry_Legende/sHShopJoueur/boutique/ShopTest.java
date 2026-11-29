package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopTest {

    final CleBloc bloc = new CleBloc("w", 0, 64, 0);

    /** Fermer un shop ne peut commencer qu'une fois (double clic, casse pendant la fermeture). */
    @Test
    void uneSeuleFermetureALaFois() {
        Shop s = shop(1, ALICE, bloc, null, "i", 1, 100, -1);
        assertTrue(s.commencerFermeture());
        assertTrue(s.enFermeture());
        assertFalse(s.commencerFermeture());
        s.annulerFermeture();
        assertFalse(s.enFermeture());
        assertTrue(s.commencerFermeture());
    }

    @Test
    void unLotVideEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> shop(1, ALICE, bloc, null, "i", 0, 100, -1));
        Shop s = shop(1, ALICE, bloc, null, "i", 1, 100, -1);
        assertThrows(IllegalArgumentException.class, () -> s.prix(0, 100, -1));
        assertThrows(IllegalArgumentException.class, () -> s.prix(-3, 100, -1));
    }
}
