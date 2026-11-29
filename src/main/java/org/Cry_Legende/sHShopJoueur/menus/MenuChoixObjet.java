package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.Cry_Legende.sHShopJoueur.coffre.Creation;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * « Que voulez-vous vendre ou racheter ? » : le joueur clique un objet de son inventaire, ou prend l'objet de son
 * dernier shop, ou celui d'un autre shop, ou cherche un bloc par son nom.
 */
public final class MenuChoixObjet extends Menu {

    private final SHShopJoueur plugin;
    private final Creation creation;
    private final CleBloc bloc;
    private final int niveau;

    public MenuChoixObjet(SHShopJoueur plugin, Creation creation, Player joueur, CleBloc bloc, int niveau) {
        super(3, plugin.messages().texte("menus.choix.titre", Map.of()));
        this.plugin = plugin;
        this.creation = creation;
        this.bloc = bloc;
        this.niveau = niveau;
        Messages m = plugin.messages();
        ItemStack fond = bouton(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), List.of());
        for (int i = 0; i < 27; i++) {
            poser(i, fond, null);
        }
        poser(4, bouton(Material.PAPER, m.texte("menus.choix.aide-nom", Map.of()), m.lignes("menus.choix.aide-description", Map.of())), null);
        poser(11, bouton(Material.SPYGLASS, m.texte("menus.choix.copier-nom", Map.of()), m.lignes("menus.choix.copier-description", Map.of())),
                e -> this.creation.commencerCopie(joueur, this.bloc, this.niveau));
        Optional<ItemStack> dernier = creation.objetDuDernierShop(joueur.getUniqueId());
        if (dernier.isPresent()) {
            ItemStack icone = dernier.get().clone();
            ItemMeta meta = icone.getItemMeta();
            meta.itemName(m.texte("menus.choix.dernier-nom", Map.of()));
            meta.customName(null);
            meta.lore(m.lignes("menus.choix.dernier-description", Map.of("objet", this.plugin.nomObjet(dernier.get()))));
            icone.setItemMeta(meta);
            poser(13, icone, e -> this.creation.objetChoisi(joueur, this.bloc, this.niveau, dernier.get()));
        } else {
            poser(13, bouton(Material.GRAY_DYE, m.texte("menus.choix.dernier-aucun", Map.of()), List.of()), null);
        }
        poser(15, bouton(Material.OAK_SIGN, m.texte("menus.choix.chercher-nom", Map.of()), m.lignes("menus.choix.chercher-description", Map.of())),
                e -> chercher(joueur));
    }

    @Override
    protected void clicEnBas(InventoryClickEvent evenement) {
        ItemStack objet = evenement.getCurrentItem();
        if (objet == null || objet.isEmpty() || !(evenement.getWhoClicked() instanceof Player joueur)) {
            return;
        }
        if (CoffreBoutique.niveau(objet) > 0) {
            this.plugin.messages().envoyer(joueur, "erreur.pas-un-coffre-boutique");
            return;
        }
        this.creation.objetChoisi(joueur, this.bloc, this.niveau, objet.clone());
    }

    private void chercher(Player joueur) {
        Messages m = this.plugin.messages();
        List<Component> lignes = new ArrayList<>(m.lignes("dialogues.recherche.lignes", Map.of()));
        this.plugin.dialogueTexte().ouvrir(joueur, lignes, m.texte("dialogues.recherche.champ", Map.of()),
                m.texte("dialogues.recherche.bouton", Map.of()), m.texte("dialogues.recherche.annuler", Map.of()),
                (qui, texte) -> {
                    Material trouve = chercherMateriau(texte);
                    if (trouve == null) {
                        this.plugin.messages().envoyer(qui, "erreur.objet-introuvable", Map.of("saisie", texte));
                        this.creation.choisirObjet(qui, this.bloc, this.niveau);
                        return;
                    }
                    this.creation.objetChoisi(qui, this.bloc, this.niveau, ItemStack.of(trouve));
                });
    }

    /** Un objet du jeu par son nom (identifiant anglais, espaces acceptés) ; le premier qui contient le texte sinon. */
    static Material chercherMateriau(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String cle = texte.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        Material exact = Material.matchMaterial(cle);
        if (exact != null && exact.isItem() && !exact.isAir()) {
            return exact;
        }
        for (Material materiau : Material.values()) {
            if (!materiau.isLegacy() && materiau.isItem() && !materiau.isAir() && materiau.name().contains(cle)) {
                return materiau;
            }
        }
        return null;
    }

    private static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
