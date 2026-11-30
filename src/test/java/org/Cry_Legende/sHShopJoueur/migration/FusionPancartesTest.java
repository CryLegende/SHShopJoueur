package org.Cry_Legende.sHShopJoueur.migration;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Plusieurs pancartes ChestShop du même objet sur un coffre : un seul shop, celui du plus petit lot, qui prend le côté
 * qui lui manque (vente ou rachat) d'une autre pancarte, ramené à son lot.
 */
class FusionPancartesTest {

    private static final long F = PanneauChestShop.FERME;

    @Test
    void uneQuiVendUneQuiRachete() {
        assertEquals(new FusionPancartes.Offre(64, 10_000, 5_000),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(64, 10_000, F), new FusionPancartes.Offre(64, F, 5_000))));
    }

    @Test
    void leRachatDUnGrosLotRameneAuPetit() {
        // 640 rachetés 700 → 64 rachetés 70
        assertEquals(new FusionPancartes.Offre(64, 10_000, 7_000),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(640, 90_000, 70_000), new FusionPancartes.Offre(64, 10_000, F))));
    }

    /** La vente s'arrondit au centime au-dessus, le rachat au-dessous : jamais moins cher ni plus payé que prévu. */
    @Test
    void arrondisDansLeBonSens() {
        assertEquals(new FusionPancartes.Offre(1, 1_000, 333),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(1, 1_000, F), new FusionPancartes.Offre(3, F, 1_000))));
        assertEquals(new FusionPancartes.Offre(1, 334, F),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(1, F, F), new FusionPancartes.Offre(3, 1_000, F))));
    }

    /** Même règle que les pancartes : un prix gratuit ferme le côté (personne ne donne ses objets pour rien). */
    @Test
    void unRachatQuiTombeAZeroSeFerme() {
        assertEquals(new FusionPancartes.Offre(1, 1_000, F),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(1, 1_000, F), new FusionPancartes.Offre(64, F, 10))));
    }

    /** Le côté manquant vient du lot le plus proche du lot gardé. */
    @Test
    void leLotLePlusProche() {
        assertEquals(new FusionPancartes.Offre(1, 1_000, 90),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(1, 1_000, F), new FusionPancartes.Offre(64, F, 6_400),
                        new FusionPancartes.Offre(2, F, 180))));
    }

    @Test
    void unRachatPlusCherQueLaVenteResteFerme() {
        assertEquals(new FusionPancartes.Offre(1, 1_000, F),
                FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(1, 1_000, F), new FusionPancartes.Offre(1, F, 2_000))));
    }

    @Test
    void uneSeulePancarte() {
        assertEquals(new FusionPancartes.Offre(16, 500, 200), FusionPancartes.fusionner(List.of(new FusionPancartes.Offre(16, 500, 200))));
    }
}
