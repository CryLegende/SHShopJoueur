package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Réglages des notifications d'un joueur (tous activés par défaut) et résumé des échanges pendant son absence. */
public final class DepotReglages {

    /** « visites » : un message quand un joueur arrive devant un de ses shops par « Shops joueurs ». */
    public record Reglages(boolean direct, boolean alertes, boolean resume, boolean visites) {

        public static final Reglages PAR_DEFAUT = new Reglages(true, true, true, true);

        public Reglages avecDirect(boolean actif) {
            return new Reglages(actif, this.alertes, this.resume, this.visites);
        }

        public Reglages avecAlertes(boolean actif) {
            return new Reglages(this.direct, actif, this.resume, this.visites);
        }

        public Reglages avecResume(boolean actif) {
            return new Reglages(this.direct, this.alertes, actif, this.visites);
        }

        public Reglages avecVisites(boolean actif) {
            return new Reglages(this.direct, this.alertes, this.resume, actif);
        }
    }

    /** Échanges non lus d'un propriétaire, par sens ; « achats » : ses shops ont vendu. */
    public record Absence(int ventes, long gainVentes, int rachats, long coutRachats) {
    }

    private final BaseDeDonnees base;

    public DepotReglages(BaseDeDonnees base) {
        this.base = base;
    }

    public Reglages charger(UUID joueur) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT notifs_direct, alerte_stock, "
                + "resume_connexion, notifs_visites FROM " + this.base.table("reglages") + " WHERE joueur = ?")) {
            s.setString(1, joueur.toString());
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? new Reglages(r.getBoolean(1), r.getBoolean(2), r.getBoolean(3), r.getBoolean(4)) : Reglages.PAR_DEFAUT;
            }
        }
    }

    public void sauver(UUID joueur, Reglages reglages) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("reglages")
                + " (joueur, notifs_direct, alerte_stock, resume_connexion, notifs_visites) VALUES (?,?,?,?,?) ON DUPLICATE KEY UPDATE "
                + "notifs_direct = VALUES(notifs_direct), alerte_stock = VALUES(alerte_stock), resume_connexion = VALUES(resume_connexion), "
                + "notifs_visites = VALUES(notifs_visites)")) {
            s.setString(1, joueur.toString());
            s.setBoolean(2, reglages.direct());
            s.setBoolean(3, reglages.alertes());
            s.setBoolean(4, reglages.resume());
            s.setBoolean(5, reglages.visites());
            s.executeUpdate();
        }
    }

    /** Résume puis marque lus les échanges de ses shops que ce propriétaire n'a pas encore vus. */
    public Absence lireAbsence(UUID proprietaire) throws SQLException {
        int ventes = 0;
        long gain = 0;
        int rachats = 0;
        long cout = 0;
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement s = c.prepareStatement("SELECT sens, COUNT(*), COALESCE(SUM(prix), 0) FROM "
                        + this.base.table("echanges") + " WHERE proprietaire = ? AND lu = 0 GROUP BY sens")) {
                    s.setString(1, proprietaire.toString());
                    try (ResultSet r = s.executeQuery()) {
                        while (r.next()) {
                            if ("achat".equals(r.getString(1))) {
                                ventes = r.getInt(2);
                                gain = r.getLong(3);
                            } else {
                                rachats = r.getInt(2);
                                cout = r.getLong(3);
                            }
                        }
                    }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("echanges")
                        + " SET lu = 1 WHERE proprietaire = ? AND lu = 0")) {
                    s.setString(1, proprietaire.toString());
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
        return new Absence(ventes, gain, rachats, cout);
    }
}
