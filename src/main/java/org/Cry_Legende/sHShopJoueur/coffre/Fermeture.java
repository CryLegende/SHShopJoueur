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
        int objetsDuStock = 0;
        for (ItemStack objet : stock.getInventory().getContents()) {
            if (objet != null && !objet.isEmpty()) {
                rendu.add(objet.clone());
                objetsDuStock += objet.getAmount();
            }
        }
        ItemStack modele = ServiceEchanges.modele(shop);
        String nomObjet = Creation.nom(modele);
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
                        shop.annulerFermeture();
                        if (qui != null && qui.isOnline()) {
                            this.plugin.messages().envoyer(qui, "erreur.base");
                        }
                        return;
                    }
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

    /** Le coffre du monde disparaît (son contenu, au plus une copie pour les entonnoirs, ne tombe pas au sol). */
    private void retirerBloc(Shop shop) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return;
        }
        List<CleBloc> blocs = shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
        monde.getChunkAtAsync(shop.bloc().x() >> 4, shop.bloc().z() >> 4).thenAccept(chunk ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    for (CleBloc cle : blocs) {
                        Block bloc = monde.getBlockAt(cle.x(), cle.y(), cle.z());
                        if (bloc.getType() != Material.CHEST) {
                            continue;
                        }
                        if (bloc.getState(false) instanceof Chest coffre) {
                            coffre.getBlockInventory().clear();
                        }
                        bloc.setType(Material.AIR);
                    }
                }));
    }
}
