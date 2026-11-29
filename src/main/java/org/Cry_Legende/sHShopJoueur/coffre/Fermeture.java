package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fermer un shop : tout ce qui revient au propriétaire (le stock et le Coffre boutique avec son niveau et ses réglages)
 * est mis de côté en base dans la même transaction que la suppression du shop, puis le coffre disparaît du monde et
 * les objets sont rendus (tout de suite si le propriétaire est là, sinon à sa connexion). Pendant l'enregistrement,
 * plus aucun échange ne passe ; si la base refuse, le shop rouvre tel quel.
 */
public final class Fermeture {

    private final SHShopJoueur plugin;

    public Fermeture(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** « qui » : le joueur qui ferme (propriétaire, staff, chef d'île), prévenu du résultat ; « raison » pour les retours. */
    public void fermer(Player qui, Shop shop, String raison) {
        if (!shop.commencerFermeture()) {
            return;
        }
        Stock stock = this.plugin.stocks().stock(shop);
        for (HumanEntity spectateur : List.copyOf(stock.getInventory().getViewers())) {
            spectateur.closeInventory();
        }
        List<ItemStack> rendu = new ArrayList<>();
        ItemStack[] contenuStock = stock.getInventory().getContents();
        ItemStack[] copieStock = new ItemStack[contenuStock.length];
        int objetsDuStock = 0;
        for (int i = 0; i < contenuStock.length; i++) {
            ItemStack objet = contenuStock[i];
            if (objet != null && !objet.isEmpty()) {
                copieStock[i] = objet.clone();
                rendu.add(objet.clone());
                objetsDuStock += objet.getAmount();
            }
        }
        // ce qu'un autre plugin a laissé dans le coffre du monde revient aussi au propriétaire
        List<ItemStack> duMonde = viderCoffreDuMonde(shop, false);
        rendu.addAll(duMonde);
        // le stock et sa copie mise de côté n'existent jamais en même temps : rien à prendre pendant la fermeture
        stock.getInventory().clear();
        ItemStack modele = ServiceEchanges.modele(shop);
        String nomObjet = this.plugin.nomObjet(shop);
        ReglagesSauves reglages;
        int niveau;
        synchronized (shop) {
            reglages = new ReglagesSauves(shop.objet(), shop.lot(), shop.prixVente(), shop.prixRachat());
            niveau = shop.niveau();
        }
        rendu.add(CoffreBoutique.creer(this.plugin.messages(), this.plugin.settings(), niveau, reglages, nomObjet));
        byte[] octets = ItemStack.serializeItemsAsBytes(rendu.toArray(ItemStack[]::new));
        UUID proprietaire = shop.proprietaire();
        int compte = objetsDuStock;
        this.plugin.ecrivain().fermer(shop.id(), proprietaire, octets, raison, retour ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    if (retour < 0) {
                        // la base a refusé : le stock et le coffre du monde reviennent tels quels, à enregistrer de nouveau
                        stock.getInventory().setContents(copieStock);
                        remettreDansLeMonde(shop, duMonde);
                        shop.aEnregistrer();
                        this.plugin.stocks().marquer(shop);
                        shop.annulerFermeture();
                        if (qui != null && qui.isOnline()) {
                            this.plugin.messages().envoyer(qui, "erreur.base");
                        }
                        return;
                    }
                    this.plugin.etiquettes().retirer(shop);
                    this.plugin.registre().retirer(shop);
                    this.plugin.stocks().oublier(shop.id());
                    retirerBloc(shop);
                    this.plugin.journal().mouvement(shop.id(), qui == null ? null : qui.getUniqueId(), "fermeture",
                            shop.identite(), compte);
                    if (qui != null && qui.isOnline()) {
                        this.plugin.messages().envoyer(qui, "succes.shop-ferme", Map.of("objet", nomObjet,
                                "romain", Niveaux.romain(niveau)));
                    }
                    Player present = this.plugin.getServer().getPlayer(proprietaire);
                    if (present != null) {
                        this.plugin.restitution().rendre(present, true);
                    }
                }));
    }

    /**
     * Vide le coffre du monde d'un shop et rend ce qu'il contenait (rien ne tombe au sol). « charger » : charger le
     * chunk s'il ne l'est pas (sinon le coffre est laissé tel quel).
     */
    private List<ItemStack> viderCoffreDuMonde(Shop shop, boolean charger) {
        List<ItemStack> contenu = new ArrayList<>();
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return contenu;
        }
        List<CleBloc> blocs = shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
        for (CleBloc cle : blocs) {
            if (!charger && !monde.isChunkLoaded(cle.x() >> 4, cle.z() >> 4)) {
                continue;
            }
            Block bloc = monde.getBlockAt(cle.x(), cle.y(), cle.z());
            if (bloc.getType() == Material.CHEST && bloc.getState(false) instanceof Chest coffre) {
                for (ItemStack objet : coffre.getBlockInventory().getContents()) {
                    if (objet != null && !objet.isEmpty()) {
                        contenu.add(objet.clone());
                    }
                }
                coffre.getBlockInventory().clear();
            }
        }
        return contenu;
    }

    private void remettreDansLeMonde(Shop shop, List<ItemStack> objets) {
        if (objets.isEmpty()) {
            return;
        }
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        Block bloc = monde == null ? null : monde.getBlockAt(shop.bloc().x(), shop.bloc().y(), shop.bloc().z());
        if (bloc != null && bloc.getState(false) instanceof Chest coffre) {
            for (ItemStack reste : coffre.getBlockInventory().addItem(objets.toArray(ItemStack[]::new)).values()) {
                monde.dropItemNaturally(bloc.getLocation().add(0.5, 1.0, 0.5), reste);
            }
        }
    }

    /** Le coffre du monde disparaît ; ce qui y serait arrivé entre-temps va aux retours du propriétaire. */
    private void retirerBloc(Shop shop) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return;
        }
        List<CleBloc> blocs = shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
        monde.getChunkAtAsync(shop.bloc().x() >> 4, shop.bloc().z() >> 4).thenAccept(chunk ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    List<ItemStack> restes = viderCoffreDuMonde(shop, true);
                    for (CleBloc cle : blocs) {
                        Block bloc = monde.getBlockAt(cle.x(), cle.y(), cle.z());
                        if (bloc.getType() == Material.CHEST) {
                            bloc.setType(Material.AIR);
                        }
                    }
                    if (!restes.isEmpty()) {
                        byte[] octets = ItemStack.serializeItemsAsBytes(restes.toArray(ItemStack[]::new));
                        UUID proprietaire = shop.proprietaire();
                        this.plugin.arrierePlan().execute(() -> {
                            try {
                                this.plugin.retours().ajouter(proprietaire, octets, "coffre-du-monde");
                            } catch (Exception e) {
                                this.plugin.getLogger().severe("Objets du coffre du shop " + shop.id() + " non mis de côté : " + e.getMessage());
                            }
                        });
                    }
                }));
    }
}
