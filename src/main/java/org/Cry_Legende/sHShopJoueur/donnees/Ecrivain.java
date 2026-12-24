package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.logging.Level;

/**
 * Enregistre les shops et les stocks modifiés toutes les quelques secondes. Les copies se prennent sur le fil du
 * serveur (là où les stocks changent) ; seul le fil d'écriture touche la base, dans l'ordre, si bien qu'une copie
 * ancienne ne peut jamais écraser une plus récente. Rien n'est perdu quand la base ne répond pas : la dernière copie
 * de chaque shop attend le passage suivant. À l'arrêt, une dernière copie est prise et le fil d'écriture la termine.
 */
public final class Ecrivain {

    /** Attente maximale de la base à l'arrêt du serveur (une requête bloquée finit en erreur après 30 s). */
    private static final int ATTENTE_ARRET_SECONDES = 40;

    private final Plugin plugin;
    private final Registre registre;
    private final DepotShops depot;
    private final LongFunction<byte[]> stockEnOctets;
    private final Set<Long> stocksSales = ConcurrentHashMap.newKeySet();
    private final EcritureEnAttente attente = new EcritureEnAttente();
    private final AtomicBoolean ecriturePrevue = new AtomicBoolean();
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SHShopJoueur-ecriture");
        t.setDaemon(true);
        return t;
    });
    private BukkitTask tache;

    /**
     * « stockEnOctets » rend le contenu d'un stock en mémoire, ou null s'il n'y a rien à écrire (stock jamais chargé,
     * ou shop supprimé entre-temps).
     */
    public Ecrivain(Plugin plugin, Registre registre, DepotShops depot, LongFunction<byte[]> stockEnOctets) {
        this.plugin = plugin;
        this.registre = registre;
        this.depot = depot;
        this.stockEnOctets = stockEnOctets;
    }

    /** Lance les enregistrements réguliers, ou change leur période (ecriture.secondes relu par /shsj reload). */
    public void demarrer(int secondes) {
        if (this.tache != null) {
            this.tache.cancel();
        }
        long ticks = Math.max(1, secondes) * 20L;
        this.tache = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::passage, ticks, ticks);
    }

    /** Le stock de ce shop a changé. */
    public void marquerStock(long shopId) {
        this.stocksSales.add(shopId);
    }

    /**
     * Supprime un shop de la base : ses copies en attente sont oubliées et la suppression passe par le fil d'écriture,
     * après les écritures déjà commencées. « apres » est appelé sur ce fil, avec true si la suppression a réussi.
     */
    public void supprimer(long shopId, Consumer<Boolean> apres) {
        this.stocksSales.remove(shopId);
        this.attente.oublier(shopId);
        this.fil.execute(() -> {
            boolean ok = true;
            try {
                this.depot.supprimer(shopId);
            } catch (Exception e) {
                ok = false;
                this.plugin.getLogger().log(Level.WARNING, "Shop " + shopId + " non supprimé de la base : " + e.getMessage());
            }
            apres.accept(ok);
        });
    }

    /**
     * Ferme un shop en base (voir DepotShops.fermer), sur le fil d'écriture, après les écritures déjà commencées.
     * « apres » reçoit le numéro du retour, ou -1 si la base a refusé (le shop reste alors en base, intact).
     */
    public void fermer(long shopId, java.util.UUID proprietaire, byte[] rendu, String raison,
                       java.util.function.LongConsumer apres) {
        this.stocksSales.remove(shopId);
        this.attente.oublier(shopId);
        this.fil.execute(() -> {
            long retour;
            try {
                retour = this.depot.fermer(shopId, proprietaire, rendu, raison);
            } catch (Exception e) {
                retour = -1;
                this.plugin.getLogger().log(Level.WARNING, "Fermeture du shop " + shopId + " refusée par la base : " + e.getMessage());
            }
            apres.accept(retour);
        });
    }

    /**
     * Change l'objet d'un shop en base (voir DepotShops.changerObjet), sur le fil d'écriture, après les écritures déjà
     * commencées ou en file : une copie du shop prise avant le changement passe avant lui. L'ancienne réserve part avec
     * « rendu » : sa copie qui attendait encore la base est oubliée, elle la ferait revenir en double. « apres » reçoit le
     * numéro du retour (0 sans stock), ou -1 si la base a refusé.
     */
    public void changerObjet(long shopId, java.util.UUID proprietaire, byte[] rendu, String raison, byte[] objet, String identite,
                             int lot, long prixVente, long prixRachat, java.util.function.LongConsumer apres) {
        this.stocksSales.remove(shopId);
        this.attente.oublierStock(shopId);
        this.fil.execute(() -> {
            long retour;
            try {
                retour = this.depot.changerObjet(shopId, proprietaire, rendu, raison, objet, identite, lot, prixVente, prixRachat);
            } catch (Exception e) {
                retour = -1;
                this.plugin.getLogger().log(Level.WARNING, "Changement d'objet du shop " + shopId + " refusé par la base : " + e.getMessage());
            }
            apres.accept(retour);
        });
    }

    private void passage() {
        try {
            // seulement les shops modifiés depuis le passage précédent (l'arrêt, lui, relit tous les shops)
            EcritureEnAttente.Lot lot = copier(this.registre.aEnregistrer(), this.stocksSales, this.stockEnOctets, this::avertir);
            this.attente.ajouter(lot.shops(), lot.stocks());
        } catch (RuntimeException e) {
            this.plugin.getLogger().log(Level.WARNING, "Copie des shops pour l'enregistrement : " + e.getMessage(), e);
        }
        planifier();
    }

    /** Au plus une écriture en cours et une en file : une base lente ne fait pas s'empiler les passages. */
    private void planifier() {
        if (this.attente.enAttente() == 0 || !this.ecriturePrevue.compareAndSet(false, true)) {
            return;
        }
        this.fil.execute(() -> {
            this.ecriturePrevue.set(false);
            this.attente.ecrire(this.depot, this::avertir);
        });
    }

    private void avertir(String message) {
        this.plugin.getLogger().warning(message);
    }

    /**
     * Copie les shops modifiés (et les marque propres) et les stocks signalés. Un stock illisible reste signalé pour le
     * passage suivant et n'empêche pas la copie des autres.
     */
    static EcritureEnAttente.Lot copier(Collection<Shop> shops, Set<Long> stocksSales, LongFunction<byte[]> stockEnOctets,
                                        Consumer<String> avertir) {
        List<DepotShops.InstantaneShop> copiesShops = new ArrayList<>();
        for (Shop shop : shops) {
            synchronized (shop) {
                if (shop.estSale()) {
                    copiesShops.add(DepotShops.InstantaneShop.de(shop));
                    shop.nettoyer();
                }
            }
        }
        List<DepotShops.InstantaneStock> copiesStocks = new ArrayList<>();
        for (Long id : List.copyOf(stocksSales)) {
            stocksSales.remove(id);
            try {
                byte[] octets = stockEnOctets.apply(id);
                if (octets != null) {
                    copiesStocks.add(new DepotShops.InstantaneStock(id, octets));
                }
            } catch (RuntimeException e) {
                stocksSales.add(id);
                avertir.accept("Stock du shop " + id + " illisible, réessayé au prochain passage : " + e);
            }
        }
        return new EcritureEnAttente.Lot(copiesShops, copiesStocks);
    }

    /** Arrêt : dernière copie sur le fil du serveur, puis le fil d'écriture termine tout ce qui attend, dans l'ordre. */
    public void vider() {
        if (this.tache != null) {
            this.tache.cancel();
        }
        try {
            EcritureEnAttente.Lot lot = copier(this.registre.tous(), this.stocksSales, this.stockEnOctets, this::avertir);
            this.attente.ajouter(lot.shops(), lot.stocks());
        } catch (RuntimeException e) {
            this.plugin.getLogger().log(Level.SEVERE, "Dernière copie des shops impossible à l'arrêt : " + e.getMessage(), e);
        }
        this.fil.execute(() -> this.attente.ecrire(this.depot, this::avertir));
        this.fil.shutdown();
        try {
            if (!this.fil.awaitTermination(ATTENTE_ARRET_SECONDES, TimeUnit.SECONDS)) {
                this.plugin.getLogger().severe("La base n'a pas répondu à temps à l'arrêt.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int restants = this.attente.enAttente();
        if (restants > 0) {
            this.plugin.getLogger().severe("Shops non enregistrés à l'arrêt : " + restants
                    + " copies de shops ou de stocks (voir les erreurs ci-dessus).");
        }
    }
}
