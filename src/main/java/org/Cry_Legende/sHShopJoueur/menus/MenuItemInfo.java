package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.objets.Identite;
import org.Cry_Legende.sHShopJoueur.objets.RegleFamille;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * /iteminfo : la fiche de l'objet en main. Son nom utile, ce qui compte pour les shops (toute la famille ou l'objet
 * exact), combien de shops le vendent ou le rachètent et à quel meilleur prix ; un clic montre les offres.
 */
public final class MenuItemInfo extends Menu {

    public MenuItemInfo(SHShopJoueur plugin, Player joueur, ItemStack enMain) {
        super(3, plugin.messages().texte("menus.iteminfo.titre", Map.of()));
        Messages m = plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(plugin.configAnnuaire().fond(), Component.text(" "), List.of());
        for (int i = 0; i < 27; i++) {
            poser(i, fond, null);
        }
        ItemStack modele = enMain.asOne();
        Identite identite = plugin.lecteur().identite(modele);
        List<Component> description = new ArrayList<>();
        String famille = identite.famille() == null ? null : plugin.lecteur().moteur().familles().stream()
                .filter(f -> f.id().equals(identite.famille())).map(RegleFamille::nom).findFirst().orElse(null);
        description.add(famille == null ? m.texte("menus.iteminfo.exact", Map.of())
                : m.texte("menus.iteminfo.famille", Map.of("famille", famille)));
        description.add(Component.empty());
        Marche.Ligne ligne = plugin.annuaire().lignes().stream().filter(l -> l.identite().equals(identite.cle())).findFirst().orElse(null);
        if (ligne == null) {
            description.add(m.texte("menus.iteminfo.aucun-shop", Map.of()));
        } else {
            Shop vente = ligne.meilleureVente() == null ? null : plugin.registre().parId(ligne.meilleureVente()).orElse(null);
            Shop rachat = ligne.meilleurRachat() == null ? null : plugin.registre().parId(ligne.meilleurRachat()).orElse(null);
            description.add(vente == null ? m.texte("menus.iteminfo.personne-ne-vend", Map.of())
                    : m.texte("menus.annuaire.ligne-vente", Map.of("prix", Prix.ecrire(Lots.prixAchat(vente.prixVente(), vente.lot(), 1)),
                    "shops", MenuAnnuaire.shops(m, ligne.shopsVente()))));
            description.add(rachat == null ? m.texte("menus.iteminfo.personne-ne-rachete", Map.of())
                    : m.texte("menus.annuaire.ligne-rachat", Map.of("prix", Prix.ecrire(Lots.prixRachat(rachat.prixRachat(), rachat.lot(), 1)),
                    "shops", MenuAnnuaire.shops(m, ligne.shopsRachat()))));
            if (ligne.achats() > 0) {
                description.add(m.texte("menus.annuaire.ligne-achats", Map.of("achats", Prix.ecrireEntier(ligne.achats()))));
            }
            description.add(Component.empty());
            description.add(m.texte("menus.iteminfo.clic", Map.of()));
        }
        ItemStack fiche = modele.clone();
        ItemMeta meta = fiche.getItemMeta();
        ItemStack modeleDuShop = ligne == null ? null : plugin.annuaire().modele(ligne);
        meta.itemName(modeleDuShop != null ? plugin.annuaire().nom(identite.cle(), modeleDuShop) : plugin.annuaire().nomSansCache(modele));
        meta.customName(null);
        meta.lore(description);
        fiche.setItemMeta(meta);
        poser(13, fiche, ligne == null ? null : clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuObjet(plugin, joueur, identite.cle(), MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(joueur);
        });
    }
}
