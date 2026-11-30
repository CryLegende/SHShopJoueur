package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.Attente;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Les Coffres boutique posés pas encore réglés de ce serveur (table attente). Hors du fil du serveur. */
public final class DepotAttentes {

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotAttentes(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    public List<Attente> charger() throws SQLException {
        List<Attente> attentes = new ArrayList<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT * FROM " + this.base.table("attente") + " WHERE serveur = ?")) {
            s.setString(1, this.serveur);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    BlockFace face;
                    try {
                        face = BlockFace.valueOf(r.getString("face"));
                    } catch (IllegalArgumentException e) {
                        face = BlockFace.SOUTH;
                    }
                    attentes.add(new Attente(new CleBloc(r.getString("monde"), r.getInt("x"), r.getInt("y"), r.getInt("z")),
                            UUID.fromString(r.getString("proprietaire")), r.getInt("niveau"), face));
                }
            }
        }
        return attentes;
    }

    public void ajouter(Attente a) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("attente")
                + " (serveur, monde, x, y, z, proprietaire, niveau, face, pose_le) VALUES (?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE proprietaire = VALUES(proprietaire), niveau = VALUES(niveau), face = VALUES(face)")) {
            s.setString(1, this.serveur);
            s.setString(2, a.bloc().monde());
            s.setInt(3, a.bloc().x());
            s.setInt(4, a.bloc().y());
            s.setInt(5, a.bloc().z());
            s.setString(6, a.proprietaire().toString());
            s.setInt(7, a.niveau());
            s.setString(8, a.face().name());
            s.setTimestamp(9, new Timestamp(System.currentTimeMillis()));
            s.executeUpdate();
        }
    }

    public void retirer(CleBloc bloc) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("attente")
                + " WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
            s.setString(1, this.serveur);
            s.setString(2, bloc.monde());
            s.setInt(3, bloc.x());
            s.setInt(4, bloc.y());
            s.setInt(5, bloc.z());
            s.executeUpdate();
        }
    }
}
