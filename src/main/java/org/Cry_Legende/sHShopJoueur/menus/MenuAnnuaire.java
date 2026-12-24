package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Categories;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.objets.IndexObjets;
import org.Cry_Legende.sHShopJoueur.objets.Recherche;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * « Shops joueurs » : une ligne par objet que des shops vendent ou rachètent en ce moment, des plus échangés (joueurs
 * différents sur 30 jours) aux moins échangés, avec le meilleur prix de chaque côté. Un clic ouvre la page de l'objet
 * (tous ses shops, le meilleur d'abord). « Par catégorie » range les objets par type ; « Chercher » trouve un objet
 * par son nom, y compris ceux qu'aucun shop n'échange pour l'instant, et ceux du jeu qu'aucun shop n'a (un clic : être
 * prévenu dès qu'un shop en vend). 4 lignes d'objets, une ligne de vitre, puis les boutons.
 */
public final class MenuAnnuaire extends Menu {

    public enum Mode { POPULAIRE, CATEGORIE, RECHERCHE }

    public static final List<String> BOUTONS = List.of("precedent", "suivant", "categories", "chercher", "coffre", "retour",
            "mes-shops", "tri", "alertes", "aide");

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final Mode mode;
    private final String filtre;
    /** Recherche : ce qu'elle trouve dans le jeu et qu'aucun shop n'a, montré en premier (cherché une fois). */
    private List<ItemStack> sansVendeur;
    private int page;

    public MenuAnnuaire(SHShopJoueur plugin, Player joueur, Mode mode, String filtre, int page) {
        super(6, titre(plugin, mode, filtre));
        this.plugin = plugin;
        this.joueur = joueur;
        this.mode = mode;
        this.filtre = filtre;
        this.page = Math.max(0, page);
        construire();
    }

    private static Component titre(SHShopJoueur plugin, Mode mode, String filtre) {
        Messages m = plugin.messages();
        return switch (mode) {
            case CATEGORIE -> m.texte("menus.annuaire.titre-categorie", Map.of("categorie", nomCategorie(plugin, filtre)));
            case RECHERCHE -> m.texte("menus.annuaire.titre-recherche", Map.of("texte", filtre == null ? "" : filtre));
            default -> m.texte("menus.annuaire.titre", Map.of());
        };
    }

    private static String nomCategorie(SHShopJoueur plugin, String id) {
        for (Categories.Categorie c : plugin.categories().ordre()) {
            if (c.id().equals(id)) {
                return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(Messages.depuisTexte(c.nom()));
            }
        }
        return id == null ? "" : id;
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        List<Marche.Ligne> lignes = filtrer(this.plugin.annuaire().lignes());
        if (this.sansVendeur == null) {
            this.sansVendeur = this.mode == Mode.RECHERCHE ? sansVendeur(lignes) : List.of();
        }
        int absents = this.sansVendeur.size();
        int total = absents + lignes.size();
        int pages = Math.max(1, (total + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        int debut = this.page * PAR_PAGE;
        if (total == 0) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte(this.mode == Mode.RECHERCHE ? "menus.annuaire.rien-trouve" : "menus.annuaire.vide",
                    Map.of()), List.of()), null);
        }
        for (int i = 0; i < PAR_PAGE && debut + i < total; i++) {
            if (debut + i < absents) {
                ItemStack objet = this.sansVendeur.get(debut + i);
                poser(total == 1 ? 22 : i, iconeSansVendeur(objet), clic -> {
                    this.plugin.alertesObjets().basculer(this.joueur, objet);
                    construire();
                });
                continue;
            }
            Marche.Ligne ligne = lignes.get(debut + i - absents);
            ItemStack modele = this.plugin.annuaire().modele(ligne);
            if (modele == null) {
                continue;
            }
            poser(i, icone(ligne, modele), clic -> {
                this.plugin.settings().sonNavigation().jouer(this.joueur);
                new MenuObjet(this.plugin, this.joueur, ligne.identite(), this.mode, this.filtre, this.page).ouvrir(this.joueur);
            });
        }
        poser(config.caseDe("aide"), aide(this.plugin, "menus.annuaire.aide", Map.of()), null);
        poserBarre(this, this.plugin, this.joueur, this.page, pages, this::tourner, switch (this.mode) {
            case CATEGORIE -> () -> new MenuCategories(this.plugin, this.joueur).ouvrir(this.joueur);
            case RECHERCHE -> () -> new MenuAnnuaire(this.plugin, this.joueur, Mode.POPULAIRE, null, 0).ouvrir(this.joueur);
            default -> null;
        });
    }

    /**
     * La ligne des boutons de toutes les pages de « Shops joueurs » (liste, catégorie, recherche, objet, île), aux mêmes
     * cases partout : catégories, chercher, pages, retour, mes shops, Coffre boutique. retour : rouvrir la page d'avant ;
     * null sur la liste elle-même, où Retour lance la commande « commande-liste » (le /shop), s'il y en a une.
     */
    static void poserBarre(Menu menu, SHShopJoueur plugin, Player joueur, int page, int pages, java.util.function.IntConsumer tourner,
                           Runnable retour) {
        ConfigMenu config = plugin.configAnnuaire();
        Messages m = plugin.messages();
        Map<String, String> v = Map.of("page", String.valueOf(page + 1), "pages", String.valueOf(pages));
        if (page > 0) {
            menu.poser(config.caseDe("precedent"), objetSimple(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner.accept(page - 1));
        }
        if (page < pages - 1) {
            menu.poser(config.caseDe("suivant"), objetSimple(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner.accept(page + 1));
        }
        menu.poser(config.caseDe("categories"), objetSimple(config.objet("categories", "objet"), m.texte("menus.annuaire.categories-nom", Map.of()),
                m.lignes("menus.annuaire.categories-description", Map.of())), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuCategories(plugin, joueur).ouvrir(joueur);
        });
        menu.poser(config.caseDe("chercher"), objetSimple(config.objet("chercher", "objet"), m.texte("menus.annuaire.chercher-nom", Map.of()),
                m.lignes("menus.annuaire.chercher-description", Map.of())), clic -> chercher(plugin, joueur));
        menu.poser(config.caseDe("coffre"), objetSimple(config.objet("coffre", "objet"), m.texte("menus.annuaire.coffre-nom", Map.of()),
                plugin.stand().description(joueur)), clic -> plugin.stand().demander(joueur));
        menu.poser(config.caseDe("mes-shops"), objetSimple(config.objet("mes-shops", "objet"), m.texte("menus.annuaire.mes-shops-nom", Map.of()),
                m.lignes("menus.annuaire.mes-shops-description", Map.of())), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuMesShops(plugin, joueur).ouvrir(joueur);
        });
        menu.poser(config.caseDe("alertes"), objetSimple(config.objet("alertes", "objet"), m.texte("menus.alertes.bouton-nom", Map.of()),
                m.lignes("menus.alertes.bouton-description", Map.of())), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuAlertes(plugin, joueur).ouvrir(joueur);
        });
        String commande = config.option("retour", "commande-liste").replaceFirst("^/", "");
        if (retour == null && commande.isEmpty()) {
            return;
        }
        menu.poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                retour == null ? m.lignes("menus.annuaire.retour-liste-description", Map.of()) : List.of()), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            if (retour != null) {
                retour.run();
            } else {
                joueur.performCommand(commande);
            }
        });
    }

    /** La fiche du milieu de la ligne de vitre : « cle-nom » et « cle-description » de messages.yml. */
    static ItemStack aide(SHShopJoueur plugin, String cle, Map<String, String> v) {
        Messages m = plugin.messages();
        return objetSimple(plugin.configAnnuaire().objet("aide", "objet"), m.texte(cle + "-nom", v), m.lignes(cle + "-description", v));
    }

    /**
     * La liste et les catégories ne montrent que les objets qu'un shop vend ou rachète en ce moment ; la recherche montre
     * aussi les autres (shops en rupture, pleins ou en pause).
     */
    private List<Marche.Ligne> filtrer(List<Marche.Ligne> toutes) {
        if (this.mode == Mode.RECHERCHE) {
            // les plus proches de ce qui est tapé d'abord ; à égalité, l'ordre du marché
            return this.plugin.rechercheFloue().classer(this.filtre == null ? "" : this.filtre, toutes,
                    this.plugin.annuaire()::documentRecherche, 0).trouves();
        }
        List<Marche.Ligne> lignes = new ArrayList<>();
        for (Marche.Ligne l : toutes) {
            boolean garde = switch (this.mode) {
                case CATEGORIE -> l.ouverte() && this.filtre != null && this.filtre.equals(this.plugin.categories().de(l.identite()));
                default -> l.ouverte();
            };
            if (garde) {
                lignes.add(l);
            }
        }
        return lignes;
    }

    /**
     * Ce que la recherche trouve dans le jeu et qu'aucun shop n'a : l'objet dont le texte est le nom, ou, si aucun shop n'a
     * rien qui ressemble, les objets du jeu les plus proches. Le joueur peut demander à être prévenu.
     */
    private List<ItemStack> sansVendeur(List<Marche.Ligne> lignes) {
        String texte = this.filtre == null ? "" : this.filtre;
        List<ItemStack> objets = IndexObjets.reconnaissance(this.plugin, this.plugin.configQuiVend()).reconnaitre(texte, lignes.isEmpty()).objets();
        if (!objets.isEmpty()) {
            // le même objet sous une autre forme est déjà dans la liste : rien à ajouter
            for (ItemStack objet : objets) {
                String identite = this.plugin.lecteur().identite(objet).cle();
                if (lignes.stream().anyMatch(l -> l.identite().equals(identite))) {
                    return List.of();
                }
            }
            return List.of(objets.getFirst());
        }
        if (!lignes.isEmpty()) {
            return List.of();
        }
        Recherche.Resultat<ItemStack> trouves = IndexObjets.construire(this.plugin).chercher(texte, PAR_PAGE);
        return trouves.exact() != null ? List.of(trouves.exact()) : trouves.candidats();
    }

    private ItemStack iconeSansVendeur(ItemStack objet) {
        Messages m = this.plugin.messages();
        List<Component> description = new ArrayList<>();
        description.add(m.texte("menus.annuaire.ligne-aucun", Map.of()));
        description.addAll(this.plugin.prixDuShop().lignes(m, this.joueur, objet));
        description.addAll(m.lignes(this.plugin.alertesObjets().attend(this.joueur, this.plugin.lecteur().identite(objet).cle())
                ? "menus.objet.prevenir-active-description" : "menus.objet.prevenir-description", Map.of()));
        return vitrine(objet, this.plugin.nomColore(objet), description, 1);
    }

    private ItemStack icone(Marche.Ligne ligne, ItemStack modele) {
        Messages m = this.plugin.messages();
        List<Component> description = new ArrayList<>(lignesDuMarche(this.plugin, this.joueur, ligne, modele));
        description.add(Component.empty());
        description.add(m.texte("menus.annuaire.ligne-clic", Map.of()));
        return vitrine(modele, this.plugin.annuaire().nom(ligne.identite(), modele), description, 1);
    }

    /** Meilleurs prix, prix du /shop pour comparer, nombre de shops et activité d'un objet (liste, page de l'objet). */
    static List<Component> lignesDuMarche(SHShopJoueur plugin, Player joueur, Marche.Ligne ligne, ItemStack modele) {
        Messages m = plugin.messages();
        List<Component> lignes = new ArrayList<>();
        // la liste a jusqu'à une seconde : un shop qui ne vend plus depuis n'a plus de prix à montrer
        Shop vente = ligne.meilleureVente() == null ? null : plugin.registre().parId(ligne.meilleureVente()).filter(Shop::vend).orElse(null);
        Shop rachat = ligne.meilleurRachat() == null ? null : plugin.registre().parId(ligne.meilleurRachat()).filter(Shop::rachete).orElse(null);
        if (vente != null) {
            lignes.add(m.texte("menus.annuaire.ligne-vente", Map.of("prix", Prix.ecrire(Lots.prixAchat(vente.prixVente(), vente.lot(), 1)),
                    "shops", shops(m, ligne.shopsVente()))));
        }
        if (rachat != null) {
            lignes.add(m.texte("menus.annuaire.ligne-rachat", Map.of("prix", Prix.ecrire(Lots.prixRachat(rachat.prixRachat(), rachat.lot(), 1)),
                    "shops", shops(m, ligne.shopsRachat()))));
        }
        if (vente == null && rachat == null) {
            lignes.add(m.texte("menus.annuaire.ligne-aucun", Map.of()));
        }
        lignes.addAll(plugin.prixDuShop().lignes(m, joueur, modele));
        if (ligne.joueurs() > 0) {
            lignes.add(m.texte(m.accord("menus.annuaire.ligne-joueurs", ligne.joueurs()), Map.of("joueurs", Prix.ecrireEntier(ligne.joueurs()))));
        }
        return lignes;
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    private static void chercher(SHShopJoueur plugin, Player joueur) {
        Messages m = plugin.messages();
        plugin.dialogueTexte().ouvrir(joueur, m.lignes("dialogues.recherche-annuaire.lignes", Map.of()),
                m.texte("dialogues.recherche.champ", Map.of()), m.texte("dialogues.recherche.bouton", Map.of()),
                m.texte("dialogues.recherche.annuler", Map.of()), (qui, texte) -> plugin.surLeFilDuServeur(() -> {
                    if (!texte.isBlank()) {
                        new MenuAnnuaire(plugin, qui, Mode.RECHERCHE, texte, 0).ouvrir(qui);
                    }
                }));
    }

    /** « 1 shop », « 3 shops ». */
    static String shops(Messages m, long n) {
        return m.brut(m.accord("menus.annuaire.shops", n), Map.of("n", String.valueOf(n)));
    }

    static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        return objetSimple(materiau, nom, description);
    }
}
