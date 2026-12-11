package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** La marque d'un Coffre boutique ramassé : l'île et son compte écrits tels quels, jamais une exception sur un texte forgé. */
class MarqueIleTest {

    @Test
    void uneMarqueEcriteSeRelit() {
        UUID ile = UUID.randomUUID();
        assertEquals(new CoffreBoutique.Marque(ile, 7), CoffreBoutique.lireMarque(ile.toString(), 7));
        assertEquals(new CoffreBoutique.Marque(ile, 0), CoffreBoutique.lireMarque("  " + ile + " ", 0));
    }

    @Test
    void uneMarqueIncompleteOuForgeeNEstPasUneMarque() {
        UUID ile = UUID.randomUUID();
        assertNull(CoffreBoutique.lireMarque(null, 3));
        assertNull(CoffreBoutique.lireMarque(ile.toString(), null));
        assertNull(CoffreBoutique.lireMarque(ile.toString(), -1));
        assertNull(CoffreBoutique.lireMarque("", 3));
        assertNull(CoffreBoutique.lireMarque("pas-un-numero", 3));
    }
}
