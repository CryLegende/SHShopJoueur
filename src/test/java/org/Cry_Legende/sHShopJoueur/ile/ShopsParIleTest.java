package org.Cry_Legende.sHShopJoueur.ile;

import org.Cry_Legende.sHShopJoueur.boutique.Attente;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopsParIleTest {

    static final UUID PROPRIO = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID ILE_A = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    static final UUID ILE_B = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    /** Une île par centaine de blocs en x : x < 100 île A, x entre 100 et 199 île B, au-delà de 200 hors d'une île. */
    static final java.util.function.Function<CleBloc, UUID> ILES = bloc -> bloc.x() < 100 ? ILE_A : bloc.x() < 200 ? ILE_B : null;

    final Registre registre = new Registre();
    final List<Attente> attentes = new ArrayList<>();
    final Map<CleBloc, Integer> recherches = new HashMap<>();
    final ShopsParIle comptes = new ShopsParIle(registre, () -> List.copyOf(attentes), bloc -> {
        recherches.merge(bloc, 1, Integer::sum);
        return ILES.apply(bloc);
    });

    static Shop shop(long id, int x, Shop.Type type) {
        return new Shop(id, PROPRIO, new CleBloc("superiorworld", x, 64, 0), null, BlockFace.NORTH, new byte[]{1}, "i", 1, 100, -1,
                3, false, false, false, type, 0L, 0L);
    }

    @Test
    void compteLesShopsDeChaqueIle() {
        registre.ajouter(shop(1, 10, Shop.Type.JOUEUR));
        registre.ajouter(shop(2, 20, Shop.Type.JOUEUR));
        registre.ajouter(shop(3, 150, Shop.Type.JOUEUR));
        assertEquals(2, comptes.compter(ILE_A));
        assertEquals(1, comptes.compter(ILE_B));
        assertEquals(0, comptes.compter(UUID.randomUUID()));
    }

    @Test
    void unShopHorsDeToutIleOuDuServeurNeCompteNullePart() {
        registre.ajouter(shop(1, 250, Shop.Type.JOUEUR));
        registre.ajouter(shop(2, 10, Shop.Type.SERVEUR));
        assertEquals(0, comptes.compter(ILE_A));
        assertEquals(0, comptes.compter(ILE_B));
    }

    @Test
    void unCoffreBoutiquePasEncoreRegleCompteDejaCommeUnShop() {
        registre.ajouter(shop(1, 10, Shop.Type.JOUEUR));
        attentes.add(new Attente(new CleBloc("superiorworld", 30, 64, 0), PROPRIO, 1, BlockFace.SOUTH));
        attentes.add(new Attente(new CleBloc("superiorworld", 130, 64, 0), PROPRIO, 1, BlockFace.SOUTH));
        assertEquals(2, comptes.compter(ILE_A));
        assertEquals(1, comptes.compter(ILE_B));
    }

    @Test
    void unShopRetireNeComptePlus() {
        Shop s = shop(1, 10, Shop.Type.JOUEUR);
        registre.ajouter(s);
        registre.ajouter(shop(2, 11, Shop.Type.JOUEUR));
        registre.retirer(s);
        assertEquals(1, comptes.compter(ILE_A));
    }

    @Test
    void lIleDUnShopEstChercheeUneSeuleFois() {
        Shop s = shop(1, 10, Shop.Type.JOUEUR);
        registre.ajouter(s);
        comptes.compter(ILE_A);
        comptes.compter(ILE_A);
        comptes.compter(ILE_B);
        assertEquals(1, recherches.get(s.bloc()));
        assertEquals(ILE_A, s.ile());
    }

    @Test
    void uneIleNonTrouveeEstChercheeDeNouveau() {
        Shop s = shop(1, 250, Shop.Type.JOUEUR);
        registre.ajouter(s);
        comptes.compter(ILE_A);
        comptes.compter(ILE_A);
        assertEquals(2, recherches.get(s.bloc()));
        assertEquals(null, s.ile());
    }
}
