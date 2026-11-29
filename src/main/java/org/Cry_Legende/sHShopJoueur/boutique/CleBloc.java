package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.block.Block;

/** Position d'un bloc : monde et coordonnées entières. */
public record CleBloc(String monde, int x, int y, int z) {

    public static CleBloc de(Block bloc) {
        return new CleBloc(bloc.getWorld().getName(), bloc.getX(), bloc.getY(), bloc.getZ());
    }

    public CleChunk chunk() {
        return new CleChunk(this.monde, this.x >> 4, this.z >> 4);
    }
}
