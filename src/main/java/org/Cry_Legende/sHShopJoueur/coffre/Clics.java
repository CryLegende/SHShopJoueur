package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.Retours;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.Cry_Legende.sHShopJoueur.menus.MenuBoutique;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clics sur un shop, avant tout autre plugin : le coffre du monde ne s'ouvre jamais, le clic suit la table de
 * {@link Routage}. L'évènement est annulé tout de suite (il peut arriver sur le fil d'une région), la suite se fait sur
 * le fil du serveur. Un Coffre boutique posé mais pas encore réglé rouvre le choix de l'objet pour celui qui l'a posé.
 */
public final class Clics implements Listener {

    /**
     * Deux échanges accroupis du même joueur à moins de 350 ms : le second est un doublon (double clic, clic maintenu
     * que le jeu répète toutes les 200 ms). Un lot par clic.
     */
    private static final long ECART_MINIMUM_MS = 350;

    private final SHShopJoueur plugin;
    private final AccesIle acces;
    private final Map<UUID, Long> dernierEchange = new ConcurrentHashMap<>();

    public Clics(SHShopJoueur plugin, AccesIle acces) {
        this.plugin = plugin;
        this.acces = acces;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(PlayerInteractEvent evenement) {
        Action action = evenement.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Block bloc = evenement.getClickedBlock();
        if (bloc == null || !Blocs.porteShop(bloc.getType())) {
            return;
        }
        CleBloc cle = CleBloc.de(bloc);
        Optional<Shop> trouve = this.plugin.registre().parBloc(cle);
        Player joueur = evenement.getPlayer();
        if (trouve.isEmpty()) {
            pasEncoreRegle(evenement, joueur, bloc, cle);
            return;
        }
        Shop shop = trouve.get();
        if (action == Action.RIGHT_CLICK_BLOCK && evenement.getHand() != EquipmentSlot.HAND) {
            // le même clic droit arrive une seconde fois pour la seconde main : rien ne doit se poser ni s'utiliser
            evenement.setCancelled(true);
            return;
        }
        // les gérants de l'île du shop (droit d'ouvrir ses coffres) et le staff le gèrent, les autres sont des clients
        Routage.Role role = this.acces.gere(joueur, shop) ? Routage.Role.GESTIONNAIRE : Routage.Role.VISITEUR;
        if (role == Routage.Role.GESTIONNAIRE && action == Action.RIGHT_CLICK_BLOCK && !joueur.isSneaking()
                && this.plugin.batonsDeVente() != null
                && this.plugin.batonsDeVente().estUnBatonDeVente(joueur.getInventory().getItemInMainHand())) {
            // bâton de vente en main : le plugin du bâton vend la réserve (le coffre du monde reste fermé, voir fermerLeCoffre)
            return;
        }
        Routage.Action quoi = Routage.decider(role, joueur.isSneaking(),
                action == Action.RIGHT_CLICK_BLOCK ? Routage.Clic.DROIT : Routage.Clic.GAUCHE);
        if (quoi == Routage.Action.RIEN) {
            return;
        }
        evenement.setCancelled(true);
        this.plugin.surLeFilDuServeur(() -> executer(quoi, joueur, shop, bloc));
    }

    /**
     * Après le bâton de vente (qui vend la réserve plus tôt), le coffre du monde d'un shop ne s'ouvre jamais : il ne
     * contient rien, la réserve est ailleurs.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void fermerLeCoffre(PlayerInteractEvent evenement) {
        if (evenement.getAction() != Action.RIGHT_CLICK_BLOCK || evenement.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) {
            return;
        }
        Block bloc = evenement.getClickedBlock();
        if (bloc != null && Blocs.porteShop(bloc.getType()) && this.plugin.registre().parBloc(CleBloc.de(bloc)).isPresent()) {
            evenement.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        }
    }

    private void pasEncoreRegle(PlayerInteractEvent evenement, Player joueur, Block bloc, CleBloc cle) {
        if (evenement.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        int niveau = CoffreBoutique.niveauDuBloc(bloc);
        if (niveau <= 0) {
            return;
        }
        evenement.setCancelled(true);
        long ancien = CoffreBoutique.shopDuBloc(bloc);
        if (ancien >= 0) {
            if (this.plugin.registre().parId(ancien).isEmpty()) {
                // coffre resté d'un shop disparu (arrêt brutal pendant une fermeture) : un coffre ordinaire
                evenement.setCancelled(false);
            }
            // sinon : coffre d'un shop qui ferme, il disparaît au tick suivant
            return;
        }
        if (evenement.getHand() != EquipmentSlot.HAND) {
            return;
        }
        UUID poseur = CoffreBoutique.poseurDuBloc(bloc);
        this.plugin.surLeFilDuServeur(() -> {
            if (joueur.getUniqueId().equals(poseur) || joueur.hasPermission(Permissions.BYPASS)) {
                this.plugin.creation().choisirObjet(joueur, cle, niveau);
            } else {
                this.plugin.messages().envoyer(joueur, "info.coffre-pas-encore-ouvert");
            }
        });
    }

    private void executer(Routage.Action quoi, Player joueur, Shop shop, Block bloc) {
        if (!joueur.isOnline() || shop.retire() || shop.enFermeture()) {
            return;
        }
        if ((quoi == Routage.Action.MENU_VISITEUR || quoi == Routage.Action.ACHETER_UN_LOT || quoi == Routage.Action.VENDRE_UN_LOT)
                && !joueur.hasPermission(Permissions.USE)) {
            this.plugin.messages().envoyer(joueur, "erreur.permission");
            return;
        }
        switch (quoi) {
            case OUVRIR_STOCK -> this.plugin.vueStock().ouvrir(joueur, shop, bloc);
            case MON_SHOP -> new org.Cry_Legende.sHShopJoueur.menus.MenuMonShop(this.plugin, joueur, shop, bloc).ouvrir(joueur);
            case MENU_VISITEUR -> new MenuBoutique(this.plugin, joueur, shop).ouvrir(joueur);
            case ACHETER_UN_LOT -> echangeAccroupi(joueur, shop, true);
            case VENDRE_UN_LOT -> echangeAccroupi(joueur, shop, false);
            case RIEN -> {
            }
        }
    }

    private void echangeAccroupi(Player joueur, Shop shop, boolean achat) {
        long maintenant = System.currentTimeMillis();
        Long dernier = this.dernierEchange.put(joueur.getUniqueId(), maintenant);
        if (dernier != null && maintenant - dernier < ECART_MINIMUM_MS) {
            return;
        }
        ServiceEchanges.Resultat r = achat ? this.plugin.echanges().acheter(joueur, shop, 1, null)
                : this.plugin.echanges().vendre(joueur, shop, 1, null);
        Retours.annoncer(joueur, shop, achat, r, this.plugin.nomObjet(shop), true, this.plugin.messages(),
                this.plugin.settings(), this.plugin.nomDuShop(shop));
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.dernierEchange.remove(evenement.getPlayer().getUniqueId());
    }
}
