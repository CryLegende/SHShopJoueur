package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.List;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Où arrive le joueur envoyé vers un shop : devant sa face, pieds et tête libres, sol solide, tourné vers le coffre. */
class TeleportationTest {

    /** Un monde de test : un sol plein en y = 64 et des blocs ajoutés au-dessus. */
    static class Monde implements Teleportation.Monde {
        final Set<String> pleins = new HashSet<>();

        Monde plein(int x, int y, int z) {
            this.pleins.add(x + "," + y + "," + z);
            return this;
        }

        @Override
        public boolean passable(int x, int y, int z) {
            return y > 64 && !this.pleins.contains(x + "," + y + "," + z);
        }

        @Override
        public boolean solide(int x, int y, int z) {
            return y <= 64 || this.pleins.contains(x + "," + y + "," + z);
        }
    }

    static final CleBloc SHOP = new CleBloc("w", 10, 65, 10);

    @Test
    void devantLaFaceTourneVersLeCoffre() {
        Monde monde = new Monde().plein(10, 65, 10);
        Teleportation.Point p = Teleportation.devant(SHOP, BlockFace.SOUTH, monde);
        assertNotNull(p);
        assertEquals(10.5, p.x(), 1e-9);
        assertEquals(65.0, p.y(), 1e-9);
        assertEquals(12.5, p.z(), 1e-9);
        assertEquals(180f, p.yaw());
    }

    @Test
    void devantBloqueOnPasseSurLeCote() {
        Monde monde = new Monde().plein(10, 65, 10).plein(10, 65, 11).plein(10, 65, 12).plein(10, 66, 12).plein(10, 66, 11);
        Teleportation.Point p = Teleportation.devant(SHOP, BlockFace.SOUTH, monde);
        assertNotNull(p);
        assertEquals(65.0, p.y(), 1e-9);
        // à côté du coffre, tourné vers lui
        assertEquals(10.5, p.z(), 1e-9);
    }

    @Test
    void unShopEnHauteurSeVoitDepuisLeSolDuDessous() {
        CleBloc enHaut = new CleBloc("w", 10, 66, 10);
        Monde monde = new Monde().plein(10, 65, 10).plein(10, 66, 10);
        Teleportation.Point p = Teleportation.devant(enHaut, BlockFace.SOUTH, monde);
        assertNotNull(p);
        assertEquals(65.0, p.y(), 1e-9);
    }

    @Test
    void aucunEndroitSurNestPasInvente() {
        Monde monde = new Monde() {
            @Override
            public boolean passable(int x, int y, int z) {
                return false;
            }
        };
        assertNull(Teleportation.devant(SHOP, BlockFace.SOUTH, monde));
    }

    /** On n'arrive pas dans le feu, une toile, un buisson de baies, de la neige poudreuse ou un portail. */
    @Test
    void lesBlocsOuOnNArrivePas() {
        for (org.bukkit.Material m : List.of(org.bukkit.Material.FIRE, org.bukkit.Material.SOUL_FIRE, org.bukkit.Material.COBWEB,
                org.bukkit.Material.SWEET_BERRY_BUSH, org.bukkit.Material.POWDER_SNOW, org.bukkit.Material.NETHER_PORTAL,
                org.bukkit.Material.END_PORTAL, org.bukkit.Material.WITHER_ROSE)) {
            org.junit.jupiter.api.Assertions.assertTrue(Teleportation.dangereux(m), m.name());
        }
        org.junit.jupiter.api.Assertions.assertFalse(Teleportation.dangereux(org.bukkit.Material.AIR));
        org.junit.jupiter.api.Assertions.assertFalse(Teleportation.dangereux(org.bukkit.Material.SHORT_GRASS));
    }

    /** Ni sur du magma, un cactus, un feu de camp ou une stalagmite. */
    @Test
    void lesSolsOuOnNArrivePas() {
        for (org.bukkit.Material m : List.of(org.bukkit.Material.MAGMA_BLOCK, org.bukkit.Material.CACTUS, org.bukkit.Material.CAMPFIRE,
                org.bukkit.Material.SOUL_CAMPFIRE, org.bukkit.Material.POINTED_DRIPSTONE)) {
            org.junit.jupiter.api.Assertions.assertTrue(Teleportation.solDangereux(m), m.name());
        }
        org.junit.jupiter.api.Assertions.assertFalse(Teleportation.solDangereux(org.bukkit.Material.STONE));
    }
}
