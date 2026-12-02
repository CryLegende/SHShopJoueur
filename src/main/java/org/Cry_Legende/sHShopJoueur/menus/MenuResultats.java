package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.coffre.Creation;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Les objets qui ressemblent à ce que le joueur a cherché (rien d'exact) : il clique celui de son shop. 4 lignes par page,
 * une ligne de vitre, puis les pages et Retour (au choix de l'objet) aux cases de « Shops joueurs ».
 */
public final class MenuResultats extends Menu {

    public MenuResultats(SHShopJoueur plugin, Creation.Choix choix, Player joueur, String texte, List<ItemStack> resultats, int page) {
        super(6, plugin.messages().texte("menus.resultats.titre", Map.of("texte", texte, "nombre", String.valueOf(resultats.size()))));
        Messages m = plugin.messages();
        ConfigMenu config = plugin.configAnnuaire();
        poserCadreDeListe(config);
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
            // le nom des étiquettes : le niveau d'un Coffre boutique, l'enchantement d'un livre…
            nommer(meta, plugin.nomColore(objet));
            meta.lore(description);
            icone.setItemMeta(meta);
            poser(i, icone, clic -> choix.choisi(joueur, objet.clone()));
        }
        if (page > 0) {
            poser(config.caseDe("precedent"), objetSimple(config.objet("precedent", "objet"), m.texte("menus.resultats.precedent-nom", Map.of()),
                    List.of()), clic -> {
                plugin.settings().sonNavigation().jouer(joueur);
                new MenuResultats(plugin, choix, joueur, texte, resultats, page - 1).ouvrir(joueur);
            });
        }
        poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.resultats.retour-nom", Map.of()),
                m.lignes("menus.resultats.retour-description", Map.of())), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            choix.rouvrir(joueur);
        });
        if (debut + PAR_PAGE < resultats.size()) {
            poser(config.caseDe("suivant"), objetSimple(config.objet("suivant", "objet"), m.texte("menus.resultats.suivant-nom", Map.of()),
                    List.of()), clic -> {
                plugin.settings().sonNavigation().jouer(joueur);
                new MenuResultats(plugin, choix, joueur, texte, resultats, page + 1).ouvrir(joueur);
            });
        }
    }
}
