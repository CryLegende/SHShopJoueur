package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.block.BlockFace;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lecture et écriture des shops et de leurs stocks dans MariaDB. */
public final class DepotShops implements EcritureEnAttente.Cible {

    /** Copie figée des colonnes d'un shop qui changent, prise sous son verrou pour l'écriture en arrière-plan. */
    public record InstantaneShop(long id, UUID proprietaire, byte[] objet, String identite, int lot, long prixVente,
                                 long prixRachat, int niveau, boolean pause, boolean filtreEntree, boolean sortieBas,
                                 int stockConnu, int placeConnue, long modifieLe, int limiteRachat) {

        public static InstantaneShop de(Shop shop) {
            synchronized (shop) {
                return new InstantaneShop(shop.id(), shop.proprietaire(), shop.objet(), shop.identite(), shop.lot(),
                        shop.prixVente(), shop.prixRachat(), shop.niveau(), shop.enPause(), shop.filtreEntree(),
                        shop.sortieBas(), shop.stockConnu(), shop.placeConnue(), shop.modifieLe(), shop.limiteRachat());
            }
        }
    }

    public record InstantaneStock(long shopId, byte[] contenu) {
    }

    private final BaseDeDonnees base;
    private final String serveur;

    public DepotShops(BaseDeDonnees base, String serveur) {
        this.base = base;
        this.serveur = serveur;
    }

    /** Tous les shops de ce serveur ; une ligne illisible est passée et signalée, les autres se chargent. */
    public List<Shop> chargerTous(java.util.function.Consumer<String> avertir) throws SQLException {
        List<Shop> shops = new ArrayList<>();
        // un shop repris de ChestShop dont le monde n'a pas encore été enregistré depuis attend la vérification du démarrage
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT * FROM " + this.base.table("shops") + " WHERE serveur = ? AND id NOT IN (SELECT shop_id FROM "
                        + this.base.table("migration") + " WHERE shop_id IS NOT NULL AND etat = 'FINI' AND verifie = 0)")) {
            s.setString(1, this.serveur);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    try {
                        shops.add(lire(r));
                    } catch (RuntimeException e) {
                        avertir.accept("Shop " + r.getLong("id") + " illisible, laissé de côté : " + e.getMessage());
                    }
                }
            }
        }
        return shops;
    }

    /** Un shop par son numéro, quel que soit son serveur (shop repris de ChestShop qui vient d'être fini) ; null s'il n'existe pas. */
    public Shop chargerUn(long id) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT * FROM " + this.base.table("shops") + " WHERE id = ?")) {
            s.setLong(1, id);
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? lire(r) : null;
            }
        }
    }

    private static Shop lire(ResultSet r) throws SQLException {
        String monde = r.getString("monde");
        CleBloc bloc = new CleBloc(monde, r.getInt("x"), r.getInt("y"), r.getInt("z"));
        int x2 = r.getInt("x2");
        CleBloc bloc2 = r.wasNull() ? null : new CleBloc(monde, x2, r.getInt("y2"), r.getInt("z2"));
        org.bukkit.Material conteneur = org.bukkit.Material.matchMaterial(r.getString("conteneur"));
        Shop shop = new Shop(r.getLong("id"), UUID.fromString(r.getString("proprietaire")), bloc, bloc2,
                BlockFace.valueOf(r.getString("face")), conteneur, r.getBytes("objet"), r.getString("identite"), r.getInt("lot"),
                r.getLong("prix_vente"), r.getLong("prix_rachat"), r.getInt("niveau"), r.getBoolean("en_pause"),
                r.getBoolean("filtre_entree"), r.getBoolean("sortie_bas"), Shop.Type.valueOf(r.getString("type")),
                r.getTimestamp("cree_le").getTime(), r.getTimestamp("modifie_le").getTime());
        shop.connus(r.getInt("stock_connu"), r.getInt("place_connue"));
        shop.limiteRachatChargee(r.getInt("limite_rachat"));
        String ile = r.getString("ile");
        if (ile != null) {
            try {
                shop.ile(UUID.fromString(ile));
            } catch (IllegalArgumentException e) {
                // numéro illisible : retrouvé d'après la position au démarrage
            }
        }
        shop.nettoyer();
        return shop;
    }

    /** Contenu de tous les stocks de ce serveur, en une requête (démarrage). */
    public java.util.Map<Long, byte[]> chargerTousLesStocks() throws SQLException {
        java.util.Map<Long, byte[]> stocks = new java.util.HashMap<>();
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT st.shop_id, st.contenu FROM "
                + this.base.table("stock") + " st JOIN " + this.base.table("shops") + " sh ON sh.id = st.shop_id WHERE sh.serveur = ?")) {
            s.setString(1, this.serveur);
            try (ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    stocks.put(r.getLong(1), r.getBytes(2));
                }
            }
        }
        return stocks;
    }

    /** Ces shops-là, quel que soit leur serveur (reprise au démarrage), par paquets de 500 numéros. */
    public java.util.Map<Long, Shop> chargerParNumeros(java.util.Collection<Long> ids) throws SQLException {
        java.util.Map<Long, Shop> shops = new java.util.HashMap<>();
        for (List<Long> paquet : paquets(ids)) {
            try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT * FROM " + this.base.table("shops")
                    + " WHERE id IN (" + String.join(",", java.util.Collections.nCopies(paquet.size(), "?")) + ")")) {
                for (int i = 0; i < paquet.size(); i++) {
                    s.setLong(i + 1, paquet.get(i));
                }
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        Shop shop = lire(r);
                        shops.put(shop.id(), shop);
                    }
                }
            }
        }
        return shops;
    }

    /** Le stock de ces shops-là, par paquets de 500 numéros. */
    public java.util.Map<Long, byte[]> chargerStocks(java.util.Collection<Long> ids) throws SQLException {
        java.util.Map<Long, byte[]> stocks = new java.util.HashMap<>();
        for (List<Long> paquet : paquets(ids)) {
            try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("SELECT shop_id, contenu FROM "
                    + this.base.table("stock") + " WHERE shop_id IN (" + String.join(",", java.util.Collections.nCopies(paquet.size(), "?")) + ")")) {
                for (int i = 0; i < paquet.size(); i++) {
                    s.setLong(i + 1, paquet.get(i));
                }
                try (ResultSet r = s.executeQuery()) {
                    while (r.next()) {
                        stocks.put(r.getLong(1), r.getBytes(2));
                    }
                }
            }
        }
        return stocks;
    }

    private static List<List<Long>> paquets(java.util.Collection<Long> ids) {
        List<Long> tous = new ArrayList<>(new java.util.LinkedHashSet<>(ids));
        List<List<Long>> paquets = new ArrayList<>();
        for (int i = 0; i < tous.size(); i += 500) {
            paquets.add(tous.subList(i, Math.min(tous.size(), i + 500)));
        }
        return paquets;
    }

    public byte[] chargerStock(long shopId) throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT contenu FROM " + this.base.table("stock") + " WHERE shop_id = ?")) {
            s.setLong(1, shopId);
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? r.getBytes(1) : null;
            }
        }
    }

    /** Enregistre un nouveau shop et rend son numéro (origine : NOUVEAU ou CHESTSHOP). */
    public long inserer(UUID proprietaire, CleBloc bloc, CleBloc bloc2, BlockFace face, byte[] objet, String identite,
                        int lot, long prixVente, long prixRachat, int niveau, Shop.Type type, String origine)
            throws SQLException {
        return inserer(proprietaire, null, bloc, bloc2, face, objet, identite, lot, prixVente, prixRachat, niveau, type, origine);
    }

    /** Enregistre un nouveau shop posé sur cette île (null hors d'une île) et rend son numéro. */
    public long inserer(UUID proprietaire, UUID ile, CleBloc bloc, CleBloc bloc2, BlockFace face, byte[] objet, String identite,
                        int lot, long prixVente, long prixRachat, int niveau, Shop.Type type, String origine)
            throws SQLException {
        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                + this.base.table("shops") + " (serveur, monde, x, y, z, x2, y2, z2, face, proprietaire, objet, identite, lot, "
                + "prix_vente, prix_rachat, niveau, type, origine, cree_le, modifie_le, ile) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            s.setString(1, this.serveur);
            s.setString(2, bloc.monde());
            s.setInt(3, bloc.x());
            s.setInt(4, bloc.y());
            s.setInt(5, bloc.z());
            if (bloc2 == null) {
                s.setNull(6, java.sql.Types.INTEGER);
                s.setNull(7, java.sql.Types.INTEGER);
                s.setNull(8, java.sql.Types.INTEGER);
            } else {
                s.setInt(6, bloc2.x());
                s.setInt(7, bloc2.y());
                s.setInt(8, bloc2.z());
            }
            s.setString(9, face.name());
            s.setString(10, proprietaire.toString());
            s.setBytes(11, objet);
            s.setString(12, identite);
            s.setInt(13, lot);
            s.setLong(14, prixVente);
            s.setLong(15, prixRachat);
            s.setInt(16, niveau);
            s.setString(17, type.name());
            s.setString(18, origine);
            s.setTimestamp(19, maintenant);
            s.setTimestamp(20, maintenant);
            s.setString(21, ile == null ? null : ile.toString());
            s.executeUpdate();
            try (ResultSet cles = s.getGeneratedKeys()) {
                if (!cles.next()) {
                    throw new SQLException("pas de numéro rendu pour le nouveau shop");
                }
                return cles.getLong(1);
            }
        }
    }

    /** L'île de chaque shop retrouvée d'après sa position (démarrage) : écrite une fois, un shop ne change pas d'île. */
    public void ecrireIles(java.util.Map<Long, UUID> iles) throws SQLException {
        if (iles.isEmpty()) {
            return;
        }
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("shops")
                + " SET ile = ? WHERE id = ? AND ile IS NULL")) {
            for (java.util.Map.Entry<Long, UUID> e : iles.entrySet()) {
                s.setString(1, e.getValue().toString());
                s.setLong(2, e.getKey());
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    /**
     * Les échanges notés avant que les shops aient une île la reçoivent : celle de leur shop ; avec « retires », ceux d'un
     * shop retiré depuis reçoivent celle où est aujourd'hui le joueur qui l'avait posé (« ileDuJoueur », null s'il n'en a
     * pas). Rend le nombre d'échanges complétés.
     */
    public int completerIlesDesEchanges(java.util.function.Function<UUID, UUID> ileDuJoueur, boolean retires) throws SQLException {
        String echanges = this.base.table("echanges");
        int total;
        try (Connection c = this.base.connexion()) {
            try (PreparedStatement s = c.prepareStatement("UPDATE " + echanges + " e JOIN " + this.base.table("shops")
                    + " sh ON sh.id = e.shop_id SET e.ile = sh.ile WHERE e.ile IS NULL AND sh.ile IS NOT NULL")) {
                total = s.executeUpdate();
            }
            java.util.List<String> poseurs = new java.util.ArrayList<>();
            if (!retires) {
                return total;
            }
            String sansShop = echanges + " e LEFT JOIN " + this.base.table("shops") + " sh ON sh.id = e.shop_id";
            try (PreparedStatement s = c.prepareStatement("SELECT DISTINCT e.proprietaire FROM " + sansShop
                    + " WHERE e.ile IS NULL AND sh.id IS NULL");
                 ResultSet r = s.executeQuery()) {
                while (r.next()) {
                    poseurs.add(r.getString(1));
                }
            }
            try (PreparedStatement s = c.prepareStatement("UPDATE " + sansShop + " SET e.ile = ? WHERE e.ile IS NULL AND sh.id IS NULL "
                    + "AND e.proprietaire = ?")) {
                for (String poseur : poseurs) {
                    UUID ile;
                    try {
                        ile = ileDuJoueur.apply(UUID.fromString(poseur));
                    } catch (IllegalArgumentException e) {
                        continue;
                    }
                    if (ile != null) {
                        s.setString(1, ile.toString());
                        s.setString(2, poseur);
                        total += s.executeUpdate();
                    }
                }
            }
        }
        return total;
    }

    @Override
    public void tout(java.util.Collection<InstantaneShop> shops, java.util.Collection<InstantaneStock> stocks) throws SQLException {
        sauver(shops, stocks);
    }

    @Override
    public void unShop(InstantaneShop shop) throws SQLException {
        sauver(List.of(shop), List.of());
    }

    @Override
    public void unStock(InstantaneStock stock) throws SQLException {
        sauver(List.of(), List.of(stock));
    }

    /**
     * Écrit en une transaction les shops et les stocks modifiés. Le stock d'un shop qui n'existe plus en base n'est pas
     * écrit (pas de stock orphelin après une suppression).
     */
    public void sauver(java.util.Collection<InstantaneShop> shops, java.util.Collection<InstantaneStock> stocks) throws SQLException {
        if (shops.isEmpty() && stocks.isEmpty()) {
            return;
        }
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                if (!shops.isEmpty()) {
                    try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("shops") + " SET proprietaire = ?, "
                            + "objet = ?, identite = ?, lot = ?, prix_vente = ?, prix_rachat = ?, niveau = ?, en_pause = ?, "
                            + "filtre_entree = ?, sortie_bas = ?, stock_connu = ?, place_connue = ?, modifie_le = ?, limite_rachat = ? "
                            + "WHERE id = ?")) {
                        for (InstantaneShop i : shops) {
                            s.setString(1, i.proprietaire().toString());
                            s.setBytes(2, i.objet());
                            s.setString(3, i.identite());
                            s.setInt(4, i.lot());
                            s.setLong(5, i.prixVente());
                            s.setLong(6, i.prixRachat());
                            s.setInt(7, i.niveau());
                            s.setBoolean(8, i.pause());
                            s.setBoolean(9, i.filtreEntree());
                            s.setBoolean(10, i.sortieBas());
                            s.setInt(11, i.stockConnu());
                            s.setInt(12, i.placeConnue());
                            s.setTimestamp(13, new Timestamp(i.modifieLe()));
                            s.setInt(14, i.limiteRachat());
                            s.setLong(15, i.id());
                            s.addBatch();
                        }
                        s.executeBatch();
                    }
                }
                if (!stocks.isEmpty()) {
                    try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("stock")
                            + " (shop_id, contenu, modifie_le) SELECT ?, ?, ? FROM DUAL WHERE EXISTS (SELECT 1 FROM "
                            + this.base.table("shops") + " WHERE id = ?) ON DUPLICATE KEY UPDATE contenu = VALUES(contenu), "
                            + "modifie_le = VALUES(modifie_le)")) {
                        Timestamp maintenant = new Timestamp(System.currentTimeMillis());
                        for (InstantaneStock i : stocks) {
                            s.setLong(1, i.shopId());
                            s.setBytes(2, i.contenu());
                            s.setTimestamp(3, maintenant);
                            s.setLong(4, i.shopId());
                            s.addBatch();
                        }
                        s.executeBatch();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /**
     * Ferme un shop en une transaction : ce qui revient au propriétaire (stock, Coffre boutique) est d'abord mis de côté
     * dans les retours, puis le shop et son stock sont supprimés. Un arrêt du serveur à n'importe quel moment ne peut
     * ni dupliquer ni perdre d'objets : soit le shop existe encore avec son stock, soit les objets attendent dans les
     * retours. Rend le numéro du retour.
     */
    public long fermer(long shopId, java.util.UUID proprietaire, byte[] rendu, String raison) throws SQLException {
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                long retour;
                try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("retours")
                        + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    s.setString(1, proprietaire.toString());
                    s.setBytes(2, rendu);
                    s.setString(3, raison);
                    s.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
                    s.executeUpdate();
                    try (ResultSet cles = s.getGeneratedKeys()) {
                        if (!cles.next()) {
                            throw new SQLException("pas de numéro rendu pour le retour");
                        }
                        retour = cles.getLong(1);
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
                c.commit();
                return retour;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /**
     * Change l'objet d'un shop en une transaction : l'ancien stock (s'il y en a) est mis de côté dans les retours du
     * propriétaire, le shop prend son nouvel objet, son lot et ses prix (sans limite de rachat) et son stock repart
     * vide. Un arrêt à n'importe quel moment ne duplique ni ne perd rien. Rend le numéro du retour (0 sans stock).
     */
    public long changerObjet(long shopId, java.util.UUID proprietaire, byte[] rendu, String raison, byte[] objet, String identite,
                             int lot, long prixVente, long prixRachat) throws SQLException {
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                long retour = 0;
                if (rendu != null) {
                    try (PreparedStatement s = c.prepareStatement("INSERT INTO " + this.base.table("retours")
                            + " (proprietaire, contenu, raison, cree_le) VALUES (?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                        s.setString(1, proprietaire.toString());
                        s.setBytes(2, rendu);
                        s.setString(3, raison);
                        s.setTimestamp(4, new Timestamp(System.currentTimeMillis()));
                        s.executeUpdate();
                        try (ResultSet cles = s.getGeneratedKeys()) {
                            if (!cles.next()) {
                                throw new SQLException("pas de numéro rendu pour le retour");
                            }
                            retour = cles.getLong(1);
                        }
                    }
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE " + this.base.table("shops") + " SET objet = ?, identite = ?, "
                        + "lot = ?, prix_vente = ?, prix_rachat = ?, limite_rachat = -1, stock_connu = 0, modifie_le = ? WHERE id = ?")) {
                    s.setBytes(1, objet);
                    s.setString(2, identite);
                    s.setInt(3, lot);
                    s.setLong(4, prixVente);
                    s.setLong(5, prixRachat);
                    s.setTimestamp(6, new Timestamp(System.currentTimeMillis()));
                    s.setLong(7, shopId);
                    if (s.executeUpdate() != 1) {
                        throw new SQLException("shop " + shopId + " absent de la base");
                    }
                }
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("stock") + " WHERE shop_id = ?")) {
                    s.setLong(1, shopId);
                    s.executeUpdate();
                }
                c.commit();
                return retour;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /** Supprime un shop et son stock en une transaction. */
    public void supprimer(long shopId) throws SQLException {
        try (Connection c = this.base.connexion()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("stock") + " WHERE shop_id = ?")) {
                    s.setLong(1, shopId);
                    s.executeUpdate();
                }
                try (PreparedStatement s = c.prepareStatement("DELETE FROM " + this.base.table("shops") + " WHERE id = ?")) {
                    s.setLong(1, shopId);
                    s.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }
}
