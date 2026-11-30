package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * Au démarrage, les shops repris pas encore sûrs : restés entre les deux étapes (ECRIT : en base mais coffre pas encore
 * vidé), ou finis sans que le monde ait été enregistré depuis (un arrêt brutal remet alors le coffre plein et la
 * pancarte ChestShop sur le disque). Ils ne sont pas chargés avec les autres. La pancarte ChestShop revenue est retirée ;
 * coffre comme à la reprise : il est vidé ; coffre vide : rien à faire ; coffre qui a bougé : shop en pause « à
 * vérifier ». Puis le monde est enregistré et ces shops comptent comme sûrs. Ne demande pas ChestShop.
 */
public final class Reprise {

    private final SHShopJoueur plugin;
    private final DepotMigration depot;
    private volatile java.util.concurrent.atomic.AtomicInteger restants = new java.util.concurrent.atomic.AtomicInteger();

    public Reprise(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public void lancer() {
        this.plugin.arrierePlan().execute(() -> {
            try {
                List<DepotMigration.Ligne> aReprendre = new ArrayList<>();
                List<DepotMigration.Ligne> fusionnees = new ArrayList<>();
                for (DepotMigration.Ligne ligne : this.depot.toutes()) {
                    if (ligne.shopId() != null && (ligne.etat() == DepotMigration.Etat.ECRIT
                            || ligne.etat() == DepotMigration.Etat.FINI && !ligne.verifie())) {
                        aReprendre.add(ligne);
                    } else if ("fusionne".equals(ligne.raison()) && !ligne.verifie()) {
                        fusionnees.add(ligne);
                    }
                }
                if (aReprendre.isEmpty() && fusionnees.isEmpty()) {
                    return;
                }
                this.restants = new java.util.concurrent.atomic.AtomicInteger(aReprendre.size() + fusionnees.size());
                // pancartes réunies à un shop repris : revenues aussi si le monde est revenu en arrière
                for (DepotMigration.Ligne ligne : fusionnees) {
                    this.plugin.surLeFilDuServeur(() -> retirerPancarte(ligne));
                }
                for (DepotMigration.Ligne ligne : aReprendre) {
                    Shop shop = this.plugin.depot().chargerUn(ligne.shopId());
                    byte[] stock = this.plugin.depot().chargerStock(ligne.shopId());
                    if (shop == null) {
                        this.plugin.getLogger().warning("Reprise ChestShop : shop " + ligne.shopId() + " introuvable pour la pancarte " + ligne.panneau());
                        continue;
                    }
                    this.plugin.surLeFilDuServeur(() -> finir(shop, stock, ligne));
                }
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : lignes en cours illisibles", e);
            }
        });
    }

    private void retirerPancarte(DepotMigration.Ligne ligne) {
        World monde = this.plugin.getServer().getWorld(ligne.panneau().monde());
        if (monde == null) {
            unDeMoins();
            return;
        }
        monde.getChunkAtAsync(ligne.panneau().x() >> 4, ligne.panneau().z() >> 4).thenRun(() -> this.plugin.surLeFilDuServeur(() -> {
            Block pancarte = monde.getBlockAt(ligne.panneau().x(), ligne.panneau().y(), ligne.panneau().z());
            if (org.bukkit.Tag.ALL_SIGNS.isTagged(pancarte.getType())) {
                pancarte.setType(org.bukkit.Material.AIR, false);
            }
            unDeMoins();
        }));
    }

    private void unDeMoins() {
        if (this.restants.decrementAndGet() == 0) {
            enregistrerLeMonde(this.plugin, this.depot);
        }
    }

    private void finir(Shop shop, byte[] stock, DepotMigration.Ligne ligne) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return;
        }
        Blocs.charger(monde, shop).thenRun(() -> this.plugin.surLeFilDuServeur(() -> {
            List<Block> blocs = new ArrayList<>();
            for (CleBloc cle : Blocs.blocs(shop)) {
                blocs.add(monde.getBlockAt(cle.x(), cle.y(), cle.z()));
            }
            // pancarte ChestShop revenue avec le monde : plus d'échange ChestShop sur ce coffre
            Block pancarte = monde.getBlockAt(ligne.panneau().x(), ligne.panneau().y(), ligne.panneau().z());
            if (org.bukkit.Tag.ALL_SIGNS.isTagged(pancarte.getType())) {
                pancarte.setType(org.bukkit.Material.AIR, false);
            }
            List<ItemStack> cases = Contenus.cases(blocs);
            boolean pareil = Contenus.empreinte(cases).equals(ligne.empreinte());
            if (pareil) {
                Contenus.vider(blocs);
            }
            boolean doute = !pareil && !Contenus.vides(cases);
            this.plugin.arrierePlan().execute(() -> {
                try {
                    if (doute) {
                        this.depot.douter(shop.id(), ligne.panneau(), "coffre-change");
                    } else if (ligne.etat() == DepotMigration.Etat.ECRIT) {
                        this.depot.finir(shop.id(), ligne.panneau());
                    }
                    this.plugin.surLeFilDuServeur(() -> {
                        enregistrer(this.plugin, shop, stock, doute);
                        unDeMoins();
                    });
                    this.plugin.getLogger().info("Reprise ChestShop : shop " + shop.id() + (doute ? " mis en pause à vérifier" : " fini"));
                } catch (Exception e) {
                    this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : shop " + shop.id() + " pas fini (réessayé au prochain démarrage)", e);
                }
            });
        }));
    }

    /** Le monde enregistré jusqu'au disque, puis les shops finis comptent comme sûrs. Sur le fil du serveur. */
    static void enregistrerLeMonde(SHShopJoueur plugin, DepotMigration depot) {
        plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "save-all flush");
        plugin.arrierePlan().execute(() -> {
            try {
                depot.verifierFinis();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : shops finis non marqués sûrs (revérifiés au démarrage)", e);
            }
        });
    }

    /** Un shop repris devient un shop du serveur : registre, stock, étiquette. */
    static void enregistrer(SHShopJoueur plugin, Shop shop, byte[] stock, boolean pause) {
        if (pause) {
            // la base l'a déjà en pause : rien à réécrire
            shop.mettreEnPause(true);
            shop.nettoyer();
        }
        plugin.stocks().bruts(Map.of(shop.id(), stock == null ? new byte[0] : stock));
        if (!plugin.registre().ajouter(shop)) {
            plugin.getLogger().severe("Reprise ChestShop : le shop " + shop.id() + " tombe sur un shop déjà là, laissé de côté");
            return;
        }
        plugin.etiquettes().afficher(shop);
    }
}
