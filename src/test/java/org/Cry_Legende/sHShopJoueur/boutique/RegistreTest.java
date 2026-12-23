package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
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
    void lesShopsDUneIle() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        Shop t = shop(2, BOB, a2, null, "j", 1, 100, -1);
        UUID ile = UUID.randomUUID();
        s.ile(ile);
        t.ile(ile);
        r.ajouter(s);
        r.ajouter(t);
        assertEquals(2, r.deIle(ile).size());
        assertTrue(r.deIle(UUID.randomUUID()).isEmpty());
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
    void seulsLesShopsModifiesSontARegistrer() {
        Registre r = new Registre();
        Shop calme = shop(1, ALICE, a, null, "i", 1, 100, -1);
        Shop modifie = shop(2, BOB, b, null, "j", 1, 100, -1);
        r.ajouter(calme);
        r.ajouter(modifie);
        assertTrue(r.aEnregistrer().isEmpty());
        modifie.mettreEnPause(true);
        assertEquals(List.of(modifie), r.aEnregistrer());
        // rendu une fois : rien de plus tant qu'il ne change pas de nouveau
        assertTrue(r.aEnregistrer().isEmpty());
        modifie.prix(1, 200, -1);
        calme.limiteRachat(5);
        assertEquals(java.util.Set.of(calme, modifie), java.util.Set.copyOf(r.aEnregistrer()));
    }

    @Test
    void unShopModifieAvantSonAjoutEstARegistrer() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        s.prix(1, 300, -1);
        r.ajouter(s);
        assertEquals(List.of(s), r.aEnregistrer());
    }

    @Test
    void unShopRetireNEstPlusARegistrer() {
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        r.ajouter(s);
        s.prix(1, 300, -1);
        r.retirer(s);
        assertTrue(r.aEnregistrer().isEmpty());
    }

    @Test
    void aucunChangementPerduEntreDeuxPassages() throws Exception {
        // un fil modifie sans cesse pendant que l'autre prend les shops à enregistrer et les nettoie comme l'écriture
        Registre r = new Registre();
        Shop s = shop(1, ALICE, a, null, "i", 1, 100, -1);
        r.ajouter(s);
        java.util.concurrent.atomic.AtomicBoolean fini = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicInteger dernierEcrit = new java.util.concurrent.atomic.AtomicInteger(-1);
        Thread ecriture = new Thread(() -> {
            while (!fini.get()) {
                for (Shop shop : r.aEnregistrer()) {
                    synchronized (shop) {
                        if (shop.estSale()) {
                            dernierEcrit.set(shop.limiteRachat());
                            shop.nettoyer();
                        }
                    }
                }
            }
        });
        ecriture.start();
        for (int i = 0; i < 200_000; i++) {
            s.limiteRachat(i);
        }
        fini.set(true);
        ecriture.join();
        // le dernier changement est soit écrit, soit encore à prendre au passage suivant
        for (Shop shop : r.aEnregistrer()) {
            synchronized (shop) {
                if (shop.estSale()) {
                    dernierEcrit.set(shop.limiteRachat());
                    shop.nettoyer();
                }
            }
        }
        assertEquals(199_999, dernierEcrit.get());
    }

    /** Un monde comme le serveur en donne : seuls son nom et son UID sont demandés. */
    static World monde(String nom, UUID uid) {
        return (World) java.lang.reflect.Proxy.newProxyInstance(RegistreTest.class.getClassLoader(), new Class<?>[]{World.class},
                (proxy, methode, arguments) -> switch (methode.getName()) {
                    case "getName" -> nom;
                    case "getUID" -> uid;
                    default -> throw new UnsupportedOperationException(methode.getName());
                });
    }

    /** Entonnoirs et regards : le chunk se cherche par l'UID du monde, que le monde ait été vu avant ou après ses shops. */
    @Test
    void chunksAShopsParMonde() {
        Registre r = new Registre();
        World iles = monde("superiorworld", UUID.randomUUID());
        World ailleurs = monde("spawn", UUID.randomUUID());
        assertFalse(r.chunksDe(iles).contient(a.x() >> 4, a.z() >> 4));
        Shop s = shop(1, ALICE, a, a2, "i", 1, 100, -1);
        r.ajouter(s);
        assertTrue(r.chunksDe(iles).contient(a.x() >> 4, a.z() >> 4), "coordonnées négatives comprises");
        assertFalse(r.chunksDe(iles).contient(b.x() >> 4, b.z() >> 4));
        assertFalse(r.chunksDe(ailleurs).contient(a.x() >> 4, a.z() >> 4));
        assertEquals(List.of(a.chunk()), r.chunks());
        // un monde rechargé a un autre UID et le même nom
        assertTrue(r.chunksDe(monde("superiorworld", UUID.randomUUID())).contient(a.x() >> 4, a.z() >> 4));
        r.retirer(s);
        assertFalse(r.chunksDe(iles).contient(a.x() >> 4, a.z() >> 4));
    }

    /** Des îles alignées sur une grille, des deux côtés de zéro : chaque chunk noté répond, ses voisins non, retraits compris. */
    @Test
    void chunksAlignesSurUneGrille() {
        ChunksDuMonde chunks = new ChunksDuMonde();
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                chunks.noter(x * 32, z * 32, true);
            }
        }
        for (int x = -20; x < 20; x += 3) {
            for (int z = -20; z < 20; z++) {
                chunks.noter(x * 32, z * 32, false);
            }
        }
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                assertEquals((x + 20) % 3 != 0, chunks.contient(x * 32, z * 32), x + ", " + z);
                assertFalse(chunks.contient(x * 32 + 1, z * 32));
                assertFalse(chunks.contient(x * 32, z * 32 - 1));
            }
        }
    }

    /** Un chunk reste marqué tant qu'il lui reste un shop, et l'index suit celui des shops sous des changements simultanés. */
    @Test
    void lesChunksSuiventLesShopsDepuisPlusieursFils() throws Exception {
        Registre r = new Registre();
        World iles = monde("superiorworld", UUID.randomUUID());
        try (ExecutorService fils = Executors.newFixedThreadPool(8)) {
            List<Future<?>> travaux = new java.util.ArrayList<>();
            for (int f = 0; f < 8; f++) {
                int fil = f;
                travaux.add(fils.submit(() -> {
                    for (int i = 0; i < 400; i++) {
                        // seize chunks partagés par tous les fils ; un shop sur deux est retiré
                        long id = fil * 1000L + i;
                        Shop s = shop(id, ALICE, new CleBloc("superiorworld", (i % 16) * 16, fil, i), null, "i", 1, 100, -1);
                        r.ajouter(s);
                        if (i % 2 == 0) {
                            r.retirer(s);
                        }
                    }
                }));
            }
            for (Future<?> travail : travaux) {
                travail.get();
            }
        }
        for (int x = -1; x <= 16; x++) {
            for (int z = -1; z <= 25; z++) {
                assertEquals(!r.dansChunk(new CleChunk("superiorworld", x, z)).isEmpty(), r.chunksDe(iles).contient(x, z), x + ", " + z);
            }
        }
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
