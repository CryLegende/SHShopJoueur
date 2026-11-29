package org.Cry_Legende.sHShopJoueur.ile;

import com.bgsoftware.superiorskyblock.api.events.IslandDisbandEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Une île supprimée emporte ses blocs sans évènement de casse : ses shops se ferment comme avec « Fermer et ramasser »
 * et tout revient à leurs propriétaires (à leur prochaine connexion s'ils ne sont pas là). Enregistré seulement avec
 * SuperiorSkyblock2.
 */
public final class SuppressionIle implements Listener {

    private final SHShopJoueur plugin;

    public SuppressionIle(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void suppression(IslandDisbandEvent evenement) {
        Island ile = evenement.getIsland();
        for (Shop shop : this.plugin.registre().tous()) {
            World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
            if (monde != null && ile.isInside(new Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z()))) {
                this.plugin.surLeFilDuServeur(() -> this.plugin.fermeture().fermer(null, shop, "ile-supprimee"));
            }
        }
    }
}
