package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.block.BlockFace;

import java.util.UUID;

/** Fabrique de shops pour les tests. */
final class ShopsDeTest {

    static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private ShopsDeTest() {
    }

    static Shop shop(long id, UUID proprietaire, CleBloc bloc, CleBloc bloc2, String identite, int lot, long prixVente, long prixRachat) {
        return new Shop(id, proprietaire, bloc, bloc2, BlockFace.NORTH, new byte[]{1}, identite, lot, prixVente, prixRachat,
                3, false, false, false, Shop.Type.JOUEUR, 0L, 0L);
    }
}
