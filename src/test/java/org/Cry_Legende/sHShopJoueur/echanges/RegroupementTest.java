package org.Cry_Legende.sHShopJoueur.echanges;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les ventes d'un même client à un même shop, regroupées en un seul message pour le propriétaire. */
class RegroupementTest {

    static final UUID PROPRIETAIRE = new UUID(0, 1);

    @Test
    void troisAchatsDuMemeClientDonnentUnSeulMessage() {
        Regroupement r = new Regroupement();
        assertTrue(r.ajouter(7, PROPRIETAIRE, "Fenoow", true, true, "Terre", 64, 100_000));
        assertFalse(r.ajouter(7, PROPRIETAIRE, "Fenoow", true, true, "Terre", 64, 100_000));
        assertFalse(r.ajouter(7, PROPRIETAIRE, "Fenoow", true, true, "Terre", 10, 15_625));
        List<Regroupement.Groupe> groupes = r.vider();
        assertEquals(1, groupes.size());
        Regroupement.Groupe g = groupes.getFirst();
        assertEquals(3, g.echanges());
        assertEquals(138, g.objets());
        assertEquals(215_625, g.prix());
        assertTrue(r.vider().isEmpty());
    }

    @Test
    void unAutreClientOuLAutreSensFontUnAutreMessage() {
        Regroupement r = new Regroupement();
        r.ajouter(7, PROPRIETAIRE, "Fenoow", true, true, "Terre", 64, 100_000);
        assertTrue(r.ajouter(7, PROPRIETAIRE, "Monfleur", true, true, "Terre", 64, 100_000));
        assertTrue(r.ajouter(7, PROPRIETAIRE, "Fenoow", false, false, "Terre", 64, 50_000));
        assertEquals(3, r.vider().size());
    }

    @Test
    void uneVenteVerseeAuPorteMonnaieNeSeRegroupePasAvecLaBanque() {
        Regroupement r = new Regroupement();
        assertTrue(r.ajouter(7, PROPRIETAIRE, "Fenoow", true, true, "Terre", 64, 100_000));
        assertTrue(r.ajouter(7, PROPRIETAIRE, "Fenoow", true, false, "Terre", 64, 100_000));
        List<Regroupement.Groupe> groupes = r.vider();
        assertEquals(2, groupes.size());
        assertTrue(groupes.get(0).banque());
        assertFalse(groupes.get(1).banque());
    }

    @Test
    void uneAlerteDeStockParHeureEtParShop() {
        Alertes a = new Alertes(3_600_000);
        assertTrue(a.peutAlerter(7, 0));
        assertFalse(a.peutAlerter(7, 3_599_999));
        assertTrue(a.peutAlerter(8, 10));
        assertTrue(a.peutAlerter(7, 3_600_000));
    }
}
