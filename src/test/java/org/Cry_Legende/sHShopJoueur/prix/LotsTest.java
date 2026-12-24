package org.Cry_Legende.sHShopJoueur.prix;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LotsTest {

    @Test
    void prixAuProrata() {
        assertEquals(15_625, Lots.prixAchat(100_000, 64, 10));
        assertEquals(100_000, Lots.prixAchat(100_000, 64, 64));
        assertEquals(200_000, Lots.prixAchat(100_000, 64, 128));
        assertEquals(15_625, Lots.prixRachat(100_000, 64, 10));
    }

    @Test
    void leClientQuiAchetePaieLeCentimeEntame() {
        // lot de 3 456 objets à 10 SHCoins : un objet seul coûte 0,29 centime, il est payé 1 centime
        assertEquals(1, Lots.prixAchat(1_000, 3_456, 1));
        assertEquals(33_334, Lots.prixAchat(100_000, 3, 1));
    }

    @Test
    void lePropritaireQuiRachetePaieLeCentimeComplet() {
        // lot de 64 à 0,32 SHCoin : un objet seul vaut 0,5 centime, il ne rapporte rien
        assertEquals(0, Lots.prixRachat(32, 64, 1));
        assertEquals(1, Lots.prixRachat(32, 64, 2));
        assertEquals(33_333, Lots.prixRachat(100_000, 3, 1));
    }

    @Test
    void minimumDObjetsPourToucherUnCentime() {
        assertEquals(2, Lots.minimumPaye(32, 64));
        assertEquals(1, Lots.minimumPaye(100_000, 64));
        assertEquals(346, Lots.minimumPaye(10, 3_456));
        assertEquals(1, Lots.minimumPaye(0, 64));
    }

    /** Un rachat à 50 millions l'unité, multiplié par toute la place possible : hors de portée, jamais une erreur. */
    @Test
    void unMontantImmenseEstHorsDePortee() {
        assertEquals(Long.MAX_VALUE, Lots.prixRachat(5_000_000_000L, 1, Integer.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, Lots.prixAchat(100_000_000_000_000L, 1, Integer.MAX_VALUE));
        assertEquals(17_280L * 100_000_000_000_000L, Lots.prixAchat(100_000_000_000_000L, 1, 17_280));
    }

    @Test
    void lotsComplets() {
        assertEquals(2, Lots.lotsComplets(130, 64));
        assertEquals(0, Lots.lotsComplets(63, 64));
        assertEquals(5, Lots.lotsComplets(5, 1));
    }
}
