package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.etiquette.Composition;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * La page d'un objet : tous ses shops, ceux qui vendent du moins cher au plus cher, puis ceux qui rachètent du mieux
 * payé au moins payé. Un clic emmène devant le shop, son menu ouvert.
 */
public final class MenuObjet extends Menu {

    private static final int PAR_PAGE = 45;

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final String identite;
    private final MenuAnnuaire.Mode retourMode;
    private final String retourFiltre;
    private final int retourPage;

    public MenuObjet(SHShopJoueur plugin, Player joueur, String identite, MenuAnnuaire.Mode retourMode, String retourFiltre,
                     int retourPage) {
        super(plugin.configAnnuaire().lignes(), plugin.messages().texte("menus.objet.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.identite = identite;
        this.retourMode = retourMode;
        this.retourFiltre = retourFiltre;
        this.retourPage = retourPage;
        construire();
    }

    private void construire() {
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(config.fond(), Component.text(" "), List.of());
        for (int i = PAR_PAGE; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        List<Shop> vendeurs = new ArrayList<>();
        List<Shop> acheteurs = new ArrayList<>();
        for (Shop shop : this.plugin.registre().parIdentite(this.identite)) {
            if (shop.retire() || shop.enFermeture()) {
                continue;
            }
            if (shop.vend()) {
                vendeurs.add(shop);
            }
            if (shop.rachete() && !shop.vend()) {
                acheteurs.add(shop);
            }
        }
        vendeurs.sort(Comparator.comparingLong(s -> Lots.prixAchat(s.prixVente(), s.lot(), 1)));
        acheteurs.sort(Comparator.comparingLong((Shop s) -> Lots.prixRachat(s.prixRachat(), s.lot(), 1)).reversed());
        List<Shop> tous = new ArrayList<>(vendeurs);
        tous.addAll(acheteurs);
        for (int i = 0; i < PAR_PAGE && i < tous.size(); i++) {
            Shop shop = tous.get(i);
            poser(i, icone(shop, m), clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        poser(config.caseDe("retour"), MenuAnnuaire.bouton(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuAnnuaire(this.plugin, this.joueur, this.retourMode, this.retourFiltre, this.retourPage).ouvrir(this.joueur);
        });
    }

    private ItemStack icone(Shop shop, Messages m) {
        ItemStack icone = ServiceEchanges.modele(shop);
        icone.setAmount(Math.max(1, Math.min(shop.lot(), icone.getMaxStackSize())));
        List<Component> description = new ArrayList<>();
        Composition.Contenu c = this.plugin.etiquettes().contenu(shop.id());
        if (shop.vend()) {
            description.add(m.texte("menus.objet.shop-vend", Map.of("lot", String.valueOf(shop.lot()), "prix", Prix.ecrire(shop.prixVente()))));
            if (shop.lot() > 1) {
                description.add(m.texte("menus.objet.shop-unitaire", Map.of("unitaire", Prix.ecrire(Lots.prixAchat(shop.prixVente(), shop.lot(), 1)))));
            }
            if (c != null && c.vente().etat() == EtatShop.RUPTURE) {
                description.add(m.texte("menus.objet.shop-rupture", Map.of()));
            }
        }
        if (shop.rachete()) {
            description.add(m.texte("menus.objet.shop-rachete", Map.of("lot", String.valueOf(shop.lot()), "prix", Prix.ecrire(shop.prixRachat()))));
            if (c != null && (c.rachat().etat() == EtatShop.PLEIN || c.rachat().etat() == EtatShop.SANS_ARGENT)) {
                description.add(m.texte("menus.objet.shop-plein", Map.of()));
            }
        }
        description.add(Component.empty());
        description.add(m.texte("menus.objet.shop-clic", Map.of()));
        ItemMeta meta = icone.getItemMeta();
        meta.itemName(m.texte("menus.objet.shop-nom", Map.of("proprietaire", this.plugin.noms().nom(shop.proprietaire()))));
        meta.customName(null);
        meta.lore(description);
        icone.setItemMeta(meta);
        return icone;
    }
}
