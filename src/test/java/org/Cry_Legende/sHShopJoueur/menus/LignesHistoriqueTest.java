package org.Cry_Legende.sHShopJoueur.menus;

import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Les lignes de l'historique : les échanges qui se suivent avec le même client ne font qu'une ligne. */
class LignesHistoriqueTest {

    private static final long MINUTE = 60_000;
    private static final long DIX_MINUTES = 10 * MINUTE;

    private static DepotStats.Echange e(long minute, String client, boolean achat, int objets, long prix, long shop, String identite) {
        return new DepotStats.Echange(minute * MINUTE, client, achat, objets, prix, "Diamant", shop, identite);
    }

    @Test
    void desAchatsALUniteQuiSeSuiventFontUneLigne() {
        // du plus récent au plus ancien, comme la base les rend
        List<LignesHistorique.Ligne> lignes = LignesHistorique.regrouper(List.of(
                e(100, "Plume", true, 1, 1_500, 7, "exact|minecraft:diamond|a"),
                e(99, "Plume", true, 1, 1_500, 7, "exact|minecraft:diamond|a"),
                e(95, "Plume", true, 2, 3_000, 7, "exact|minecraft:diamond|a")), DIX_MINUTES);
        assertEquals(1, lignes.size());
        LignesHistorique.Ligne l = lignes.getFirst();
        assertEquals(4, l.objets());
        assertEquals(6_000, l.prix());
        assertEquals(3, l.fois());
        assertEquals(100 * MINUTE, l.dernier());
        assertEquals(95 * MINUTE, l.premier());
        assertEquals(1_500, l.prixUnitaire());
    }

    @Test
    void unAutreClientUnAutreSensUnAutreShopOuUnAutreObjetCoupent() {
        List<LignesHistorique.Ligne> lignes = LignesHistorique.regrouper(List.of(
                e(100, "Plume", true, 1, 100, 7, "a"),
                e(99, "Lux", true, 1, 100, 7, "a"),
                e(98, "Lux", false, 1, 100, 7, "a"),
                e(97, "Lux", false, 1, 100, 8, "a"),
                e(96, "Lux", false, 1, 100, 8, "b")), DIX_MINUTES);
        assertEquals(5, lignes.size());
    }

    @Test
    void unTropLongSilenceCoupe() {
        // l'écart se mesure depuis l'échange le plus ancien déjà réuni
        List<LignesHistorique.Ligne> lignes = LignesHistorique.regrouper(List.of(
                e(100, "Plume", true, 1, 100, 7, "a"),
                e(91, "Plume", true, 1, 100, 7, "a"),
                e(82, "Plume", true, 1, 100, 7, "a"),
                e(60, "Plume", true, 1, 100, 7, "a")), DIX_MINUTES);
        assertEquals(2, lignes.size());
        assertEquals(3, lignes.getFirst().fois());
        assertEquals(1, lignes.getLast().fois());
    }

    @Test
    void sansEcartChaqueEchangeGardeSaLigne() {
        assertEquals(2, LignesHistorique.regrouper(List.of(e(100, "Plume", true, 1, 100, 7, "a"),
                e(100, "Plume", true, 1, 100, 7, "a")), 0).size());
    }

    @Test
    void leFiltreGardeLeSensDemande() {
        List<LignesHistorique.Ligne> lignes = LignesHistorique.regrouper(List.of(
                e(100, "Plume", true, 1, 100, 7, "a"),
                e(99, "Lux", false, 3, 900, 7, "a")), DIX_MINUTES);
        assertEquals(2, LignesHistorique.filtrer(lignes, LignesHistorique.Filtre.TOUT).size());
        assertEquals("Plume", LignesHistorique.filtrer(lignes, LignesHistorique.Filtre.VENTES).getFirst().client());
        assertEquals("Lux", LignesHistorique.filtrer(lignes, LignesHistorique.Filtre.RACHATS).getFirst().client());
        assertEquals(300, LignesHistorique.filtrer(lignes, LignesHistorique.Filtre.RACHATS).getFirst().prixUnitaire());
        assertEquals(LignesHistorique.Filtre.VENTES, LignesHistorique.Filtre.TOUT.suivant());
        assertEquals(LignesHistorique.Filtre.TOUT, LignesHistorique.Filtre.RACHATS.suivant());
    }
}
