package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les blocs qui portent un shop : le Coffre boutique, et les coffres piégés et tonneaux des anciens shops à pancarte. */
class BlocsTest {

    private static Shop shop(CleBloc bloc, CleBloc bloc2) {
        return new Shop(1, new UUID(0, 1), bloc, bloc2, BlockFace.SOUTH, new byte[]{1}, "exact|minecraft:dirt|x", 1, 100, 0,
                3, false, false, false, Shop.Type.JOUEUR, 0L, 0L);
    }

    @Test
    void lesTroisConteneursDesShops() {
        assertTrue(Blocs.porteShop(Material.CHEST));
        assertTrue(Blocs.porteShop(Material.TRAPPED_CHEST));
        assertTrue(Blocs.porteShop(Material.BARREL));
        assertFalse(Blocs.porteShop(Material.HOPPER));
        assertFalse(Blocs.porteShop(Material.ENDER_CHEST));
        assertFalse(Blocs.porteShop(Material.SHULKER_BOX));
        assertFalse(Blocs.porteShop(Material.AIR));
    }

    @Test
    void lesBlocsDUnShopSimpleOuDouble() {
        CleBloc a = new CleBloc("w", 1, 64, 1);
        CleBloc b = new CleBloc("w", 2, 64, 1);
        assertEquals(List.of(a), Blocs.blocs(shop(a, null)));
        assertEquals(List.of(a, b), Blocs.blocs(shop(a, b)));
    }

    /**
     * L'autre moitié d'un coffre double se lit sur le bloc lui-même (même règle que le jeu), sans que son chunk soit chargé :
     * une moitié « gauche » a l'autre à sa droite dans le sens des aiguilles d'une montre, une « droite » dans l'autre sens.
     */
    @Test
    void lAutreMoitieDUnCoffreDouble() {
        assertEquals(BlockFace.EAST, Blocs.autreMoitie(BlockFace.NORTH, org.bukkit.block.data.type.Chest.Type.LEFT));
        assertEquals(BlockFace.WEST, Blocs.autreMoitie(BlockFace.NORTH, org.bukkit.block.data.type.Chest.Type.RIGHT));
        assertEquals(BlockFace.SOUTH, Blocs.autreMoitie(BlockFace.EAST, org.bukkit.block.data.type.Chest.Type.LEFT));
        assertEquals(BlockFace.NORTH, Blocs.autreMoitie(BlockFace.EAST, org.bukkit.block.data.type.Chest.Type.RIGHT));
        assertEquals(BlockFace.WEST, Blocs.autreMoitie(BlockFace.SOUTH, org.bukkit.block.data.type.Chest.Type.LEFT));
        assertEquals(BlockFace.NORTH, Blocs.autreMoitie(BlockFace.WEST, org.bukkit.block.data.type.Chest.Type.LEFT));
        assertEquals(null, Blocs.autreMoitie(BlockFace.NORTH, org.bukkit.block.data.type.Chest.Type.SINGLE));
    }

    @Test
    void unShopGardeSonConteneur() {
        CleBloc a = new CleBloc("w", 1, 64, 1);
        assertEquals(Material.CHEST, shop(a, null).conteneur());
        Shop tonneau = new Shop(1, new UUID(0, 1), a, null, BlockFace.SOUTH, Material.BARREL, new byte[]{1}, "exact|x", 1, 100, 0,
                3, false, false, false, Shop.Type.JOUEUR, 0L, 0L);
        assertEquals(Material.BARREL, tonneau.conteneur());
    }
}
