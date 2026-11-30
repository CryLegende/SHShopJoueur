package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Le message de ce qui est rendu : le Coffre boutique d'un shop retiré est nommé, jamais « 1 objet de vos shops ». */
class RestitutionTest {

    @Test
    void unShopVideRetireRendSonCoffreNomme() {
        assertEquals("succes.retour-coffre", Restitution.cleDuRendu(1, 0));
    }

    @Test
    void unShopRetireAvecSaReserve() {
        assertEquals("succes.retour-coffre-objets", Restitution.cleDuRendu(1, 1_500));
        assertEquals("succes.retour-coffre-objet", Restitution.cleDuRendu(1, 1));
        assertEquals("succes.retour-coffres-objets", Restitution.cleDuRendu(2, 64));
        assertEquals("succes.retour-coffres", Restitution.cleDuRendu(3, 0));
    }

    @Test
    void desObjetsSeulsEtRienDuTout() {
        assertEquals("succes.objets-rendus", Restitution.cleDuRendu(0, 64));
        assertEquals("succes.objets-rendus-un", Restitution.cleDuRendu(0, 1));
        assertNull(Restitution.cleDuRendu(0, 0));
    }
}
