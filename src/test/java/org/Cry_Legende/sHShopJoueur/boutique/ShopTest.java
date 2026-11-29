package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShopTest {

    final CleBloc bloc = new CleBloc("w", 0, 64, 0);

    @Test
    void unLotVideEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> shop(1, ALICE, bloc, null, "i", 0, 100, -1));
        Shop s = shop(1, ALICE, bloc, null, "i", 1, 100, -1);
        assertThrows(IllegalArgumentException.class, () -> s.prix(0, 100, -1));
        assertThrows(IllegalArgumentException.class, () -> s.prix(-3, 100, -1));
    }
}
