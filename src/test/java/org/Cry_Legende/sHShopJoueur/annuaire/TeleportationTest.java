package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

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
}
