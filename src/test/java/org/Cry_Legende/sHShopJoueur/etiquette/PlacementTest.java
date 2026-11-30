package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Où se pose l'étiquette : 0,5175 bloc du centre vers la face avant, soit 0,0175 devant la face d'un bloc plein (un
 * bloc posé au-dessus du coffre ne cache pas le haut du texte, le loquet reste derrière), au ras du bas, et son texte
 * regarde dans le même sens que la face (une entité texte se lit du côté où elle regarde).
 */
class PlacementTest {

    static final CleBloc BLOC = new CleBloc("w", 10, 64, -3);

    @Test
    void coffreTourneVersLeSud() {
        Placement p = Placement.de(BLOC, null, BlockFace.SOUTH);
        assertEquals(10.5, p.x(), 1e-9);
        assertEquals(64.04, p.y(), 1e-9);
        assertEquals(-1.9825, p.z(), 1e-9);
        assertEquals(0f, p.yaw());
    }

    @Test
    void coffreTourneVersLeNordLEstEtLOuest() {
        assertEquals(-3.0175, Placement.de(BLOC, null, BlockFace.NORTH).z(), 1e-9);
        assertEquals(180f, Placement.de(BLOC, null, BlockFace.NORTH).yaw());
        assertEquals(11.0175, Placement.de(BLOC, null, BlockFace.EAST).x(), 1e-9);
        assertEquals(270f, Placement.de(BLOC, null, BlockFace.EAST).yaw());
        assertEquals(9.9825, Placement.de(BLOC, null, BlockFace.WEST).x(), 1e-9);
        assertEquals(90f, Placement.de(BLOC, null, BlockFace.WEST).yaw());
    }

    /** Coffre tourné vers le nord en z = 4 : étiquette en z = 3,9825 (devant la face d'un bloc posé au-dessus), tournée de 180°. */
    @Test
    void commeLaMaquetteValidee() {
        Placement p = Placement.de(new CleBloc("w", 1, 65, 4), null, BlockFace.NORTH);
        assertEquals(3.9825, p.z(), 1e-9);
        assertEquals(180f, p.yaw());
    }

    @Test
    void coffreDoubleCentreEntreSesDeuxMoities() {
        Placement p = Placement.de(BLOC, new CleBloc("w", 11, 64, -3), BlockFace.SOUTH);
        assertEquals(11.0, p.x(), 1e-9);
        assertEquals(-1.9825, p.z(), 1e-9);
        org.junit.jupiter.api.Assertions.assertTrue(Placement.large(BLOC, new CleBloc("w", 11, 64, -3), BlockFace.SOUTH));
    }

    /**
     * Pancarte ChestShop sur le bout d'un coffre double (ses deux moitiés l'une derrière l'autre vues depuis la face) :
     * l'étiquette va sur la moitié de ce bout, comme sur un coffre simple, et pas au milieu (elle serait dans le bloc).
     */
    @Test
    void coffreDoubleVuParSonBout() {
        CleBloc auNord = new CleBloc("w", 10, 64, -4);
        Placement p = Placement.de(BLOC, auNord, BlockFace.SOUTH);
        assertEquals(10.5, p.x(), 1e-9);
        assertEquals(-1.9825, p.z(), 1e-9);
        Placement versLeNord = Placement.de(BLOC, auNord, BlockFace.NORTH);
        assertEquals(-4.0175, versLeNord.z(), 1e-9);
        org.junit.jupiter.api.Assertions.assertFalse(Placement.large(BLOC, auNord, BlockFace.SOUTH));
    }

    /** Un tonneau est un bloc plein : sa face est à 0,5 du centre, l'étiquette 0,0175 devant (sinon elle serait dedans). */
    @Test
    void tonneauBlocPlein() {
        Placement p = Placement.de(BLOC, null, BlockFace.SOUTH, Material.BARREL);
        assertEquals(-1.9825, p.z(), 1e-9);
        assertEquals(0f, p.yaw());
        assertEquals(11.0175, Placement.de(BLOC, null, BlockFace.EAST, Material.BARREL).x(), 1e-9);
    }

    @Test
    void coffrePiegeCommeUnCoffre() {
        assertEquals(-1.9825, Placement.de(BLOC, null, BlockFace.SOUTH, Material.TRAPPED_CHEST).z(), 1e-9);
    }
}
