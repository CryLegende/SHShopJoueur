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

    /** Lignes du menu, cases des catégories (centrées, une ligne par tranche de 9, au plus 4), case du retour. */
    public record Disposition(int lignes, List<Integer> cases, int retour) {
    }

    public static Disposition disposer(int nombre) {
        int lignesCategories = Math.max(1, Math.min(4, (nombre + 8) / 9));
        int lignes = lignesCategories + 2;
        List<Integer> cases = new java.util.ArrayList<>();
        int reste = Math.min(nombre, lignesCategories * 9);
        for (int ligne = 1; reste > 0; ligne++) {
            int ici = Math.min(9, reste);
            int depart = (9 - ici) / 2;
            for (int i = 0; i < ici; i++) {
                cases.add(ligne * 9 + depart + i);
            }
            reste -= ici;
        }
        return new Disposition(lignes, cases, (lignes - 1) * 9 + 4);
    }

    public MenuCategories(SHShopJoueur plugin, Player joueur) {
        this(plugin, joueur, disposer(plugin.categories().ordre().size()));
    }

    private MenuCategories(SHShopJoueur plugin, Player joueur, Disposition d) {
        super(d.lignes(), plugin.messages().texte("menus.categories.titre", Map.of()));
        Messages m = plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(plugin.configAnnuaire().fond(), Component.text(" "), List.of());
        for (int i = 0; i < d.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        Map<String, Integer> comptes = new HashMap<>();
        for (Marche.Ligne ligne : plugin.annuaire().lignes()) {
            String c = ligne.ouverte() ? plugin.categories().de(ligne.identite()) : null;
            if (c != null) {
                comptes.merge(c, 1, Integer::sum);
            }
        }
        List<Categories.Categorie> ordre = plugin.categories().ordre();
        for (int i = 0; i < ordre.size() && i < d.cases().size(); i++) {
            Categories.Categorie c = ordre.get(i);
            int caseMenu = d.cases().get(i);
            poser(caseMenu, MenuAnnuaire.bouton(c.icone(), Messages.depuisTexte(c.nom()),
                    m.lignes(m.accord("menus.categories.description", comptes.getOrDefault(c.id(), 0)),
                            Map.of("n", String.valueOf(comptes.getOrDefault(c.id(), 0))))), clic -> {
                plugin.settings().sonNavigation().jouer(joueur);
                new MenuAnnuaire(plugin, joueur, MenuAnnuaire.Mode.CATEGORIE, c.id(), 0).ouvrir(joueur);
            });
        }
        poser(d.retour(), MenuAnnuaire.bouton(plugin.configAnnuaire().objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuAnnuaire(plugin, joueur, MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(joueur);
        });
    }
}
