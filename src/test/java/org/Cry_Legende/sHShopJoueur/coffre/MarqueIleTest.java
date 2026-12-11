package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** La marque d'île d'un Coffre boutique ramassé : un numéro écrit tel quel, jamais une exception sur un texte forgé. */
class MarqueIleTest {

    @Test
    void unNumeroEcritSeRelit() {
        UUID ile = UUID.randomUUID();
        assertEquals(ile, CoffreBoutique.analyserIle(ile.toString()));
        assertEquals(ile, CoffreBoutique.analyserIle("  " + ile + " "));
    }

    @Test
    void uneMarqueAbsenteOuForgeeNEstPasUneIle() {
        assertNull(CoffreBoutique.analyserIle(null));
        assertNull(CoffreBoutique.analyserIle(""));
        assertNull(CoffreBoutique.analyserIle("pas-un-numero"));
    }
}
