package org.Cry_Legende.sHShopJoueur.annuaire;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La page d'un objet : pour acheter, le moins cher d'abord ; pour vendre, le meilleur rachat d'abord ; puis les autres. */
class OrdreShopsTest {

    static final OrdreShops.Offre A = new OrdreShops.Offre(1, 500, -1);
    static final OrdreShops.Offre B = new OrdreShops.Offre(2, 300, 250);
    static final OrdreShops.Offre C = new OrdreShops.Offre(3, -1, 400);
    static final OrdreShops.Offre D = new OrdreShops.Offre(4, 900, 100);

    @Test
    void pourAcheter() {
        assertEquals(List.of(2L, 1L, 4L, 3L), OrdreShops.trier(List.of(A, B, C, D), false));
    }

    @Test
    void pourVendre() {
        assertEquals(List.of(3L, 2L, 4L, 1L), OrdreShops.trier(List.of(A, B, C, D), true));
    }
}
