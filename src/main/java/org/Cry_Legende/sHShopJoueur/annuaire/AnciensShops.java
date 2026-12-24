package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotAnnonces;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Un joueur revient après une longue absence : ce que sont devenus ses anciens shops à pancarte lui est dit une fois
 * (info.migration de messages.yml). Les annonces qui restent sont lues au démarrage ; quand il n'en reste plus, cette classe,
 * DepotAnnonces, les textes et la table « migration » peuvent partir.
 */
public final class AnciensShops implements Listener {

    private static final long DELAI_CONNEXION_TICKS = 80;
    /** Pancarte réunie à une autre du même objet : elle fait partie du shop repris, rien à en dire. */
    private static final String RAISON_FUSIONNE = "fusionne";
    /** Shop repris dont un entonnoir touchait l'autre moitié du coffre double, retirée depuis. */
    private static final String RAISON_ENTONNOIR = "entonnoir-detache";

    private final SHShopJoueur plugin;
    private final DepotAnnonces depot;
    private final Map<UUID, List<DepotAnnonces.Ligne>> annonces;

    public AnciensShops(SHShopJoueur plugin, DepotAnnonces depot) throws SQLException {
        this.plugin = plugin;
        this.depot = depot;
        this.annonces = new ConcurrentHashMap<>(depot.charger());
    }

    public boolean vide() {
        return this.annonces.isEmpty();
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        if (!this.annonces.containsKey(joueur.getUniqueId())) {
            return;
        }
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            List<DepotAnnonces.Ligne> lignes = joueur.isOnline() ? this.annonces.remove(joueur.getUniqueId()) : null;
            if (lignes == null) {
                return;
            }
            dire(joueur, lignes);
            List<Long> dites = lignes.stream().map(DepotAnnonces.Ligne::id).toList();
            this.plugin.arrierePlan().execute(() -> {
                try {
                    this.depot.annoncees(dites);
                } catch (Exception e) {
                    this.plugin.getLogger().log(Level.WARNING, "Anciens shops de " + joueur.getName() + " : annonce non notée, elle sera redite", e);
                }
            });
        }, DELAI_CONNEXION_TICKS);
    }

    private void dire(Player joueur, List<DepotAnnonces.Ligne> lignes) {
        Messages m = this.plugin.messages();
        long repris = lignes.stream().filter(DepotAnnonces.Ligne::repris).count();
        m.envoyer(joueur, "info.migration.titre");
        if (repris > 0) {
            m.envoyer(joueur, m.accord("info.migration.repris", repris), Map.of("n", String.valueOf(repris)));
        }
        for (DepotAnnonces.Ligne l : lignes) {
            if (RAISON_FUSIONNE.equals(l.raison()) || l.repris() && !RAISON_ENTONNOIR.equals(l.raison())) {
                continue;
            }
            m.envoyer(joueur, l.repris() ? "info.migration.entonnoir" : "info.migration.laisse", Map.of("objet", l.objet() == null ? "?" : l.objet(),
                    "x", String.valueOf(l.x()), "y", String.valueOf(l.y()), "z", String.valueOf(l.z()),
                    "raison", m.brut("info.migration.raisons." + (l.raison() == null ? "autre" : l.raison()), Map.of())));
        }
        if (lignes.stream().anyMatch(l -> l.retour() > 0)) {
            m.envoyer(joueur, "info.migration.retours");
        }
        if (lignes.stream().anyMatch(l -> l.accroches() > 0)) {
            m.envoyer(joueur, "info.migration.accroches");
        }
    }
}
