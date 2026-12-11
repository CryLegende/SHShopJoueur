package org.Cry_Legende.sHShopJoueur.ile;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteShopsTest {

    static final UUID ILE_A = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    static final UUID ILE_B = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    @Test
    void unShopRamasseReposeSurSonIleEstUnDeplacement() {
        assertTrue(LimiteShops.deplacement(ILE_A, ILE_A));
        assertTrue(LimiteShops.deplacement(UUID.fromString(ILE_A.toString()), ILE_A));
    }

    @Test
    void unCoffreVenuDUneAutreIleSuitLaLimite() {
        assertFalse(LimiteShops.deplacement(ILE_B, ILE_A));
    }

    @Test
    void unCoffreSansMarqueSuitLaLimite() {
        assertFalse(LimiteShops.deplacement(null, ILE_A));
    }
}
