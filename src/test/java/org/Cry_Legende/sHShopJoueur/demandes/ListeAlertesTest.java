package org.Cry_Legende.sHShopJoueur.demandes;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** « Prévenez-moi » : nombre d'alertes par joueur, durée de vie, une seule utilisation, objets les plus demandés. */
class ListeAlertesTest {

    static final UUID ALICE = new UUID(0, 1);
    static final UUID BOB = new UUID(0, 2);

    static ListeAlertes.Alerte alerte(UUID joueur, String identite, long poseeLe) {
        return new ListeAlertes.Alerte(joueur, identite, identite, null, poseeLe);
    }

    static List<String> identites(ListeAlertes liste, UUID joueur, long limite) {
        return liste.duJoueur(joueur, limite).stream().map(ListeAlertes.Alerte::identite).toList();
    }

    @Test
    void pasPlusQueLeMaximumNiDeuxFoisLeMemeObjet() {
        ListeAlertes liste = new ListeAlertes();
        assertEquals(ListeAlertes.Pose.POSEE, liste.poser(alerte(ALICE, "terre", 10), 2, 0));
        assertEquals(ListeAlertes.Pose.DEJA, liste.poser(alerte(ALICE, "terre", 11), 2, 0));
        assertEquals(ListeAlertes.Pose.POSEE, liste.poser(alerte(ALICE, "miel", 12), 2, 0));
        assertEquals(ListeAlertes.Pose.MAXIMUM, liste.poser(alerte(ALICE, "sable", 13), 2, 0));
        assertEquals(ListeAlertes.Pose.POSEE, liste.poser(alerte(BOB, "sable", 13), 2, 0));
        assertEquals(List.of("terre", "miel"), identites(liste, ALICE, 0));
    }

    /** Prise une fois (message envoyé, ou retirée par le joueur), elle n'existe plus : jamais deux messages. */
    @Test
    void uneAlerteNeSertQuUneFois() {
        ListeAlertes liste = new ListeAlertes();
        liste.poser(alerte(ALICE, "terre", 10), 5, 0);
        assertNotNull(liste.retirer(ALICE, "terre"));
        assertNull(liste.retirer(ALICE, "terre"));
        assertFalse(liste.attend(ALICE, "terre", 0));
        assertTrue(liste.duJoueur(ALICE, 0).isEmpty());
        assertTrue(liste.demandes(0).isEmpty());
    }

    @Test
    void uneVieilleAlerteNeComptePlusEtLibereSaPlace() {
        ListeAlertes liste = new ListeAlertes();
        liste.poser(alerte(ALICE, "terre", 10), 1, 0);
        assertTrue(liste.attend(ALICE, "terre", 10));
        assertFalse(liste.attend(ALICE, "terre", 11));
        assertTrue(liste.demandes(11).isEmpty());
        assertEquals(ListeAlertes.Pose.POSEE, liste.poser(alerte(ALICE, "miel", 20), 1, 11));
        assertEquals(List.of("miel"), identites(liste, ALICE, 11));
    }

    @Test
    void lesObjetsLesPlusDemandesDAbord() {
        ListeAlertes liste = new ListeAlertes();
        liste.poser(alerte(ALICE, "terre", 10), 5, 0);
        liste.poser(alerte(ALICE, "miel", 11), 5, 0);
        liste.poser(alerte(BOB, "sable", 5), 5, 0);
        liste.poser(alerte(BOB, "miel", 12), 5, 0);
        assertEquals(List.of("miel 2", "sable 1", "terre 1"),
                liste.demandes(0).stream().map(d -> d.identite() + " " + d.joueurs()).toList());
    }

    /** Lues en base après le démarrage : celles posées entre-temps restent, et l'identité du jour retrouve la ligne de la base. */
    @Test
    void lesAlertesRelues() {
        ListeAlertes liste = new ListeAlertes();
        liste.poser(alerte(ALICE, "terre", 50), 5, 0);
        liste.charger(List.of(alerte(ALICE, "terre", 10), new ListeAlertes.Alerte(ALICE, "ancienne", "nouvelle", null, 12)));
        assertEquals(List.of("terre", "nouvelle"), identites(liste, ALICE, 0));
        assertEquals(50, liste.duJoueur(ALICE, 0).getFirst().poseeLe());
        liste.reidentifier(a -> a.identite() + "+");
        assertEquals("ancienne", liste.retirer(ALICE, "nouvelle+").cle());
    }
}
