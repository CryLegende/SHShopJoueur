package org.Cry_Legende.sHShopJoueur.integration;

import org.Cry_Legende.sHShop.api.ConteneurVente;
import org.Cry_Legende.sHShop.api.SHShopAPI;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.stock.Reserve;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Les bâtons de vente de SHShop sur un shop joueur : un clic droit avec un bâton vend la réserve du shop au shop du serveur,
 * comme un coffre ordinaire, sans la vider à la main d'abord (une réserve pleine de rachats). SHShop donne le prix (celui
 * de ce joueur), applique le multiplicateur et les utilisations du bâton, déclare la vente, paie et l'écrit dans son
 * journal ; ce lien dit seulement ce que la réserve contient et retire ce qui se vend : la boutique paie exactement ce qui
 * est sorti de la réserve. Seuls ceux qui peuvent ouvrir la réserve (propriétaire, membres de l'île avec l'accès aux
 * coffres, staff) vendent. Enregistré par le ServicesManager ; avec PrixDuShop, seule classe qui touche à SHShop.
 */
public final class LienBatons implements ConteneurVente, BatonsDeVente {

    private final SHShopJoueur plugin;

    private LienBatons(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** Enregistre les réserves comme conteneurs des bâtons ; rend le lien (bâtons reconnus). */
    public static BatonsDeVente relier(SHShopJoueur plugin) {
        LienBatons lien = new LienBatons(plugin);
        plugin.getServer().getServicesManager().register(ConteneurVente.class, lien, plugin, ServicePriority.Normal);
        return lien;
    }

    @Override
    public boolean estUnBatonDeVente(ItemStack objet) {
        if (objet == null || objet.isEmpty()) {
            return false;
        }
        SHShopAPI api = SHShopAPI.get();
        return api != null && api.estUnBaton(objet);
    }

    private Optional<Shop> shop(Block bloc) {
        return this.plugin.registre().parBloc(new CleBloc(bloc.getWorld().getName(), bloc.getX(), bloc.getY(), bloc.getZ()))
                .filter(s -> s.type() == Shop.Type.JOUEUR && !s.retire() && !s.enFermeture() && !this.plugin.stocks().stock(s).illisible());
    }

    @Override
    public boolean gere(Block bloc) {
        return shop(bloc).isPresent();
    }

    @Override
    public boolean peutVendre(Player joueur, Block bloc) {
        Shop shop = shop(bloc).orElse(null);
        return shop != null && this.plugin.acces().gere(joueur, shop);
    }

    @Override
    public List<ItemStack> piles(Block bloc, Player joueur, Predicate<ItemStack> vendable, boolean retirer) {
        Shop shop = shop(bloc).orElse(null);
        if (shop == null) {
            return List.of();
        }
        Stock stock = this.plugin.stocks().stock(shop);
        // tout est choisi avant que rien ne sorte : une erreur du tarif ne perd pas ce qui serait déjà sorti
        List<Reserve.Ligne<ItemStack>> aVendre = stock.lignes().stream()
                .filter(ligne -> ligne.quantite() > 0 && vendable.test(ligne.exemplaire().asOne())).toList();
        List<ItemStack> out = new ArrayList<>();
        for (Reserve.Ligne<ItemStack> ligne : aVendre) {
            if (retirer) {
                // ce qui est vraiment sorti : la réserve a pu changer depuis sa lecture
                try {
                    out.addAll(stock.retirerExacte(ligne.exacte(), ligne.quantite()));
                } catch (RuntimeException e) {
                    this.plugin.getLogger().warning("Bâton de vente : une variante du shop " + shop.id() + " n'a pas pu sortir (" + e + ").");
                }
            } else {
                ItemStack exemplaire = ligne.exemplaire().asOne();
                int max = Math.max(1, exemplaire.getMaxStackSize());
                for (int reste = ligne.quantite(); reste > 0; reste -= max) {
                    out.add(exemplaire.asQuantity(Math.min(max, reste)));
                }
            }
        }
        if (retirer && !out.isEmpty()) {
            marquer(shop);
        }
        return out;
    }

    @Override
    public List<ItemStack> remettre(Block bloc, List<ItemStack> piles) {
        Shop shop = shop(bloc).orElse(null);
        if (shop == null) {
            return piles;
        }
        this.plugin.stocks().stock(shop).remettre(piles);
        marquer(shop);
        return List.of();
    }

    /** La vente peut arriver sur le fil d'une région : l'enregistrement est noté tout de suite, l'étiquette au tick suivant. */
    private void marquer(Shop shop) {
        this.plugin.stocks().marquerAEnregistrer(shop.id());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.plugin.stocks().marquer(shop));
    }
}
