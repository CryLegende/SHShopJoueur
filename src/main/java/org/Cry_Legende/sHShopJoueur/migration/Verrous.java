package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coffres et pancartes d'une reprise ChestShop pas encore sûre (en cours, ou à reprendre au démarrage) : ils ne s'ouvrent
 * pas, ne se cassent pas, n'explosent pas, les entonnoirs les ignorent et ChestShop n'y échange plus. Ce qui s'y trouve
 * ne bouge donc que par la reprise elle-même. Lu depuis plusieurs fils de région à la fois.
 */
public final class Verrous implements Listener {

    private final SHShopJoueur plugin;
    private final Set<CleBloc> blocs = ConcurrentHashMap.newKeySet();

    public Verrous(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    public void poser(Collection<CleBloc> cles) {
        this.blocs.addAll(cles);
    }

    public void lever(Collection<CleBloc> cles) {
        this.blocs.removeAll(cles);
    }

    public boolean contient(CleBloc cle) {
        return !this.blocs.isEmpty() && this.blocs.contains(cle);
    }

    public boolean contient(Block bloc) {
        return !this.blocs.isEmpty() && this.blocs.contains(CleBloc.de(bloc));
    }

    public boolean contient(InventoryHolder titulaire) {
        if (this.blocs.isEmpty()) {
            return false;
        }
        for (Block b : Blocs.blocsDe(titulaire)) {
            if (contient(b)) {
                return true;
            }
        }
        return false;
    }

    /** Les fenêtres déjà ouvertes sur ces coffres se ferment : qui regardait le coffre ne peut plus rien y prendre. */
    public static void fermerLesVues(List<Block> blocs) {
        for (Block b : blocs) {
            if (b.getState(false) instanceof Container conteneur) {
                for (HumanEntity qui : new ArrayList<>(conteneur.getInventory().getViewers())) {
                    qui.closeInventory();
                }
            }
        }
    }

    void refuser(Player joueur) {
        this.plugin.messages().envoyer(joueur, "info.migration.shop-en-reprise");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void ouverture(InventoryOpenEvent evenement) {
        if (contient(evenement.getInventory().getHolder(false))) {
            evenement.setCancelled(true);
            if (evenement.getPlayer() instanceof Player joueur) {
                refuser(joueur);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void deplacement(InventoryMoveItemEvent evenement) {
        if (this.blocs.isEmpty()) {
            return;
        }
        if (contient(evenement.getSource().getHolder(false)) || contient(evenement.getDestination().getHolder(false))) {
            evenement.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void casse(BlockBreakEvent evenement) {
        if (contient(evenement.getBlock())) {
            evenement.setCancelled(true);
            refuser(evenement.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void explosion(EntityExplodeEvent evenement) {
        if (!this.blocs.isEmpty()) {
            evenement.blockList().removeIf(this::contient);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void explosionBloc(BlockExplodeEvent evenement) {
        if (!this.blocs.isEmpty()) {
            evenement.blockList().removeIf(this::contient);
        }
    }
}
