package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Categories;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * « Shops joueurs » : une ligne par objet, du plus acheté au moins acheté sur 7 jours, avec le meilleur prix de chaque
 * côté. « Par catégorie » range les objets par type, « Achat et vente rapides » emmène d'un clic devant le meilleur shop
 * (clic gauche pour acheter, clic droit pour vendre) avec son menu ouvert, « Chercher » trouve un objet par son nom.
 */
public final class MenuAnnuaire extends Menu {

    public enum Mode { POPULAIRE, CATEGORIE, RAPIDE, RECHERCHE }

    public static final List<String> BOUTONS = List.of("precedent", "suivant", "categories", "chercher", "coffre", "rapide", "retour",
            "mes-shops", "tri");
    private static final int PAR_PAGE = 45;

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final Mode mode;
    private final String filtre;
    private final int page;

    public MenuAnnuaire(SHShopJoueur plugin, Player joueur, Mode mode, String filtre, int page) {
        super(plugin.configAnnuaire().lignes(), titre(plugin, mode, filtre));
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
            case RAPIDE -> m.texte("menus.annuaire.titre-rapide", Map.of());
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
        ItemStack fond = bouton(config.fond(), Component.text(" "), List.of());
        for (int i = PAR_PAGE; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        List<Marche.Ligne> lignes = filtrer(this.plugin.annuaire().lignes());
        int debut = this.page * PAR_PAGE;
        if (lignes.isEmpty()) {
            poser(22, bouton(Material.GRAY_DYE, m.texte("menus.annuaire.vide", Map.of()), List.of()), null);
        }
        for (int i = 0; i < PAR_PAGE && debut + i < lignes.size(); i++) {
            Marche.Ligne ligne = lignes.get(debut + i);
            ItemStack modele = this.plugin.annuaire().modele(ligne);
            if (modele == null) {
                continue;
            }
            poser(i, icone(ligne, modele), clic -> cliquer(ligne, clic.getClick()));
        }
        if (this.page > 0) {
            poser(config.caseDe("precedent"), bouton(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    List.of()), clic -> aller(this.mode, this.filtre, this.page - 1));
        }
        if (debut + PAR_PAGE < lignes.size()) {
            poser(config.caseDe("suivant"), bouton(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    List.of()), clic -> aller(this.mode, this.filtre, this.page + 1));
        }
        poser(config.caseDe("categories"), bouton(config.objet("categories", "objet"), m.texte("menus.annuaire.categories-nom", Map.of()),
                m.lignes("menus.annuaire.categories-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuCategories(this.plugin, this.joueur).ouvrir(this.joueur);
        });
        poser(config.caseDe("rapide"), bouton(config.objet("rapide", "objet"), m.texte("menus.annuaire.rapide-nom", Map.of()),
                m.lignes("menus.annuaire.rapide-description", Map.of())), clic -> aller(Mode.RAPIDE, null, 0));
        poser(config.caseDe("chercher"), bouton(config.objet("chercher", "objet"), m.texte("menus.annuaire.chercher-nom", Map.of()),
                m.lignes("menus.annuaire.chercher-description", Map.of())), clic -> chercher());
        poser(config.caseDe("coffre"), bouton(config.objet("coffre", "objet"), m.texte("menus.annuaire.coffre-nom", Map.of()),
                this.plugin.stand().description()), clic -> this.plugin.stand().demander(this.joueur));
        poser(config.caseDe("mes-shops"), bouton(config.objet("mes-shops", "objet"), m.texte("menus.annuaire.mes-shops-nom", Map.of()),
                m.lignes("menus.annuaire.mes-shops-description", Map.of())), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuMesShops(this.plugin, this.joueur).ouvrir(this.joueur);
        });
        if (this.mode == Mode.CATEGORIE) {
            poser(config.caseDe("retour"), bouton(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                    List.of()), clic -> {
                this.plugin.settings().sonNavigation().jouer(this.joueur);
                new MenuCategories(this.plugin, this.joueur).ouvrir(this.joueur);
            });
        } else if (this.mode != Mode.POPULAIRE) {
            poser(config.caseDe("retour"), bouton(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                    List.of()), clic -> aller(Mode.POPULAIRE, null, 0));
        }
    }

    private List<Marche.Ligne> filtrer(List<Marche.Ligne> toutes) {
        List<Marche.Ligne> lignes = new ArrayList<>();
        String recherche = this.filtre == null ? "" : sansAccents(this.filtre);
        for (Marche.Ligne l : toutes) {
            boolean garde = switch (this.mode) {
                case CATEGORIE -> this.filtre != null && this.filtre.equals(this.plugin.categories().de(l.identite()));
                case RAPIDE -> l.meilleureVente() != null || l.meilleurRachat() != null;
                case RECHERCHE -> sansAccents(this.plugin.annuaire().nomSimple(l.identite(), () -> this.plugin.annuaire().modele(l)))
                        .contains(recherche);
                default -> true;
            };
            if (garde) {
                lignes.add(l);
            }
        }
        return lignes;
    }

    private ItemStack icone(Marche.Ligne ligne, ItemStack modele) {
        Messages m = this.plugin.messages();
        List<Component> description = new ArrayList<>();
        Shop vente = ligne.meilleureVente() == null ? null : this.plugin.registre().parId(ligne.meilleureVente()).orElse(null);
        Shop rachat = ligne.meilleurRachat() == null ? null : this.plugin.registre().parId(ligne.meilleurRachat()).orElse(null);
        if (vente != null) {
            description.add(m.texte("menus.annuaire.ligne-vente", Map.of("prix", Prix.ecrire(Lots.prixAchat(vente.prixVente(), vente.lot(), 1)),
                    "shops", shops(m, ligne.shopsVente()))));
        }
        if (rachat != null) {
            description.add(m.texte("menus.annuaire.ligne-rachat", Map.of("prix", Prix.ecrire(Lots.prixRachat(rachat.prixRachat(), rachat.lot(), 1)),
                    "shops", shops(m, ligne.shopsRachat()))));
        }
        if (vente == null && rachat == null) {
            description.add(m.texte("menus.annuaire.ligne-aucun", Map.of()));
        }
        if (ligne.achats() > 0) {
            description.add(m.texte("menus.annuaire.ligne-achats", Map.of("achats", Prix.ecrireEntier(ligne.achats()))));
        }
        description.add(Component.empty());
        if (this.mode == Mode.RAPIDE) {
            if (vente != null) {
                description.add(m.texte("menus.annuaire.ligne-rapide-achat", Map.of()));
            }
            if (rachat != null) {
                description.add(m.texte("menus.annuaire.ligne-rapide-vente", Map.of()));
            }
        } else {
            description.add(m.texte("menus.annuaire.ligne-clic", Map.of()));
        }
        ItemStack icone = modele.clone();
        icone.setAmount(1);
        ItemMeta meta = icone.getItemMeta();
        meta.itemName(this.plugin.annuaire().nom(ligne.identite(), modele));
        meta.customName(null);
        meta.lore(description);
        icone.setItemMeta(meta);
        return icone;
    }

    private void cliquer(Marche.Ligne ligne, ClickType clic) {
        if (this.mode == Mode.RAPIDE) {
            java.util.Optional<Shop> cible = this.plugin.annuaire().meilleurPour(this.joueur, ligne.identite(), clic.isRightClick());
            if (cible.isEmpty()) {
                this.plugin.messages().envoyer(this.joueur, "erreur.aucun-shop-ouvert");
                this.plugin.settings().sonRefus().jouer(this.joueur);
                return;
            }
            this.joueur.closeInventory();
            this.plugin.teleportation().envoyer(this.joueur, cible.get());
            return;
        }
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        new MenuObjet(this.plugin, this.joueur, ligne.identite(), this.mode, this.filtre, this.page).ouvrir(this.joueur);
    }

    private void aller(Mode nouveau, String nouveauFiltre, int nouvellePage) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        new MenuAnnuaire(this.plugin, this.joueur, nouveau, nouveauFiltre, nouvellePage).ouvrir(this.joueur);
    }

    private void chercher() {
        Messages m = this.plugin.messages();
        this.plugin.dialogueTexte().ouvrir(this.joueur, m.lignes("dialogues.recherche-annuaire.lignes", Map.of()),
                m.texte("dialogues.recherche.champ", Map.of()), m.texte("dialogues.recherche.bouton", Map.of()),
                m.texte("dialogues.recherche.annuler", Map.of()), (qui, texte) -> this.plugin.surLeFilDuServeur(() -> {
                    if (!texte.isBlank()) {
                        new MenuAnnuaire(this.plugin, qui, Mode.RECHERCHE, texte, 0).ouvrir(qui);
                    }
                }));
    }

    static String sansAccents(String texte) {
        return java.text.Normalizer.normalize(texte.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** « 1 shop », « 3 shops ». */
    static String shops(Messages m, long n) {
        return m.brut(m.accord("menus.annuaire.shops", n), Map.of("n", String.valueOf(n)));
    }

    static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
