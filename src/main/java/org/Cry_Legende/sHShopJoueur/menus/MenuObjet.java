package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.Cry_Legende.sHShopJoueur.annuaire.OrdreShops;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.etiquette.Composition;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * La page d'un objet : tous ses shops, page par page. Pour acheter, ceux qui le vendent en ce moment du moins cher au
 * plus cher, puis les autres (rupture, en pause) ; un bouton passe à « pour vendre », le meilleur rachat d'abord. Clic
 * gauche : aller devant le shop, son menu ouvert ; clic droit : tous les shops de son île. L'objet lui-même (sa
 * description, ses meilleurs prix) est au milieu de la ligne de vitre.
 */
public final class MenuObjet extends Menu {

    /** Case de l'objet, au milieu de la ligne de vitre. */
    static final int CASE_OBJET = 40;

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
        super(6, plugin.messages().texte("menus.objet.titre", Map.of()));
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
        poserCadreDeListe(config);
        Map<Long, Shop> parId = new HashMap<>();
        List<OrdreShops.Offre> offres = new ArrayList<>();
        for (Shop shop : this.plugin.registre().parIdentite(this.identite)) {
            if (shop.retire() || shop.enFermeture() || shop.type() != Shop.Type.JOUEUR) {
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
            // un côté qui ne peut pas échanger maintenant (rupture, plein, pause) passe après ceux qui le peuvent
            Composition.Contenu c = this.plugin.etiquettes().contenu(shop.id());
            boolean venteOuverte = vente >= 0 && (c == null || c.vente().etat() == EtatShop.OUVERT);
            boolean rachatOuvert = prixRachat >= 0 && (c == null || c.rachat().etat() == EtatShop.OUVERT);
            offres.add(new OrdreShops.Offre(shop.id(), venteOuverte ? Lots.prixAchat(vente, lot, 1) : -1,
                    rachatOuvert ? Lots.prixRachat(prixRachat, lot, 1) : -1));
        }
        List<Long> ordre = OrdreShops.trier(offres, this.rachat);
        int pages = Math.max(1, (ordre.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (ordre.isEmpty()) {
            poser(22, objetSimple(org.bukkit.Material.GRAY_DYE, m.texte("menus.objet.aucun", Map.of()), List.of()), null);
        }
        for (int i = 0; i < PAR_PAGE && this.page * PAR_PAGE + i < ordre.size(); i++) {
            Shop shop = parId.get(ordre.get(this.page * PAR_PAGE + i));
            poser(i, icone(shop, m), clic -> {
                if (clic.isRightClick()) {
                    ouvrirIle(shop);
                    return;
                }
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        poserObjet(m);
        Map<String, String> v = Map.of("page", String.valueOf(this.page + 1), "pages", String.valueOf(pages));
        if (this.page > 0) {
            poser(config.caseDe("precedent"), objetSimple(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(config.caseDe("suivant"), objetSimple(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page + 1));
        }
        String tri = this.rachat ? "rachat" : "achat";
        poser(config.caseDe("tri"), objetSimple(config.objet("tri", "objet-" + tri), m.texte("menus.objet.tri-" + tri + "-nom", Map.of()),
                m.lignes("menus.objet.tri-" + tri + "-description", Map.of())), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.rachat = !this.rachat;
            this.page = 0;
            construire();
        });
        poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuAnnuaire(this.plugin, this.joueur, this.retourMode, this.retourFiltre, this.retourPage).ouvrir(this.joueur);
        });
    }

    /** L'objet de la page, avec sa propre description et ses meilleurs prix. */
    private void poserObjet(Messages m) {
        Marche.Ligne ligne = this.plugin.annuaire().lignes().stream().filter(l -> l.identite().equals(this.identite)).findFirst().orElse(null);
        if (ligne == null) {
            return;
        }
        ItemStack modele = this.plugin.annuaire().modele(ligne);
        if (modele == null) {
            return;
        }
        poser(CASE_OBJET, vitrine(modele, this.plugin.annuaire().nom(this.identite, modele), MenuAnnuaire.lignesDuMarche(this.plugin, ligne), 1),
                null);
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    private void ouvrirIle(Shop shop) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        java.util.Optional<org.Cry_Legende.sHShopJoueur.ile.AccesIle.Ile> ile = monde == null ? java.util.Optional.empty()
                : this.plugin.acces().ileDe(new Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z()));
        if (ile.isEmpty()) {
            this.plugin.settings().sonRefus().jouer(this.joueur);
            return;
        }
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        new MenuIle(this.plugin, this.joueur, ile.get(), 0, qui -> new MenuObjet(this.plugin, qui, this.identite, this.retourMode,
                this.retourFiltre, this.retourPage).ouvrir(qui)).ouvrir(this.joueur);
    }

    private ItemStack icone(Shop shop, Messages m) {
        List<Component> description = new ArrayList<>(lignesDuShop(this.plugin, shop));
        description.add(Component.empty());
        description.add(m.texte(this.plugin.acces().superiorSkyblock() ? "menus.objet.shop-clic-gauche" : "menus.objet.shop-clic", Map.of()));
        if (this.plugin.acces().superiorSkyblock()) {
            description.add(m.texte("menus.objet.shop-clic-ile", Map.of()));
        }
        ItemStack icone = ServiceEchanges.modele(shop);
        icone.setAmount(Math.max(1, Math.min(shop.lot(), icone.getMaxStackSize())));
        org.bukkit.inventory.meta.ItemMeta meta = icone.getItemMeta();
        nommer(meta, m.texte("menus.objet.shop-nom", Map.of("proprietaire", this.plugin.noms().nom(shop.proprietaire()))));
        meta.lore(description);
        icone.setItemMeta(meta);
        montrerDescription(icone);
        return icone;
    }

    /** Ce que fait un shop (lot, prix, prix à l'unité) et s'il ne peut pas échanger maintenant. */
    static List<Component> lignesDuShop(SHShopJoueur plugin, Shop shop) {
        Messages m = plugin.messages();
        List<Component> lignes = new ArrayList<>();
        Composition.Contenu c = plugin.etiquettes().contenu(shop.id());
        int lot;
        long vente;
        long rachat;
        boolean pause;
        synchronized (shop) {
            lot = shop.lot();
            vente = shop.prixVente();
            rachat = shop.prixRachat();
            pause = shop.enPause();
        }
        if (vente >= 0) {
            lignes.add(m.texte("menus.objet.shop-vend", Map.of("lot", String.valueOf(lot), "prix", Prix.ecrire(vente))));
            if (lot > 1) {
                lignes.add(m.texte("menus.objet.shop-unitaire", Map.of("unitaire", Prix.ecrire(Lots.prixAchat(vente, lot, 1)))));
            }
            if (!pause && c != null && c.vente().etat() == EtatShop.RUPTURE) {
                lignes.add(m.texte("menus.objet.shop-rupture", Map.of()));
            }
        }
        if (rachat >= 0) {
            lignes.add(m.texte("menus.objet.shop-rachete", Map.of("lot", String.valueOf(lot), "prix", Prix.ecrire(rachat))));
            if (lot > 1) {
                lignes.add(m.texte("menus.objet.shop-unitaire", Map.of("unitaire", Prix.ecrire(Lots.prixRachat(rachat, lot, 1)))));
            }
            if (!pause && c != null && (c.rachat().etat() == EtatShop.PLEIN || c.rachat().etat() == EtatShop.SANS_ARGENT
                    || c.rachat().etat() == EtatShop.LIMITE)) {
                lignes.add(m.texte("menus.objet.shop-plein", Map.of()));
            }
        }
        if (pause) {
            lignes.add(m.texte("menus.objet.shop-pause", Map.of()));
        }
        return lignes;
    }
}
