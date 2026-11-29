package org.Cry_Legende.sHShopJoueur.migration;

import org.bukkit.block.BlockFace;

/** Face où se pose l'étiquette d'un shop converti : celle de la pancarte murale, sinon l'avant du coffre. */
public final class Faces {

    private Faces() {
    }

    /**
     * @param panneau face d'une pancarte murale (ou orientation d'une pancarte au sol quand le coffre n'a pas d'avant), ou null
     * @param conteneur avant du coffre ou du tonneau (un tonneau peut regarder en haut ou en bas)
     */
    public static BlockFace etiquette(BlockFace panneau, BlockFace conteneur) {
        if (cardinale(panneau)) {
            return panneau;
        }
        if (cardinale(conteneur)) {
            return conteneur;
        }
        if (panneau != null && panneau != BlockFace.UP && panneau != BlockFace.DOWN && panneau != BlockFace.SELF) {
            return Math.abs(panneau.getModZ()) >= Math.abs(panneau.getModX())
                    ? (panneau.getModZ() < 0 ? BlockFace.NORTH : BlockFace.SOUTH)
                    : (panneau.getModX() < 0 ? BlockFace.WEST : BlockFace.EAST);
        }
        return BlockFace.SOUTH;
    }

    public static boolean cardinale(BlockFace face) {
        return face == BlockFace.NORTH || face == BlockFace.SOUTH || face == BlockFace.EAST || face == BlockFace.WEST;
    }
}
