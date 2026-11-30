package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.block.BlockFace;

import java.util.UUID;

/** Un Coffre boutique posé mais pas encore réglé : sa place, qui l'a posé, son niveau et le sens de son avant. */
public record Attente(CleBloc bloc, UUID proprietaire, int niveau, BlockFace face) {
}
