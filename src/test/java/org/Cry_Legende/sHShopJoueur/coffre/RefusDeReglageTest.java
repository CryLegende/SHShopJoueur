package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Une fenêtre de réglage restée ouverte ne vaut que tant que le joueur gère le shop et que le shop propose le même objet. */
class RefusDeReglageTest {

    static Shop shop() {
        return new Shop(1, UUID.randomUUID(), new CleBloc("w", 0, 64, 0), null, BlockFace.NORTH, new byte[]{1}, "diamant",
                1, 100_000, 90_000, 6, false, false, false, Shop.Type.JOUEUR, 0, 0);
    }

    @Test
    void unGerantRegleSonShop() {
        assertNull(Creation.refusDeReglage(true, shop(), "diamant"));
    }

    @Test
    void unMembreExcluNeRegleplus() {
        assertEquals("info.reglage-droit-ile", Creation.refusDeReglage(false, shop(), "diamant"));
    }

    @Test
    void unShopQuiFermeNeSeReglePlus() {
        Shop shop = shop();
        shop.commencerFermeture();
        assertEquals("erreur.coffre-disparu", Creation.refusDeReglage(true, shop, "diamant"));
    }

    /** Un prix de rachat tapé pour des diamants ne doit pas s'appliquer à la terre qu'un autre gérant vient de choisir. */
    @Test
    void leShopAChangeDObjetEntreTemps() {
        Shop shop = shop();
        Registre registre = new Registre();
        registre.ajouter(shop);
        registre.changerIdentite(shop, "terre");
        assertEquals("erreur.shop-change", Creation.refusDeReglage(true, shop, "diamant"));
        assertNull(Creation.refusDeReglage(true, shop, "terre"));
    }
}
