package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Marche;
import org.Cry_Legende.sHShopJoueur.demandes.ListeAlertes;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * « Objets demandés » : ce que les joueurs attendent (« Prévenez-moi ») et combien ils sont, des plus demandés aux moins
 * demandés, avec le prix du /shop pour comparer : un vendeur sait quoi produire. Un clic ouvre la page d'un objet que des
 * shops ont déjà. Mêmes boutons aux mêmes cases que la liste.
 */
public final class MenuDemandes extends Menu {

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final Consumer<Player> retour;
    private int page;

    /** « retour » : rouvrir le menu d'où l'on vient. */
    public MenuDemandes(SHShopJoueur plugin, Player joueur, int page, Consumer<Player> retour) {
        super(6, plugin.messages().texte("menus.demandes.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.retour = retour;
        this.page = Math.max(0, page);
        construire();
    }

    /** Le bouton qui ouvre cette page (« Mes alertes », « Shops de mon île »). */
    static ItemStack bouton(SHShopJoueur plugin, Material objet) {
        Messages m = plugin.messages();
        return objetSimple(objet, m.texte("menus.demandes.bouton-nom", Map.of()), m.lignes("menus.demandes.bouton-description", Map.of()));
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        List<ListeAlertes.Demande> demandes = this.plugin.alertesObjets().demandes();
        int pages = Math.max(1, (demandes.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (demandes.isEmpty()) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte("menus.demandes.vide", Map.of()), List.of()), null);
        }
        Map<String, Marche.Ligne> marche = new HashMap<>();
        if (!demandes.isEmpty()) {
            this.plugin.annuaire().lignes().forEach(ligne -> marche.put(ligne.identite(), ligne));
        }
        for (int i = 0; i < PAR_PAGE && this.page * PAR_PAGE + i < demandes.size(); i++) {
            ListeAlertes.Demande demande = demandes.get(this.page * PAR_PAGE + i);
            Marche.Ligne ligne = marche.get(demande.identite());
            poser(i, icone(demande, ligne, m), ligne == null ? null : clic -> {
                this.plugin.settings().sonNavigation().jouer(this.joueur);
                new MenuObjet(this.plugin, this.joueur, demande.identite(), MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(this.joueur);
            });
        }
        poser(config.caseDe("aide"), MenuAnnuaire.aide(this.plugin, "menus.demandes.aide", Map.of()), null);
        MenuAnnuaire.poserBarre(this, this.plugin, this.joueur, this.page, pages, this::tourner, () -> this.retour.accept(this.joueur));
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    private ItemStack icone(ListeAlertes.Demande demande, Marche.Ligne ligne, Messages m) {
        List<Component> description = new ArrayList<>();
        description.add(m.texte(m.accord("menus.demandes.attendu", demande.joueurs()), Map.of("n", Prix.ecrireEntier(demande.joueurs()))));
        if (ligne == null) {
            description.addAll(this.plugin.prixDuShop().lignes(m, this.joueur, demande.modele()));
        } else {
            description.addAll(MenuAnnuaire.lignesDuMarche(this.plugin, this.joueur, ligne, demande.modele()));
            description.add(Component.empty());
            description.add(m.texte("menus.annuaire.ligne-clic", Map.of()));
        }
        return vitrine(demande.modele(), this.plugin.nomColore(demande.modele()), description, 1);
    }
}
