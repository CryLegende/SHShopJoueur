package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Les arrivées devant un shop par « Shops joueurs » : une ligne par visite comptée. */
public final class DepotVisites {

    /** Ce qui est relu au démarrage : total par shop, dates des visites des 7 derniers jours. */
    public record Lu(Map<Long, Integer> totaux, Map<Long, List<Long>> recentes) {
    }

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotVisites(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    public void ajouter(long shopId, UUID joueur, long ts) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("visites")
                + " (serveur, shop_id, joueur, ts) VALUES (?,?,?,?)")) {
            s.setString(1, this.serveur);
            s.setLong(2, shopId);
            s.setString(3, joueur.toString());
            s.setTimestamp(4, new Timestamp(ts));
            s.executeUpdate();
        }
    }

    public Lu lire(long maintenant) throws SQLException {
        Map<Long, Integer> totaux = new HashMap<>();
        Map<Long, List<Long>> recentes = new HashMap<>();
        try (Connection c = this.base.connexion()) {
            try (PreparedStatement s = c.prepareStatement("SELECT shop_id, COUNT(*) FROM " + this.base.table("visites")
                    + " WHERE serveur = ? GROUP BY shop_id")) {
                s.setString(1, this.serveur);
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        totaux.put(r.getLong(1), r.getInt(2));
                    }
                }
            }
            try (PreparedStatement s = c.prepareStatement("SELECT shop_id, ts FROM " + this.base.table("visites")
                    + " WHERE serveur = ? AND ts > ?")) {
                s.setString(1, this.serveur);
                s.setTimestamp(2, new Timestamp(maintenant - 7L * 24 * 3600 * 1000));
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        recentes.computeIfAbsent(r.getLong(1), k -> new ArrayList<>()).add(r.getTimestamp(2).getTime());
                    }
                }
            }
        }
        return new Lu(totaux, recentes);
    }
}
