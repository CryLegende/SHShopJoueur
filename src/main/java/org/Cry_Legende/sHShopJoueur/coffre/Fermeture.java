package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fermer un shop : tout ce qu'il rend (le stock et le Coffre boutique avec son niveau et ses réglages) va au gérant de
 * l'île qui le retire, sinon (staff, île supprimée) au chef de l'île ; il est mis de côté en base dans la même transaction
 * que la suppression du shop, puis le coffre disparaît du monde et les objets sont rendus (tout de suite si le joueur est
 * là, sinon à sa connexion). Pendant l'enregistrement, plus aucun échange ne passe ; si la base refuse, le shop rouvre
 * tel quel. Un shop dont la réserve est illisible ne se ferme pas.
 */
public final class Fermeture {

    private final SHShopJoueur plugin;

    public Fermeture(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** « qui » : le joueur qui ferme (gérant de l'île, staff), prévenu du résultat ; null : personne ; « raison » pour les retours. */
    public void fermer(Player qui, Shop shop, String raison) {
        fermer(qui, shop, raison, true);
    }

    /**
     * « garderReglages » : le Coffre boutique rendu garde l'objet et les prix du shop (reposé, il rouvre le même shop) ;
     * sinon c'est un coffre vierge du même niveau.
     */
    public void fermer(Player qui, Shop shop, String raison, boolean garderReglages) {
        if (shop.retire() || shop.enFermeture()) {
            return;
        }
        Stock stock = this.plugin.stocks().stock(shop);
        if (stock.illisible()) {
            // fermer effacerait sa réserve de la base : elle y reste jusqu'à ce que le staff la répare
            if (qui != null && qui.isOnline()) {
                this.plugin.settings().sonRefus().jouer(qui);
                this.plugin.messages().envoyer(qui, "erreur.reserve-illisible");
            }
            return;
        }
        if (!shop.commencerFermeture()) {
            return;
        }
        this.plugin.vueStock().fermerPour(shop);
        // le stock et sa copie mise de côté n'existent jamais en même temps : rien à prendre pendant la fermeture
        List<ItemStack> copieStock = stock.vider();
        // ce qu'un autre plugin a laissé dans le coffre du monde revient aussi
        List<ItemStack> duMonde = viderCoffreDuMonde(shop, false);
        int niveau = shop.niveau();
        String nomObjet = this.plugin.nomObjet(shop);
        byte[] octets;
        UUID proprietaire;
        try {
            List<ItemStack> rendu = new ArrayList<>(copieStock);
            rendu.addAll(duMonde);
            rendu.add(coffreRendu(shop, niveau, garderReglages ? nomObjet : null));
            octets = ItemStack.serializeItemsAsBytes(rendu.toArray(ItemStack[]::new));
            proprietaire = this.plugin.acces().destinataire(qui, shop);
        } catch (RuntimeException e) {
            // un objet illisible : rien n'est parti en base, tout revient et le shop reste ouvert
            this.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Shop " + shop.id() + " non fermé, objet illisible", e);
            rouvrir(shop, stock, copieStock, duMonde, qui);
            return;
        }
        int compte = copieStock.stream().mapToInt(ItemStack::getAmount).sum();
        this.plugin.ecrivain().fermer(shop.id(), proprietaire, octets, raison, retour ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    if (retour < 0) {
                        rouvrir(shop, stock, copieStock, duMonde, qui);
                        return;
                    }
                    this.plugin.etiquettes().retirer(shop);
                    this.plugin.registre().retirer(shop);
                    this.plugin.stocks().oublier(shop.id());
                    this.plugin.visites().oublier(shop);
                    retirerBloc(shop);
                    this.plugin.journal().mouvement(shop.id(), qui == null ? null : qui.getUniqueId(), "fermeture",
                            shop.identite(), compte);
                    if (qui != null && qui.isOnline()) {
                        this.plugin.messages().envoyer(qui, garderReglages ? "succes.shop-ferme" : "succes.shop-ferme-vierge",
                                Map.of("objet", nomObjet, "romain", Niveaux.romain(niveau)));
                    }
                    Player present = this.plugin.getServer().getPlayer(proprietaire);
                    if (present != null) {
                        this.plugin.restitution().rendre(present, true);
                    }
                }));
    }

    /**
     * Le Coffre boutique rendu, à son niveau. « nomObjet » : celui du shop dont il garde les réglages, null pour un coffre
     * vierge. Il porte l'île d'où il vient et ce qu'elle portait de shops (celui-ci compris) : le reposer sur cette île est un
     * déplacement tant qu'elle en porte moins (limite de shops par île).
     */
    private ItemStack coffreRendu(Shop shop, int niveau, String nomObjet) {
        ReglagesSauves reglages = null;
        if (nomObjet != null) {
            synchronized (shop) {
                reglages = new ReglagesSauves(shop.objet(), shop.lot(), shop.prixVente(), shop.prixRachat());
            }
        }
        UUID ile = this.plugin.limiteShops().ileDe(shop);
        return CoffreBoutique.creer(this.plugin.messages(), this.plugin.settings(), niveau, reglages, nomObjet, ile,
                ile == null ? 0 : this.plugin.limiteShops().compter(ile));
    }

    /** Fermeture refusée : le stock et le coffre du monde reviennent tels quels, à enregistrer de nouveau. */
    private void rouvrir(Shop shop, Stock stock, List<ItemStack> copieStock, List<ItemStack> duMonde, Player qui) {
        stock.remettre(copieStock);
        remettreDansLeMonde(shop, duMonde);
        shop.aEnregistrer();
        this.plugin.stocks().marquer(shop);
        shop.annulerFermeture();
        if (qui != null && qui.isOnline()) {
            this.plugin.messages().envoyer(qui, "erreur.base");
        }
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
        for (CleBloc cle : Blocs.blocs(shop)) {
            if (!charger && !monde.isChunkLoaded(cle.x() >> 4, cle.z() >> 4)) {
                continue;
            }
            Block bloc = monde.getBlockAt(cle.x(), cle.y(), cle.z());
            Inventory duMonde = Blocs.porteShop(bloc.getType()) ? Blocs.inventaire(bloc) : null;
            if (duMonde != null) {
                for (ItemStack objet : duMonde.getContents()) {
                    if (objet != null && !objet.isEmpty()) {
                        contenu.add(objet.clone());
                    }
                }
                duMonde.clear();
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
        Inventory duMonde = bloc != null && Blocs.porteShop(bloc.getType()) ? Blocs.inventaire(bloc) : null;
        if (duMonde != null) {
            for (ItemStack reste : duMonde.addItem(objets.toArray(ItemStack[]::new)).values()) {
                monde.dropItemNaturally(bloc.getLocation().add(0.5, 1.0, 0.5), reste);
            }
        }
    }

    /** Le coffre du monde disparaît ; ce qui y serait arrivé entre-temps va aux retours du chef de l'île. */
    private void retirerBloc(Shop shop) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return;
        }
        List<CleBloc> blocs = Blocs.blocs(shop);
        Blocs.charger(monde, shop).thenAccept(charges ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    List<ItemStack> restes = viderCoffreDuMonde(shop, true);
                    for (CleBloc cle : blocs) {
                        Block bloc = monde.getBlockAt(cle.x(), cle.y(), cle.z());
                        if (Blocs.porteShop(bloc.getType())) {
                            bloc.setType(Material.AIR);
                        }
                    }
                    if (!restes.isEmpty()) {
                        byte[] octets = ItemStack.serializeItemsAsBytes(restes.toArray(ItemStack[]::new));
                        UUID proprietaire = this.plugin.acces().destinataire(null, shop);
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
