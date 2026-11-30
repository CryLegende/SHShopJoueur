package org.Cry_Legende.sHShopJoueur.annuaire;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les visites d'un shop par « Shops joueurs » : une par joueur et par demi-heure, sur 7 jours et en tout. */
class CompteurVisitesTest {

    static final UUID ALICE = UUID.randomUUID();
    static final UUID BOB = UUID.randomUUID();
    static final long MINUTE = 60_000L;
    static final long JOUR = 24 * 60 * MINUTE;
    static final long T = 1_800_000_000_000L;

    @Test
    void unPremierPassageCompte() {
        CompteurVisites c = new CompteurVisites();
        assertTrue(c.noter(1, ALICE, T));
        assertEquals(new CompteurVisites.Compte(1, 1), c.compte(1, T));
        assertEquals(CompteurVisites.Compte.AUCUN, c.compte(2, T));
    }

    /** Aller-retour, téléportations en boucle : le même joueur ne compte qu'une fois par demi-heure. */
    @Test
    void leMemeJoueurNeCompteQuUneFoisParDemiHeure() {
        CompteurVisites c = new CompteurVisites();
        assertTrue(c.noter(1, ALICE, T));
        assertFalse(c.noter(1, ALICE, T + 10 * MINUTE));
        assertFalse(c.noter(1, ALICE, T + 29 * MINUTE));
        assertEquals(new CompteurVisites.Compte(1, 1), c.compte(1, T + 29 * MINUTE));
        assertTrue(c.noter(1, ALICE, T + 31 * MINUTE));
        assertTrue(c.noter(1, BOB, T + 31 * MINUTE));
        assertEquals(new CompteurVisites.Compte(3, 3), c.compte(1, T + 31 * MINUTE));
    }

    @Test
    void uneVisiteDePlusDeSeptJoursSortDeLaSemaine() {
        CompteurVisites c = new CompteurVisites();
        c.noter(1, ALICE, T);
        c.noter(1, BOB, T + 2 * JOUR);
        assertEquals(new CompteurVisites.Compte(1, 2), c.compte(1, T + 8 * JOUR));
        assertEquals(new CompteurVisites.Compte(0, 2), c.compte(1, T + 10 * JOUR));
    }

    /** Au démarrage, la base donne le total et les visites de la semaine ; les suivantes s'y ajoutent. */
    @Test
    void lesVisitesDeLaBaseSontReprises() {
        CompteurVisites c = new CompteurVisites();
        c.charger(Map.of(1L, 10), Map.of(1L, List.of(T - JOUR, T - 3 * JOUR, T - 9 * JOUR)), T);
        assertEquals(new CompteurVisites.Compte(2, 10), c.compte(1, T));
        assertTrue(c.noter(1, ALICE, T));
        assertEquals(new CompteurVisites.Compte(3, 11), c.compte(1, T));
    }

    @Test
    void unShopRetireOublieSesVisites() {
        CompteurVisites c = new CompteurVisites();
        c.noter(1, ALICE, T);
        c.oublier(1);
        assertEquals(CompteurVisites.Compte.AUCUN, c.compte(1, T));
    }
}
