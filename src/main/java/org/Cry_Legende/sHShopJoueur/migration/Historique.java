package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Les échanges des derniers jours de ChestShop.log rejoignent l'historique des shops repris (classement « Shops joueurs »
 * dès le premier jour, « Historique » de Mes shops). Une seule fois : un fichier marque que c'est fait.
 */
final class Historique {

    private final SHShopJoueur plugin;
    private final DepotMigration depot;

    Historique(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    void importer() {
        ReglagesMigration r = this.plugin.reglagesMigration();
        Path fait = this.plugin.getDataFolder().toPath().resolve("migration").resolve("historique.fait");
        Path journal = Path.of(r.journal());
        if (r.historiqueJours() == 0 || Files.exists(fait) || !Files.isRegularFile(journal)) {
            return;
        }
        this.plugin.arrierePlan().execute(() -> {
            try {
                Map<CleBloc, Long> shops = this.depot.shopsParPancarte();
                LocalDateTime depuis = LocalDateTime.now().minusDays(r.historiqueJours());
                List<JournalChestShop.Echange> echanges = new ArrayList<>();
                try (Stream<String> lignes = Files.lines(journal, StandardCharsets.UTF_8)) {
                    lignes.forEach(ligne -> {
                        if (JournalChestShop.lire(ligne) instanceof JournalChestShop.Echange e && e.quand().isAfter(depuis)
                                && shops.containsKey(e.lieu())) {
                            echanges.add(e);
                        }
                    });
                }
                // les noms des clients en UUID par les comptes de ChestShop, sur le fil du serveur
                this.plugin.surLeFilDuServeur(() -> {
                    Map<String, UUID> clients = new HashMap<>();
                    for (JournalChestShop.Echange e : echanges) {
                        UUID client = clients.computeIfAbsent(e.client(), LienChestShop::uuid);
                        if (client != null && !this.plugin.noms().connu(client)) {
                            this.plugin.noms().vu(client, e.client());
                        }
                    }
                    this.plugin.arrierePlan().execute(() -> ecrire(echanges, shops, clients, fait));
                });
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : historique non repris", e);
            }
        });
    }

    private void ecrire(List<JournalChestShop.Echange> echanges, Map<CleBloc, Long> shops, Map<String, UUID> clients, Path fait) {
        int ecrits = 0;
        try (Connection c = this.plugin.base().connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                + this.plugin.base().table("echanges") + " (ts, serveur, shop_id, client, proprietaire, sens, objets, prix, identite, nom, lu) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,1)")) {
            for (JournalChestShop.Echange e : echanges) {
                UUID client = clients.get(e.client());
                Shop shop = this.plugin.registre().parId(shops.get(e.lieu())).orElse(null);
                if (client == null || shop == null) {
                    continue;
                }
                s.setTimestamp(1, Timestamp.from(e.quand().atZone(ZoneId.systemDefault()).toInstant()));
                s.setString(2, this.plugin.settings().serveur());
                s.setLong(3, shop.id());
                s.setString(4, client.toString());
                s.setString(5, shop.proprietaire().toString());
                s.setString(6, e.achat() ? "achat" : "vente");
                s.setInt(7, e.objets());
                s.setLong(8, e.prix());
                s.setString(9, shop.identite());
                s.setString(10, this.plugin.nomObjet(shop));
                s.addBatch();
                if (++ecrits % 500 == 0) {
                    s.executeBatch();
                }
            }
            s.executeBatch();
            Files.createDirectories(fait.getParent());
            Files.writeString(fait, ecrits + " échanges repris le " + LocalDateTime.now() + "\n");
            this.plugin.getLogger().info("Reprise ChestShop : " + ecrits + " échanges repris dans l'historique");
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : historique non repris", e);
        }
    }
}
