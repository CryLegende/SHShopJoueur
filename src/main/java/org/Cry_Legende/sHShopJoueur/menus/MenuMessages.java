package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotReglages;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * « Messages de vos shops » (depuis « Mes shops ») : un interrupteur par message, vert ACTIVÉ ou rouge ÉTEINT, qui bascule
 * sans fermer le menu. Ventes en direct, alertes de stock, résumé à la connexion, visites par « Shops joueurs ».
 * Cases et objets dans menus/mes-shops.yml, section messages.
 */
public final class MenuMessages extends Menu {

    public static final List<String> BOUTONS = List.of("direct", "alertes", "resume", "visites", "retour");

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final int pageMesShops;

    public MenuMessages(SHShopJoueur plugin, Player joueur, int pageMesShops) {
        super(plugin.configMessages().lignes(), plugin.messages().texte("menus.mes-shops.titre-messages", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.pageMesShops = pageMesShops;
        construire();
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configMessages();
        Messages m = this.plugin.messages();
        var fond = objetSimple(config.fond(), Component.text(" "), List.of());
        for (int i = 0; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        DepotReglages.Reglages r = this.plugin.notifications().reglages(this.joueur.getUniqueId());
        interrupteur(config, "direct", r.direct(), actuel -> actuel.avecDirect(!actuel.direct()));
        interrupteur(config, "alertes", r.alertes(), actuel -> actuel.avecAlertes(!actuel.alertes()));
        interrupteur(config, "resume", r.resume(), actuel -> actuel.avecResume(!actuel.resume()));
        interrupteur(config, "visites", r.visites(), actuel -> actuel.avecVisites(!actuel.visites()));
        poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.mes-shops.retour-messages", Map.of()),
                List.of()), clic -> {
            this.plugin.settings().sonNavigation().jouer(this.joueur);
            new MenuMesShops(this.plugin, this.joueur, this.pageMesShops).ouvrir(this.joueur);
        });
    }

    private void interrupteur(ConfigMenu config, String cle, boolean actif, UnaryOperator<DepotReglages.Reglages> bascule) {
        Messages m = this.plugin.messages();
        String etat = actif ? "active" : "eteint";
        poser(config.caseDe(cle), objetSimple(config.objet(cle, actif ? "objet-active" : "objet-eteint"),
                m.texte("menus.mes-shops." + cle + "-" + etat + "-nom", Map.of()),
                m.lignes("menus.mes-shops." + cle + "-" + etat + "-description", Map.of())), clic -> {
            this.plugin.notifications().changer(this.joueur.getUniqueId(), bascule.apply(this.plugin.notifications().reglages(this.joueur.getUniqueId())));
            this.plugin.settings().sonClic().jouer(this.joueur);
            construire();
        });
    }
}
