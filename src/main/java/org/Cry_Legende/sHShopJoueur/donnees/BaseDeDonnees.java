package org.Cry_Legende.sHShopJoueur.donnees;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.Cry_Legende.sHShopJoueur.Settings;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/** Connexion MariaDB du plugin (petit pool) et création des tables au démarrage. */
public final class BaseDeDonnees implements AutoCloseable {

    private final HikariDataSource source;
    private final String prefixe;

    private BaseDeDonnees(HikariDataSource source, String prefixe) {
        this.source = source;
        this.prefixe = prefixe;
    }

    public static BaseDeDonnees ouvrir(Settings.BaseConfig config) {
        HikariConfig hikari = new HikariConfig();
        // Sans pilote nommé, Hikari ne trouve que celui qu'un autre plugin a déjà enregistré
        hikari.setDriverClassName("org.mariadb.jdbc.Driver");
        hikari.setJdbcUrl(url(config));
        hikari.setUsername(config.utilisateur());
        hikari.setPassword(config.motDePasse());
        hikari.setPoolName("SHShopJoueur");
        hikari.setMinimumIdle(1);
        hikari.setMaximumPoolSize(3);
        hikari.setConnectionTimeout(5_000);
        return new BaseDeDonnees(new HikariDataSource(hikari), config.prefixe());
    }

    /** Adresse de la base ; une requête bloquée (disque plein…) finit en erreur après 30 s au lieu d'attendre toujours. */
    static String url(Settings.BaseConfig config) {
        return "jdbc:mariadb://" + config.hote() + ":" + config.port() + "/" + config.nom()
                + "?useUnicode=true&characterEncoding=utf8&socketTimeout=30000";
    }

    public Connection connexion() throws SQLException {
        return this.source.getConnection();
    }

    public String table(String nom) {
        return this.prefixe + nom;
    }

    public void creerTables() throws SQLException {
        try (Connection c = connexion(); Statement s = c.createStatement()) {
            for (String requete : schema(this.prefixe)) {
                s.execute(requete);
            }
            for (String requete : misesAJour(this.prefixe)) {
                s.execute(requete);
            }
        }
    }

    @Override
    public void close() {
        this.source.close();
    }

    /** Colonnes ajoutées après la création des premières tables (sans effet si elles existent). */
    static List<String> misesAJour(String p) {
        return List.of("ALTER TABLE " + p + "shops ADD COLUMN IF NOT EXISTS conteneur VARCHAR(16) NOT NULL DEFAULT 'CHEST' AFTER face",
                "ALTER TABLE " + p + "shops ADD COLUMN IF NOT EXISTS limite_rachat INT NOT NULL DEFAULT -1 AFTER prix_rachat",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS verifie TINYINT NOT NULL DEFAULT 0 AFTER annonce",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS retour_id BIGINT NULL AFTER shop_id",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS x2 INT NULL AFTER z",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS y2 INT NULL AFTER x2",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS z2 INT NULL AFTER y2",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS empreinte2 CHAR(40) NULL AFTER empreinte",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS objets_accroches INT NOT NULL DEFAULT 0 AFTER objets_retour",
                "ALTER TABLE " + p + "migration ADD COLUMN IF NOT EXISTS accroches_traces MEDIUMTEXT NULL AFTER objets_accroches",
                "ALTER TABLE " + p + "reglages ADD COLUMN IF NOT EXISTS notifs_visites TINYINT NOT NULL DEFAULT 1 AFTER resume_connexion",
                // un shop appartient à l'île où il est posé ; ses échanges la gardent
                "ALTER TABLE " + p + "shops ADD COLUMN IF NOT EXISTS ile CHAR(36) NULL AFTER proprietaire",
                "ALTER TABLE " + p + "shops ADD INDEX IF NOT EXISTS ile (ile)",
                "ALTER TABLE " + p + "echanges ADD COLUMN IF NOT EXISTS ile CHAR(36) NULL AFTER proprietaire",
                "ALTER TABLE " + p + "echanges ADD INDEX IF NOT EXISTS ile_ts (ile, ts)",
                // résumé de l'absence, par joueur : les échanges des shops de son île depuis ce moment
                "ALTER TABLE " + p + "reglages ADD COLUMN IF NOT EXISTS resume_depuis DATETIME(3) NULL AFTER derniere_connexion");
    }

    /** Les tables du plugin, préfixe compris. */
    static List<String> schema(String p) {
        return List.of(
                "CREATE TABLE IF NOT EXISTS " + p + "shops (id BIGINT AUTO_INCREMENT PRIMARY KEY, serveur VARCHAR(32) NOT NULL, "
                        + "monde VARCHAR(64) NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, x2 INT NULL, y2 INT NULL, "
                        + "z2 INT NULL, face VARCHAR(16) NOT NULL, conteneur VARCHAR(16) NOT NULL DEFAULT 'CHEST', "
                        + "proprietaire CHAR(36) NOT NULL, objet MEDIUMBLOB NOT NULL, "
                        + "identite VARCHAR(190) NOT NULL, lot INT NOT NULL, prix_vente BIGINT NOT NULL, prix_rachat BIGINT NOT NULL, "
                        + "limite_rachat INT NOT NULL DEFAULT -1, "
                        + "niveau TINYINT NOT NULL, en_pause TINYINT NOT NULL DEFAULT 0, filtre_entree TINYINT NOT NULL DEFAULT 0, "
                        + "sortie_bas TINYINT NOT NULL DEFAULT 0, type VARCHAR(16) NOT NULL DEFAULT 'JOUEUR', "
                        + "origine VARCHAR(16) NOT NULL DEFAULT 'NOUVEAU', stock_connu INT NOT NULL DEFAULT 0, "
                        + "place_connue INT NOT NULL DEFAULT 0, cree_le DATETIME NOT NULL, modifie_le DATETIME NOT NULL, "
                        + "UNIQUE KEY bloc (serveur, monde, x, y, z), KEY proprietaire (proprietaire), KEY identite (identite)) "
                        + "CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "stock (shop_id BIGINT PRIMARY KEY, contenu MEDIUMBLOB NOT NULL, "
                        + "modifie_le DATETIME NOT NULL) CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "echanges (id BIGINT AUTO_INCREMENT PRIMARY KEY, ts DATETIME(3) NOT NULL, "
                        + "serveur VARCHAR(32) NOT NULL, shop_id BIGINT NOT NULL, client CHAR(36) NOT NULL, proprietaire CHAR(36) NOT NULL, "
                        + "sens VARCHAR(8) NOT NULL, objets INT NOT NULL, prix BIGINT NOT NULL, identite VARCHAR(190) NOT NULL, "
                        + "nom VARCHAR(190) NOT NULL, lu TINYINT NOT NULL DEFAULT 0, KEY proprio_ts (proprietaire, ts), "
                        + "KEY identite_ts (identite, ts)) CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "mouvements (id BIGINT AUTO_INCREMENT PRIMARY KEY, ts DATETIME(3) NOT NULL, "
                        + "shop_id BIGINT NOT NULL, joueur CHAR(36) NULL, sens VARCHAR(12) NOT NULL, identite VARCHAR(190) NOT NULL, "
                        + "objets INT NOT NULL, KEY shop_ts (shop_id, ts)) CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "retours (id BIGINT AUTO_INCREMENT PRIMARY KEY, proprietaire CHAR(36) NOT NULL, "
                        + "contenu MEDIUMBLOB NOT NULL, raison VARCHAR(32) NOT NULL, cree_le DATETIME NOT NULL, "
                        + "KEY proprietaire (proprietaire)) CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "reglages (joueur CHAR(36) PRIMARY KEY, notifs_direct TINYINT NOT NULL DEFAULT 1, "
                        + "alerte_stock TINYINT NOT NULL DEFAULT 1, resume_connexion TINYINT NOT NULL DEFAULT 1, "
                        + "derniere_connexion DATETIME NULL) CHARACTER SET utf8mb4",
                "CREATE TABLE IF NOT EXISTS " + p + "noms (uuid CHAR(36) PRIMARY KEY, nom VARCHAR(16) NOT NULL, "
                        + "vu_le DATETIME NOT NULL) CHARACTER SET utf8mb4",
                // arrivées devant un shop par « Shops joueurs » (une par joueur et par demi-heure)
                "CREATE TABLE IF NOT EXISTS " + p + "visites (id BIGINT AUTO_INCREMENT PRIMARY KEY, serveur VARCHAR(32) NOT NULL, "
                        + "shop_id BIGINT NOT NULL, joueur CHAR(36) NOT NULL, ts DATETIME(3) NOT NULL, KEY shop_ts (shop_id, ts)) "
                        + "CHARACTER SET utf8mb4",
                // joueurs qui ont déjà eu un Coffre boutique : leur premier n'est plus offert (coffre.premier-offert)
                "CREATE TABLE IF NOT EXISTS " + p + "premiers_coffres (serveur VARCHAR(32) NOT NULL, joueur CHAR(36) NOT NULL, "
                        + "offert TINYINT NOT NULL DEFAULT 0, le DATETIME NOT NULL, PRIMARY KEY (serveur, joueur)) "
                        + "CHARACTER SET utf8mb4",
                // « Prévenez-moi » : un joueur attend qu'un shop vende cet objet (effacée dès qu'elle a servi)
                "CREATE TABLE IF NOT EXISTS " + p + "alertes (serveur VARCHAR(32) NOT NULL, joueur CHAR(36) NOT NULL, "
                        + "identite VARCHAR(190) NOT NULL, objet MEDIUMBLOB NOT NULL, posee_le DATETIME NOT NULL, "
                        + "PRIMARY KEY (serveur, joueur, identite)) CHARACTER SET utf8mb4",
                // Coffres boutique posés pas encore réglés (leur étiquette revient après un redémarrage)
                "CREATE TABLE IF NOT EXISTS " + p + "attente (serveur VARCHAR(32) NOT NULL, monde VARCHAR(64) NOT NULL, "
                        + "x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, proprietaire CHAR(36) NOT NULL, niveau TINYINT NOT NULL, "
                        + "face VARCHAR(16) NOT NULL, pose_le DATETIME NOT NULL, PRIMARY KEY (serveur, monde, x, y, z)) "
                        + "CHARACTER SET utf8mb4",
                // reprise des shops ChestShop : une ligne par pancarte (son lieu), et où en est sa reprise
                "CREATE TABLE IF NOT EXISTS " + p + "migration (id BIGINT AUTO_INCREMENT PRIMARY KEY, serveur VARCHAR(32) NOT NULL, "
                        + "monde VARCHAR(64) NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, x2 INT NULL, y2 INT NULL, z2 INT NULL, "
                        + "shop_id BIGINT NULL, "
                        + "retour_id BIGINT NULL, etat VARCHAR(12) NOT NULL, raison VARCHAR(32) NULL, proprietaire CHAR(36) NULL, objet VARCHAR(64) NULL, "
                        + "empreinte CHAR(40) NULL, empreinte2 CHAR(40) NULL, objets_avant INT NOT NULL DEFAULT 0, objets_stock INT NOT NULL DEFAULT 0, "
                        + "objets_retour INT NOT NULL DEFAULT 0, objets_accroches INT NOT NULL DEFAULT 0, accroches_traces MEDIUMTEXT NULL, "
                        + "pancarte MEDIUMTEXT NULL, "
                        + "annonce TINYINT NOT NULL DEFAULT 0, "
                        + "verifie TINYINT NOT NULL DEFAULT 0, "
                        + "cree_le DATETIME NOT NULL, modifie_le DATETIME NOT NULL, UNIQUE KEY lieu (serveur, monde, x, y, z), "
                        + "KEY proprietaire (proprietaire), KEY etat (etat)) CHARACTER SET utf8mb4");
    }
}
