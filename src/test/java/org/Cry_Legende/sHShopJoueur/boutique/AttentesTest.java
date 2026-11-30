package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les Coffres boutique posés pas encore réglés : retrouvés par leur place et par leur chunk (étiquette envoyée avec lui). */
class AttentesTest {

    static final UUID ALICE = new UUID(0, 1);

    @Test
    void unCoffrePoseSeRetrouveDansSonChunk() {
        Attentes attentes = new Attentes();
        CleBloc bloc = new CleBloc("w", -1, 64, 17);
        attentes.ajouter(new Attente(bloc, ALICE, 2, BlockFace.NORTH));
        assertEquals(1, attentes.dansChunk(new CleChunk("w", -1, 1)).size());
        assertTrue(attentes.dansChunk(new CleChunk("w", 0, 1)).isEmpty());
        assertEquals(2, attentes.a(bloc).orElseThrow().niveau());
    }

    @Test
    void unCoffreRegleOuCasseDisparait() {
        Attentes attentes = new Attentes();
        CleBloc bloc = new CleBloc("w", 5, 64, 5);
        attentes.ajouter(new Attente(bloc, ALICE, 1, BlockFace.SOUTH));
        assertTrue(attentes.retirer(bloc).isPresent());
        assertTrue(attentes.dansChunk(new CleChunk("w", 0, 0)).isEmpty());
        assertTrue(attentes.retirer(bloc).isEmpty());
        assertEquals(0, attentes.toutes().size());
    }
}
