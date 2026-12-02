package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Les joueurs qui ont déjà eu un Coffre boutique (offert, acheté, posé, ou un shop à leur nom) : leur premier coffre
 * n'est plus offert. Une ligne par joueur et par serveur ; « offert » dit si c'était le coffre offert.
 */
public final class DepotPremiersCoffres {

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotPremiersCoffres(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /**
     * Au démarrage : note d'abord tous ceux qui ont un shop, un coffre posé pas réglé ou des échanges à leur nom (les
     * coffres d'avant ce registre), puis rend la liste entière.
     */
    public Set<UUID> charger() throws SQLException {
        Set<UUID> joueurs = new HashSet<>();
        try (Connection c = this.base.connexion()) {
            for (String table : new String[] {"shops", "attente", "echanges"}) {
                try (PreparedStatement s = c.prepareStatement("INSERT IGNORE INTO " + this.base.table("premiers_coffres")
                        + " (serveur, joueur, offert, le) SELECT DISTINCT ?, proprietaire, 0, NOW() FROM " + this.base.table(table)
                        + " WHERE serveur = ?")) {
                    s.setString(1, this.serveur);
                    s.setString(2, this.serveur);
                    s.executeUpdate();
                }
            }
            try (PreparedStatement s = c.prepareStatement("SELECT joueur FROM " + this.base.table("premiers_coffres")
                    + " WHERE serveur = ?")) {
                s.setString(1, this.serveur);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        try {
                            joueurs.add(UUID.fromString(r.getString(1)));
                        } catch (IllegalArgumentException e) {
                            // une ligne illisible ne bloque pas les autres
                        }
                    }
                }
            }
        }
        return joueurs;
    }

    public void noter(UUID joueur, boolean offert) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT IGNORE INTO "
                + this.base.table("premiers_coffres") + " (serveur, joueur, offert, le) VALUES (?,?,?,NOW())")) {
            s.setString(1, this.serveur);
            s.setString(2, joueur.toString());
            s.setBoolean(3, offert);
            s.executeUpdate();
        }
    }
}
