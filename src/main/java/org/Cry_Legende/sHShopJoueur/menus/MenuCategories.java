package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Categories;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Le choix d'une catégorie de « Shops joueurs » : une icône par catégorie, avec son nombre d'objets. */
public final class MenuCategories extends Menu {

    public MenuCategories(SHShopJoueur plugin, Player joueur) {
        super(3, plugin.messages().texte("menus.categories.titre", Map.of()));
        Messages m = plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(plugin.configAnnuaire().fond(), Component.text(" "), List.of());
        for (int i = 0; i < 27; i++) {
            poser(i, fond, null);
        }
        Map<String, Integer> comptes = new HashMap<>();
        for (Marche.Ligne ligne : plugin.annuaire().lignes()) {
            String c = plugin.categories().de(ligne.identite());
            if (c != null) {
                comptes.merge(c, 1, Integer::sum);
            }
        }
        List<Categories.Categorie> ordre = plugin.categories().ordre();
        int depart = Math.max(0, (9 - Math.min(9, ordre.size())) / 2) + 9;
        for (int i = 0; i < ordre.size() && i < 18; i++) {
            Categories.Categorie c = ordre.get(i);
            int caseMenu = ordre.size() <= 9 ? depart + i : i < 9 ? i + 9 : i + 9;
            poser(caseMenu, MenuAnnuaire.bouton(c.icone(), Messages.depuisTexte(c.nom()),
                    m.lignes(m.accord("menus.categories.description", comptes.getOrDefault(c.id(), 0)),
                            Map.of("n", String.valueOf(comptes.getOrDefault(c.id(), 0))))), clic -> {
                plugin.settings().sonNavigation().jouer(joueur);
                new MenuAnnuaire(plugin, joueur, MenuAnnuaire.Mode.CATEGORIE, c.id(), 0).ouvrir(joueur);
            });
        }
        poser(22, MenuAnnuaire.bouton(plugin.configAnnuaire().objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuAnnuaire(plugin, joueur, MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(joueur);
        });
    }
}
