package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Objets qui reviennent à un joueur et attendent qu'il ait de la place : stock d'un shop fermé, Coffre boutique
 * ramassé, shop cassé par le chef d'île. Rendus à la connexion et dès qu'ils rentrent dans l'inventaire.
 */
public final class DepotRetours {

    public record Retour(long id, byte[] contenu, String raison) {
    }

    /** Objets d'un ancien shop dont la reprise n'est jamais allée au bout : le coffre du monde les a gardés, ils ne se rendent pas. */
    private static final String REPRISE_INACHEVEE = "reprise-attente";

    private final BaseDeDonnees base;

    public DepotRetours(BaseDeDonnees base) {
        this.base = base;
    }

    public List<Retour> duJoueur(UUID joueur) throws SQLException {
        List<Retour> retours = new ArrayList<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT id, contenu, raison FROM "
                + this.base.table("retours") + " WHERE proprietaire = ? AND raison <> ? ORDER BY id")) {
            s.setString(1, joueur.toString());
            s.setString(2, REPRISE_INACHEVEE);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    retours.add(new Retour(r.getLong(1), r.getBytes(2), r.getString(3)));
                }
            }
        }
        return retours;
    }

    public long ajouter(UUID joueur, byte[] contenu, String raison) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                + this.base.table("retours") + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            s.setString(1, joueur.toString());
            s.setBytes(2, contenu);
            s.setString(3, raison);
            s.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
            s.executeUpdate();
            try (ResultSet cles = s.getGeneratedKeys()) {
                return cles.next() ? cles.getLong(1) : -1;
            }
        }
    }

    /** Ce qui n'a pas pu être rendu remplace le contenu du retour. */
    public void remplacer(long id, byte[] reste) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE "
                + this.base.table("retours") + " SET contenu = ? WHERE id = ?")) {
            s.setBytes(1, reste);
            s.setLong(2, id);
            s.executeUpdate();
        }
    }

    public void supprimer(long id) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("DELETE FROM "
                + this.base.table("retours") + " WHERE id = ?")) {
            s.setLong(1, id);
            s.executeUpdate();
        }
    }
}
