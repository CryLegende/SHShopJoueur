package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.BOB;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegistreTest {

    final CleBloc a = new CleBloc("superiorworld", 10, 64, -3);
    final CleBloc a2 = new CleBloc("superiorworld", 11, 64, -3);
    final CleBloc b = new CleBloc("superiorworld", 40, 64, 40);

    @Test
    void lesDeuxMoitiesDUnCoffreDoubleDonnentLeMemeShop() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, a2, "exact|minecraft:dirt|x", 64, 100_000, -1);
        r.ajouter(s);
        assertSame(s, r.parBloc(a).orElseThrow());
        assertSame(s, r.parBloc(a2).orElseThrow());
        assertSame(s, r.parId(1).orElseThrow());
    }

    @Test
    void indexParChunkEtParIdentite() {
        Registre r = new Registre();
        Shop s1 = shop(1, ALICE, a, null, "cles|minecraft:tripwire_hook|k", 1, 6_500_000, 5_500_000);
        Shop s2 = shop(2, BOB, b, null, "cles|minecraft:tripwire_hook|k", 1, 6_000_000, -1);
        r.ajouter(s1);
        r.ajouter(s2);
        assertEquals(1, r.dansChunk(a.chunk()).size());
        assertEquals(2, r.parIdentite("cles|minecraft:tripwire_hook|k").size());
        assertEquals(1, r.deProprietaire(BOB).size());
    }

    @Test
    void retirerVideTousLesIndex() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, a2, "i", 1, 100, -1);
        r.ajouter(s);
        r.retirer(s);
        assertTrue(r.parBloc(a).isEmpty());
        assertTrue(r.parBloc(a2).isEmpty());
        assertTrue(r.dansChunk(a.chunk()).isEmpty());
        assertTrue(r.deProprietaire(ALICE).isEmpty());
        assertTrue(r.parIdentite("i").isEmpty());
        assertEquals(0, r.tous().size());
    }

    @Test
    void changerDeProprietaireSuitDansLIndex() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        r.ajouter(s);
        r.changerProprietaire(s, BOB);
        assertTrue(r.deProprietaire(ALICE).isEmpty());
        assertEquals(1, r.deProprietaire(BOB).size());
        assertEquals(BOB, s.proprietaire());
        assertTrue(s.estSale());
    }

    @Test
    void changerDIdentiteSuitDansLIndex() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "ancienne", 1, 100, -1);
        r.ajouter(s);
        r.changerIdentite(s, "nouvelle");
        assertTrue(r.parIdentite("ancienne").isEmpty());
        assertEquals(1, r.parIdentite("nouvelle").size());
    }

    @Test
    void chunkDUneCoordonneeNegative() {
        assertEquals(-1, new CleBloc("w", -1, 0, -16).chunk().x());
        assertEquals(-1, new CleBloc("w", -1, 0, -16).chunk().z());
    }
}
