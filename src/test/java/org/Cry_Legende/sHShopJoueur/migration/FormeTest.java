package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.bukkit.block.BlockFace.EAST;
import static org.bukkit.block.BlockFace.NORTH;
import static org.bukkit.block.BlockFace.SOUTH;
import static org.bukkit.block.BlockFace.SOUTH_SOUTH_WEST;
import static org.bukkit.block.BlockFace.SOUTH_WEST;
import static org.bukkit.block.BlockFace.UP;
import static org.bukkit.block.BlockFace.WEST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Un ancien shop ChestShop devient un coffre simple dont l'avant est là où était sa pancarte : la moitié gardée d'un
 * coffre double, et le sens du coffre.
 */
class FormeTest {

    /** Pancarte à côté du coffre (sur une de ses faces, ou accrochée ailleurs mais contre lui) : l'avant se tourne vers elle. */
    @Test
    void lAvantSeTourneVersLaPancarteDeCote() {
        // sur la face est d'un coffre qui regardait au nord
        assertEquals(EAST, Forme.devant(1, 0, 0, EAST, null, NORTH));
        // derrière le coffre
        assertEquals(SOUTH, Forme.devant(0, 0, 1, SOUTH, null, NORTH));
        // à l'ouest du coffre mais accrochée à un autre bloc (tournée vers le sud) : vers elle quand même
        assertEquals(WEST, Forme.devant(-1, 0, 0, SOUTH, null, NORTH));
        // au sol à côté du coffre
        assertEquals(NORTH, Forme.devant(0, 0, -1, null, EAST, SOUTH));
    }

    /** Pancarte au-dessus ou en dessous : l'avant dans le sens où elle se lisait. */
    @Test
    void auDessusDansLeSensDeLaPancarte() {
        // murale au-dessus du coffre, accrochée au mur derrière
        assertEquals(EAST, Forme.devant(0, 1, 0, EAST, null, NORTH));
        // au sol sur le coffre, de travers : la direction la plus proche
        assertEquals(SOUTH, Forme.devant(0, 1, 0, null, SOUTH_SOUTH_WEST, NORTH));
        assertEquals(SOUTH, Forme.devant(0, 1, 0, null, SOUTH_WEST, NORTH));
        assertEquals(WEST, Forme.devant(0, -1, 0, null, WEST, NORTH));
        // sans sens lisible : l'avant du coffre, sinon le sud (tonneau tourné vers le haut)
        assertEquals(NORTH, Forme.devant(0, 1, 0, null, null, NORTH));
        assertEquals(SOUTH, Forme.devant(0, 1, 0, null, null, UP));
    }

    /**
     * L'autre moitié d'avant se reconnaît à ce qu'elle est encore collée au coffre gardé : un coffre simple, un entonnoir ou
     * un tonneau posé à sa place depuis n'est pas elle (et n'est jamais vidé ni retiré).
     */
    @Test
    void lAncienneMoitieSeReconnait() {
        // moitié gauche tournée vers le nord : son autre moitié est à l'est
        assertTrue(Forme.ancienneMoitie(Material.CHEST, NORTH, Chest.Type.LEFT, EAST));
        assertTrue(Forme.ancienneMoitie(Material.TRAPPED_CHEST, NORTH, Chest.Type.LEFT, EAST));
        assertFalse(Forme.ancienneMoitie(Material.CHEST, NORTH, Chest.Type.RIGHT, EAST));
        assertFalse(Forme.ancienneMoitie(Material.CHEST, NORTH, Chest.Type.SINGLE, EAST));
        assertFalse(Forme.ancienneMoitie(Material.HOPPER, NORTH, null, EAST));
        assertFalse(Forme.ancienneMoitie(Material.BARREL, NORTH, null, EAST));
        assertFalse(Forme.ancienneMoitie(Material.AIR, null, null, EAST));
    }

    /** La moitié gardée d'un coffre double : celle où la pancarte est accrochée, sinon celle qu'elle touche. */
    @Test
    void laMoitieGardee() {
        CleBloc gauche = new CleBloc("w", 0, 64, 0);
        CleBloc droite = new CleBloc("w", 1, 64, 0);
        List<CleBloc> moities = List.of(gauche, droite);
        // murale devant la droite (accrochée vers le nord)
        assertEquals(droite, Forme.principal(new CleBloc("w", 1, 64, 1), NORTH, moities));
        // au bout du coffre double, côté droite
        assertEquals(droite, Forme.principal(new CleBloc("w", 2, 64, 0), WEST, moities));
        // au sol sur la droite
        assertEquals(droite, Forme.principal(new CleBloc("w", 1, 65, 0), null, moities));
        // accrochée au mur mais posée au-dessus de la gauche
        assertEquals(gauche, Forme.principal(new CleBloc("w", 0, 65, 0), NORTH, moities));
        // rien ne la touche (ne devrait pas arriver) : la première
        assertEquals(gauche, Forme.principal(new CleBloc("w", 5, 64, 5), null, moities));
        // coffre simple
        assertEquals(gauche, Forme.principal(new CleBloc("w", 0, 64, 1), BlockFace.NORTH, List.of(gauche)));
    }
}
