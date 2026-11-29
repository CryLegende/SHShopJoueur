package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.donnees.DepotReglages;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.etiquette.Composition;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * « Mes shops » : les shops du joueur (état, prix, niveau, endroit ; un clic y emmène), son historique, les objets qui
 * l'attendent, et ses réglages de messages (interrupteurs vert ACTIVÉ / rouge ÉTEINT qui basculent sans fermer).
 */
public final class MenuMesShops extends Menu {

    private static final int PAR_PAGE = 36;

    private final SHShopJoueur plugin;
    private final Player joueur;

    public MenuMesShops(SHShopJoueur plugin, Player joueur) {
        super(6, plugin.messages().texte("menus.mes-shops.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        construire();
    }

    private void construire() {
        vider();
        Messages m = this.plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(this.plugin.configAnnuaire().fond(), Component.text(" "), List.of());
        for (int i = PAR_PAGE; i < 54; i++) {
            poser(i, fond, null);
        }
        List<Shop> shops = new ArrayList<>(this.plugin.registre().deProprietaire(this.joueur.getUniqueId()));
        shops.sort(Comparator.comparingLong(Shop::creeLe));
        if (shops.isEmpty()) {
            poser(13, MenuAnnuaire.bouton(Material.GRAY_DYE, m.texte("menus.mes-shops.aucun", Map.of()),
                    m.lignes("menus.mes-shops.aucun-description", Map.of())), null);
        }
        for (int i = 0; i < PAR_PAGE && i < shops.size(); i++) {
            Shop shop = shops.get(i);
            poser(i, icone(shop, m), clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        poser(45, MenuAnnuaire.bouton(Material.WRITABLE_BOOK, m.texte("menus.mes-shops.historique-nom", Map.of()),
                m.lignes("menus.mes-shops.historique-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            MenuHistorique.ouvrir(this.plugin, this.joueur);
        });
        poser(46, MenuAnnuaire.bouton(Material.CHEST_MINECART, m.texte("menus.mes-shops.retours-nom", Map.of()),
                m.lignes("menus.mes-shops.retours-description", Map.of())), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.plugin.restitution().rendre(this.joueur, true);
        });
        DepotReglages.Reglages r = this.plugin.notifications().reglages(this.joueur.getUniqueId());
        interrupteur(48, "direct", r.direct(), () -> new DepotReglages.Reglages(!r.direct(), r.alertes(), r.resume()));
        interrupteur(49, "alertes", r.alertes(), () -> new DepotReglages.Reglages(r.direct(), !r.alertes(), r.resume()));
        interrupteur(50, "resume", r.resume(), () -> new DepotReglages.Reglages(r.direct(), r.alertes(), !r.resume()));
        poser(52, MenuAnnuaire.bouton(Material.CHEST, m.texte("menus.annuaire.coffre-nom", Map.of()), this.plugin.stand().description()),
                clic -> this.plugin.stand().acheter(this.joueur));
        poser(53, MenuAnnuaire.bouton(Material.SPECTRAL_ARROW, m.texte("menus.mes-shops.annuaire-nom", Map.of()), List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuAnnuaire(this.plugin, this.joueur, MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(this.joueur);
        });
    }

    private void interrupteur(int caseMenu, String cle, boolean actif, java.util.function.Supplier<DepotReglages.Reglages> bascule) {
        Messages m = this.plugin.messages();
        String etat = actif ? "active" : "eteint";
        poser(caseMenu, MenuAnnuaire.bouton(actif ? Material.LIME_DYE : Material.RED_DYE,
                m.texte("menus.mes-shops." + cle + "-" + etat + "-nom", Map.of()),
                m.lignes("menus.mes-shops." + cle + "-" + etat + "-description", Map.of())), clic -> {
            this.plugin.notifications().changer(this.joueur.getUniqueId(), bascule.get());
            this.plugin.settings().sonClic().jouer(this.joueur);
            construire();
        });
    }

    private ItemStack icone(Shop shop, Messages m) {
        ItemStack icone = ServiceEchanges.modele(shop);
        icone.setAmount(Math.max(1, Math.min(shop.lot(), icone.getMaxStackSize())));
        List<Component> description = new ArrayList<>();
        description.add(m.texte("menus.mes-shops.shop-niveau", Map.of("romain", Niveaux.romain(shop.niveau()),
                "jauge", Niveaux.jauge(this.plugin.settings().niveau(shop.niveau()), this.plugin.settings().niveauMaximum()))));
        Composition.Contenu c = this.plugin.etiquettes().contenu(shop.id());
        if (shop.vend()) {
            description.add(m.texte("menus.objet.shop-vend", Map.of("lot", String.valueOf(shop.lot()), "prix", Prix.ecrire(shop.prixVente()))));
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
        if (shop.enPause()) {
            description.add(m.texte("menus.mes-shops.shop-pause", Map.of()));
        }
        description.add(m.texte("menus.mes-shops.shop-lieu", Map.of("x", String.valueOf(shop.bloc().x()), "y", String.valueOf(shop.bloc().y()),
                "z", String.valueOf(shop.bloc().z()))));
        description.add(Component.empty());
        description.add(m.texte("menus.mes-shops.shop-clic", Map.of()));
        ItemMeta meta = icone.getItemMeta();
        meta.lore(description);
        icone.setItemMeta(meta);
        return icone;
    }
}
