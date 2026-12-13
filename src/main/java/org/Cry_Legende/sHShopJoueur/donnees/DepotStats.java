package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.annuaire.Marche;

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

/** Lectures du journal des échanges : achats de la semaine par objet, historique d'un propriétaire. */
public final class DepotStats {

    /**
     * Une ligne d'historique ; « achat » : le client a acheté au shop. Prix en centimes. Le shop et l'identité de l'objet
     * retrouvent l'objet échangé (le shop a pu être retiré depuis).
     */
    public record Echange(long ts, String client, boolean achat, int objets, long prix, String nom, long shopId, String identite) {
    }

    /** Ce que les shops d'un propriétaire ont rapporté (ventes) et coûté (rachats) sur une période, en centimes. */
    public record Periode(int ventes, long gains, int rachats, long couts) {

        public static final Periode VIDE = new Periode(0, 0, 0, 0);

        public boolean vide() {
            return this.ventes == 0 && this.rachats == 0;
        }
    }

    /** Le bilan des shops d'un propriétaire : depuis minuit, sur 7 jours et sur 30 jours. */
    public record Bilan(Periode jour, Periode semaine, Periode mois) {
    }

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotStats(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /** Activité du marché : par identité d'objet, et le nombre d'achats aux shops des 7 derniers jours (tout le serveur). */
    public record Activite(Map<String, Marche.Stat> parIdentite, int achatsSemaine) {
    }

    /** Jours d'échanges qui font le classement des objets. */
    public static final int JOURS_CLASSEMENT = 30;

    /**
     * Par identité d'objet, sur 30 jours : les joueurs différents qui ont acheté ou vendu à un shop (un joueur ne compte
     * qu'une fois, quel que soit son nombre d'échanges ; échanger avec ses propres shops ne compte pas) et le nombre
     * d'échanges.
     */
    public Activite activite() throws SQLException {
        Map<String, Marche.Stat> stats = new HashMap<>();
        int achatsSemaine = 0;
        long maintenant = System.currentTimeMillis();
        try (Connection c = this.base.connexion()) {
            try (PreparedStatement s = c.prepareStatement("SELECT identite, COUNT(DISTINCT client), COUNT(*) FROM "
                    + this.base.table("echanges") + " WHERE serveur = ? AND ts > ? AND client <> proprietaire GROUP BY identite")) {
                s.setString(1, this.serveur);
                s.setTimestamp(2, new Timestamp(maintenant - JOURS_CLASSEMENT * 24L * 3600 * 1000));
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        stats.put(r.getString(1), new Marche.Stat(r.getInt(2), r.getInt(3)));
                    }
                }
            }
            try (PreparedStatement s = c.prepareStatement("SELECT COUNT(*) FROM " + this.base.table("echanges")
                    + " WHERE serveur = ? AND sens = 'achat' AND ts > ?")) {
                s.setString(1, this.serveur);
                s.setTimestamp(2, new Timestamp(maintenant - 7L * 24 * 3600 * 1000));
                try (ResultSet r = s.executeQuery()) {
                    if (r.next()) {
                        achatsSemaine = r.getInt(1);
                    }
                }
            }
        }
        return new Activite(stats, achatsSemaine);
    }

    /**
     * Les derniers échanges des shops d'une île (ou, « ile » null, des shops qu'un joueur a posés hors d'une île), du plus
     * récent au plus ancien.
     */
    public List<Echange> historique(UUID ile, UUID proprietaire, Map<UUID, String> noms, int limite) throws SQLException {
        List<Echange> lignes = new ArrayList<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT ts, client, sens, objets, prix, nom, "
                + "shop_id, identite FROM " + this.base.table("echanges") + " WHERE " + (ile != null ? "ile" : "proprietaire")
                + " = ? ORDER BY ts DESC LIMIT ?")) {
            s.setString(1, (ile != null ? ile : proprietaire).toString());
            s.setInt(2, limite);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    String client = r.getString(2);
                    String nomClient = client;
                    try {
                        nomClient = noms.getOrDefault(UUID.fromString(client), client);
                    } catch (IllegalArgumentException e) {
                        // identifiant illisible : gardé tel quel
                    }
                    lignes.add(new Echange(r.getTimestamp(1).getTime(), nomClient, "achat".equals(r.getString(3)), r.getInt(4),
                            r.getLong(5), r.getString(6), r.getLong(7), r.getString(8)));
                }
            }
        }
        return lignes;
    }

    /**
     * Ventes et rachats des shops d'une île (ou, « ile » null, des shops qu'un joueur a posés hors d'une île) depuis « jour »
     * (minuit), « semaine » et « mois » (instants en millisecondes, du plus récent au plus ancien), en une lecture.
     */
    public Bilan bilan(UUID ile, UUID proprietaire, long jour, long semaine, long mois) throws SQLException {
        Periode[] periodes = {Periode.VIDE, Periode.VIDE, Periode.VIDE};
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT sens, "
                + "SUM(ts >= ?), SUM(CASE WHEN ts >= ? THEN prix ELSE 0 END), "
                + "SUM(ts >= ?), SUM(CASE WHEN ts >= ? THEN prix ELSE 0 END), "
                + "COUNT(*), SUM(prix) FROM " + this.base.table("echanges")
                + " WHERE " + (ile != null ? "ile" : "proprietaire") + " = ? AND ts >= ? GROUP BY sens")) {
            s.setTimestamp(1, new Timestamp(jour));
            s.setTimestamp(2, new Timestamp(jour));
            s.setTimestamp(3, new Timestamp(semaine));
            s.setTimestamp(4, new Timestamp(semaine));
            s.setString(5, (ile != null ? ile : proprietaire).toString());
            s.setTimestamp(6, new Timestamp(mois));
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    boolean vente = "achat".equals(r.getString(1));
                    int[] nombres = {r.getInt(2), r.getInt(4), r.getInt(6)};
                    long[] sommes = {r.getLong(3), r.getLong(5), r.getLong(7)};
                    for (int i = 0; i < 3; i++) {
                        Periode p = periodes[i];
                        periodes[i] = vente ? new Periode(nombres[i], sommes[i], p.rachats(), p.couts())
                                : new Periode(p.ventes(), p.gains(), nombres[i], sommes[i]);
                    }
                }
            }
        }
        return new Bilan(periodes[0], periodes[1], periodes[2]);
    }
}
