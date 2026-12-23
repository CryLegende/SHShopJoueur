package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.menus.MenuReserve;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Lidded;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * La réserve vue par son gestionnaire : le menu de la réserve s'ouvre avec le couvercle du coffre, qui se referme quand
 * plus personne ne la regarde. Quand le stock change (échange, entonnoir, autre gérant), les menus ouverts sur ce shop
 * se redessinent au tick suivant ; une fermeture du shop les ferme.
 */
public final class VueStock implements Listener {

    private final SHShopJoueur plugin;
    private final Map<Long, Set<MenuReserve>> ouverts = new ConcurrentHashMap<>();
    private final Set<Long> aRedessiner = ConcurrentHashMap.newKeySet();

    public VueStock(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** Ouvre la réserve de ce shop ; rend le menu ouvert, ou null si le shop n'est plus là. */
    public MenuReserve ouvrir(Player joueur, Shop shop, Block bloc) {
        if (shop.retire() || shop.enFermeture()) {
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return null;
        }
        // rouverte plus tard (fenêtre « Retirer un nombre précis ») : le droit et la distance sont revus
        if (!MenuReserve.peutManier(this.plugin, joueur, shop, bloc)) {
            this.plugin.messages().envoyer(joueur, "erreur.reserve-acces");
            return null;
        }
        if (this.plugin.stocks().stock(shop).illisible()) {
            this.plugin.settings().sonRefus().jouer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.reserve-illisible");
            return null;
        }
        MenuReserve menu = new MenuReserve(this.plugin, joueur, shop, bloc);
        this.ouverts.computeIfAbsent(shop.id(), id -> ConcurrentHashMap.newKeySet()).add(menu);
        menu.ouvrir(joueur);
        // les deux moitiés d'un ancien coffre double, quelle que soit celle cliquée : la fermeture referme les deux
        couvercles(bloc.getWorld(), shop, true);
        return menu;
    }

    /** Le stock de ce shop a changé : ses menus ouverts se redessinent au tick suivant, une fois. */
    public void rafraichir(Shop shop) {
        Set<MenuReserve> menus = this.ouverts.get(shop.id());
        if (menus == null || menus.isEmpty() || !this.aRedessiner.add(shop.id())) {
            return;
        }
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            this.aRedessiner.remove(shop.id());
            Set<MenuReserve> encore = this.ouverts.get(shop.id());
            if (encore != null) {
                for (MenuReserve menu : List.copyOf(encore)) {
                    menu.construire();
                }
            }
        });
    }

    /** Le shop se ferme : plus personne ne regarde sa réserve. */
    public void fermerPour(Shop shop) {
        Set<MenuReserve> menus = this.ouverts.remove(shop.id());
        if (menus != null) {
            for (MenuReserve menu : List.copyOf(menus)) {
                menu.joueur().closeInventory();
            }
        }
    }

    @EventHandler
    public void fermeture(InventoryCloseEvent evenement) {
        if (!(evenement.getInventory().getHolder(false) instanceof MenuReserve menu)) {
            return;
        }
        Shop shop = menu.shop();
        Set<MenuReserve> menus = this.ouverts.get(shop.id());
        if (menus != null) {
            menus.remove(menu);
            if (!menus.isEmpty()) {
                return;
            }
            this.ouverts.remove(shop.id(), menus);
        }
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde != null) {
            couvercles(monde, shop, false);
        }
    }

    private static void couvercles(World monde, Shop shop, boolean ouvrir) {
        for (org.Cry_Legende.sHShopJoueur.boutique.CleBloc cle : Blocs.blocs(shop)) {
            if (monde.isChunkLoaded(cle.x() >> 4, cle.z() >> 4)
                    && monde.getBlockAt(cle.x(), cle.y(), cle.z()).getState(false) instanceof Lidded couvercle) {
                if (ouvrir) {
                    couvercle.open();
                } else {
                    couvercle.close();
                }
            }
        }
    }
}
