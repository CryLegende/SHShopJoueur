package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.demandes.ListeAlertes;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * « Mes alertes » : les objets que le joueur attend (« Prévenez-moi »), du plus ancien au plus récent, et le temps qu'il
 * leur reste ; un clic en retire un. Les boutons du bas sont ceux de « Shops joueurs » ; celui de cette page mène aux objets
 * que tous les joueurs attendent.
 */
public final class MenuAlertes extends Menu {

    private final SHShopJoueur plugin;
    private final Player joueur;
    private int page;

    public MenuAlertes(SHShopJoueur plugin, Player joueur) {
        super(6, plugin.messages().texte("menus.alertes.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        construire();
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configAnnuaire();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        List<ListeAlertes.Alerte> alertes = this.plugin.alertesObjets().duJoueur(this.joueur);
        int pages = Math.max(1, (alertes.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (alertes.isEmpty()) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte("menus.alertes.vide", Map.of()), m.lignes("menus.alertes.vide-description", Map.of())),
                    null);
        }
        for (int i = 0; i < PAR_PAGE && this.page * PAR_PAGE + i < alertes.size(); i++) {
            ListeAlertes.Alerte alerte = alertes.get(this.page * PAR_PAGE + i);
            poser(i, icone(alerte, m), clic -> {
                this.plugin.alertesObjets().oublier(this.joueur.getUniqueId(), alerte.identite());
                this.plugin.settings().sonClic().jouer(this.joueur);
                construire();
            });
        }
        poser(config.caseDe("aide"), MenuAnnuaire.aide(this.plugin, "menus.alertes.aide", Map.of("max",
                String.valueOf(this.plugin.settings().alertes().maximum()))), null);
        MenuAnnuaire.poserBarre(this, this.plugin, this.joueur, this.page, pages, this::tourner,
                () -> new MenuAnnuaire(this.plugin, this.joueur, MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(this.joueur));
        poser(config.caseDe("alertes"), MenuDemandes.bouton(this.plugin, config.objet("alertes", "objet-demandes")), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuDemandes(this.plugin, this.joueur, 0, qui -> new MenuAlertes(this.plugin, qui).ouvrir(qui)).ouvrir(this.joueur);
        });
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    private ItemStack icone(ListeAlertes.Alerte alerte, Messages m) {
        long jours = this.plugin.alertesObjets().joursRestants(alerte);
        List<Component> description = new ArrayList<>();
        description.add(m.texte("menus.alertes.attente", Map.of()));
        description.add(m.texte(m.accord("menus.alertes.reste", jours), Map.of("jours", String.valueOf(jours))));
        description.add(Component.empty());
        description.add(m.texte("menus.alertes.clic", Map.of()));
        return vitrine(alerte.modele(), this.plugin.nomColore(alerte.modele()), description, 1);
    }
}
