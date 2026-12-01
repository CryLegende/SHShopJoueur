package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.donnees.DepotRetours;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /** Ce que la reprise ChestShop a mis de côté attend le clic sur « Objets à récupérer » ; le reste revient seul. */
    @Test
    void laRepriseAttendLeClicLeResteRevientSeul() {
        assertFalse(Restitution.renduSeul("reprise-chestshop"));
        assertFalse(Restitution.renduSeul("coffre-simple"));
        assertFalse(Restitution.renduSeul("reprise-attente"));
        assertTrue(Restitution.renduSeul("coffre-du-monde"));
        assertTrue(Restitution.renduSeul("reste"));
    }

    /** À la connexion et chaque minute : sans la reprise ; au clic du joueur : tout. */
    @Test
    void unRenduDemandeDonneToutUnRenduSeulGardeLaReprise() {
        List<DepotRetours.Retour> retours = List.of(retour(1, "coffre-du-monde"), retour(2, "coffre-simple"),
                retour(3, "reprise-chestshop"), retour(4, "reste"));
        Restitution.Tri seul = Restitution.trier(retours, false);
        assertEquals(List.of(1L, 4L), ids(seul.aRendre()));
        assertEquals(List.of(2L, 3L), ids(seul.misDeCote()));
        Restitution.Tri demande = Restitution.trier(retours, true);
        assertEquals(List.of(1L, 2L, 3L, 4L), ids(demande.aRendre()));
        assertTrue(demande.misDeCote().isEmpty());
    }

    private static DepotRetours.Retour retour(long id, String raison) {
        return new DepotRetours.Retour(id, new byte[0], raison);
    }

    private static List<Long> ids(List<DepotRetours.Retour> retours) {
        return retours.stream().map(DepotRetours.Retour::id).toList();
    }

    @Test
    void desObjetsSeulsEtRienDuTout() {
        assertEquals("succes.objets-rendus", Restitution.cleDuRendu(0, 64));
        assertEquals("succes.objets-rendus-un", Restitution.cleDuRendu(0, 1));
        assertNull(Restitution.cleDuRendu(0, 0));
    }
}
