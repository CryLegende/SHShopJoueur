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
 * Au démarrage, les shops repris restés entre les deux étapes (ligne ECRIT : en base mais coffre pas encore vidé, arrêt
 * du serveur entre-temps). Coffre inchangé : il est vidé et le shop fini ; coffre déjà vide : le shop est fini ; coffre
 * qui a bougé : le shop est mis en pause « à vérifier ». Ne demande pas ChestShop.
 */
public final class Reprise {

    private final SHShopJoueur plugin;
    private final DepotMigration depot;

    public Reprise(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public void lancer() {
        this.plugin.arrierePlan().execute(() -> {
            try {
                for (DepotMigration.Ligne ligne : this.depot.toutes()) {
                    if (ligne.etat() != DepotMigration.Etat.ECRIT || ligne.shopId() == null) {
                        continue;
                    }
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
                    } else {
                        this.depot.finir(shop.id(), ligne.panneau());
                    }
                    this.plugin.surLeFilDuServeur(() -> enregistrer(this.plugin, shop, stock, doute));
                    this.plugin.getLogger().info("Reprise ChestShop : shop " + shop.id() + (doute ? " mis en pause à vérifier" : " fini"));
                } catch (Exception e) {
                    this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : shop " + shop.id() + " pas fini (réessayé au prochain démarrage)", e);
                }
            });
        }));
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
