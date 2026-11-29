package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ChestShop.log d'Opale (lignes réelles, pseudos remplacés) : créations, retraits, échanges. */
class JournalChestShopTest {

    static final String CREATION = "2025/07/05 16:12:02 Alice created a shop - 96Dirt - B 3000 - at [SuperiorWorld] 2387, 100, 18";
    static final String RETRAIT = "2025/07/05 16:12:08 A shop belonging to Alice was removed by Alice - 96Dirt - B 3000 - at [SuperiorWorld] 2387, 100, 18";
    static final String TETE = "2026/11/29 22:18:08 Bob created a shop - 33Player Head#72 - S 120000 - at [SuperiorWorld] -15583, 115, -33576";
    static final String VENTE = "2026/11/29 23:36:08 Carol sold 1 Spawner#6Y for 120000.00 to Bob at [SuperiorWorld] 2, 175, 1230";
    static final String ACHAT = "2026/11/28 10:01:00 Carol bought 64 Cocoa Beans:3 for 35000.00 from Dave at [SuperiorWorld] -1164, 215, 2293";

    @Test
    void creation() {
        JournalChestShop.Creation c = assertInstanceOf(JournalChestShop.Creation.class, JournalChestShop.lire(CREATION));
        assertEquals("Alice", c.joueur());
        assertEquals(new CleBloc("SuperiorWorld", 2387, 100, 18), c.lieu());
    }

    @Test
    void retraitParLeProprietaire() {
        JournalChestShop.Retrait r = assertInstanceOf(JournalChestShop.Retrait.class, JournalChestShop.lire(RETRAIT));
        assertEquals(new CleBloc("SuperiorWorld", 2387, 100, 18), r.lieu());
    }

    @Test
    void venteAuShop() {
        JournalChestShop.Echange e = assertInstanceOf(JournalChestShop.Echange.class, JournalChestShop.lire(VENTE));
        assertEquals("Carol", e.client());
        assertEquals("Bob", e.proprietaire());
        assertEquals(false, e.achat());
        assertEquals(1, e.objets());
        assertEquals(12_000_000, e.prix());
        assertEquals("Spawner#6Y", e.objet());
        assertEquals(new CleBloc("SuperiorWorld", 2, 175, 1230), e.lieu());
        assertEquals(java.time.LocalDateTime.of(2026, 11, 29, 23, 36, 8), e.quand());
    }

    @Test
    void achatAuShop() {
        JournalChestShop.Echange e = assertInstanceOf(JournalChestShop.Echange.class, JournalChestShop.lire(ACHAT));
        assertTrue(e.achat());
        assertEquals(64, e.objets());
        assertEquals("Cocoa Beans:3", e.objet());
        assertEquals("Dave", e.proprietaire());
    }

    @Test
    void uneLigneInconnueNeCassePasLaLecture() {
        assertEquals(null, JournalChestShop.lire("ligne quelconque"));
        assertEquals(null, JournalChestShop.lire(""));
    }

    /** Les pancartes encore là d'après le journal : créées, et pas retirées depuis (la dernière ligne d'un lieu compte). */
    @Test
    void lesShopsEncoreEnPlace() {
        Set<CleBloc> en = JournalChestShop.enPlace(List.of(CREATION, TETE, RETRAIT, VENTE).stream());
        assertEquals(Set.of(new CleBloc("SuperiorWorld", -15583, 115, -33576)), en);
        Set<CleBloc> recree = JournalChestShop.enPlace(List.of(CREATION, RETRAIT, CREATION).stream());
        assertEquals(Set.of(new CleBloc("SuperiorWorld", 2387, 100, 18)), recree);
    }
}
