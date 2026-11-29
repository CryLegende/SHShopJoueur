package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.ALICE;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.BOB;
import static org.Cry_Legende.sHShopJoueur.boutique.ShopsDeTest.shop;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void unBlocDejaPrisRefuseLeSecondShop() {
        Registre r = new Registre();
        Shop premier = shop(1, ALICE, a, a2, "i", 1, 100, -1);
        Shop second = shop(2, BOB, a2, null, "j", 1, 100, -1);
        assertTrue(r.ajouter(premier));
        assertFalse(r.ajouter(second));
        assertSame(premier, r.parBloc(a2).orElseThrow());
        assertTrue(r.parId(2).isEmpty());
        assertTrue(r.deProprietaire(BOB).isEmpty());
        assertTrue(r.parIdentite("j").isEmpty());
        assertEquals(1, r.dansChunk(a2.chunk()).size());
    }

    @Test
    void unShopRetireNeRevientPasParUnChangement() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        r.ajouter(s);
        r.retirer(s);
        r.changerProprietaire(s, BOB);
        r.changerIdentite(s, "autre");
        assertTrue(s.retire());
        assertTrue(r.deProprietaire(BOB).isEmpty());
        assertTrue(r.parIdentite("autre").isEmpty());
    }

    @Test
    void ajoutEtRetraitEnMemeTempsNePerdentAucunShop() throws Exception {
        ExecutorService fils = Executors.newFixedThreadPool(2);
        int perdus = 0;
        try {
            for (int i = 0; i < 20_000; i++) {
                Registre r = new Registre();
                Shop ancien = shop(1, ALICE, a, null, "rare", 1, 100, -1);
                Shop nouveau = shop(2, ALICE, b, null, "rare", 1, 100, -1);
                r.ajouter(ancien);
                CyclicBarrier depart = new CyclicBarrier(2);
                Future<?> ajout = fils.submit(() -> {
                    depart.await();
                    r.ajouter(nouveau);
                    return null;
                });
                Future<?> retrait = fils.submit(() -> {
                    depart.await();
                    r.retirer(ancien);
                    return null;
                });
                ajout.get();
                retrait.get();
                if (!r.deProprietaire(ALICE).contains(nouveau) || !r.parIdentite("rare").contains(nouveau)) {
                    perdus++;
                }
            }
        } finally {
            fils.shutdownNow();
        }
        assertEquals(0, perdus);
    }

    @Test
    void identitesRecalculeesApresUnChangementDeRegles() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "ancienne", 1, 100, -1);
        Shop inchange = shop(2, BOB, b, null, "pareille", 1, 100, -1);
        r.ajouter(s);
        r.ajouter(inchange);
        int changes = r.recalculerIdentites(shop -> shop.id() == 1 ? "nouvelle" : shop.identite());
        assertEquals(1, changes);
        assertEquals(List.of(s), r.parIdentite("nouvelle"));
        assertTrue(r.parIdentite("ancienne").isEmpty());
        assertEquals(List.of(inchange), r.parIdentite("pareille"));
    }

    @Test
    void uneIdentiteIncalculableGardeLAncienne() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "ancienne", 1, 100, -1);
        r.ajouter(s);
        assertEquals(0, r.recalculerIdentites(shop -> null));
        assertEquals(List.of(s), r.parIdentite("ancienne"));
    }
}
