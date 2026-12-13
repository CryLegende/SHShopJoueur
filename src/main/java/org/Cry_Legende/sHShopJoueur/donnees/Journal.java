package org.Cry_Legende.sHShopJoueur.donnees;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.prix.Prix;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Journal des échanges : une ligne lisible par échange dans ventes.log (même ordre que l'ancien ChestShop.log, pour
 * les recherches du staff) et une ligne dans la table des échanges. Le fichier et la base ont chacun leur fil : une
 * base lente ne retarde jamais ventes.log, qui reste complet même à l'arrêt.
 */
public final class Journal implements AutoCloseable {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss")
            .withZone(ZoneId.of("Europe/Paris"));

    /**
     * Un échange terminé. « achat » : le client a acheté au shop ; sinon il lui a vendu. Prix en centimes. « proprietaire » :
     * qui a posé le shop ; « nomShop » : le nom de son île (ou de qui l'a posé, hors d'une île) ; « ile » : son île, null
     * hors d'une île. « lu » : qui a posé le shop était connecté.
     */
    public record Echange(long ts, String serveur, long shopId, UUID client, String nomClient, UUID proprietaire,
                          String nomShop, boolean achat, int objets, long prix, String identite, String nomObjet,
                          CleBloc bloc, boolean lu, UUID ile) {
    }

    private final File fichier;
    private final BaseDeDonnees base;
    private final Logger logger;
    private final ExecutorService filFichier = fil("SHShopJoueur-journal");
    private final ExecutorService filBase = fil("SHShopJoueur-journal-base");

    private static ExecutorService fil(String nom) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, nom);
            t.setDaemon(true);
            return t;
        });
    }

    public Journal(File fichier, BaseDeDonnees base, Logger logger) {
        this.fichier = fichier;
        this.base = base;
        this.logger = logger;
    }

    /** « 2026/12/08 14:03:22 Fenoow a acheté 64 Terre pour 1 000 à Monfleur [superiorworld] 12, 64, -88 (shop 1532) » */
    static String ligne(Echange e) {
        return DATE.format(Instant.ofEpochMilli(e.ts())) + ' ' + e.nomClient() + (e.achat() ? " a acheté " : " a vendu ")
                + e.objets() + ' ' + e.nomObjet() + " pour " + Prix.ecrire(e.prix()) + " à " + e.nomShop()
                + " [" + e.bloc().monde() + "] " + e.bloc().x() + ", " + e.bloc().y() + ", " + e.bloc().z()
                + " (shop " + e.shopId() + ")";
    }

    public void echange(Echange e) {
        String ligne = ligne(e);
        this.filFichier.execute(() -> ecrireFichier(ligne));
        if (this.base == null) {
            return;
        }
        this.filBase.execute(() -> {
            try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                    + this.base.table("echanges") + " (ts, serveur, shop_id, client, proprietaire, sens, objets, prix, "
                    + "identite, nom, lu, ile) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)")) {
                s.setTimestamp(1, new Timestamp(e.ts()));
                s.setString(2, e.serveur());
                s.setLong(3, e.shopId());
                s.setString(4, e.client().toString());
                s.setString(5, e.proprietaire().toString());
                s.setString(6, e.achat() ? "achat" : "vente");
                s.setInt(7, e.objets());
                s.setLong(8, e.prix());
                s.setString(9, tronquer(e.identite()));
                s.setString(10, tronquer(e.nomObjet()));
                s.setBoolean(11, e.lu());
                s.setString(12, e.ile() == null ? null : e.ile().toString());
                s.executeUpdate();
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Échange non noté en base (il reste dans ventes.log) : " + ex.getMessage());
            }
        });
    }

    /** Objets rangés dans un stock ou retirés (« depot », « retrait », « entonnoir »), pour les enquêtes du staff. */
    public void mouvement(long shopId, UUID joueur, String sens, String identite, int objets) {
        if (this.base == null) {
            return;
        }
        long ts = System.currentTimeMillis();
        this.filBase.execute(() -> {
            try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                    + this.base.table("mouvements") + " (ts, shop_id, joueur, sens, identite, objets) VALUES (?,?,?,?,?,?)")) {
                s.setTimestamp(1, new Timestamp(ts));
                s.setLong(2, shopId);
                s.setString(3, joueur == null ? null : joueur.toString());
                s.setString(4, sens);
                s.setString(5, tronquer(identite));
                s.setInt(6, objets);
                s.executeUpdate();
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Mouvement de stock non noté : " + ex.getMessage());
            }
        });
    }

    private void ecrireFichier(String ligne) {
        try (BufferedWriter w = Files.newBufferedWriter(this.fichier.toPath(), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            w.write(ligne);
            w.newLine();
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "ventes.log illisible : " + ex.getMessage());
        }
    }

    private static String tronquer(String texte) {
        return texte.length() <= 190 ? texte : texte.substring(0, 190);
    }

    /** Termine les écritures en attente (arrêt du serveur) : ventes.log d'abord, puis la base. */
    @Override
    public void close() {
        this.filFichier.shutdown();
        this.filBase.shutdown();
        try {
            if (!this.filFichier.awaitTermination(10, TimeUnit.SECONDS)) {
                this.logger.warning("Journal : lignes de ventes.log encore en attente à l'arrêt.");
            }
            if (!this.filBase.awaitTermination(10, TimeUnit.SECONDS)) {
                this.logger.warning("Journal : échanges encore en attente d'écriture en base à l'arrêt (ils sont dans ventes.log).");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
