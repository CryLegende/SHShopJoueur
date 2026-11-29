package org.Cry_Legende.sHShopJoueur.boutique;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaisieCreationTest {

    static final long MAX = 100_000_000_000_000L;

    @Test
    void venteSeule() {
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.VEND, "64", "1 000", "", 1728, MAX, true);
        assertTrue(r.ok());
        assertEquals(64, r.lot());
        assertEquals(100_000, r.prixVente());
        assertEquals(-1, r.prixRachat());
    }

    @Test
    void rachatSeulIgnoreLePrixDeVente() {
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.RACHETE, "1", "n'importe quoi", "500", 1728, MAX, true);
        assertTrue(r.ok());
        assertEquals(-1, r.prixVente());
        assertEquals(50_000, r.prixRachat());
    }

    @Test
    void lesDeuxPrixEgauxAcceptes() {
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.LES_DEUX, "64", "1000", "1000", 1728, MAX, true);
        assertTrue(r.ok());
        assertEquals(100_000, r.prixVente());
        assertEquals(100_000, r.prixRachat());
    }

    @Test
    void rachatAuDessusDeLaVenteRefuse() {
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.LES_DEUX, "1", "500", "600", 1728, MAX, true);
        assertFalse(r.ok());
        assertEquals("erreur.rachat-trop-haut", r.cleErreur());
    }

    @Test
    void rachatAuDessusAccepteSiLaRegleEstEteinte() {
        assertTrue(SaisieCreation.valider(SaisieCreation.Mode.LES_DEUX, "1", "500", "600", 1728, MAX, false).ok());
    }

    @Test
    void lotHorsLimites() {
        assertEquals("erreur.lot-invalide", SaisieCreation.valider(SaisieCreation.Mode.VEND, "0", "5", "", 1728, MAX, true).cleErreur());
        assertEquals("erreur.lot-invalide", SaisieCreation.valider(SaisieCreation.Mode.VEND, "1729", "5", "", 1728, MAX, true).cleErreur());
        assertEquals("erreur.lot-invalide", SaisieCreation.valider(SaisieCreation.Mode.VEND, "abc", "5", "", 1728, MAX, true).cleErreur());
        assertEquals("1728", SaisieCreation.valider(SaisieCreation.Mode.VEND, "0", "5", "", 1728, MAX, true).variables().get("max"));
    }

    @Test
    void lotVideVautUn() {
        assertEquals(1, SaisieCreation.valider(SaisieCreation.Mode.VEND, " ", "5", "", 1728, MAX, true).lot());
    }

    @Test
    void prixManquantOuInvalide() {
        assertEquals("erreur.prix-vide", SaisieCreation.valider(SaisieCreation.Mode.VEND, "1", "", "", 1728, MAX, true).cleErreur());
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.LES_DEUX, "1", "5", "x", 1728, MAX, true);
        assertEquals("erreur.prix-invalide", r.cleErreur());
        assertEquals("x", r.variables().get("saisie"));
    }

    @Test
    void prixTropHaut() {
        SaisieCreation.Resultat r = SaisieCreation.valider(SaisieCreation.Mode.VEND, "1", "2000", "", 1728, 100_000, true);
        assertEquals("erreur.prix-trop-haut", r.cleErreur());
        assertEquals("1 000", r.variables().get("max"));
    }
}
