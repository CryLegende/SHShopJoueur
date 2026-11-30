package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Les blocs qui portent un shop : le Coffre boutique (un coffre), et les coffres piégés et tonneaux repris des anciens
 * shops ChestShop, sur un bloc ou sur les deux moitiés d'un coffre double.
 */
public final class Blocs {

    private Blocs() {
    }

    public static boolean porteShop(Material materiau) {
        return materiau == Material.CHEST || materiau == Material.TRAPPED_CHEST || materiau == Material.BARREL;
    }

    /** Le bloc, puis l'autre moitié d'un coffre double. */
    public static List<CleBloc> blocs(Shop shop) {
        return shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
    }

    /** L'inventaire de ce bloc seul (une moitié de coffre double, un tonneau), ou null. */
    public static Inventory inventaire(Block bloc) {
        BlockState etat = bloc.getState(false);
        if (etat instanceof Chest coffre) {
            return coffre.getBlockInventory();
        }
        return etat instanceof Container conteneur ? conteneur.getInventory() : null;
    }

    /** Les blocs du monde derrière un inventaire (coffre, coffre double, tonneau). */
    public static List<Block> blocsDe(InventoryHolder titulaire) {
        List<Block> blocs = new ArrayList<>(2);
        if (titulaire instanceof DoubleChest double_) {
            if (double_.getLeftSide(false) instanceof BlockInventoryHolder gauche) {
                blocs.add(gauche.getBlock());
            }
            if (double_.getRightSide(false) instanceof BlockInventoryHolder droite) {
                blocs.add(droite.getBlock());
            }
        } else if (titulaire instanceof BlockInventoryHolder bloc) {
            blocs.add(bloc.getBlock());
        }
        return blocs;
    }

    /**
     * Côté où se trouve l'autre moitié d'un coffre double, lu sur le bloc lui-même (même règle que le jeu) : son chunk n'a pas
     * à être chargé. null pour un coffre simple.
     */
    public static BlockFace autreMoitie(BlockFace devant, org.bukkit.block.data.type.Chest.Type type) {
        BlockFace horaire = switch (devant) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> null;
        };
        if (horaire == null) {
            return null;
        }
        return switch (type) {
            case LEFT -> horaire;
            case RIGHT -> horaire.getOppositeFace();
            case SINGLE -> null;
        };
    }

    /** Charge les chunks de tous les blocs du shop (les deux moitiés d'un coffre double peuvent être dans deux chunks). */
    public static CompletableFuture<Void> charger(World monde, Shop shop) {
        return CompletableFuture.allOf(blocs(shop).stream()
                .map(cle -> monde.getChunkAtAsync(cle.x() >> 4, cle.z() >> 4))
                .toArray(CompletableFuture[]::new));
    }
}
