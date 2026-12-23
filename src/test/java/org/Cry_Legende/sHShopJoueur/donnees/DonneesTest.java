package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DonneesTest {

    @Test
    void douzeTablesAvecLePrefixe() {
        List<String> schema = BaseDeDonnees.schema("test_");
        assertEquals(12, schema.size());
        for (String requete : schema) {
            assertTrue(requete.startsWith("CREATE TABLE IF NOT EXISTS test_"), requete);
        }
        assertTrue(schema.getFirst().contains("test_shops"));
    }

    /**
     * Toutes les tables avec le même jeu de caractères écrit : une table « nue » prend la collation par défaut de la base
     * (utf8mb4_unicode_ci pour Opale), les autres celle du jeu de caractères (general_ci), et une jointure entre deux
     * colonnes de texte des deux finit en « Illegal mix of collations » (incident SHCoffres du 30/11).
     */
    @Test
    void toutesLesTablesOntLeMemeJeuDeCaracteres() {
        for (String requete : BaseDeDonnees.schema("p_")) {
            assertTrue(requete.endsWith(" CHARACTER SET utf8mb4"), requete);
        }
    }

    /** Une requête bloquée (disque plein…) finit en erreur au lieu de retenir l'arrêt du serveur pour toujours. */
    @Test
    void lesRequetesOntUneLimiteDeTemps() {
        String url = BaseDeDonnees.url(new org.Cry_Legende.sHShopJoueur.Settings.BaseConfig("127.0.0.1", 3306, "Opale",
                "Serveur", "x", "shopjoueur_"));
        assertTrue(url.startsWith("jdbc:mariadb://127.0.0.1:3306/Opale?"), url);
        assertTrue(url.contains("socketTimeout=30000"), url);
    }

    /** Une ligne par pancarte ChestShop reprise (ou laissée), retrouvée par son lieu ; l'état dit où en est la reprise. */
    @Test
    void laTableDeLaReprise() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_migration ")).findFirst().orElseThrow();
        assertTrue(table.contains("UNIQUE KEY lieu (serveur, monde, x, y, z)"), table);
        assertTrue(table.contains("etat VARCHAR(12) NOT NULL"), table);
        assertTrue(table.contains("empreinte CHAR(40)"), table);
        // un shop fini n'est sûr qu'une fois le monde enregistré : un arrêt brutal avant remet le coffre plein sur le disque
        assertTrue(table.contains("verifie TINYINT NOT NULL DEFAULT 0"), table);
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_migration ADD COLUMN IF NOT EXISTS verifie TINYINT")));
    }

    /** Une reprise défaite retire ses objets à récupérer : la ligne garde leur numéro, aussi sur une table déjà créée. */
    @Test
    void laRepriseConnaitSesObjetsARecuperer() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_migration ")).findFirst().orElseThrow();
        assertTrue(table.contains("retour_id BIGINT NULL"), table);
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_migration ADD COLUMN IF NOT EXISTS retour_id BIGINT NULL")));
    }

    /**
     * Un coffre double devient un coffre simple : la ligne de reprise garde l'autre moitié et l'empreinte de chaque moitié
     * (deux chunks enregistrés à des moments différents se jugent chacun), aussi sur une table déjà créée.
     */
    @Test
    void laRepriseConnaitLAutreMoitie() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_migration ")).findFirst().orElseThrow();
        assertTrue(table.contains("x2 INT NULL, y2 INT NULL, z2 INT NULL"), table);
        assertTrue(table.contains("empreinte2 CHAR(40) NULL"), table);
        for (String colonne : new String[]{"x2 INT NULL", "y2 INT NULL", "z2 INT NULL", "empreinte2 CHAR(40) NULL"}) {
            assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                    .anyMatch(r -> r.startsWith("ALTER TABLE p_migration ADD COLUMN IF NOT EXISTS " + colonne)), colonne);
        }
    }

    /**
     * Ce qui tenait sur la moitié retirée (cadres, pancartes) part aux objets à récupérer : la ligne en garde le nombre pour
     * le dire au propriétaire, aussi sur une table déjà créée.
     */
    @Test
    void laRepriseCompteCeQuiEtaitAccroche() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_migration ")).findFirst().orElseThrow();
        assertTrue(table.contains("objets_accroches INT NOT NULL DEFAULT 0"), table);
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_migration ADD COLUMN IF NOT EXISTS objets_accroches INT NOT NULL DEFAULT 0")));
    }

    /**
     * Ce qui a déjà été rendu (cadre par son identifiant, bloc par sa place) est noté avec les objets à récupérer, dans la
     * même transaction : revenu avec le monde après un arrêt brutal, il est retiré sans être rendu une seconde fois.
     */
    @Test
    void laRepriseSaitCeQuiADejaEteRendu() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_migration ")).findFirst().orElseThrow();
        assertTrue(table.contains("accroches_traces MEDIUMTEXT NULL"), table);
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_migration ADD COLUMN IF NOT EXISTS accroches_traces MEDIUMTEXT NULL")));
        assertEquals(java.util.Set.of(), DepotMigration.traces(null));
        assertEquals(java.util.Set.of(), DepotMigration.traces(""));
        assertEquals(java.util.Set.of("e:8f2c", "b:1,64,-3,WALL_TORCH"), DepotMigration.traces("e:8f2c;b:1,64,-3,WALL_TORCH"));
    }

    /** Les Coffres boutique posés pas encore réglés, avec leur place : leur étiquette revient après un redémarrage. */
    @Test
    void lesCoffresPasEncoreReglesSontGardes() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_attente ")).findFirst().orElseThrow();
        assertTrue(table.contains("PRIMARY KEY (serveur, monde, x, y, z)"), table);
        assertTrue(table.contains("proprietaire CHAR(36) NOT NULL") && table.contains("niveau TINYINT NOT NULL")
                && table.contains("face VARCHAR(16) NOT NULL"), table);
    }

    /** « Prévenez-moi » : une alerte par joueur et par objet, avec l'objet lui-même (aucun shop ne l'a forcément). */
    @Test
    void lesAlertesSontGardees() {
        String table = BaseDeDonnees.schema("p_").stream().filter(r -> r.contains("p_alertes ")).findFirst().orElseThrow();
        assertTrue(table.contains("PRIMARY KEY (serveur, joueur, identite)"), table);
        assertTrue(table.contains("identite VARCHAR(190) NOT NULL") && table.contains("objet MEDIUMBLOB NOT NULL"), table);
    }

    /** Ce que le shop rachète encore (-1 : sans limite) est gardé avec lui, aussi sur une table déjà créée. */
    @Test
    void laLimiteDeRachatEstEnregistree() {
        assertTrue(BaseDeDonnees.schema("p_").getFirst().contains("limite_rachat INT NOT NULL DEFAULT -1"));
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_shops ADD COLUMN IF NOT EXISTS limite_rachat INT NOT NULL DEFAULT -1")));
    }

    /** Coffre, coffre piégé ou tonneau (shops repris de ChestShop) : la colonne existe aussi sur une table déjà créée. */
    @Test
    void leConteneurDuShopEstEnregistre() {
        assertTrue(BaseDeDonnees.schema("p_").getFirst().contains("conteneur VARCHAR(16) NOT NULL DEFAULT 'CHEST'"));
        assertTrue(BaseDeDonnees.misesAJour("p_").stream()
                .anyMatch(r -> r.startsWith("ALTER TABLE p_shops ADD COLUMN IF NOT EXISTS conteneur VARCHAR(16)")));
    }

    @Test
    void lePremierCoteDUnCoffreTientDansLaColonne() {
        assertTrue(BaseDeDonnees.schema("p_").getFirst().contains("face VARCHAR(16)"));
    }

    @Test
    void ligneDuJournalPourUnAchat() {
        long ts = LocalDateTime.of(2026, 12, 8, 14, 3, 22).atZone(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli();
        Journal.Echange e = new Journal.Echange(ts, "opale", 1532, UUID.randomUUID(), "Fenoow", UUID.randomUUID(), "Île de Monfleur",
                true, 64, 100_000, "exact|minecraft:dirt|x", "Terre", new CleBloc("superiorworld", 12, 64, -88), false, UUID.randomUUID());
        assertEquals("2026/12/08 14:03:22 Fenoow a acheté 64 Terre pour 1 000 à Île de Monfleur [superiorworld] 12, 64, -88 (shop 1532)",
                Journal.ligne(e));
    }

    @Test
    void ligneDuJournalPourUneVente() {
        long ts = LocalDateTime.of(2026, 1, 2, 3, 4, 5).atZone(ZoneId.of("Europe/Paris")).toInstant().toEpochMilli();
        Journal.Echange e = new Journal.Echange(ts, "opale", 7, UUID.randomUUID(), "titi8787", UUID.randomUUID(), "LeyTV88",
                false, 1, 8_500_000, "lucky-blocks|minecraft:player_head|yellow", "LuckyBlock Jaune",
                new CleBloc("superiorworld", 18034, 97, 42046), true, null);
        assertEquals("2026/01/02 03:04:05 titi8787 a vendu 1 LuckyBlock Jaune pour 85 000 à LeyTV88 [superiorworld] 18034, 97, 42046 (shop 7)",
                Journal.ligne(e));
    }
}
