package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHWorldEditJoueur.api.PlayerCutBlocksEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Shops coupés par /cut (SHWorldEditJoueur) : le bloc est déjà retiré et l'évènement ne s'annule pas. Le shop se ferme
 * comme avec « Fermer et ramasser » et tout revient à son propriétaire ; celui qui a coupé ne reçoit rien pour ce bloc.
 * Enregistré seulement quand SHWorldEditJoueur fournit l'évènement.
 */
public final class CoupesShops implements Listener {

    private final SHShopJoueur plugin;

    public CoupesShops(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void coupe(PlayerCutBlocksEvent evenement) {
        String monde = evenement.getWorld().getName();
        List<PlayerCutBlocksEvent.CutBlock> blocs = evenement.getBlocks();
        Player coupeur = evenement.getPlayer();
        for (int i = 0; i < blocs.size(); i++) {
            PlayerCutBlocksEvent.CutBlock bloc = blocs.get(i);
            if (!Blocs.porteShop(bloc.material())) {
                continue;
            }
            Optional<Shop> trouve = this.plugin.registre().parBloc(new CleBloc(monde, bloc.x(), bloc.y(), bloc.z()));
            if (trouve.isEmpty()) {
                continue;
            }
            Shop shop = trouve.get();
            evenement.setDrops(i, List.of());
            // qui peut retirer ce shop (gérant de l'île avec le droit de casser) le récupère ; sinon tout revient au chef
            boolean gerant = this.plugin.acces().peut(coupeur, shop, org.Cry_Legende.sHShopJoueur.ile.AccesIle.Droit.RETIRER)
                    && this.plugin.acces().gerant(coupeur, shop);
            String nom = this.plugin.nomDuShop(shop);
            this.plugin.fermeture().fermer(gerant ? coupeur : null, shop, "coupe");
            if (!gerant) {
                this.plugin.messages().envoyer(coupeur, "info.shop-coupe", Map.of("ile", nom, "proprietaire", nom));
            }
        }
    }
}
