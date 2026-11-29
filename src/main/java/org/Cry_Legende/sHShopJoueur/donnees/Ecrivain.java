package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.LongFunction;
import java.util.logging.Level;

/**
 * Enregistre les shops et les stocks modifiés toutes les quelques secondes. La copie se fait sur le fil du serveur
 * (lecture des stocks), l'écriture en base sur un seul fil à part ; un échec garde les copies pour le passage suivant.
 * À l'arrêt, tout ce qui reste est écrit tout de suite.
 */
public final class Ecrivain {

    private final Plugin plugin;
    private final Registre registre;
    private final DepotShops depot;
    private final LongFunction<byte[]> stockEnOctets;
    private final Set<Long> stocksSales = ConcurrentHashMap.newKeySet();
    private final List<DepotShops.InstantaneShop> shopsEnAttente = new ArrayList<>();
    private final List<DepotShops.InstantaneStock> stocksEnAttente = new ArrayList<>();
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SHShopJoueur-ecriture");
        t.setDaemon(true);
        return t;
    });
    private BukkitTask tache;

    /** « stockEnOctets » rend le contenu d'un stock chargé, ou null s'il n'est pas en mémoire. */
    public Ecrivain(Plugin plugin, Registre registre, DepotShops depot, LongFunction<byte[]> stockEnOctets) {
        this.plugin = plugin;
        this.registre = registre;
        this.depot = depot;
        this.stockEnOctets = stockEnOctets;
    }

    public void demarrer(int secondes) {
        long ticks = Math.max(1, secondes) * 20L;
        this.tache = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::passage, ticks, ticks);
    }

    /** Le stock de ce shop a changé. */
    public void marquerStock(long shopId) {
        this.stocksSales.add(shopId);
    }

    private void passage() {
        List<DepotShops.InstantaneShop> shops = new ArrayList<>();
        List<DepotShops.InstantaneStock> stocks = new ArrayList<>();
        copier(shops, stocks);
        if (shops.isEmpty() && stocks.isEmpty()) {
            return;
        }
        this.fil.execute(() -> ecrire(shops, stocks));
    }

    private void copier(List<DepotShops.InstantaneShop> shops, List<DepotShops.InstantaneStock> stocks) {
        for (Shop shop : this.registre.tous()) {
            synchronized (shop) {
                if (shop.estSale()) {
                    shops.add(DepotShops.InstantaneShop.de(shop));
                    shop.nettoyer();
                }
            }
        }
        for (Long id : List.copyOf(this.stocksSales)) {
            this.stocksSales.remove(id);
            byte[] octets = this.stockEnOctets.apply(id);
            if (octets != null) {
                stocks.add(new DepotShops.InstantaneStock(id, octets));
            }
        }
    }

    private void ecrire(List<DepotShops.InstantaneShop> shops, List<DepotShops.InstantaneStock> stocks) {
        synchronized (this.shopsEnAttente) {
            this.shopsEnAttente.addAll(shops);
            this.stocksEnAttente.addAll(stocks);
            try {
                this.depot.sauver(this.shopsEnAttente, this.stocksEnAttente);
                this.shopsEnAttente.clear();
                this.stocksEnAttente.clear();
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Enregistrement des shops remis au passage suivant ("
                        + this.shopsEnAttente.size() + " shops, " + this.stocksEnAttente.size() + " stocks) : " + e.getMessage());
            }
        }
    }

    /** Arrêt : arrête la tâche, attend l'écriture en cours, puis écrit tout ce qui reste sur ce fil. */
    public void vider() {
        if (this.tache != null) {
            this.tache.cancel();
        }
        this.fil.shutdown();
        try {
            this.fil.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        List<DepotShops.InstantaneShop> shops = new ArrayList<>();
        List<DepotShops.InstantaneStock> stocks = new ArrayList<>();
        copier(shops, stocks);
        ecrire(shops, stocks);
        synchronized (this.shopsEnAttente) {
            if (!this.shopsEnAttente.isEmpty() || !this.stocksEnAttente.isEmpty()) {
                this.plugin.getLogger().severe("Shops non enregistrés à l'arrêt : " + this.shopsEnAttente.size()
                        + " shops, " + this.stocksEnAttente.size() + " stocks (voir les erreurs ci-dessus).");
            }
        }
    }
}
