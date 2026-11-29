package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Où se pose l'étiquette : 0,045 bloc devant la face du coffre, au ras du bas, tournée vers celui qui regarde. */
class PlacementTest {

    static final CleBloc BLOC = new CleBloc("w", 10, 64, -3);

    @Test
    void coffreTourneVersLeSud() {
        Placement p = Placement.de(BLOC, null, BlockFace.SOUTH);
        assertEquals(10.5, p.x(), 1e-9);
        assertEquals(64.04, p.y(), 1e-9);
        assertEquals(-1.955, p.z(), 1e-9);
        assertEquals(180f, p.yaw());
    }

    @Test
    void coffreTourneVersLeNordLEstEtLOuest() {
        assertEquals(-3.045, Placement.de(BLOC, null, BlockFace.NORTH).z(), 1e-9);
        assertEquals(0f, Placement.de(BLOC, null, BlockFace.NORTH).yaw());
        assertEquals(11.045, Placement.de(BLOC, null, BlockFace.EAST).x(), 1e-9);
        assertEquals(90f, Placement.de(BLOC, null, BlockFace.EAST).yaw());
        assertEquals(9.955, Placement.de(BLOC, null, BlockFace.WEST).x(), 1e-9);
        assertEquals(270f, Placement.de(BLOC, null, BlockFace.WEST).yaw());
    }

    @Test
    void coffreDoubleCentreEntreSesDeuxMoities() {
        Placement p = Placement.de(BLOC, new CleBloc("w", 11, 64, -3), BlockFace.SOUTH);
        assertEquals(11.0, p.x(), 1e-9);
        assertEquals(-1.955, p.z(), 1e-9);
    }
}
