package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.coffre.Creation;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Les objets qui ressemblent à ce que le joueur a cherché (rien d'exact) : il clique celui de son shop. 45 par page, avec
 * page précédente, suivante et retour au choix de l'objet.
 */
public final class MenuResultats extends Menu {

    private static final int PAR_PAGE = 45;

    public MenuResultats(SHShopJoueur plugin, Creation creation, Player joueur, CleBloc bloc, int niveau, String texte,
                         List<ItemStack> resultats, int page) {
        super(6, plugin.messages().texte("menus.resultats.titre", Map.of("texte", texte, "nombre", String.valueOf(resultats.size()))));
        Messages m = plugin.messages();
        int debut = page * PAR_PAGE;
        for (int i = 0; i < PAR_PAGE && debut + i < resultats.size(); i++) {
            ItemStack objet = resultats.get(debut + i);
            ItemStack icone = objet.clone();
            ItemMeta meta = icone.getItemMeta();
            List<Component> description = new ArrayList<>(meta.hasLore() && meta.lore() != null ? meta.lore() : List.of());
            if (!description.isEmpty()) {
                description.add(Component.empty());
            }
            description.addAll(m.lignes("menus.resultats.objet-description", Map.of("objet", plugin.nomObjet(objet))));
            meta.lore(description);
            icone.setItemMeta(meta);
            poser(i, icone, clic -> creation.objetChoisi(joueur, bloc, niveau, objet.clone()));
        }
        ItemStack fond = bouton(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), List.of());
        for (int i = PAR_PAGE; i < 54; i++) {
            poser(i, fond, null);
        }
        if (page > 0) {
            poser(45, bouton(Material.ARROW, m.texte("menus.resultats.precedent-nom", Map.of()), List.of()),
                    clic -> new MenuResultats(plugin, creation, joueur, bloc, niveau, texte, resultats, page - 1).ouvrir(joueur));
        }
        poser(49, bouton(Material.OAK_DOOR, m.texte("menus.resultats.retour-nom", Map.of()), m.lignes("menus.resultats.retour-description", Map.of())),
                clic -> creation.choisirObjet(joueur, bloc, niveau));
        if (debut + PAR_PAGE < resultats.size()) {
            poser(53, bouton(Material.ARROW, m.texte("menus.resultats.suivant-nom", Map.of()), List.of()),
                    clic -> new MenuResultats(plugin, creation, joueur, bloc, niveau, texte, resultats, page + 1).ouvrir(joueur));
        }
    }

    private static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
