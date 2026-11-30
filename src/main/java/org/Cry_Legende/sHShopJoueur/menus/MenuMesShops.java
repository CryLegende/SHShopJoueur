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
 * « Mes shops » : les shops du joueur (état, prix, stock, niveau, endroit ; un clic y emmène), page par page, son
 * historique, les objets qui l'attendent, et ses réglages de messages (interrupteurs vert ACTIVÉ / rouge ÉTEINT qui
 * basculent sans fermer). Cases et objets dans menus/mes-shops.yml.
 */
public final class MenuMesShops extends Menu {

    public static final List<String> BOUTONS = List.of("precedent", "suivant", "retour", "historique", "direct", "alertes", "resume",
            "retours", "coffre");

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final ConfigMenu config;
    private int page;

    public MenuMesShops(SHShopJoueur plugin, Player joueur) {
        this(plugin, joueur, 0);
    }

    public MenuMesShops(SHShopJoueur plugin, Player joueur, int page) {
        super(plugin.configMesShops().lignes(), plugin.messages().texte("menus.mes-shops.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.config = plugin.configMesShops();
        this.page = Math.max(0, page);
        construire();
    }

    /** Cases des shops : les lignes au-dessus de la dernière, sans les cases des boutons. */
    private List<Integer> casesShops() {
        java.util.Set<Integer> boutons = new java.util.HashSet<>();
        for (String bouton : BOUTONS) {
            boutons.add(this.config.caseDe(bouton));
        }
        List<Integer> cases = new ArrayList<>();
        for (int i = 0; i < (this.config.lignes() - 1) * 9; i++) {
            if (!boutons.contains(i)) {
                cases.add(i);
            }
        }
        return cases;
    }

    private void construire() {
        vider();
        Messages m = this.plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(this.config.fond(), Component.text(" "), List.of());
        for (int i = (this.config.lignes() - 1) * 9; i < this.config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        List<Shop> shops = new ArrayList<>(this.plugin.registre().deProprietaire(this.joueur.getUniqueId()));
        shops.sort(Comparator.comparingLong(Shop::creeLe));
        List<Integer> cases = casesShops();
        int parPage = Math.max(1, cases.size());
        int pages = Math.max(1, (shops.size() + parPage - 1) / parPage);
        this.page = Math.min(this.page, pages - 1);
        if (shops.isEmpty() && !cases.isEmpty()) {
            poser(cases.get(Math.min(13, cases.size() - 1)), MenuAnnuaire.bouton(Material.GRAY_DYE, m.texte("menus.mes-shops.aucun", Map.of()),
                    m.lignes("menus.mes-shops.aucun-description", Map.of())), null);
        }
        for (int i = 0; i < cases.size() && this.page * parPage + i < shops.size(); i++) {
            Shop shop = shops.get(this.page * parPage + i);
            poser(cases.get(i), icone(shop, m), clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        if (this.page > 0) {
            poser(this.config.caseDe("precedent"), MenuAnnuaire.bouton(this.config.objet("precedent", "objet"),
                    m.texte("menus.annuaire.precedent-nom", Map.of()), List.of()), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(this.config.caseDe("suivant"), MenuAnnuaire.bouton(this.config.objet("suivant", "objet"),
                    m.texte("menus.annuaire.suivant-nom", Map.of()), List.of()), clic -> tourner(this.page + 1));
        }
        poser(this.config.caseDe("historique"), MenuAnnuaire.bouton(this.config.objet("historique", "objet"),
                m.texte("menus.mes-shops.historique-nom", Map.of()), m.lignes("menus.mes-shops.historique-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            MenuHistorique.ouvrir(this.plugin, this.joueur);
        });
        poser(this.config.caseDe("retours"), MenuAnnuaire.bouton(this.config.objet("retours", "objet"),
                m.texte("menus.mes-shops.retours-nom", Map.of()), m.lignes("menus.mes-shops.retours-description", Map.of())), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.plugin.restitution().rendre(this.joueur, true);
        });
        DepotReglages.Reglages r = this.plugin.notifications().reglages(this.joueur.getUniqueId());
        interrupteur("direct", r.direct(), () -> new DepotReglages.Reglages(!r.direct(), r.alertes(), r.resume()));
        interrupteur("alertes", r.alertes(), () -> new DepotReglages.Reglages(r.direct(), !r.alertes(), r.resume()));
        interrupteur("resume", r.resume(), () -> new DepotReglages.Reglages(r.direct(), r.alertes(), !r.resume()));
        poser(this.config.caseDe("coffre"), MenuAnnuaire.bouton(this.config.objet("coffre", "objet"), m.texte("menus.annuaire.coffre-nom", Map.of()),
                this.plugin.stand().description()), clic -> this.plugin.stand().demander(this.joueur));
        poser(this.config.caseDe("retour"), MenuAnnuaire.bouton(this.config.objet("retour", "objet"),
                m.texte("menus.mes-shops.annuaire-nom", Map.of()), List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuAnnuaire(this.plugin, this.joueur, MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(this.joueur);
        });
    }

    private void tourner(int page) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = page;
        construire();
    }

    private void interrupteur(String cle, boolean actif, java.util.function.Supplier<DepotReglages.Reglages> bascule) {
        Messages m = this.plugin.messages();
        String etat = actif ? "active" : "eteint";
        int caseMenu = this.config.caseDe(cle);
        poser(caseMenu, MenuAnnuaire.bouton(this.config.objet(cle, actif ? "objet-active" : "objet-eteint"),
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
            if (c != null && (c.rachat().etat() == EtatShop.PLEIN || c.rachat().etat() == EtatShop.SANS_ARGENT
                    || c.rachat().etat() == EtatShop.LIMITE)) {
                description.add(m.texte("menus.objet.shop-plein", Map.of()));
            }
        }
        description.add(m.texte("menus.mes-shops.shop-stock", Map.of("stock",
                Prix.ecrireEntier(this.plugin.stocks().stock(shop).compter(shop.identite())))));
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
