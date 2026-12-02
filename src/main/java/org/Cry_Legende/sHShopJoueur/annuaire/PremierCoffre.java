package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.donnees.DepotPremiersCoffres;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Premier Coffre boutique offert (coffre.premier-offert) : à un joueur qui n'a jamais eu de coffre ni de shop, une fois
 * qu'il a la permission réglée (celle des 4 h de jeu). Le registre est gardé en mémoire et écrit en base en arrière-plan.
 */
public final class PremierCoffre {

    /** Ce que le stand propose à un joueur. */
    public enum Etat {
        /** Son premier coffre, offert maintenant. */
        OFFERT,
        /** Son premier coffre, offert plus tard (il n'a pas encore la permission) : le prix reste payable. */
        PLUS_TARD,
        /** Le prix normal. */
        PAYANT
    }

    private final SHShopJoueur plugin;
    private final DepotPremiersCoffres depot;
    private final Set<UUID> dejaEu = ConcurrentHashMap.newKeySet();

    public PremierCoffre(SHShopJoueur plugin, DepotPremiersCoffres depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    /** Au démarrage. */
    public void charger() throws SQLException {
        this.dejaEu.addAll(this.depot.charger());
    }

    public Etat etat(Player joueur) {
        Settings.PremierOffert reglage = this.plugin.settings().premierOffert();
        UUID id = joueur.getUniqueId();
        boolean premier = reglage.actif() && !this.dejaEu.contains(id) && this.plugin.registre().deProprietaire(id).isEmpty();
        return etat(premier, reglage.permission().isEmpty() || joueur.hasPermission(reglage.permission()));
    }

    static Etat etat(boolean premier, boolean permission) {
        if (!premier) {
            return Etat.PAYANT;
        }
        return permission ? Etat.OFFERT : Etat.PLUS_TARD;
    }

    /** Ce joueur a eu un Coffre boutique (offert, acheté ou posé) : le suivant n'est plus offert. */
    public void noter(UUID joueur, boolean offert) {
        if (!this.dejaEu.add(joueur)) {
            return;
        }
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.noter(joueur, offert);
            } catch (SQLException e) {
                this.plugin.getLogger().log(Level.WARNING, "Premier Coffre boutique de " + joueur + " pas noté en base", e);
            }
        });
    }
}
