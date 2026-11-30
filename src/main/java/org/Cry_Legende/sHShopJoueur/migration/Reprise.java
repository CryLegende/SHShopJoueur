package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * Au démarrage, les shops repris pas encore sûrs : restés entre les deux étapes (ECRIT : en base, coffre pas encore vidé,
 * jamais ouverts), ou finis sans que le monde ait été enregistré depuis (FINI non vérifié : un arrêt brutal a pu remettre
 * sur le disque le coffre plein et la pancarte ChestShop). Ils ne sont pas chargés avec les autres. Leurs coffres et
 * pancartes sont verrouillés à l'activation du plugin, avant que le monde ne tourne, puis chacun suit
 * {@link DecisionReprise} : coffre vidé et shop fini, shop fini tel quel, ou reprise défaite (le coffre ChestShop reste et
 * la reprise qui suit le reprend). Une fois le monde enregistré, ces shops comptent comme sûrs. Ce qui ne peut pas se faire
 * (chunk, base) laisse son coffre verrouillé jusqu'au démarrage suivant. Ne demande pas ChestShop.
 */
public final class Reprise {

    /** Un shop à reprendre, avec les pancartes réunies à lui. */
    private record AReprendre(DepotMigration.Ligne ligne, Shop shop, List<DepotMigration.Ligne> fondues) {

        List<CleBloc> verrous() {
            List<CleBloc> cles = new ArrayList<>(Blocs.blocs(this.shop));
            cles.add(this.ligne.panneau());
            this.fondues.forEach(f -> cles.add(f.panneau()));
            return cles;
        }

        List<CleBloc> pancartes() {
            List<CleBloc> cles = new ArrayList<>();
            cles.add(this.ligne.panneau());
            this.fondues.forEach(f -> cles.add(f.panneau()));
            return cles;
        }
    }

    private final SHShopJoueur plugin;
    private final DepotMigration depot;
    private final List<AReprendre> aReprendre = new ArrayList<>();
    /** Pancartes réunies notées par les premières versions (sans leur shop) : retirées si elles sont revenues. */
    private final List<DepotMigration.Ligne> seules = new ArrayList<>();
    private final AtomicInteger restants = new AtomicInteger();
    /** Pancartes reprises pour de bon, marquées sûres une fois le monde enregistré. */
    private final Queue<CleBloc> sures = new ConcurrentLinkedQueue<>();
    private final List<Runnable> ensuite = new ArrayList<>();
    private volatile boolean enCours = true;

    public Reprise(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public boolean enCours() {
        return this.enCours;
    }

    /** Sur le fil du serveur : tout de suite si la reprise au démarrage est finie, sinon à sa fin. */
    public void ensuite(Runnable action) {
        if (this.enCours) {
            this.ensuite.add(action);
        } else {
            action.run();
        }
    }

    /** À l'activation, avant que le monde ne tourne : les lignes à reprendre sont lues et leurs blocs verrouillés. */
    public void verrouiller() {
        try {
            Map<Long, List<DepotMigration.Ligne>> fondues = new HashMap<>();
            List<DepotMigration.Ligne> principales = new ArrayList<>();
            for (DepotMigration.Ligne l : this.depot.toutes()) {
                if (l.shopId() != null && (l.etat() == DepotMigration.Etat.ECRIT || l.etat() == DepotMigration.Etat.FINI && !l.verifie())) {
                    principales.add(l);
                } else if (DepotMigration.RAISON_FUSIONNE.equals(l.raison())) {
                    if (l.shopId() != null) {
                        fondues.computeIfAbsent(l.shopId(), k -> new ArrayList<>()).add(l);
                    } else if (!l.verifie()) {
                        this.seules.add(l);
                    }
                }
            }
            Map<Long, Shop> shops = principales.isEmpty() ? Map.of()
                    : this.plugin.depot().chargerParNumeros(principales.stream().map(DepotMigration.Ligne::shopId).toList());
            for (DepotMigration.Ligne l : principales) {
                Shop shop = shops.get(l.shopId());
                if (shop == null) {
                    this.plugin.getLogger().warning("Reprise ChestShop : shop " + l.shopId() + " introuvable pour la pancarte " + l.panneau());
                    continue;
                }
                AReprendre a = new AReprendre(l, shop, fondues.getOrDefault(l.shopId(), List.of()));
                this.aReprendre.add(a);
                this.plugin.verrous().poser(a.verrous());
            }
            for (DepotMigration.Ligne l : this.seules) {
                this.plugin.verrous().poser(List.of(l.panneau()));
            }
            if (!this.aReprendre.isEmpty() || !this.seules.isEmpty()) {
                this.plugin.getLogger().info("Reprise ChestShop : " + this.aReprendre.size() + " shops et " + this.seules.size()
                        + " pancartes à reprendre, coffres verrouillés");
            }
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : lignes en cours illisibles, rien n'est repris (prochain démarrage)", e);
            this.aReprendre.clear();
            this.seules.clear();
        }
    }

    /** Sur le fil du serveur, après {@link #verrouiller()}. */
    public void lancer() {
        if (this.aReprendre.isEmpty() && this.seules.isEmpty()) {
            fin();
            return;
        }
        this.restants.set(this.aReprendre.size() + this.seules.size());
        List<Long> ids = this.aReprendre.stream().map(a -> a.shop().id()).toList();
        this.plugin.arrierePlan().execute(() -> {
            Map<Long, byte[]> stocks;
            try {
                stocks = ids.isEmpty() ? Map.of() : this.plugin.depot().chargerStocks(ids);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : stocks illisibles, coffres verrouillés jusqu'au prochain démarrage", e);
                this.plugin.surLeFilDuServeur(() -> {
                    this.restants.set(0);
                    fin();
                });
                return;
            }
            this.plugin.surLeFilDuServeur(() -> {
                this.seules.forEach(this::retirerSeule);
                this.aReprendre.forEach(a -> reprendre(a, stocks.get(a.shop().id())));
            });
        });
    }

    private void retirerSeule(DepotMigration.Ligne ligne) {
        World monde = this.plugin.getServer().getWorld(ligne.panneau().monde());
        if (monde == null) {
            unDeMoins();
            return;
        }
        monde.getChunkAtAsync(ligne.panneau().x() >> 4, ligne.panneau().z() >> 4).whenComplete((chunk, erreur) ->
                this.plugin.surLeFilDuServeur(() -> {
                    if (chunk != null) {
                        retirerSiRevenue(bloc(monde, ligne.panneau()), ligne.pancarte());
                        this.sures.add(ligne.panneau());
                        this.plugin.verrous().lever(List.of(ligne.panneau()));
                    }
                    unDeMoins();
                }));
    }

    private void reprendre(AReprendre a, byte[] stock) {
        World monde = this.plugin.getServer().getWorld(a.shop().bloc().monde());
        if (monde == null) {
            laisser(a, "monde " + a.shop().bloc().monde() + " absent", null);
            return;
        }
        // coffre et pancartes peuvent être dans plusieurs chunks
        CompletableFuture<?>[] chunks = a.verrous().stream().map(c -> monde.getChunkAtAsync(c.x() >> 4, c.z() >> 4))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(chunks).whenComplete((rien, erreur) -> this.plugin.surLeFilDuServeur(() -> {
            if (erreur != null) {
                laisser(a, "chunk pas chargé", erreur);
                return;
            }
            try {
                decider(a, stock, monde);
            } catch (RuntimeException e) {
                laisser(a, "erreur", e);
            }
        }));
    }

    private void decider(AReprendre a, byte[] stock, World monde) {
        DepotMigration.Ligne ligne = a.ligne();
        List<Block> blocs = new ArrayList<>();
        for (CleBloc cle : Blocs.blocs(a.shop())) {
            blocs.add(bloc(monde, cle));
        }
        Block pancarte = bloc(monde, ligne.panneau());
        List<ItemStack> cases = Contenus.cases(blocs);
        DecisionReprise.Suite suite = DecisionReprise.decider(ligne.etat(), revenue(pancarte, ligne.pancarte()),
                Contenus.empreinte(cases).equals(ligne.empreinte()));
        switch (suite) {
            case VIDER_ET_FINIR, FINIR -> {
                // pancartes ChestShop revenues avec le monde : plus d'échange ChestShop sur ce coffre
                retirerSiRevenue(pancarte, ligne.pancarte());
                for (DepotMigration.Ligne f : a.fondues()) {
                    retirerSiRevenue(bloc(monde, f.panneau()), f.pancarte());
                }
                ecrireFin(a, stock, suite == DecisionReprise.Suite.VIDER_ET_FINIR ? blocs : List.of(), cases);
            }
            case ANNULER -> {
                remettreSiPartie(pancarte, ligne.pancarte());
                for (DepotMigration.Ligne f : a.fondues()) {
                    remettreSiPartie(bloc(monde, f.panneau()), f.pancarte());
                }
                annuler(a);
            }
        }
    }

    /**
     * Le shop noté fini, puis seulement son coffre vidé (aVider) : un shop resté ECRIT n'est jamais vidé. Un shop déjà
     * FINI n'a rien à écrire.
     */
    private void ecrireFin(AReprendre a, byte[] stock, List<Block> aVider, List<ItemStack> lu) {
        DepotMigration.Ligne ligne = a.ligne();
        if (ligne.etat() != DepotMigration.Etat.ECRIT) {
            terminerFin(a, stock, aVider, lu);
            return;
        }
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.finir(a.shop().id(), ligne.panneau(), ligne.retourId());
            } catch (Exception e) {
                laisser(a, "base", e);
                return;
            }
            this.plugin.surLeFilDuServeur(() -> terminerFin(a, stock, aVider, lu));
        });
    }

    private void terminerFin(AReprendre a, byte[] stock, List<Block> aVider, List<ItemStack> lu) {
        if (!aVider.isEmpty()) {
            if (lu.equals(Contenus.cases(aVider))) {
                Contenus.vider(aVider);
            } else {
                // changé pendant l'écriture malgré le verrou : rien n'est jeté, le staff regarde
                this.plugin.getLogger().severe("Reprise ChestShop : le coffre du shop " + a.shop().id() + " a bougé pendant sa reprise, "
                        + "son contenu est laissé dans le coffre (à vérifier en " + a.ligne().panneau() + ")");
            }
        }
        enregistrer(this.plugin, a.shop(), stock);
        this.sures.addAll(a.pancartes());
        this.plugin.verrous().lever(a.verrous());
        this.plugin.getLogger().info("Reprise ChestShop : shop " + a.shop().id() + " fini");
        unDeMoins();
    }

    private void annuler(AReprendre a) {
        DepotMigration.Ligne ligne = a.ligne();
        this.plugin.arrierePlan().execute(() -> {
            boolean retours;
            try {
                retours = this.depot.annuler(a.shop().id(), ligne.retourId(), ligne.panneau(), "monde-revenu");
            } catch (Exception e) {
                laisser(a, "base", e);
                return;
            }
            if (!retours) {
                this.plugin.getLogger().warning("Reprise ChestShop : les objets à récupérer du shop " + a.shop().id()
                        + " avaient déjà été rendus à " + this.plugin.noms().nom(a.shop().proprietaire()) + ", coffre à vérifier en "
                        + ligne.panneau());
            }
            this.plugin.surLeFilDuServeur(() -> {
                this.plugin.verrous().lever(a.verrous());
                this.plugin.getLogger().info("Reprise ChestShop : shop " + a.shop().id()
                        + " défait (monde revenu d'avant la reprise), le coffre ChestShop reste en " + ligne.panneau());
                unDeMoins();
            });
        });
    }

    /** Rien ne se fait pour ce shop : son coffre reste verrouillé et exclu jusqu'au démarrage suivant. */
    private void laisser(AReprendre a, String pourquoi, Throwable erreur) {
        this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : shop " + a.shop().id() + " pas repris (" + pourquoi
                + "), coffre verrouillé jusqu'au prochain démarrage", erreur);
        this.plugin.surLeFilDuServeur(this::unDeMoins);
    }

    private void unDeMoins() {
        if (this.restants.decrementAndGet() == 0) {
            fin();
        }
    }

    private void fin() {
        List<CleBloc> lieux = new ArrayList<>();
        CleBloc lieu;
        while ((lieu = this.sures.poll()) != null) {
            lieux.add(lieu);
        }
        if (!lieux.isEmpty()) {
            enregistrerLeMonde(this.plugin, this.depot, lieux);
        }
        this.enCours = false;
        List<Runnable> actions = List.copyOf(this.ensuite);
        this.ensuite.clear();
        actions.forEach(Runnable::run);
    }

    private static Block bloc(World monde, CleBloc cle) {
        return monde.getBlockAt(cle.x(), cle.y(), cle.z());
    }

    /** La pancarte ChestShop d'avant la reprise est là, telle quelle (pas une pancarte posée depuis). */
    private static boolean revenue(Block bloc, String sauvee) {
        if (!Tag.ALL_SIGNS.isTagged(bloc.getType()) || !(bloc.getState(false) instanceof Sign pancarte)) {
            return false;
        }
        return sauvee == null || sauvee.equals(Pancartes.sauver(pancarte));
    }

    private static void retirerSiRevenue(Block bloc, String sauvee) {
        if (revenue(bloc, sauvee)) {
            bloc.setType(Material.AIR, false);
        }
    }

    private static void remettreSiPartie(Block bloc, String sauvee) {
        if (sauvee != null && bloc.getType().isAir()) {
            Pancartes.remettre(bloc, sauvee);
        }
    }

    /** Le monde enregistré jusqu'au disque, puis ces reprises-là comptent comme sûres. Sur le fil du serveur. */
    static void enregistrerLeMonde(SHShopJoueur plugin, DepotMigration depot, Collection<CleBloc> lieux) {
        plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "save-all flush");
        List<CleBloc> copie = List.copyOf(lieux);
        plugin.arrierePlan().execute(() -> {
            try {
                depot.verifier(copie);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : shops finis non marqués sûrs (revérifiés au démarrage)", e);
            }
        });
    }

    /** Un shop repris devient un shop du serveur : registre, stock, étiquette. */
    static void enregistrer(SHShopJoueur plugin, Shop shop, byte[] stock) {
        plugin.stocks().bruts(Map.of(shop.id(), stock == null ? new byte[0] : stock));
        if (!plugin.registre().ajouter(shop)) {
            plugin.getLogger().severe("Reprise ChestShop : le shop " + shop.id() + " tombe sur un shop déjà là, laissé de côté");
            return;
        }
        plugin.etiquettes().afficher(shop);
    }
}
