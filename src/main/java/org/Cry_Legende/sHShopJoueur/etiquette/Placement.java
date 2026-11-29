package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;

/**
 * Position et orientation de l'étiquette d'un shop : 0,045 bloc devant la face avant du coffre (le texte ne s'enfonce
 * jamais dans le bois), au ras du bas (le texte monte depuis là), tournée vers celui qui regarde la face. Sur un coffre
 * double, au milieu des deux moitiés.
 */
public record Placement(double x, double y, double z, float yaw) {

    private static final double DEVANT = 0.545;
    private static final double BAS = 0.04;

    public static Placement de(CleBloc bloc, CleBloc bloc2, BlockFace face) {
        double cx = bloc.x() + 0.5;
        double cz = bloc.z() + 0.5;
        if (bloc2 != null) {
            cx = (bloc.x() + bloc2.x()) / 2.0 + 0.5;
            cz = (bloc.z() + bloc2.z()) / 2.0 + 0.5;
        }
        BlockFace f = face == null ? BlockFace.SOUTH : face;
        float yaw = switch (f) {
            case NORTH -> 0f;
            case EAST -> 90f;
            case WEST -> 270f;
            default -> 180f;
        };
        return new Placement(cx + f.getModX() * DEVANT, bloc.y() + BAS, cz + f.getModZ() * DEVANT, yaw);
    }
}
