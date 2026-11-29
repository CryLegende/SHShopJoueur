package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHWorldEditJoueur.api.PlayerCutBlocksEvent;
import org.bukkit.Material;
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
            if (bloc.material() != Material.CHEST) {
                continue;
            }
            Optional<Shop> trouve = this.plugin.registre().parBloc(new CleBloc(monde, bloc.x(), bloc.y(), bloc.z()));
            if (trouve.isEmpty()) {
                continue;
            }
            Shop shop = trouve.get();
            evenement.setDrops(i, List.of());
            boolean proprietaire = coupeur.getUniqueId().equals(shop.proprietaire());
            this.plugin.fermeture().fermer(proprietaire ? coupeur : null, shop, "coupe");
            if (!proprietaire) {
                this.plugin.messages().envoyer(coupeur, "info.shop-coupe",
                        Map.of("proprietaire", this.plugin.noms().nom(shop.proprietaire())));
            }
        }
    }
}
