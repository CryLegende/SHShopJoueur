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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reprise des shops ChestShop en base. Un shop repris s'écrit d'abord sous un serveur provisoire (« opale~reprise ») avec
 * son stock, ses objets à récupérer et sa ligne ECRIT, en une transaction ; il ne devient un shop du serveur qu'une fois
 * le coffre du monde vidé (FINI). Un arrêt entre les deux laisse une ligne ECRIT que le démarrage suivant reprend.
 */
public final class DepotMigration {

    public enum Etat { ECRIT, FINI, DOUTE, INERTE, ECHEC }

    /** Une pancarte reprise ou laissée. */
    public record Ligne(CleBloc panneau, Long shopId, Etat etat, String raison, UUID proprietaire, String objet, String empreinte,
                        int avant, int stock, int retour, String pancarte, boolean annonce, boolean verifie) {
    }

    /** Tout ce que la première étape écrit. stock et retours : objets en octets (format du serveur), retours null si rien. */
    public record Ecriture(CleBloc panneau, UUID proprietaire, CleBloc bloc, CleBloc bloc2, BlockFace face, Material conteneur, byte[] objet,
                           String identite, int lot, long vente, long rachat, int niveau, boolean sortieBas, byte[] stock, byte[] retours,
                           String ligneObjet, String empreinte, int avant, int nbStock, int nbRetour, String pancarte) {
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

    /** Première étape, en une transaction ; rend le numéro du nouveau shop. */
    public long ecrire(Ecriture e) throws SQLException {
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
                    if (e.bloc2() == null) {
                        s.setNull(6, Types.INTEGER);
                        s.setNull(7, Types.INTEGER);
                        s.setNull(8, Types.INTEGER);
                    } else {
                        s.setInt(6, e.bloc2().x());
                        s.setInt(7, e.bloc2().y());
                        s.setInt(8, e.bloc2().z());
                    }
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
                if (e.retours() != null) {
                    try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("retours")
                            + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)")) {
                        s.setString(1, e.proprietaire().toString());
                        s.setBytes(2, e.retours());
                        s.setString(3, "reprise-chestshop");
                        s.setTimestamp(4, maintenant);
                        s.executeUpdate();
                    }
                }
                noter(c, e.panneau(), id, Etat.ECRIT, null, e.proprietaire(), e.ligneObjet(), e.empreinte(), e.avant(), e.nbStock(),
                        e.nbRetour(), e.pancarte(), maintenant);
                c.commit();
                return id;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    /** Seconde étape : le coffre du monde est vidé, le shop devient un shop du serveur. */
    public void finir(long shopId, CleBloc panneau) throws SQLException {
        changer(shopId, panneau, Etat.FINI, null, false);
    }

    /** Le coffre a bougé entre les deux étapes : le shop devient un shop du serveur, en pause, et le staff regarde. */
    public void douter(long shopId, CleBloc panneau, String raison) throws SQLException {
        changer(shopId, panneau, Etat.DOUTE, raison, true);
    }

    private void changer(long shopId, CleBloc panneau, Etat etat, String raison, boolean pause) throws SQLException {
        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("shops")
                        + " SET serveur = ?, en_pause = (en_pause OR ?), modifie_le = ? WHERE id = ?")) {
                    s.setString(1, this.serveur);
                    s.setBoolean(2, pause);
                    s.setTimestamp(3, maintenant);
                    s.setLong(4, shopId);
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                        + " SET etat = ?, raison = ?, modifie_le = ? WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
                    s.setString(1, etat.name());
                    s.setString(2, raison);
                    s.setTimestamp(3, maintenant);
                    lieu(s, 4, panneau);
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

    /** Le monde a été enregistré : les shops finis jusqu'ici ne peuvent plus revenir en arrière avec lui. */
    public void verifierFinis() throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET verifie = 1 WHERE serveur = ? AND (etat = 'FINI' OR raison = 'fusionne') AND verifie = 0")) {
            s.setString(1, this.serveur);
            s.executeUpdate();
        }
    }

    /** Un shop fini dont le monde est revenu en arrière (arrêt brutal) a été remis d'aplomb au démarrage. */
    public void verifiee(CleBloc panneau) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET verifie = 1 WHERE serveur = ? AND monde = ? AND x = ? AND y = ? AND z = ?")) {
            lieu(s, 1, panneau);
            s.executeUpdate();
        }
    }

    /** Une pancarte laissée (INERTE) ou qui n'a pas pu être reprise (ECHEC). */
    public void noter(CleBloc panneau, Etat etat, String raison, UUID proprietaire, String objet, String pancarte) throws SQLException {
        try (Connection c = this.base.connexion()) {
            noter(c, panneau, null, etat, raison, proprietaire, objet, null, 0, 0, 0, pancarte, new Timestamp(System.currentTimeMillis()));
        }
    }

    private void noter(Connection c, CleBloc panneau, Long shopId, Etat etat, String raison, UUID proprietaire, String objet,
                       String empreinte, int avant, int stock, int retour, String pancarte, Timestamp quand) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("migration")
                + " (serveur, monde, x, y, z, shop_id, etat, raison, proprietaire, objet, empreinte, objets_avant, objets_stock, "
                + "objets_retour, pancarte, cree_le, modifie_le) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE "
                + "shop_id = VALUES(shop_id), etat = VALUES(etat), raison = VALUES(raison), proprietaire = VALUES(proprietaire), "
                + "objet = VALUES(objet), empreinte = VALUES(empreinte), objets_avant = VALUES(objets_avant), "
                + "objets_stock = VALUES(objets_stock), objets_retour = VALUES(objets_retour), pancarte = VALUES(pancarte), "
                + "annonce = 0, modifie_le = VALUES(modifie_le)")) {
            lieu(s, 1, panneau);
            if (shopId == null) {
                s.setNull(6, Types.BIGINT);
            } else {
                s.setLong(6, shopId);
            }
            s.setString(7, etat.name());
            s.setString(8, raison);
            s.setString(9, proprietaire == null ? null : proprietaire.toString());
            s.setString(10, objet == null ? null : objet.length() > 64 ? objet.substring(0, 64) : objet);
            s.setString(11, empreinte);
            s.setInt(12, avant);
            s.setInt(13, stock);
            s.setInt(14, retour);
            s.setString(15, pancarte);
            s.setTimestamp(16, quand);
            s.setTimestamp(17, quand);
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

    public void annoncees(UUID proprietaire) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("migration")
                + " SET annonce = 1 WHERE serveur = ? AND proprietaire = ? AND annonce = 0 AND etat <> 'ECRIT'")) {
            s.setString(1, this.serveur);
            s.setString(2, proprietaire.toString());
            s.executeUpdate();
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
        String proprietaire = r.getString("proprietaire");
        return new Ligne(new CleBloc(r.getString("monde"), r.getInt("x"), r.getInt("y"), r.getInt("z")), shop,
                Etat.valueOf(r.getString("etat")), r.getString("raison"), proprietaire == null ? null : UUID.fromString(proprietaire),
                r.getString("objet"), r.getString("empreinte"), r.getInt("objets_avant"), r.getInt("objets_stock"),
                r.getInt("objets_retour"), r.getString("pancarte"), r.getBoolean("annonce"), r.getBoolean("verifie"));
    }
}
