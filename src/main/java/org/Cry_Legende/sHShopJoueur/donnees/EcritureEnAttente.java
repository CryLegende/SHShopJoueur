package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Ce qui attend d'être écrit en base : la dernière copie de chaque shop et de chaque stock modifié. Une copie plus
 * récente remplace la précédente, si bien que la file ne grossit pas quand la base est injoignable. L'écriture se fait
 * d'un bloc ; si la base répond mais refuse le bloc, chaque ligne est écrite seule, pour qu'une ligne refusée ne bloque
 * pas les autres. Une copie ne quitte la file qu'une fois écrite, et seulement si aucune copie plus récente n'est arrivée
 * pendant l'écriture. « ecrire » ne s'appelle que depuis un seul fil à la fois.
 */
public final class EcritureEnAttente {

    /** Là où les copies sont écrites (la base, ou une base factice dans les tests). */
    public interface Cible {
        /** Écrit tout d'un coup, dans une seule transaction. */
        void tout(Collection<DepotShops.InstantaneShop> shops, Collection<DepotShops.InstantaneStock> stocks) throws SQLException;

        void unShop(DepotShops.InstantaneShop shop) throws SQLException;

        void unStock(DepotShops.InstantaneStock stock) throws SQLException;
    }

    /** Copies prises au même passage. */
    public record Lot(List<DepotShops.InstantaneShop> shops, List<DepotShops.InstantaneStock> stocks) {
    }

    private final Map<Long, DepotShops.InstantaneShop> shops = new HashMap<>();
    private final Map<Long, DepotShops.InstantaneStock> stocks = new HashMap<>();
    /** Dernier refus signalé par ligne (fil d'écriture seulement), pour ne pas répéter le même message à chaque passage. */
    private final Map<String, String> refusSignales = new HashMap<>();
    private boolean injoignableSignale;

    public synchronized void ajouter(Collection<DepotShops.InstantaneShop> nouveauxShops,
                                     Collection<DepotShops.InstantaneStock> nouveauxStocks) {
        for (DepotShops.InstantaneShop copie : nouveauxShops) {
            this.shops.put(copie.id(), copie);
        }
        for (DepotShops.InstantaneStock copie : nouveauxStocks) {
            this.stocks.put(copie.shopId(), copie);
        }
    }

    /** Le shop est supprimé : ses copies en attente ne doivent plus être écrites. */
    public synchronized void oublier(long shopId) {
        this.shops.remove(shopId);
        this.stocks.remove(shopId);
    }

    /** Le stock du shop vient d'être vidé autrement (rendu à son propriétaire) : sa copie d'avant ne doit plus être écrite. */
    public synchronized void oublierStock(long shopId) {
        this.stocks.remove(shopId);
    }

    public synchronized int enAttente() {
        return this.shops.size() + this.stocks.size();
    }

    /** Écrit ce qui attend ; rend le nombre de copies encore en attente après ce passage. */
    public int ecrire(Cible cible, Consumer<String> avertir) {
        List<DepotShops.InstantaneShop> lotShops;
        List<DepotShops.InstantaneStock> lotStocks;
        synchronized (this) {
            if (this.shops.isEmpty() && this.stocks.isEmpty()) {
                return 0;
            }
            lotShops = List.copyOf(this.shops.values());
            lotStocks = List.copyOf(this.stocks.values());
        }
        try {
            cible.tout(lotShops, lotStocks);
            retirerEcrits(lotShops, lotStocks);
            this.refusSignales.clear();
            if (this.injoignableSignale) {
                this.injoignableSignale = false;
                avertir.accept("Base de nouveau joignable : les shops en attente sont enregistrés.");
            }
            return enAttente();
        } catch (SQLException e) {
            if (injoignable(e)) {
                signalerInjoignable(e, avertir);
                return enAttente();
            }
        }
        for (DepotShops.InstantaneShop copie : lotShops) {
            try {
                cible.unShop(copie);
                retirerEcrits(List.of(copie), List.of());
                this.refusSignales.remove("shop " + copie.id());
            } catch (SQLException e) {
                if (injoignable(e)) {
                    signalerInjoignable(e, avertir);
                    return enAttente();
                }
                signalerRefus("shop " + copie.id(), e, avertir);
            }
        }
        for (DepotShops.InstantaneStock copie : lotStocks) {
            try {
                cible.unStock(copie);
                retirerEcrits(List.of(), List.of(copie));
                this.refusSignales.remove("stock du shop " + copie.shopId());
            } catch (SQLException e) {
                if (injoignable(e)) {
                    signalerInjoignable(e, avertir);
                    return enAttente();
                }
                signalerRefus("stock du shop " + copie.shopId(), e, avertir);
            }
        }
        return enAttente();
    }

    /** Retire les copies écrites, sauf celles qu'une copie plus récente a remplacées entre-temps. */
    private synchronized void retirerEcrits(List<DepotShops.InstantaneShop> ecritsShops,
                                            List<DepotShops.InstantaneStock> ecritsStocks) {
        for (DepotShops.InstantaneShop copie : ecritsShops) {
            if (this.shops.get(copie.id()) == copie) {
                this.shops.remove(copie.id());
            }
        }
        for (DepotShops.InstantaneStock copie : ecritsStocks) {
            if (this.stocks.get(copie.shopId()) == copie) {
                this.stocks.remove(copie.shopId());
            }
        }
    }

    private void signalerInjoignable(SQLException e, Consumer<String> avertir) {
        if (!this.injoignableSignale) {
            this.injoignableSignale = true;
            avertir.accept("Base injoignable : " + enAttente() + " enregistrements de shops gardés pour le prochain passage ("
                    + e.getMessage() + ").");
        }
    }

    private void signalerRefus(String ligne, SQLException e, Consumer<String> avertir) {
        String message = String.valueOf(e.getMessage());
        if (!message.equals(this.refusSignales.put(ligne, message))) {
            avertir.accept("Enregistrement du " + ligne + " refusé par la base, réessayé à chaque passage : " + message);
        }
    }

    /** La base ne répond pas (connexion impossible ou coupée), par opposition à une ligne refusée. */
    static boolean injoignable(SQLException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLTransientConnectionException || t instanceof SQLNonTransientConnectionException) {
                return true;
            }
            if (t instanceof SQLException s && s.getSQLState() != null && s.getSQLState().startsWith("08")) {
                return true;
            }
        }
        return false;
    }
}
