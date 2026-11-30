package org.Cry_Legende.sHShopJoueur.menus;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** « Par catégorie » : les catégories centrées, une ligne de plus par tranche de 9, le retour toujours en bas au milieu. */
class DispositionCategoriesTest {

    @Test
    void huitCategoriesCentreesSurUneLigne() {
        MenuCategories.Disposition d = MenuCategories.disposer(8);
        assertEquals(3, d.lignes());
        assertEquals(List.of(9, 10, 11, 12, 13, 14, 15, 16), d.cases());
        assertEquals(22, d.retour());
    }

    @Test
    void quatorzeCategoriesSurDeuxLignes() {
        MenuCategories.Disposition d = MenuCategories.disposer(14);
        assertEquals(4, d.lignes());
        assertEquals(14, d.cases().size());
        assertEquals(31, d.retour());
        assertEquals(9, (int) d.cases().getFirst());
        assertEquals(24, (int) d.cases().getLast());
    }

    @Test
    void auPlusCinqLignesDeCategories() {
        MenuCategories.Disposition d = MenuCategories.disposer(60);
        assertEquals(6, d.lignes());
        assertEquals(36, d.cases().size());
        assertEquals(49, d.retour());
    }
}
