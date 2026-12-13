package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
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

    /** Échanges non vus par un joueur, par sens ; « ventes » : ses shops ont vendu. « ile » : ceux des shops de son île. */
    public record Absence(int ventes, long gainVentes, int rachats, long coutRachats, boolean ile) {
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

    /**
     * Les échanges que ce joueur n'a pas encore vus. Gérant d'une île (« ile ») : ceux des shops de l'île depuis son
     * dernier départ ou sa dernière connexion, puis ce moment avance ; la première fois, ceux des shops qu'il avait posés,
     * pas encore lus. Sans île : ceux des shops qu'il a posés, pas encore lus, puis marqués lus.
     */
    public Absence lireAbsence(UUID joueur, UUID ile) throws SQLException {
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                Timestamp depuis = null;
                if (ile != null) {
                    try (PreparedStatement s = c.prepareStatement("SELECT resume_depuis FROM " + this.base.table("reglages")
                            + " WHERE joueur = ?")) {
                        s.setString(1, joueur.toString());
                        try (ResultSet r = s.executeQuery()) {
                            depuis = r.next() ? r.getTimestamp(1) : null;
                        }
                    }
                }
                long[] t;
                if (ile != null && depuis != null) {
                    t = compter(c, "ile = ? AND ts > ?", ile.toString(), depuis);
                } else {
                    t = compter(c, "proprietaire = ? AND lu = 0", joueur.toString(), null);
                    try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("echanges")
                            + " SET lu = 1 WHERE proprietaire = ? AND lu = 0")) {
                        s.setString(1, joueur.toString());
                        s.executeUpdate();
                    }
                }
                if (ile != null) {
                    noterDepart(c, joueur);
                }
                c.commit();
                return new Absence((int) t[0], t[1], (int) t[2], t[3], ile != null);
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /** {ventes, gain, rachats, coût} des échanges qui répondent à « filtre » (un ou deux paramètres). */
    private long[] compter(Connection c, String filtre, String premier, Timestamp second) throws SQLException {
        long[] t = new long[4];
        try (PreparedStatement s = c.prepareStatement("SELECT sens, COUNT(*), COALESCE(SUM(prix), 0) FROM "
                + this.base.table("echanges") + " WHERE " + filtre + " GROUP BY sens")) {
            s.setString(1, premier);
            if (second != null) {
                s.setTimestamp(2, second);
            }
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    int k = "achat".equals(r.getString(1)) ? 0 : 2;
                    t[k] = r.getLong(2);
                    t[k + 1] = r.getLong(3);
                }
            }
        }
        return t;
    }

    /** Le prochain résumé de ce joueur part de maintenant. */
    public void noterDepart(UUID joueur) throws SQLException {
        try (Connection c = this.base.connexion()) {
            noterDepart(c, joueur);
        }
    }

    private void noterDepart(Connection c, UUID joueur) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("reglages") + " (joueur, resume_depuis) "
                + "VALUES (?, ?) ON DUPLICATE KEY UPDATE resume_depuis = VALUES(resume_depuis)")) {
            s.setString(1, joueur.toString());
            s.setTimestamp(2, new Timestamp(System.currentTimeMillis()));
            s.executeUpdate();
        }
    }
}
