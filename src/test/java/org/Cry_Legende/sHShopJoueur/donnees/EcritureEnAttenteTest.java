package org.Cry_Legende.sHShopJoueur.donnees;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EcritureEnAttenteTest {

    static DepotShops.InstantaneShop shop(long id, int lot) {
        return new DepotShops.InstantaneShop(id, new UUID(0, 1), new byte[]{1}, "i", lot, 100, -1, 1, false, false, false,
                0, 0, 0, -1);
    }

    static DepotShops.InstantaneStock stock(long id, int octet) {
        return new DepotShops.InstantaneStock(id, new byte[]{(byte) octet});
    }

    /** Base factice : garde ce qui est écrit, peut être injoignable ou refuser certaines lignes. */
    static final class Base implements EcritureEnAttente.Cible {
        final Map<Long, Integer> lots = new HashMap<>();
        final Map<Long, byte[]> stocks = new HashMap<>();
        final Set<Long> refuses = new HashSet<>();
        boolean injoignable;
        Runnable pendant = () -> { };
        int appels;

        @Override
        public void tout(Collection<DepotShops.InstantaneShop> shops, Collection<DepotShops.InstantaneStock> contenus)
                throws SQLException {
            this.appels++;
            this.pendant.run();
            if (this.injoignable) {
                throw new SQLTransientConnectionException("base injoignable");
            }
            for (DepotShops.InstantaneShop s : shops) {
                if (this.refuses.contains(s.id())) {
                    throw new SQLException("Data too long for column 'identite'");
                }
            }
            shops.forEach(s -> this.lots.put(s.id(), s.lot()));
            contenus.forEach(s -> this.stocks.put(s.shopId(), s.contenu()));
        }

        @Override
        public void unShop(DepotShops.InstantaneShop s) throws SQLException {
            this.appels++;
            if (this.injoignable) {
                throw new SQLTransientConnectionException("base injoignable");
            }
            if (this.refuses.contains(s.id())) {
                throw new SQLException("Data too long for column 'identite'");
            }
            this.lots.put(s.id(), s.lot());
        }

        @Override
        public void unStock(DepotShops.InstantaneStock s) throws SQLException {
            this.appels++;
            if (this.injoignable) {
                throw new SQLTransientConnectionException("base injoignable");
            }
            this.stocks.put(s.shopId(), s.contenu());
        }
    }

    final EcritureEnAttente attente = new EcritureEnAttente();
    final Base base = new Base();
    final List<String> avertissements = new ArrayList<>();

    @Test
    void laDerniereCopieDUnShopGagne() {
        this.attente.ajouter(List.of(shop(1, 1)), List.of(stock(1, 1)));
        this.attente.ajouter(List.of(shop(1, 2)), List.of(stock(1, 2)));
        assertEquals(0, this.attente.ecrire(this.base, this.avertissements::add));
        assertEquals(2, this.base.lots.get(1L));
        assertArrayEquals(new byte[]{2}, this.base.stocks.get(1L));
    }

    @Test
    void baseInjoignableToutResteSansGrossir() {
        this.base.injoignable = true;
        for (int i = 1; i <= 100; i++) {
            this.attente.ajouter(List.of(shop(1, i)), List.of(stock(1, i)));
            assertEquals(2, this.attente.ecrire(this.base, this.avertissements::add));
        }
        // une seule tentative groupée par passage : pas de ligne par ligne quand la base ne répond pas
        assertEquals(100, this.base.appels);
        this.base.injoignable = false;
        assertEquals(0, this.attente.ecrire(this.base, this.avertissements::add));
        assertEquals(100, this.base.lots.get(1L));
    }

    @Test
    void uneLigneRefuseeNeBloquePasLesAutres() {
        this.base.refuses.add(2L);
        this.attente.ajouter(List.of(shop(1, 1), shop(2, 2), shop(3, 3)), List.of(stock(1, 9)));
        assertEquals(1, this.attente.ecrire(this.base, this.avertissements::add));
        assertEquals(Set.of(1L, 3L), this.base.lots.keySet());
        assertArrayEquals(new byte[]{9}, this.base.stocks.get(1L));
        assertEquals(1, this.attente.ecrire(this.base, this.avertissements::add));
        // le même refus n'est signalé qu'une fois
        assertEquals(1, this.avertissements.stream().filter(a -> a.contains("shop 2")).count());
    }

    @Test
    void uneCopiePlusRecentePendantLEcritureResteEnAttente() {
        this.attente.ajouter(List.of(shop(1, 4)), List.of());
        this.base.pendant = () -> this.attente.ajouter(List.of(shop(1, 5)), List.of());
        assertEquals(1, this.attente.ecrire(this.base, this.avertissements::add));
        assertEquals(4, this.base.lots.get(1L));
        this.base.pendant = () -> { };
        assertEquals(0, this.attente.ecrire(this.base, this.avertissements::add));
        assertEquals(5, this.base.lots.get(1L));
    }

    /** Base coupée puis revenue : la réserve rendue quand un shop change d'objet ne revient pas en double. */
    @Test
    void uneReserveRendueNestPlusEcrite() {
        this.base.injoignable = true;
        this.attente.ajouter(List.of(shop(1, 1)), List.of(stock(1, 64), stock(2, 7)));
        this.attente.ecrire(this.base, this.avertissements::add);
        this.attente.oublierStock(1);
        this.base.injoignable = false;
        assertEquals(0, this.attente.ecrire(this.base, this.avertissements::add));
        assertFalse(this.base.stocks.containsKey(1L));
        assertArrayEquals(new byte[]{7}, this.base.stocks.get(2L));
        assertEquals(1, this.base.lots.get(1L));
    }

    @Test
    void unShopSupprimeNestPlusEcrit() {
        this.attente.ajouter(List.of(shop(1, 1)), List.of(stock(1, 1)));
        this.attente.oublier(1);
        assertEquals(0, this.attente.enAttente());
        assertEquals(0, this.attente.ecrire(this.base, this.avertissements::add));
        assertFalse(this.base.lots.containsKey(1L));
        assertEquals(0, this.base.appels);
    }
}
