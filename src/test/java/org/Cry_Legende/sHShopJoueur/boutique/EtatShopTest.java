package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EtatShopTest {

    final CleBloc bloc = new CleBloc("w", 0, 64, 0);

    @Test
    void venteOuverteRuptureAbsente() {
        Shop vend = shop(1, ALICE, bloc, null, "i", 64, 100_000, -1);
        assertEquals(EtatShop.OUVERT, EtatShop.vente(vend, 64));
        assertEquals(EtatShop.RUPTURE, EtatShop.vente(vend, 63));
        Shop rachete = shop(2, ALICE, bloc, null, "i", 64, -1, 50_000);
        assertEquals(EtatShop.ABSENT, EtatShop.vente(rachete, 1000));
    }

    @Test
    void venteEnPause() {
        Shop s = shop(1, ALICE, bloc, null, "i", 1, 100, -1);
        s.mettreEnPause(true);
        assertEquals(EtatShop.PAUSE, EtatShop.vente(s, 10));
    }

    @Test
    void rachatOuvertPleinSansArgent() {
        Shop s = shop(1, ALICE, bloc, null, "i", 64, -1, 50_000);
        assertEquals(EtatShop.OUVERT, EtatShop.rachat(s, 64, true));
        assertEquals(EtatShop.PLEIN, EtatShop.rachat(s, 63, true));
        assertEquals(EtatShop.SANS_ARGENT, EtatShop.rachat(s, 64, false));
        assertEquals(EtatShop.ABSENT, EtatShop.rachat(shop(2, ALICE, bloc, null, "i", 1, 100, -1), 64, true));
    }
}
