package org.Cry_Legende.sHShopJoueur.migration;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lecture d'une pancarte ChestShop : prix en centimes, objets dont le nom a changé depuis. */
class PanneauChestShopTest {

    @Test
    void unPrixDeChestShopDevientDesCentimes() {
        assertEquals(400_000, PanneauChestShop.centimes(new BigDecimal("4000")));
        assertEquals(1_550, PanneauChestShop.centimes(new BigDecimal("15.5")));
        assertEquals(12_000_000, PanneauChestShop.centimes(new BigDecimal("120000.00")));
    }

    /** PRICE_PRECISION 2 sur Opale ; un ancien prix plus fin s'arrondit au centime le plus proche. */
    @Test
    void auCentimeLePlusProche() {
        assertEquals(1_563, PanneauChestShop.centimes(new BigDecimal("15.625")));
        assertEquals(1, PanneauChestShop.centimes(new BigDecimal("0.006")));
    }

    /** Pas de prix d'un côté : ce côté est fermé ; « FREE » vaut 0 et ferme aussi ce côté (pas de shop gratuit). */
    @Test
    void sansPrixOuGratuitLeCoteEstFerme() {
        assertEquals(PanneauChestShop.FERME, PanneauChestShop.centimes(null));
        assertEquals(PanneauChestShop.FERME, PanneauChestShop.centimes(BigDecimal.ZERO));
    }

    @Test
    void lesObjetsRenommesDepuis() {
        assertEquals("Cocoa Beans:3", PanneauChestShop.renommer("Cocoa:3"));
        assertEquals("Turtle Scute", PanneauChestShop.renommer("Scute"));
        assertEquals("Turtle Scute#4a", PanneauChestShop.renommer("scute#4a"));
        assertEquals("Cocoa Beans:3", PanneauChestShop.renommer("Cocoa Beans:3"));
        assertEquals("Golden Hoe#l", PanneauChestShop.renommer("Golden Hoe#l"));
    }

    /** Un coffre double devient un Coffre boutique IV (3 456 objets), un coffre simple ou un tonneau un III (1 728). */
    @Test
    void niveauSelonLaTaille() {
        assertEquals(4, PanneauChestShop.niveau(true));
        assertEquals(3, PanneauChestShop.niveau(false));
    }
}
