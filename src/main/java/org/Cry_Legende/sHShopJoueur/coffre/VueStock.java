package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Lidded;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Le stock vu par son gestionnaire : il s'ouvre comme un coffre (couvercle compris) et ne prend que l'objet du shop
 * (un autre objet est refusé avec la raison sous le viseur). Tout changement marque le stock à enregistrer ; à la
 * fermeture, ce qui a été rangé ou retiré est noté pour le staff.
 */
public final class VueStock implements Listener {

    /** Ce que contenait le stock quand ce joueur l'a ouvert. */
    private record Ouverture(long shopId, int compte) {
    }

    private final SHShopJoueur plugin;
    private final Map<UUID, Ouverture> ouvertures = new ConcurrentHashMap<>();

    public VueStock(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    public void ouvrir(Player joueur, Shop shop, Block bloc) {
        if (shop.retire() || shop.enFermeture()) {
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        Stock stock = this.plugin.stocks().stock(shop);
        this.ouvertures.put(joueur.getUniqueId(), new Ouverture(shop.id(), stock.compter(shop.identite())));
        joueur.openInventory(stock.getInventory());
        // les deux moitiés d'un coffre double, quelle que soit celle cliquée : la fermeture referme les deux
        couvercles(bloc.getWorld(), shop, true);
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

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void clic(InventoryClickEvent evenement) {
        if (!(evenement.getView().getTopInventory().getHolder(false) instanceof Stock stock)) {
            return;
        }
        Optional<Shop> shop = this.plugin.registre().parId(stock.shopId());
        // shop qui ferme, ou vue restée sur l'ancien inventaire après un agrandissement : plus rien ne bouge
        if (shop.isEmpty() || shop.get().enFermeture() || evenement.getView().getTopInventory() != stock.getInventory()) {
            evenement.setCancelled(true);
            return;
        }
        if (evenement.getAction().name().contains("BUNDLE")) {
            evenement.setCancelled(true);
            return;
        }
        ItemStack entrant = objetEntrant(evenement);
        if (entrant != null && !entrant.isEmpty() && !accepte(shop.get(), entrant)) {
            evenement.setCancelled(true);
            refuser(evenement.getWhoClicked(), shop.get());
            return;
        }
        this.plugin.stocks().marquer(shop.get());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void glisser(InventoryDragEvent evenement) {
        Inventory haut = evenement.getView().getTopInventory();
        if (!(haut.getHolder(false) instanceof Stock stock)) {
            return;
        }
        Optional<Shop> shop = this.plugin.registre().parId(stock.shopId());
        boolean versLeStock = evenement.getRawSlots().stream().anyMatch(caseBrute -> caseBrute < haut.getSize());
        if (shop.isEmpty() || shop.get().enFermeture() || haut != stock.getInventory()
                || versLeStock && !accepte(shop.get(), evenement.getOldCursor())) {
            evenement.setCancelled(true);
            shop.ifPresent(s -> refuser(evenement.getWhoClicked(), s));
            return;
        }
        this.plugin.stocks().marquer(shop.get());
    }

    @EventHandler
    public void fermeture(InventoryCloseEvent evenement) {
        if (!(evenement.getInventory().getHolder(false) instanceof Stock stock)) {
            return;
        }
        Ouverture ouverture = this.ouvertures.remove(evenement.getPlayer().getUniqueId());
        Optional<Shop> trouve = this.plugin.registre().parId(stock.shopId());
        if (trouve.isEmpty()) {
            return;
        }
        Shop shop = trouve.get();
        this.plugin.stocks().marquer(shop);
        if (ouverture != null && ouverture.shopId() == shop.id()) {
            int ecart = stock.compter(shop.identite()) - ouverture.compte();
            if (ecart != 0) {
                this.plugin.journal().mouvement(shop.id(), evenement.getPlayer().getUniqueId(), ecart > 0 ? "depot" : "retrait",
                        shop.identite(), Math.abs(ecart));
            }
        }
        // le joueur qui ferme compte encore parmi les spectateurs
        if (stock.getInventory().getViewers().size() <= 1) {
            World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
            if (monde != null) {
                couvercles(monde, shop, false);
            }
        }
    }

    /** L'objet qu'un clic ferait entrer dans le stock, ou null s'il n'en fait entrer aucun. */
    private static ItemStack objetEntrant(InventoryClickEvent evenement) {
        Inventory haut = evenement.getView().getTopInventory();
        boolean dansLeStock = evenement.getRawSlot() >= 0 && evenement.getRawSlot() < haut.getSize();
        return switch (evenement.getAction()) {
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR -> dansLeStock ? evenement.getCursor() : null;
            case MOVE_TO_OTHER_INVENTORY -> dansLeStock ? null : evenement.getCurrentItem();
            case HOTBAR_SWAP -> dansLeStock ? (evenement.getHotbarButton() >= 0
                    ? evenement.getWhoClicked().getInventory().getItem(evenement.getHotbarButton())
                    : evenement.getWhoClicked().getInventory().getItemInOffHand()) : null;
            default -> null;
        };
    }

    private boolean accepte(Shop shop, ItemStack objet) {
        return objet == null || objet.isEmpty() || this.plugin.lecteur().identite(objet).cle().equals(shop.identite());
    }

    private void refuser(org.bukkit.entity.HumanEntity qui, Shop shop) {
        if (qui instanceof Player joueur) {
            this.plugin.messages().envoyer(joueur, "erreur.stock-autre-objet",
                    Map.of("objet", this.plugin.nomObjet(shop)));
            this.plugin.settings().sonRefus().jouer(joueur);
        }
    }
}
