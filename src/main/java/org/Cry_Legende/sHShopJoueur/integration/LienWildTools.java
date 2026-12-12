package org.Cry_Legende.sHShopJoueur.integration;

import com.bgsoftware.wildtools.api.WildToolsAPI;
import com.bgsoftware.wildtools.api.hooks.ContainerProvider;
import com.bgsoftware.wildtools.api.hooks.SellInfo;
import com.bgsoftware.wildtools.api.hooks.SoldItem;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.stock.Reserve;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le bâton de vente de WildTools (les SellSticks) sur un shop joueur : un clic droit avec le bâton vend la réserve du shop
 * au shop du serveur, comme un coffre ordinaire, sans la vider à la main d'abord (une réserve pleine de rachats).
 * WildTools donne le prix (celui de SHShop pour ce joueur), applique le multiplicateur et les utilisations du bâton,
 * déclare la vente à SHShop, paie et l'écrit dans son journal ; ce lien dit seulement ce que la réserve contient et retire ce qui a été vendu.
 * Seuls ceux qui peuvent ouvrir la réserve (propriétaire, membres de l'île avec l'accès aux coffres, staff) vendent.
 * Seule classe qui touche à WildTools ; enregistrée à son démarrage par son API de contenants, comme SHCoffres.
 */
public final class LienWildTools implements ContainerProvider, BatonsDeVente {

    private final SHShopJoueur plugin;

    /** Une vente : ce qu'elle retire de chaque variante de la réserve. */
    private static final class Vente extends SellInfo {

        private final long shopId;
        private final Map<String, Integer> parVariante;

        private Vente(Map<Integer, SoldItem> vendus, double total, long shopId, Map<String, Integer> parVariante) {
            super(vendus, total);
            this.shopId = shopId;
            this.parVariante = parVariante;
        }
    }

    private LienWildTools(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** Enregistre les réserves comme contenants de WildTools ; rend le lien (bâtons reconnus). */
    public static BatonsDeVente relier(SHShopJoueur plugin) {
        LienWildTools lien = new LienWildTools(plugin);
        WildToolsAPI.getWildTools().getProviders().addContainerProvider(lien);
        return lien;
    }

    @Override
    public boolean estUnBatonDeVente(ItemStack objet) {
        return objet != null && !objet.isEmpty() && WildToolsAPI.getSellTool(objet) != null;
    }

    private Optional<Shop> shop(BlockState bloc) {
        if (bloc.getWorld() == null) {
            return Optional.empty();
        }
        return this.plugin.registre().parBloc(new CleBloc(bloc.getWorld().getName(), bloc.getX(), bloc.getY(), bloc.getZ()))
                .filter(s -> s.type() == Shop.Type.JOUEUR && !s.retire() && !s.enFermeture());
    }

    @Override
    public boolean isContainer(BlockState bloc) {
        return shop(bloc).isPresent();
    }

    @Override
    public SellInfo sellContainer(BlockState bloc, Inventory inventaire, Player joueur) {
        Map<Integer, SoldItem> vendus = new HashMap<>();
        Shop shop = shop(bloc).orElse(null);
        if (shop == null || !this.plugin.acces().peutOuvrirLeStock(joueur, shop, bloc.getLocation())) {
            return new SellInfo(vendus, 0);
        }
        Stock stock = this.plugin.stocks().stock(shop);
        List<Reserve.Ligne<ItemStack>> lignes = stock.lignes();
        Map<String, Integer> parVariante = new LinkedHashMap<>();
        double total = 0;
        int numero = 0;
        for (Reserve.Ligne<ItemStack> ligne : lignes) {
            if (ligne.quantite() <= 0) {
                continue;
            }
            ItemStack exemplaire = ligne.exemplaire().asOne();
            double unite = WildToolsAPI.getPrice(joueur, exemplaire);
            if (!(unite > 0)) {
                continue;
            }
            parVariante.merge(ligne.exacte(), ligne.quantite(), Integer::sum);
            // en piles, comme un coffre : le journal de WildTools additionne les quantités
            int max = Math.max(1, exemplaire.getMaxStackSize());
            for (int reste = ligne.quantite(); reste > 0; reste -= max) {
                int n = Math.min(max, reste);
                double prix = unite * n;
                total += prix;
                vendus.put(numero++, new SoldItem(exemplaire.asQuantity(n), prix));
            }
        }
        return new Vente(vendus, total, shop.id(), parVariante);
    }

    @Override
    public void removeContainer(BlockState bloc, Inventory inventaire, SellInfo vente) {
        if (!(vente instanceof Vente v) || v.parVariante.isEmpty()) {
            return;
        }
        Shop shop = this.plugin.registre().parId(v.shopId).orElse(null);
        if (shop == null) {
            this.plugin.getLogger().warning("Bâton de vente : le shop " + v.shopId + " a disparu entre le prix et la vente.");
            return;
        }
        Stock stock = this.plugin.stocks().stock(shop);
        for (Map.Entry<String, Integer> e : v.parVariante.entrySet()) {
            int retires = stock.retirerExacte(e.getKey(), e.getValue()).stream().mapToInt(ItemStack::getAmount).sum();
            if (retires < e.getValue()) {
                this.plugin.getLogger().warning("Bâton de vente : la réserve du shop " + shop.id() + " a changé entre le prix et la vente ("
                        + retires + " objets retirés au lieu de " + e.getValue() + ").");
            }
        }
        // la vente peut arriver sur le fil d'une région : l'enregistrement est noté tout de suite, l'étiquette au tick suivant
        this.plugin.stocks().marquerAEnregistrer(shop.id());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.plugin.stocks().marquer(shop));
    }
}
