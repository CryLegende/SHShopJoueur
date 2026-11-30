package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * « Shops de l'île de X » (/shopjoueur X, ou clic droit sur un shop de la page d'un objet) : tous les shops posés sur
 * cette île, rangés par nom d'objet ; un clic emmène devant le shop, son menu ouvert. Même disposition que la liste.
 */
public final class MenuIle extends Menu {

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final AccesIle.Ile ile;
    private final Consumer<Player> retour;
    private int page;

    /** « retour » : rouvrir le menu d'où l'on vient. */
    public MenuIle(SHShopJoueur plugin, Player joueur, AccesIle.Ile ile, int page, Consumer<Player> retour) {
        super(6, plugin.messages().texte("menus.ile.titre", Map.of("chef", ile.chef())));
        this.plugin = plugin;
        this.joueur = joueur;
        this.ile = ile;
        this.retour = retour;
        this.page = Math.max(0, page);
        construire();
    }

    /** Les shops joueurs posés sur cette île, rangés par nom d'objet. */
    private List<Shop> shops() {
        Map<String, World> mondes = new HashMap<>();
        Map<Long, String> noms = new HashMap<>();
        List<Shop> shops = new ArrayList<>();
        for (Shop shop : this.plugin.registre().tous()) {
            if (shop.retire() || shop.enFermeture() || shop.type() != Shop.Type.JOUEUR) {
                continue;
            }
            World monde = mondes.computeIfAbsent(shop.bloc().monde(), n -> this.plugin.getServer().getWorld(n));
            if (monde != null && this.ile.contient().test(new Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z()))) {
                shops.add(shop);
                noms.put(shop.id(), this.plugin.annuaire().nomSimple(shop.identite()));
            }
        }
        Collator collateur = Collator.getInstance(Locale.FRENCH);
        collateur.setStrength(Collator.PRIMARY);
        shops.sort(Comparator.comparing((Shop s) -> noms.get(s.id()), collateur).thenComparingLong(Shop::id));
        return shops;
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        List<Shop> shops = shops();
        int pages = Math.max(1, (shops.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (shops.isEmpty()) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte("menus.ile.aucun", Map.of("chef", this.ile.chef())), List.of()), null);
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
            poser(config.caseDe("precedent"), objetSimple(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(config.caseDe("suivant"), objetSimple(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page + 1));
        }
        poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            this.retour.accept(this.joueur);
        });
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    private ItemStack icone(Shop shop, Messages m) {
        List<Component> description = new ArrayList<>(MenuObjet.lignesDuShop(this.plugin, shop));
        description.add(m.texte("menus.ile.shop-de", Map.of("proprietaire", this.plugin.noms().nom(shop.proprietaire()))));
        description.add(Component.empty());
        description.add(m.texte("menus.objet.shop-clic", Map.of()));
        ItemStack modele = ServiceEchanges.modele(shop);
        return vitrine(modele, this.plugin.annuaire().nom(shop.identite(), modele), description, shop.lot());
    }
}
