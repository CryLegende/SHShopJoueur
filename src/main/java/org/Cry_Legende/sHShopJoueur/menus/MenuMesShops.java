package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.CompteurVisites;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * « Mes shops » : les shops du joueur (état, prix, stock, niveau, visites, endroit ; un clic y emmène), 4 lignes par
 * page, une ligne de vitre, puis les boutons : son historique, les objets qui l'attendent, ceux que les joueurs demandent,
 * les messages de ses shops (sous-menu d'interrupteurs) et le Coffre boutique. Cases et objets dans menus/mes-shops.yml.
 */
public final class MenuMesShops extends Menu {

    public static final List<String> BOUTONS = List.of("precedent", "suivant", "retour", "historique", "retours", "demandes", "messages",
            "coffre", "aide");

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final ConfigMenu config;
    private int page;

    public MenuMesShops(SHShopJoueur plugin, Player joueur) {
        this(plugin, joueur, 0);
    }

    public MenuMesShops(SHShopJoueur plugin, Player joueur, int page) {
        super(6, plugin.messages().texte("menus.mes-shops.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.config = plugin.configMesShops();
        this.page = Math.max(0, page);
        construire();
    }

    private void construire() {
        vider();
        Messages m = this.plugin.messages();
        poserCadreDeListe(this.config);
        List<Shop> shops = new ArrayList<>(this.plugin.shopsGeres(this.joueur));
        shops.sort(Comparator.comparingLong(Shop::creeLe));
        int pages = Math.max(1, (shops.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (shops.isEmpty()) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte("menus.mes-shops.aucun", Map.of()),
                    m.lignes("menus.mes-shops.aucun-description", Map.of())), null);
        }
        for (int i = 0; i < PAR_PAGE && this.page * PAR_PAGE + i < shops.size(); i++) {
            Shop shop = shops.get(this.page * PAR_PAGE + i);
            poser(i, icone(shop, m), clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        Map<String, String> v = Map.of("page", String.valueOf(this.page + 1), "pages", String.valueOf(pages));
        if (this.page > 0) {
            poser(this.config.caseDe("precedent"), objetSimple(this.config.objet("precedent", "objet"),
                    m.texte("menus.annuaire.precedent-nom", Map.of()), m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(this.config.caseDe("suivant"), objetSimple(this.config.objet("suivant", "objet"),
                    m.texte("menus.annuaire.suivant-nom", Map.of()), m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page + 1));
        }
        poser(this.config.caseDe("historique"), objetSimple(this.config.objet("historique", "objet"),
                m.texte("menus.mes-shops.historique-nom", Map.of()), m.lignes("menus.mes-shops.historique-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            MenuHistorique.ouvrir(this.plugin, this.joueur);
        });
        poser(this.config.caseDe("retours"), objetSimple(this.config.objet("retours", "objet"),
                m.texte("menus.mes-shops.retours-nom", Map.of()), m.lignes("menus.mes-shops.retours-description", Map.of())), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.plugin.restitution().rendre(this.joueur, true, true);
        });
        poser(this.config.caseDe("demandes"), MenuDemandes.bouton(this.plugin, this.config.objet("demandes", "objet")), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuDemandes(this.plugin, this.joueur, 0, qui -> new MenuMesShops(this.plugin, qui, this.page).ouvrir(qui)).ouvrir(this.joueur);
        });
        poser(this.config.caseDe("messages"), objetSimple(this.config.objet("messages", "objet"),
                m.texte("menus.mes-shops.messages-nom", Map.of()), m.lignes("menus.mes-shops.messages-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuMessages(this.plugin, this.joueur, this.page).ouvrir(this.joueur);
        });
        poser(this.config.caseDe("aide"), objetSimple(this.config.objet("aide", "objet"), m.texte("menus.mes-shops.aide-nom", Map.of()),
                m.lignes("menus.mes-shops.aide-description", Map.of())), null);
        poser(this.config.caseDe("coffre"), objetSimple(this.config.objet("coffre", "objet"), m.texte("menus.annuaire.coffre-nom", Map.of()),
                this.plugin.stand().description(this.joueur)), clic -> this.plugin.stand().demander(this.joueur));
        poser(this.config.caseDe("retour"), objetSimple(this.config.objet("retour", "objet"),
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

    /** « 12 visites cette semaine (45 en tout) » par « Shops joueurs », ou qu'il n'y en a pas encore. */
    static Component ligneVisites(SHShopJoueur plugin, Shop shop) {
        Messages m = plugin.messages();
        CompteurVisites.Compte c = plugin.visites().compte(shop);
        if (c.total() == 0) {
            return m.texte("menus.mes-shops.shop-visites-aucune", Map.of());
        }
        return m.texte(m.accord("menus.mes-shops.shop-visites", c.semaine()), Map.of("semaine", Prix.ecrireEntier(c.semaine()),
                "total", Prix.ecrireEntier(c.total())));
    }

    private ItemStack icone(Shop shop, Messages m) {
        List<Component> description = new ArrayList<>();
        description.add(m.texte("menus.mes-shops.shop-niveau", Map.of("romain", Niveaux.romain(shop.niveau()),
                "jauge", Niveaux.jauge(this.plugin.settings().niveau(shop.niveau()), this.plugin.settings().niveauMaximum()))));
        description.addAll(MenuObjet.lignesDuShop(this.plugin, shop));
        org.Cry_Legende.sHShopJoueur.stock.Stock reserve = this.plugin.stocks().stock(shop);
        description.add(reserve.illisible() ? m.texte("menus.mes-shops.shop-bloque", Map.of())
                : m.texte("menus.mes-shops.shop-stock", Map.of("stock", Prix.ecrireEntier(reserve.compter(shop.identite())))));
        description.add(ligneVisites(this.plugin, shop));
        description.add(m.texte("menus.mes-shops.shop-lieu", Map.of("x", String.valueOf(shop.bloc().x()), "y", String.valueOf(shop.bloc().y()),
                "z", String.valueOf(shop.bloc().z()))));
        description.add(Component.empty());
        description.add(m.texte("menus.mes-shops.shop-clic", Map.of()));
        ItemStack modele = ServiceEchanges.modele(shop);
        return vitrine(modele, this.plugin.annuaire().nom(shop.identite(), modele), description, 1);
    }
}
