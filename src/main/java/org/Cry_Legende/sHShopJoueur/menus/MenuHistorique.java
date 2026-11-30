package org.Cry_Legende.sHShopJoueur.menus;

import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * Historique des shops d'un joueur (/csn, « Mes shops ») : ses derniers échanges, du plus récent au plus ancien, 4 lignes
 * par page, une ligne de vitre, puis les pages et Retour aux cases de « Mes shops ».
 */
public final class MenuHistorique extends Menu {

    /** Échanges lus au plus : 5 pages. */
    static final int MAXIMUM = PAR_PAGE * 5;

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final List<DepotStats.Echange> lignes;
    private int page;

    private MenuHistorique(SHShopJoueur plugin, Player joueur, List<DepotStats.Echange> lignes) {
        super(6, plugin.messages().texte("menus.historique.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.lignes = lignes;
        construire();
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configMesShops();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        int pages = Math.max(1, (this.lignes.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (this.lignes.isEmpty()) {
            poser(22, objetSimple(Material.GRAY_DYE, m.texte("menus.historique.vide", Map.of()), List.of()), null);
        }
        long maintenant = System.currentTimeMillis();
        int debut = this.page * PAR_PAGE;
        for (int i = 0; i < PAR_PAGE && debut + i < this.lignes.size(); i++) {
            DepotStats.Echange e = this.lignes.get(debut + i);
            Map<String, String> v = Map.of("client", e.client(), "objets", Prix.ecrireEntier(e.objets()), "objet", e.nom(),
                    "prix", Prix.ecrire(e.prix()), "quand", depuis(maintenant - e.ts()));
            poser(i, objetSimple(e.achat() ? Material.LIME_DYE : Material.LIGHT_BLUE_DYE,
                    m.texte(e.achat() ? "menus.historique.vente-nom" : "menus.historique.rachat-nom", v),
                    m.lignes(e.achat() ? "menus.historique.vente-description" : "menus.historique.rachat-description", v)), null);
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
        poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()), List.of()),
                clic -> {
                    this.plugin.settings().sonNavigation().jouer(this.joueur);
                    new MenuMesShops(this.plugin, this.joueur).ouvrir(this.joueur);
                });
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    /** Lit l'historique en arrière-plan puis ouvre le menu. */
    public static void ouvrir(SHShopJoueur plugin, Player joueur) {
        ouvrir(plugin, joueur, joueur.getUniqueId());
    }

    /** L'historique des shops de ce propriétaire, montré à ce joueur (le staff pour /shshopjoueur history). */
    public static void ouvrir(SHShopJoueur plugin, Player joueur, java.util.UUID proprietaire) {
        plugin.arrierePlan().execute(() -> {
            List<DepotStats.Echange> lignes;
            try {
                lignes = plugin.depotStats().historique(proprietaire, plugin.noms().tous(), MAXIMUM);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Historique de " + joueur.getName() + " illisible : " + e.getMessage());
                plugin.getServer().getScheduler().runTask(plugin, () -> plugin.messages().envoyer(joueur, "erreur.base"));
                return;
            }
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (joueur.isOnline()) {
                    new MenuHistorique(plugin, joueur, lignes).ouvrir(joueur);
                }
            });
        });
    }

    static String depuis(long ms) {
        long minutes = ms / 60_000;
        if (minutes < 1) {
            return "à l'instant";
        }
        if (minutes < 60) {
            return "il y a " + minutes + " min";
        }
        long heures = minutes / 60;
        if (heures < 24) {
            return "il y a " + heures + " h";
        }
        return "il y a " + heures / 24 + " j";
    }
}
