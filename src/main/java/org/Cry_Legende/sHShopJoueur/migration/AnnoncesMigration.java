package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Ce que la reprise des shops ChestShop a fait, dit une fois à chaque propriétaire (à sa connexion, ou tout de suite s'il
 * est là) ; et le rapport du staff, une ligne par pancarte.
 */
public final class AnnoncesMigration implements Listener {

    private static final long DELAI_CONNEXION_TICKS = 80;

    private final SHShopJoueur plugin;
    private final DepotMigration depot;

    public AnnoncesMigration(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> annoncer(joueur), DELAI_CONNEXION_TICKS);
    }

    public void annoncerAuxPresents() {
        for (Player joueur : this.plugin.getServer().getOnlinePlayers()) {
            annoncer(joueur);
        }
    }

    private void annoncer(Player joueur) {
        if (!joueur.isOnline()) {
            return;
        }
        UUID id = joueur.getUniqueId();
        this.plugin.arrierePlan().execute(() -> {
            List<DepotMigration.Ligne> lignes;
            try {
                lignes = this.depot.aAnnoncer(id);
            } catch (Exception e) {
                return;
            }
            if (lignes.isEmpty()) {
                return;
            }
            this.plugin.surLeFilDuServeur(() -> {
                if (!joueur.isOnline()) {
                    return;
                }
                envoyer(joueur, lignes);
                // seulement les lignes dites : une reprise notée entre-temps sera annoncée à son tour
                List<Long> dites = lignes.stream().map(DepotMigration.Ligne::id).toList();
                this.plugin.arrierePlan().execute(() -> {
                    try {
                        this.depot.annoncees(dites);
                    } catch (Exception e) {
                        this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : annonce à " + joueur.getName() + " non notée", e);
                    }
                });
            });
        });
    }

    private void envoyer(Player joueur, List<DepotMigration.Ligne> lignes) {
        Messages m = this.plugin.messages();
        long repris = lignes.stream().filter(l -> l.etat() == DepotMigration.Etat.FINI).count();
        boolean retours = lignes.stream().anyMatch(l -> l.retour() > 0);
        m.envoyer(joueur, "info.migration.titre");
        if (repris > 0) {
            m.envoyer(joueur, m.accord("info.migration.repris", repris), Map.of("n", String.valueOf(repris)));
        }
        for (DepotMigration.Ligne l : lignes) {
            if (DepotMigration.RAISON_FUSIONNE.equals(l.raison())) {
                // pancarte du même objet sur le même coffre : elle fait partie du shop repris
                continue;
            }
            Map<String, String> v = Map.of("objet", l.objet() == null ? "?" : l.objet(), "x", String.valueOf(l.panneau().x()),
                    "y", String.valueOf(l.panneau().y()), "z", String.valueOf(l.panneau().z()),
                    "raison", m.brut("info.migration.raisons." + (l.raison() == null ? "autre" : l.raison()), Map.of()));
            switch (l.etat()) {
                case DOUTE -> m.envoyer(joueur, "info.migration.doute", v);
                case INERTE, ECHEC -> m.envoyer(joueur, "info.migration.laisse", v);
                case FINI -> {
                    if (DepotMigration.RAISON_ENTONNOIR.equals(l.raison())) {
                        // coffre double devenu simple : un entonnoir contre la moitié retirée ne touche plus le shop
                        m.envoyer(joueur, "info.migration.entonnoir", v);
                    }
                }
                default -> {
                }
            }
        }
        if (retours) {
            m.envoyer(joueur, "info.migration.retours");
        }
        if (lignes.stream().anyMatch(l -> l.accroches() > 0)) {
            // cadres, pancartes, torches qui tenaient sur une moitié retirée ou un tonneau devenu coffre
            m.envoyer(joueur, "info.migration.accroches");
        }
    }

    /** Le chemin du rapport depuis le dossier du serveur (dossier du plugin relatif ou absolu). */
    static String cheminAffiche(Path fichier) {
        Path racine = Path.of("").toAbsolutePath();
        Path absolu = fichier.toAbsolutePath().normalize();
        return absolu.startsWith(racine) ? racine.relativize(absolu).toString() : absolu.toString();
    }

    /** Rapport complet dans plugins/SHShopJoueur/migration/rapport-….txt ; qui (peut être null) reçoit le chemin et les comptes. */
    public void rapport(CommandSender qui) {
        this.plugin.arrierePlan().execute(() -> {
            try {
                List<DepotMigration.Ligne> lignes = this.depot.toutes();
                Map<DepotMigration.Etat, Integer> comptes = new EnumMap<>(DepotMigration.Etat.class);
                StringBuilder texte = new StringBuilder("etat\traison\tmonde\tx\ty\tz\tproprietaire\tobjet\tavant\tstock\tretour\tshop\taccroches\n");
                for (DepotMigration.Ligne l : lignes) {
                    comptes.merge(l.etat(), 1, Integer::sum);
                    texte.append(l.etat()).append('\t').append(l.raison() == null ? "" : l.raison()).append('\t')
                            .append(l.panneau().monde()).append('\t').append(l.panneau().x()).append('\t').append(l.panneau().y())
                            .append('\t').append(l.panneau().z()).append('\t').append(l.proprietaire() == null ? "" : l.proprietaire())
                            .append('\t').append(l.objet() == null ? "" : l.objet()).append('\t').append(l.avant()).append('\t')
                            .append(l.stock()).append('\t').append(l.retour()).append('\t').append(l.shopId() == null ? "" : l.shopId())
                            .append('\t').append(l.accroches()).append('\n');
                }
                Path fichier = this.plugin.getDataFolder().toPath().resolve("migration")
                        .resolve("rapport-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")) + ".txt");
                Files.createDirectories(fichier.getParent());
                Files.writeString(fichier, texte, StandardCharsets.UTF_8);
                Map<String, String> v = Map.of("fichier", cheminAffiche(fichier),
                        "finis", String.valueOf(comptes.getOrDefault(DepotMigration.Etat.FINI, 0)),
                        "laisses", String.valueOf(comptes.getOrDefault(DepotMigration.Etat.INERTE, 0)),
                        "echecs", String.valueOf(comptes.getOrDefault(DepotMigration.Etat.ECHEC, 0)),
                        "doutes", String.valueOf(comptes.getOrDefault(DepotMigration.Etat.DOUTE, 0)),
                        "ecrits", String.valueOf(comptes.getOrDefault(DepotMigration.Etat.ECRIT, 0)));
                this.plugin.getLogger().info(this.plugin.messages().brut("info.migration-rapport", v));
                if (qui != null) {
                    this.plugin.surLeFilDuServeur(() -> this.plugin.messages().envoyer(qui, "info.migration-rapport", v));
                }
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : rapport non écrit", e);
            }
        });
    }
}
