package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reprise des shops ChestShop en base. Un shop repris s'écrit d'abord sous un serveur provisoire (« opale~reprise ») avec
 * son stock, ses objets à récupérer (en attente : personne ne les reçoit) et sa ligne ECRIT, en une transaction ; il ne
 * devient un shop du serveur qu'une fois le coffre du monde vidé (FINI), et ses objets à récupérer partent alors. Un coffre
 * qui a bougé entre les deux défait la reprise (rien n'est resté visible). Un arrêt entre les deux laisse une ligne ECRIT
 * que le démarrage suivant reprend.
 */
public final class DepotMigration {

    /** DOUTE : écrit par les premières versions seulement (une reprise dont le coffre a bougé est maintenant défaite). */
    public enum Etat { ECRIT, FINI, DOUTE, INERTE, ECHEC }

    /** Objets à récupérer d'une reprise : rendus au propriétaire une fois le shop fini. */
    public static final String RAISON_RETOURS = "reprise-chestshop";
    /** Objets à récupérer d'une reprise pas encore finie : personne ne les reçoit (une reprise défaite les retire). */
    public static final String RAISON_RETOURS_EN_ATTENTE = "reprise-attente";
    /** Pancarte du même objet réunie au shop repris de son coffre (shop_id : ce shop). */
    public static final String RAISON_FUSIONNE = "fusionne";
    /** Shop fini dont un entonnoir touchait l'autre moitié du coffre double (retirée) : dit au propriétaire. */
    public static final String RAISON_ENTONNOIR = "entonnoir-detache";
    /** Objets à récupérer de ce qui tenait sur un bloc retiré ou changé (cadre, pancarte, torche...). */
    public static final String RAISON_RETOURS_FORME = "coffre-simple";

    /**
     * Une pancarte reprise ou laissée. empreinte : contenu copié du coffre gardé ; autre et empreinte2 : l'autre moitié
     * d'un coffre double (retirée par la seconde étape) et son contenu copié, ou null. accroches : objets de ce qui tenait
     * sur un bloc retiré ou changé, partis aux objets à récupérer ; accrochesTraces : ce qui a été rendu (cadre par son
     * identifiant, bloc par sa place), pour ne pas le rendre deux fois s'il revient avec le monde.
     */
    public record Ligne(long id, CleBloc panneau, Long shopId, Long retourId, Etat etat, String raison, UUID proprietaire, String objet,
                        String empreinte, int avant, int stock, int retour, String pancarte, boolean annonce, boolean verifie,
                        CleBloc autre, String empreinte2, int accroches, Set<String> accrochesTraces) {
    }

    /** Traces de ce qui a été rendu, telles qu'écrites en base (séparées par des points-virgules). */
    public static Set<String> traces(String colonne) {
        if (colonne == null || colonne.isBlank()) {
            return Set.of();
        }
        return Set.copyOf(Arrays.asList(colonne.split(";")));
    }

    /** Une autre pancarte du même objet sur le coffre, réunie au shop : sa ligne s'écrit avec lui. */
    public record Fondue(CleBloc panneau, String objet, String pancarte) {
    }

    /**
     * Tout ce que la première étape écrit. bloc, face, conteneur : le coffre simple que devient le shop ; autre : l'autre
     * moitié d'un coffre double, retirée par la seconde étape (ou null). stock et retours : objets en octets (format du
     * serveur), retours null si rien. empreinte et empreinte2 : contenu copié de bloc et de autre.
     */
    public record Ecriture(CleBloc panneau, UUID proprietaire, CleBloc bloc, CleBloc autre, BlockFace face, Material conteneur, byte[] objet,
                           String identite, int lot, long vente, long rachat, int niveau, boolean sortieBas, byte[] stock, byte[] retours,
                           String ligneObjet, String empreinte, String empreinte2, int avant, int nbStock, int nbRetour, String pancarte,
                           List<Fondue> fondues) {
    }

    /** Ce que la première étape a créé : le shop, et ses objets à récupérer (null si rien). */
    public record Ecrite(long shopId, Long retourId) {
    }

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotMigration(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /** Serveur sous lequel un shop repris attend que son coffre soit vidé (aucun chargement ne le voit). */
    public String serveurProvisoire() {
        return this.serveur + "~reprise";
    }

    /**
     * Première étape, en une transaction : shop sous le serveur provisoire, stock, objets à récupérer (en attente), ligne
     * ECRIT, et les lignes des pancartes réunies au shop.
     */
    public Ecrite ecrire(Ecriture e) throws SQLException {
        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                long id;
                try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("shops")
                        + " (serveur, monde, x, y, z, x2, y2, z2, face, conteneur, proprietaire, objet, identite, lot, prix_vente, "
                        + "prix_rachat, niveau, sortie_bas, type, origine, cree_le, modifie_le) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    s.setString(1, serveurProvisoire());
                    s.setString(2, e.bloc().monde());
                    s.setInt(3, e.bloc().x());
                    s.setInt(4, e.bloc().y());
                    s.setInt(5, e.bloc().z());
                    // un coffre simple : l'autre moitié d'un coffre double ne fait plus partie du shop
                    s.setNull(6, Types.INTEGER);
                    s.setNull(7, Types.INTEGER);
                    s.setNull(8, Types.INTEGER);
                    s.setString(9, e.face().name());
                    s.setString(10, e.conteneur().name());
                    s.setString(11, e.proprietaire().toString());
                    s.setBytes(12, e.objet());
                    s.setString(13, e.identite());
                    s.setInt(14, e.lot());
                    s.setLong(15, e.vente());
                    s.setLong(16, e.rachat());
                    s.setInt(17, e.niveau());
                    s.setBoolean(18, e.sortieBas());
                    s.setString(19, Shop.Type.JOUEUR.name());
                    s.setString(20, "CHESTSHOP");
                    s.setTimestamp(21, maintenant);
                    s.setTimestamp(22, maintenant);
                    s.executeUpdate();
                    try (ResultSet cles = s.getGeneratedKeys()) {
                        if (!cles.next()) {
                            throw new SQLException("pas de numéro rendu pour le shop repris");
                        }
                        id = cles.getLong(1);
                    }
                }
                try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("stock")
                        + " (shop_id, contenu, modifie_le) VALUES (?,?,?)")) {
                    s.setLong(1, id);
                    s.setBytes(2, e.stock());
                    s.setTimestamp(3, maintenant);
                    s.executeUpdate();
                }
                Long retourId = null;
                if (e.retours() != null) {
                    try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("retours")
                            + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                        s.setString(1, e.proprietaire().toString());
                        s.setBytes(2, e.retours());
                        s.setString(3, RAISON_RETOURS_EN_ATTENTE);
                        s.setTimestamp(4, maintenant);
                        s.executeUpdate();
                        try (ResultSet cles = s.getGeneratedKeys()) {
                            if (!cles.next()) {
                                throw new SQLException("pas de numéro rendu pour les objets à récupérer du shop repris");
                            }
                            retourId = cles.getLong(1);
                        }
                    }
                }
                noter(c, e.panneau(), id, retourId, Etat.ECRIT, null, e.proprietaire(), e.ligneObjet(), e.empreinte(), e.autre(),
                        e.empreinte2(), e.avant(), e.nbStock(), e.nbRetour(), e.pancarte(), maintenant);
                for (Fondue f : e.fondues()) {
                    noter(c, f.panneau(), id, null, Etat.INERTE, RAISON_FUSIONNE, e.proprietaire(), f.objet(), null, null, null, 0, 0, 0,
                            f.pancarte(), maintenant);
                }
                c.commit();
                return new Ecrite(id, retourId);
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    /**
     * Seconde étape, en une transaction : le coffre du monde est vidé, le shop devient un shop du serveur et ses objets à
     * récupérer partent vers le propriétaire.
     */
    public void finir(long shopId, CleBloc panneau, Long retourId) throws SQLException {
        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("shops")
                        + " SET serveur = ?, modifie_le = ? WHERE id = ?")) {
                    s.setString(1, this.serveur);
                    s.setTimestamp(2, maintenant);
                    s.setLong(3, shopId);
                    s.executeUpdate();
                }
                if (retourId != null) {
                    try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("retours")
                            + " SET raison = ? WHERE id = ? AND raison = ?")) {
                        s.setString(1, RAISON_RETOURS);
                        s.setLong(2, retourId);
                        s.setString(3, RAISON_RETOURS_EN_ATTENTE);
                        s.executeUpdate();
                    }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                        + " SET etat = ?, raison = NULL, modifie_le = ? WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
                    s.setString(1, Etat.FINI.name());
                    s.setTimestamp(2, maintenant);
                    lieu(s, 3, panneau);
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    /**
     * La reprise est défaite, en une transaction : shop, stock et objets à récupérer retirés, lignes des pancartes réunies
     * effacées (reprises avec la sienne la prochaine fois), ligne ECHEC. Le coffre du monde et ses pancartes font foi.
     * Rend false si les objets à récupérer n'étaient plus là (déjà rendus : le staff regarde).
     */
    public boolean annuler(long shopId, Long retourId, CleBloc panneau, String raison) throws SQLException {
        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                boolean retoursLa = true;
                if (retourId != null) {
                    try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("retours") + " WHERE id = ?")) {
                        s.setLong(1, retourId);
                        retoursLa = s.executeUpdate() == 1;
                    }
                }
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("stock") + " WHERE shop_id = ?")) {
                    s.setLong(1, shopId);
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("shops") + " WHERE id = ?")) {
                    s.setLong(1, shopId);
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("migration")
                        + " WHERE serveur = ? AND shop_id = ? AND raison = ?")) {
                    s.setString(1, this.serveur);
                    s.setLong(2, shopId);
                    s.setString(3, RAISON_FUSIONNE);
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                        + " SET etat = ?, raison = ?, shop_id = NULL, retour_id = NULL, annonce = 0, verifie = 0, modifie_le = ? "
                        + "WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
                    s.setString(1, Etat.ECHEC.name());
                    s.setString(2, raison);
                    s.setTimestamp(3, maintenant);
                    lieu(s, 4, panneau);
                    s.executeUpdate();
                }
                c.commit();
                return retoursLa;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    /**
     * Le monde a été enregistré après ces reprises-là (et seulement elles : une reprise restée verrouillée attend le
     * démarrage suivant) : elles ne peuvent plus revenir en arrière avec lui.
     */
    public void verifier(java.util.Collection<CleBloc> panneaux) throws SQLException {
        if (panneaux.isEmpty()) {
            return;
        }
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET verifie = 1 WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
            for (CleBloc panneau : panneaux) {
                lieu(s, 1, panneau);
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    /** Une pancarte laissée (INERTE) ou qui n'a pas pu être reprise (ECHEC). */
    public void noter(CleBloc panneau, Etat etat, String raison, UUID proprietaire, String objet, String pancarte) throws SQLException {
        try (Connection c = this.base.connexion()) {
            noter(c, panneau, null, null, etat, raison, proprietaire, objet, null, null, null, 0, 0, 0, pancarte,
                    new Timestamp(System.currentTimeMillis()));
        }
    }

    /**
     * Shop fini mis en forme, en une transaction : ce qui tenait sur un bloc retiré ou changé part aux objets à récupérer
     * du propriétaire (octets, null si rien) et ses traces sont notées avec lui ; un entonnoir qui touchait l'autre moitié
     * retirée est noté. Son propriétaire l'apprendra à l'annonce.
     */
    public void noterForme(CleBloc panneau, UUID proprietaire, boolean entonnoir, byte[] octets, int accroches, List<String> traces)
            throws SQLException {
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                if (octets != null) {
                    try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("retours")
                            + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)")) {
                        s.setString(1, proprietaire.toString());
                        s.setBytes(2, octets);
                        s.setString(3, RAISON_RETOURS_FORME);
                        s.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
                        s.executeUpdate();
                    }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                        + " SET raison = IF(?, ?, raison), objets_accroches = objets_accroches + ?, "
                        + "accroches_traces = CONCAT_WS(';', NULLIF(accroches_traces, ''), ?) "
                        + "WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ? AND etat = 'FINI'")) {
                    s.setBoolean(1, entonnoir);
                    s.setString(2, RAISON_ENTONNOIR);
                    s.setInt(3, accroches);
                    s.setString(4, traces.isEmpty() ? null : String.join(";", traces));
                    lieu(s, 5, panneau);
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    private void noter(Connection c, CleBloc panneau, Long shopId, Long retourId, Etat etat, String raison, UUID proprietaire,
                       String objet, String empreinte, CleBloc autre, String empreinte2, int avant, int stock, int retour, String pancarte,
                       Timestamp quand) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("migration")
                + " (serveur, monde, x, y, z, shop_id, retour_id, etat, raison, proprietaire, objet, empreinte, objets_avant, "
                + "objets_stock, objets_retour, pancarte, cree_le, modifie_le, x2, y2, z2, empreinte2) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE shop_id = VALUES(shop_id), retour_id = VALUES(retour_id), etat = VALUES(etat), "
                + "raison = VALUES(raison), proprietaire = VALUES(proprietaire), objet = VALUES(objet), empreinte = VALUES(empreinte), "
                + "objets_avant = VALUES(objets_avant), objets_stock = VALUES(objets_stock), objets_retour = VALUES(objets_retour), "
                + "pancarte = VALUES(pancarte), annonce = 0, verifie = 0, modifie_le = VALUES(modifie_le), x2 = VALUES(x2), "
                + "y2 = VALUES(y2), z2 = VALUES(z2), empreinte2 = VALUES(empreinte2)")) {
            lieu(s, 1, panneau);
            if (shopId == null) {
                s.setNull(6, Types.BIGINT);
            } else {
                s.setLong(6, shopId);
            }
            if (retourId == null) {
                s.setNull(7, Types.BIGINT);
            } else {
                s.setLong(7, retourId);
            }
            s.setString(8, etat.name());
            s.setString(9, raison);
            s.setString(10, proprietaire == null ? null : proprietaire.toString());
            s.setString(11, objet == null ? null : objet.length() > 64 ? objet.substring(0, 64) : objet);
            s.setString(12, empreinte);
            s.setInt(13, avant);
            s.setInt(14, stock);
            s.setInt(15, retour);
            s.setString(16, pancarte);
            s.setTimestamp(17, quand);
            s.setTimestamp(18, quand);
            if (autre == null) {
                s.setNull(19, Types.INTEGER);
                s.setNull(20, Types.INTEGER);
                s.setNull(21, Types.INTEGER);
            } else {
                s.setInt(19, autre.x());
                s.setInt(20, autre.y());
                s.setInt(21, autre.z());
            }
            s.setString(22, empreinte2);
            s.executeUpdate();
        }
    }

    /** Toutes les lignes de ce serveur (rapport, reprise au démarrage, pancartes déjà vues). */
    public List<Ligne> toutes() throws SQLException {
        List<Ligne> lignes = new ArrayList<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT * FROM " + this.base.table("migration") + " WHERE serveur = ? ORDER BY id")) {
            s.setString(1, this.serveur);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    lignes.add(lire(r));
                }
            }
        }
        return lignes;
    }

    /** Lignes pas encore annoncées à ce propriétaire. */
    public List<Ligne> aAnnoncer(UUID proprietaire) throws SQLException {
        List<Ligne> lignes = new ArrayList<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT * FROM " + this.base.table("migration")
                + " WHERE serveur = ? AND proprietaire = ? AND annonce = 0 AND etat <> 'ECRIT' ORDER BY id")) {
            s.setString(1, this.serveur);
            s.setString(2, proprietaire.toString());
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    lignes.add(lire(r));
                }
            }
        }
        return lignes;
    }

    /** Ces lignes-là ont été annoncées (pas celles notées pendant l'annonce). */
    public void annoncees(List<Long> ids) throws SQLException {
        if (ids.isEmpty()) {
            return;
        }
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET annonce = 1 WHERE id = ?")) {
            for (long id : ids) {
                s.setLong(1, id);
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    /** Numéro du shop repris par pancarte (lignes FINI et DOUTE), pour l'historique. */
    public Map<CleBloc, Long> shopsParPancarte() throws SQLException {
        Map<CleBloc, Long> shops = new HashMap<>();
        for (Ligne l : toutes()) {
            if (l.shopId() != null && (l.etat() == Etat.FINI || l.etat() == Etat.DOUTE)) {
                shops.put(l.panneau(), l.shopId());
            }
        }
        return shops;
    }

    private void lieu(PreparedStatement s, int premier, CleBloc panneau) throws SQLException {
        s.setString(premier, this.serveur);
        s.setString(premier + 1, panneau.monde());
        s.setInt(premier + 2, panneau.x());
        s.setInt(premier + 3, panneau.y());
        s.setInt(premier + 4, panneau.z());
    }

    private static Ligne lire(ResultSet r) throws SQLException {
        long shopId = r.getLong("shop_id");
        Long shop = r.wasNull() ? null : shopId;
        long retourId = r.getLong("retour_id");
        Long retour = r.wasNull() ? null : retourId;
        String proprietaire = r.getString("proprietaire");
        int x2 = r.getInt("x2");
        CleBloc autre = r.wasNull() ? null : new CleBloc(r.getString("monde"), x2, r.getInt("y2"), r.getInt("z2"));
        return new Ligne(r.getLong("id"), new CleBloc(r.getString("monde"), r.getInt("x"), r.getInt("y"), r.getInt("z")), shop, retour,
                Etat.valueOf(r.getString("etat")), r.getString("raison"), proprietaire == null ? null : UUID.fromString(proprietaire),
                r.getString("objet"), r.getString("empreinte"), r.getInt("objets_avant"), r.getInt("objets_stock"),
                r.getInt("objets_retour"), r.getString("pancarte"), r.getBoolean("annonce"), r.getBoolean("verifie"), autre,
                r.getString("empreinte2"), r.getInt("objets_accroches"), traces(r.getString("accroches_traces")));
    }
}
