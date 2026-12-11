package org.Cry_Legende.sHShopJoueur.ile;

import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.Marque;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteShopsTest {

    static final UUID ILE_A = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    static final UUID ILE_B = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    @Test
    void sousLaLimiteToutPasse() {
        assertTrue(LimiteShops.autorise(0, 10, null, ILE_A));
        assertTrue(LimiteShops.autorise(9, 10, null, ILE_A));
        assertFalse(LimiteShops.autorise(10, 10, null, ILE_A));
    }

    @Test
    void uneIleAuDessusDeSaLimiteDeplaceUnShopRamasse() {
        // 12 shops pour une limite de 10 : un shop ramassé (11 restent) se repose, l'île retrouve ses 12
        Marque marque = new Marque(ILE_A, 12);
        assertFalse(LimiteShops.autorise(11, 10, null, ILE_A));
        assertTrue(LimiteShops.autorise(11, 10, marque, ILE_A));
        // elle n'en gagne pas un de plus avec ce coffre
        assertFalse(LimiteShops.autorise(12, 10, marque, ILE_A));
    }

    @Test
    void unCoffreMarqueSurUneAutreIleSuitLaLimite() {
        Marque marque = new Marque(ILE_A, 12);
        assertFalse(LimiteShops.autorise(10, 10, marque, ILE_B));
        assertTrue(LimiteShops.autorise(9, 10, marque, ILE_B));
    }

    /** Limite 10, les 10 shops ramassés, 10 coffres neufs posés : les 10 coffres marqués sont refusés. */
    @Test
    void ramasserTouteLIlePoserDuNeufPuisReposerLesMarquesEstRefuse() {
        int limite = 10;
        List<Marque> ramasses = new ArrayList<>();
        for (int compte = limite; compte >= 1; compte--) {
            // chaque ramassage note ce que l'île portait juste avant
            ramasses.add(new Marque(ILE_A, compte));
        }
        int surLIle = 0;
        for (int neuf = 0; neuf < 10; neuf++) {
            assertTrue(LimiteShops.autorise(surLIle, limite, null, ILE_A), "coffre neuf " + neuf);
            surLIle++;
        }
        assertEquals(10, surLIle);
        assertFalse(LimiteShops.autorise(surLIle, limite, null, ILE_A));
        for (Marque marque : ramasses) {
            assertFalse(LimiteShops.autorise(surLIle, limite, marque, ILE_A), "marque de " + marque.compte());
        }
    }

    /** Une île au-dessus de sa limite, tout ramassé : elle ne dépasse jamais le plus grand de sa limite et de ses 12 shops. */
    @Test
    void uneIleNeDepasseJamaisLePlusGrandDeSaLimiteEtDeCeQuElleAvait() {
        int limite = 10;
        List<Marque> restants = new ArrayList<>();
        for (int compte = 12; compte >= 1; compte--) {
            restants.add(new Marque(ILE_A, compte));
        }
        int surLIle = 0;
        boolean pose = true;
        while (pose && !restants.isEmpty()) {
            pose = false;
            for (Marque marque : new ArrayList<>(restants)) {
                if (LimiteShops.autorise(surLIle, limite, marque, ILE_A)) {
                    restants.remove(marque);
                    surLIle++;
                    pose = true;
                    break;
                }
            }
        }
        assertTrue(surLIle <= 12, "posés : " + surLIle);
        assertTrue(surLIle >= limite, "posés : " + surLIle);
    }

    @Test
    void deplacerUnSeulShopAUneIleExactementALaLimiteMarche() {
        // 10 pour 10 : le shop ramassé (9 restent) se repose, puis plus rien
        Marque marque = new Marque(ILE_A, 10);
        assertTrue(LimiteShops.autorise(9, 10, marque, ILE_A));
        assertFalse(LimiteShops.autorise(10, 10, marque, ILE_A));
    }
}
