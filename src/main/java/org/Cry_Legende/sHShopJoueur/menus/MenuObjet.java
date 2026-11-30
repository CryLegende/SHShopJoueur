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
import java.util.List;
import java.util.Map;

/**
 * La page d'un objet : tous ses shops, page par page. Pour acheter, ceux qui vendent du moins cher au plus cher puis les
 * autres ; un bouton passe à « pour vendre », le meilleur rachat d'abord. Un clic emmène devant le shop, son menu ouvert.
 */
public final class MenuObjet extends Menu {

    private static final int PAR_PAGE = 45;

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final String identite;
    private final MenuAnnuaire.Mode retourMode;
    private final String retourFiltre;
    private final int retourPage;
    private int page;
    private boolean rachat;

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
        vider();
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(config.fond(), Component.text(" "), List.of());
        for (int i = PAR_PAGE; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        Map<Long, Shop> parId = new java.util.HashMap<>();
        List<org.Cry_Legende.sHShopJoueur.annuaire.OrdreShops.Offre> offres = new ArrayList<>();
        for (Shop shop : this.plugin.registre().parIdentite(this.identite)) {
            if (shop.retire() || shop.enFermeture()) {
                continue;
            }
            parId.put(shop.id(), shop);
            long vente;
            long prixRachat;
            int lot;
            synchronized (shop) {
                lot = shop.lot();
                vente = shop.prixVente();
                prixRachat = shop.prixRachat();
            }
            offres.add(new org.Cry_Legende.sHShopJoueur.annuaire.OrdreShops.Offre(shop.id(), vente >= 0 ? Lots.prixAchat(vente, lot, 1) : -1,
                    prixRachat >= 0 ? Lots.prixRachat(prixRachat, lot, 1) : -1));
        }
        List<Long> ordre = org.Cry_Legende.sHShopJoueur.annuaire.OrdreShops.trier(offres, this.rachat);
        int pages = Math.max(1, (ordre.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (ordre.isEmpty()) {
            poser(22, MenuAnnuaire.bouton(org.bukkit.Material.GRAY_DYE, m.texte("menus.objet.aucun", Map.of()), List.of()), null);
        }
        for (int i = 0; i < PAR_PAGE && this.page * PAR_PAGE + i < ordre.size(); i++) {
            Shop shop = parId.get(ordre.get(this.page * PAR_PAGE + i));
            poser(i, icone(shop, m), clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        if (this.page > 0) {
            poser(config.caseDe("precedent"), MenuAnnuaire.bouton(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    List.of()), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(config.caseDe("suivant"), MenuAnnuaire.bouton(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    List.of()), clic -> tourner(this.page + 1));
        }
        String tri = this.rachat ? "rachat" : "achat";
        poser(config.caseDe("tri"), MenuAnnuaire.bouton(config.objet("tri", "objet-" + tri), m.texte("menus.objet.tri-" + tri + "-nom", Map.of()),
                m.lignes("menus.objet.tri-" + tri + "-description", Map.of())), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.rachat = !this.rachat;
            this.page = 0;
            construire();
        });
        poser(config.caseDe("retour"), MenuAnnuaire.bouton(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuAnnuaire(this.plugin, this.joueur, this.retourMode, this.retourFiltre, this.retourPage).ouvrir(this.joueur);
        });
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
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
            if (c != null && (c.rachat().etat() == EtatShop.PLEIN || c.rachat().etat() == EtatShop.SANS_ARGENT
                    || c.rachat().etat() == EtatShop.LIMITE)) {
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
