package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Les alertes « Prévenez-moi » de ce serveur (table alertes) : un joueur attend qu'un shop vende un objet. Hors du fil du serveur. */
public final class DepotAlertes {

    /** Une ligne : l'identité de l'objet telle qu'elle a été écrite, et l'objet lui-même en octets. */
    public record Ligne(UUID joueur, String identite, byte[] objet, long poseeLe) {
    }

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotAlertes(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /** Efface les alertes posées avant « limite », puis rend les autres, de la plus ancienne à la plus récente. */
    public List<Ligne> charger(long limite) throws SQLException {
        List<Ligne> lignes = new ArrayList<>();
        try (Connection c = this.base.connexion()) {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("alertes") + " WHERE serveur = ? AND posee_le < ?")) {
                s.setString(1, this.serveur);
                s.setTimestamp(2, new Timestamp(limite));
                s.executeUpdate();
            }
            try (PreparedStatement s = c.prepareStatement("SELECT joueur, identite, objet, posee_le FROM " + this.base.table("alertes")
                    + " WHERE serveur = ? ORDER BY posee_le")) {
                s.setString(1, this.serveur);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        lignes.add(new Ligne(UUID.fromString(r.getString(1)), r.getString(2), r.getBytes(3), r.getTimestamp(4).getTime()));
                    }
                }
            }
        }
        return lignes;
    }

    public void ajouter(Ligne ligne) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("alertes")
                + " (serveur, joueur, identite, objet, posee_le) VALUES (?,?,?,?,?) ON DUPLICATE KEY UPDATE objet = VALUES(objet), "
                + "posee_le = VALUES(posee_le)")) {
            s.setString(1, this.serveur);
            s.setString(2, ligne.joueur().toString());
            s.setString(3, ligne.identite());
            s.setBytes(4, ligne.objet());
            s.setTimestamp(5, new Timestamp(ligne.poseeLe()));
            s.executeUpdate();
        }
    }

    public void retirer(UUID joueur, String identite) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("alertes")
                + " WHERE serveur = ? AND joueur = ? AND identite = ?")) {
            s.setString(1, this.serveur);
            s.setString(2, joueur.toString());
            s.setString(3, identite);
            s.executeUpdate();
        }
    }
}
