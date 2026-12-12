package org.Cry_Legende.sHShopJoueur.integration;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShop.api.SHShopAPI;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le prix du /shop (SHShop) à côté de celui des shops joueurs, pour comparer : un à l'achat, un à la vente, à l'unité et
 * pour ce joueur. Rien pour un objet que le /shop ne connaît pas, ni sans SHShop. SHShop répond sans attendre et chaque
 * question est lue au moment de l'affichage : les prix montrés suivent le cours et les évènements.
 */
public final class PrixDuShop {

    private static final String PLUGIN = "SHShop";

    /** Les lignes à montrer, vide s'il n'y a rien à comparer. */
    public List<Component> lignes(Messages m, Player joueur, ItemStack modele) {
        if (modele == null || !Bukkit.getPluginManager().isPluginEnabled(PLUGIN)) {
            return List.of();
        }
        try {
            return Lecture.lignes(m, joueur, modele);
        } catch (RuntimeException | LinkageError e) {
            // autre version de SHShop : pas de comparaison
            return List.of();
        }
    }

    /** Tout ce qui touche à SHShop, chargé seulement s'il est là. */
    private static final class Lecture {

        static List<Component> lignes(Messages m, Player joueur, ItemStack modele) {
            SHShopAPI api = SHShopAPI.get();
            if (api == null) {
                return List.of();
            }
            ItemStack unite = modele.asOne();
            List<Component> lignes = new ArrayList<>(2);
            ajouter(lignes, m, "menus.annuaire.ligne-shop-achat", api.prixAchat(joueur, unite));
            ajouter(lignes, m, "menus.annuaire.ligne-shop-vente", api.prixVente(joueur, unite));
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
