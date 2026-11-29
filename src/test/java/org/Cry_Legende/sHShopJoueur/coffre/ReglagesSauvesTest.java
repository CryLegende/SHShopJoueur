package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ReglagesSauvesTest {

    @Test
    void allerRetour() {
        ReglagesSauves r = new ReglagesSauves(new byte[]{1, 2, 3, 4}, 64, 100_000, 50_000);
        ReglagesSauves lu = ReglagesSauves.lire(r.ecrire());
        assertArrayEquals(new byte[]{1, 2, 3, 4}, lu.objet());
        assertEquals(64, lu.lot());
        assertEquals(100_000, lu.prixVente());
        assertEquals(50_000, lu.prixRachat());
    }

    @Test
    void neVendPasEtNeRachetePas() {
        ReglagesSauves r = ReglagesSauves.lire(new ReglagesSauves(new byte[]{9}, 1, -1, 25).ecrire());
        assertEquals(-1, r.prixVente());
        assertEquals(25, r.prixRachat());
    }

    @Test
    void octetsIllisibles() {
        assertNull(ReglagesSauves.lire(new byte[]{7, 7}));
        assertNull(ReglagesSauves.lire(null));
    }
}
