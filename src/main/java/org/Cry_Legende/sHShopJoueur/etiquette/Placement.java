package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;

/**
 * Position et orientation de l'étiquette d'un shop : 0,455 bloc du centre vers la face avant, soit 0,0175 devant le
 * bois (la face d'un coffre est en retrait d'un seizième ; le loquet dépasse au travers, la jauge s'écarte autour), au
 * ras du bas (le texte monte depuis là). Une entité texte se lit du côté où elle regarde : son orientation est celle de
 * la face. Sur un coffre double, au milieu des deux moitiés.
 */
public record Placement(double x, double y, double z, float yaw) {

    private static final double DEVANT = 0.455;
    /** Un tonneau est un bloc plein : sa face est à 0,5 du centre. */
    private static final double DEVANT_BLOC_PLEIN = 0.5175;
    private static final double BAS = 0.04;

    /**
     * Vrai quand l'étiquette couvre les deux moitiés d'un coffre double (face sur son long côté) ; faux pour un coffre
     * simple ou le bout d'un coffre double (la face regarde dans l'axe des deux moitiés).
     */
    public static boolean large(CleBloc bloc, CleBloc bloc2, BlockFace face) {
        if (bloc2 == null) {
            return false;
        }
        BlockFace f = face == null ? BlockFace.SOUTH : face;
        return f.getModX() * (bloc2.x() - bloc.x()) == 0 && f.getModZ() * (bloc2.z() - bloc.z()) == 0;
    }

    public static Placement de(CleBloc bloc, CleBloc bloc2, BlockFace face) {
        return de(bloc, bloc2, face, org.bukkit.Material.CHEST);
    }

    public static Placement de(CleBloc bloc, CleBloc bloc2, BlockFace face, org.bukkit.Material conteneur) {
        double devant = conteneur == org.bukkit.Material.BARREL ? DEVANT_BLOC_PLEIN : DEVANT;
        BlockFace f = face == null ? BlockFace.SOUTH : face;
        double cx = bloc.x() + 0.5;
        double cz = bloc.z() + 0.5;
        if (bloc2 != null) {
            if (large(bloc, bloc2, f)) {
                cx = (bloc.x() + bloc2.x()) / 2.0 + 0.5;
                cz = (bloc.z() + bloc2.z()) / 2.0 + 0.5;
            } else {
                // bout du coffre double : sur la moitié de ce côté
                int versBloc2 = f.getModX() * (bloc2.x() - bloc.x()) + f.getModZ() * (bloc2.z() - bloc.z());
                CleBloc auBout = versBloc2 > 0 ? bloc2 : bloc;
                cx = auBout.x() + 0.5;
                cz = auBout.z() + 0.5;
            }
        }
        float yaw = switch (f) {
            case NORTH -> 180f;
            case EAST -> 270f;
            case WEST -> 90f;
            default -> 0f;
        };
        return new Placement(cx + f.getModX() * devant, bloc.y() + BAS, cz + f.getModZ() * devant, yaw);
    }
}
