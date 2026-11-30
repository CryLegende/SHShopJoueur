package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Historique des shops d'un joueur (/csn, « Mes shops ») : ses 45 derniers échanges, du plus récent au plus ancien. */
public final class MenuHistorique extends Menu {

    private MenuHistorique(SHShopJoueur plugin, Player joueur, List<DepotStats.Echange> lignes) {
        super(6, plugin.messages().texte("menus.historique.titre", Map.of()));
        Messages m = plugin.messages();
        ItemStack fond = MenuAnnuaire.bouton(plugin.configAnnuaire().fond(), Component.text(" "), List.of());
        for (int i = 45; i < 54; i++) {
            poser(i, fond, null);
        }
        if (lignes.isEmpty()) {
            poser(22, MenuAnnuaire.bouton(Material.GRAY_DYE, m.texte("menus.historique.vide", Map.of()), List.of()), null);
        }
        long maintenant = System.currentTimeMillis();
        for (int i = 0; i < 45 && i < lignes.size(); i++) {
            DepotStats.Echange e = lignes.get(i);
            Map<String, String> v = Map.of("client", e.client(), "objets", Prix.ecrireEntier(e.objets()), "objet", e.nom(),
                    "prix", Prix.ecrire(e.prix()), "quand", depuis(maintenant - e.ts()));
            poser(i, MenuAnnuaire.bouton(e.achat() ? Material.LIME_DYE : Material.LIGHT_BLUE_DYE,
                    m.texte(e.achat() ? "menus.historique.vente-nom" : "menus.historique.rachat-nom", v),
                    m.lignes(e.achat() ? "menus.historique.vente-description" : "menus.historique.rachat-description", v)), null);
        }
        poser(49, MenuAnnuaire.bouton(plugin.configMesShops().objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()), List.of()), clic -> {
            plugin.settings().sonNavigation().jouer(joueur);
            new MenuMesShops(plugin, joueur).ouvrir(joueur);
        });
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
                lignes = plugin.depotStats().historique(proprietaire, plugin.noms().tous(), 45);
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
