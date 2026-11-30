package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EtatShopTest {

    static final long ILLIMITE = Long.MAX_VALUE;

    final CleBloc bloc = new CleBloc("w", 0, 64, 0);

    @Test
    void venteOuverteRuptureAbsente() {
        Shop vend = shop(1, ALICE, bloc, null, "i", 64, 100_000, -1);
        assertEquals(EtatShop.OUVERT, EtatShop.vente(vend, 64, false));
        assertEquals(EtatShop.RUPTURE, EtatShop.vente(vend, 63, false));
        Shop rachete = shop(2, ALICE, bloc, null, "i", 64, -1, 50_000);
        assertEquals(EtatShop.ABSENT, EtatShop.vente(rachete, 1000, false));
    }

    @Test
    void venteEnPause() {
        Shop s = shop(1, ALICE, bloc, null, "i", 1, 100, -1);
        s.mettreEnPause(true);
        assertEquals(EtatShop.PAUSE, EtatShop.vente(s, 10, false));
    }

    @Test
    void rachatOuvertPleinSansArgent() {
        Shop s = shop(1, ALICE, bloc, null, "i", 64, -1, 50_000);
        assertEquals(EtatShop.OUVERT, EtatShop.rachat(s, 64, ILLIMITE, false));
        assertEquals(EtatShop.PLEIN, EtatShop.rachat(s, 63, ILLIMITE, false));
        assertEquals(EtatShop.SANS_ARGENT, EtatShop.rachat(s, 64, 49_999, false));
        assertEquals(EtatShop.ABSENT, EtatShop.rachat(shop(2, ALICE, bloc, null, "i", 1, 100, -1), 64, ILLIMITE, false));
    }

    @Test
    void avecLesVentesPartiellesUnLotEntamePasseEncore() {
        Shop vend = shop(1, ALICE, bloc, null, "i", 64, 100_000, -1);
        assertEquals(EtatShop.OUVERT, EtatShop.vente(vend, 10, true));
        assertEquals(EtatShop.RUPTURE, EtatShop.vente(vend, 0, true));
        Shop rachete = shop(2, ALICE, bloc, null, "i", 64, -1, 50_000);
        assertEquals(EtatShop.OUVERT, EtatShop.rachat(rachete, 10, 10_000, true));
        assertEquals(EtatShop.PLEIN, EtatShop.rachat(rachete, 0, ILLIMITE, true));
        assertEquals(EtatShop.SANS_ARGENT, EtatShop.rachat(rachete, 10, 0, true));
    }

    /** La limite de rachat atteinte : l'étiquette dit que le rachat est fini (avant plein ou sans argent). */
    @Test
    void limiteDeRachatAtteinte() {
        Shop rachete = shop(3, ALICE, new CleBloc("w", 0, 64, 0), null, "i", 64, -1, 50_000);
        rachete.limiteRachat(0);
        assertEquals(EtatShop.LIMITE, EtatShop.rachat(rachete, 0, 0, true));
        rachete.limiteRachat(10);
        assertEquals(EtatShop.OUVERT, EtatShop.rachat(rachete, 1000, ILLIMITE, true));
    }
}
