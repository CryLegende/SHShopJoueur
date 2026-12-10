package org.Cry_Legende.sHShopJoueur.integration;

import net.brcdev.shopgui.ShopGuiPlusApi;
import net.brcdev.shopgui.shop.item.ShopItem;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.kyori.adventure.text.Component;

/**
 * Le prix du /shop (ShopGUIPlus) à côté de celui des shops joueurs, pour comparer : un à l'achat, un à la vente, à
 * l'unité et pour ce joueur. Rien pour un objet que le /shop ne connaît pas, ni sans ShopGUIPlus. Fil principal.
 */
public final class PrixDuShop {

    private static final String PLUGIN = "ShopGUIPlus";
    /** ShopGUIPlus parcourt toute sa boutique à chaque question : la réponse est gardée le temps de feuilleter. */
    private static final long GARDE_MS = 60_000;

    private final Map<String, Optional<ShopItem>> connus = new HashMap<>();
    private long depuis;

    /** Les lignes à montrer, vide s'il n'y a rien à comparer. */
    public List<Component> lignes(Messages m, Player joueur, String identite, ItemStack modele) {
        if (modele == null || !Bukkit.getPluginManager().isPluginEnabled(PLUGIN)) {
            return List.of();
        }
        try {
            return Lecture.lignes(this, m, joueur, identite, modele);
        } catch (RuntimeException | LinkageError e) {
            // boutiques pas encore chargées ou autre version de ShopGUIPlus : pas de comparaison
            return List.of();
        }
    }

    /** Tout ce qui touche à ShopGUIPlus, chargé seulement s'il est là. */
    private static final class Lecture {

        static List<Component> lignes(PrixDuShop prix, Messages m, Player joueur, String identite, ItemStack modele) {
            long maintenant = System.currentTimeMillis();
            if (maintenant - prix.depuis > GARDE_MS) {
                prix.connus.clear();
                prix.depuis = maintenant;
            }
            ShopItem article = prix.connus.computeIfAbsent(identite,
                    i -> Optional.ofNullable(ShopGuiPlusApi.getItemStackShopItem(modele.asOne()))).orElse(null);
            if (article == null) {
                return List.of();
            }
            List<Component> lignes = new ArrayList<>();
            ajouter(lignes, m, "menus.annuaire.ligne-shop-achat", article.getBuyPriceForAmount(joueur, 1));
            ajouter(lignes, m, "menus.annuaire.ligne-shop-vente", article.getSellPriceForAmount(joueur, 1));
            return lignes;
        }

        private static void ajouter(List<Component> lignes, Messages m, String cle, double prix) {
            long centimes = Math.round(prix * 100);
            if (centimes > 0) {
                lignes.add(m.texte(cle, Map.of("prix", Prix.ecrire(centimes))));
            }
        }
    }
}
