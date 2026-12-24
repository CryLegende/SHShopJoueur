package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ce que sont devenus les anciens shops à pancarte de chaque joueur (table « migration », une ligne par pancarte), pour le
 * dire à ceux qui ne sont pas revenus depuis. La table n'est jamais créée ici : un serveur qui ne l'a pas n'a rien à annoncer.
 */
public final class DepotAnnonces {

    /**
     * Une ancienne pancarte : reprise en Coffre boutique ou laissée, et pourquoi. retour : objets mis de côté ; accroches :
     * objets qui tenaient sur le coffre.
     */
    public record Ligne(long id, boolean repris, String raison, String objet, int x, int y, int z, int retour, int accroches) {
    }

    private static final String TABLE_ABSENTE = "42S02";

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotAnnonces(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /** Les lignes pas encore dites, par propriétaire (démarrage) ; vide si la table n'existe pas. */
    public Map<UUID, List<Ligne>> charger() throws SQLException {
        Map<UUID, List<Ligne>> annonces = new HashMap<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT id, etat, raison, proprietaire, "
                + "objet, x, y, z, objets_retour, objets_accroches FROM " + this.base.table("migration") + " WHERE serveur = ? "
                + "AND annonce = 0 AND etat IN ('FINI', 'INERTE', 'ECHEC') AND proprietaire IS NOT NULL ORDER BY id")) {
            s.setString(1, this.serveur);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    annonces.computeIfAbsent(UUID.fromString(r.getString("proprietaire")), u -> new ArrayList<>())
                            .add(new Ligne(r.getLong("id"), "FINI".equals(r.getString("etat")), r.getString("raison"), r.getString("objet"),
                                    r.getInt("x"), r.getInt("y"), r.getInt("z"), r.getInt("objets_retour"), r.getInt("objets_accroches")));
                }
            }
        } catch (SQLException e) {
            if (!TABLE_ABSENTE.equals(e.getSQLState())) {
                throw e;
            }
        }
        return annonces;
    }

    /** Ces lignes-là ont été dites. */
    public void annoncees(List<Long> ids) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET annonce = 1 WHERE id = ?")) {
            for (long id : ids) {
                s.setLong(1, id);
                s.addBatch();
            }
            s.executeBatch();
        }
    }
}
