package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EcrivainTest {

    static Shop shop(long id) {
        return new Shop(id, new UUID(0, 1), new CleBloc("w", (int) id, 64, 0), null, BlockFace.NORTH, new byte[]{1}, "i", 1,
                100, -1, 1, false, false, false, Shop.Type.JOUEUR, 0, 0);
    }

    @Test
    void unStockIlisibleResteAEnregistrerSansBloquerLesAutres() {
        Set<Long> sales = ConcurrentHashMap.newKeySet();
        sales.addAll(List.of(1L, 2L, 3L));
        List<String> avertissements = new ArrayList<>();
        EcritureEnAttente.Lot lot = Ecrivain.copier(List.of(), sales, id -> {
            if (id == 2) {
                throw new IllegalStateException("objet cassé");
            }
            return new byte[]{(byte) id};
        }, avertissements::add);
        assertEquals(Set.of(1L, 3L), Set.copyOf(lot.stocks().stream().map(DepotShops.InstantaneStock::shopId).toList()));
        assertEquals(Set.of(2L), sales);
        assertEquals(1, avertissements.size());
    }

    @Test
    void unShopModifieEstCopieEtNettoye() {
        Shop modifie = shop(1);
        modifie.mettreEnPause(true);
        Shop intact = shop(2);
        EcritureEnAttente.Lot lot = Ecrivain.copier(List.of(modifie, intact), ConcurrentHashMap.newKeySet(), id -> null, a -> { });
        assertEquals(1, lot.shops().size());
        assertEquals(1L, lot.shops().getFirst().id());
        assertFalse(modifie.estSale());
    }

    @Test
    void unStockQuiNEstPlusEnMemoireNEstPasEcrit() {
        Set<Long> sales = ConcurrentHashMap.newKeySet();
        sales.add(7L);
        EcritureEnAttente.Lot lot = Ecrivain.copier(List.of(), sales, id -> null, a -> { });
        assertEquals(0, lot.stocks().size());
        assertEquals(Set.of(), sales);
    }
}
