package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;

/**
 * Position et orientation de l'étiquette d'un shop : 0,5175 bloc du centre vers la face avant, soit 0,0175 devant la
 * face d'un bloc plein. Le texte monte au-dessus du coffre : un bloc posé au-dessus n'en cache rien, et le loquet reste
 * derrière (la jauge s'écarte encore autour). Au ras du bas (le texte monte depuis là). Une entité texte se lit du côté
 * où elle regarde : son orientation est celle de la face. Sur un coffre double, au milieu des deux moitiés.
 */
public record Placement(double x, double y, double z, float yaw) {

    /** Devant la face d'un bloc plein (tonneau, ou bloc posé au-dessus d'un coffre). */
    private static final double DEVANT = 0.5175;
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
        double devant = DEVANT;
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
