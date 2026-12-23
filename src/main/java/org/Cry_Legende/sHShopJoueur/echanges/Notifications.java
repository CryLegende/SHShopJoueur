package org.Cry_Legende.sHShopJoueur.echanges;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.DepotReglages;
import org.Cry_Legende.sHShopJoueur.donnees.Journal;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Ce que les gérants d'un shop apprennent de lui (membres de son île qui ont le droit d'en ouvrir les coffres, chef
 * compris ; hors d'une île, celui qui l'a posé), chacun avec ses réglages : les ventes et rachats en direct (regroupés sur
 * 5 secondes par client), une alerte par heure et par shop quand un shop tombe en rupture, est plein ou ne peut plus
 * racheter, et à la connexion le résumé de ce que les shops de son île ont fait depuis son départ (dans le chat si
 * absence.message, et par les placeholders). Chacun des trois s'éteint ; /cstoggle éteint le direct. Une vente dit où est
 * allé l'argent : banque de l'île (textes « -banque ») ou porte-monnaie.
 */
public final class Notifications implements ServiceEchanges.Ecouteur, Listener {

    private static final long REGROUPEMENT_TICKS = 100;
    private static final long DELAI_CONNEXION_TICKS = 100;
    private static final long PERIODE_ALERTES_MS = 3_600_000;

    private final SHShopJoueur plugin;
    private final DepotReglages depot;
    private final Regroupement regroupement = new Regroupement();
    private final Alertes alertes = new Alertes(PERIODE_ALERTES_MS);
    private final Map<UUID, DepotReglages.Reglages> reglages = new ConcurrentHashMap<>();
    /** Ce que les shops ont fait pendant l'absence de chaque joueur présent, lu à sa connexion. */
    private final Map<UUID, DepotReglages.Absence> absences = new ConcurrentHashMap<>();

    public Notifications(SHShopJoueur plugin, DepotReglages depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public DepotReglages.Reglages reglages(UUID joueur) {
        return this.reglages.getOrDefault(joueur, DepotReglages.Reglages.PAR_DEFAUT);
    }

    /** Change les réglages d'un joueur (en mémoire tout de suite, en base en arrière-plan). */
    public void changer(UUID joueur, DepotReglages.Reglages nouveaux) {
        this.reglages.put(joueur, nouveaux);
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.sauver(joueur, nouveaux);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Réglages des notifications non enregistrés : " + e.getMessage());
            }
        });
    }

    @Override
    public void apres(Shop shop, Journal.Echange echange, boolean banque) {
        java.util.List<Player> presents = new java.util.ArrayList<>();
        for (UUID gerant : this.plugin.acces().gerants(shop)) {
            Player present = this.plugin.getServer().getPlayer(gerant);
            if (present != null) {
                presents.add(present);
            }
        }
        if (presents.isEmpty()) {
            return;
        }
        boolean aAnnoncer = false;
        for (Player present : presents) {
            if (reglages(present.getUniqueId()).direct() && this.regroupement.ajouter(shop.id(), present.getUniqueId(),
                    echange.nomClient(), echange.achat(), banque, echange.nomObjet(), echange.objets(), echange.prix())) {
                aAnnoncer = true;
            }
        }
        if (aAnnoncer) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, this::annoncer, REGROUPEMENT_TICKS);
        }
        if (presents.stream().anyMatch(p -> reglages(p.getUniqueId()).alertes())) {
            String cle = alerte(shop, echange.achat());
            if (cle != null && this.alertes.peutAlerter(shop.id(), System.currentTimeMillis())) {
                for (Player present : presents) {
                    if (reglages(present.getUniqueId()).alertes()) {
                        this.plugin.messages().envoyer(present, cle, Map.of("objet", echange.nomObjet()));
                    }
                }
            }
        }
    }

    private void annoncer() {
        for (Regroupement.Groupe g : this.regroupement.vider()) {
            Player present = this.plugin.getServer().getPlayer(g.proprietaire());
            if (present == null) {
                continue;
            }
            String cle = (g.achat() ? (g.echanges() == 1 ? "info.ventes.une" : "info.ventes.plusieurs")
                    : (g.echanges() == 1 ? "info.rachats.un" : "info.rachats.plusieurs")) + (g.banque() ? "-banque" : "");
            this.plugin.messages().envoyer(present, cle, Map.of("n", String.valueOf(g.echanges()),
                    "objets", Prix.ecrireEntier(g.objets()), "objet", g.objet(), "client", g.client(), "prix", Prix.ecrire(g.prix())));
        }
    }

    /** Clé du message d'alerte si ce shop vient de tomber dans un état à signaler, sinon null. */
    private String alerte(Shop shop, boolean achat) {
        Stock stock = this.plugin.stocks().stock(shop);
        if (achat) {
            return EtatShop.vente(shop, stock.compter(shop.identite())) == EtatShop.RUPTURE ? "alerte.rupture" : null;
        }
        long solde = this.plugin.echanges().soldeShop(shop);
        return switch (EtatShop.rachat(shop, stock.place(), solde)) {
            case PLEIN -> "alerte.plein";
            case SANS_ARGENT -> "alerte.sans-argent";
            default -> null;
        };
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        UUID id = joueur.getUniqueId();
        int arrivee = this.plugin.getServer().getCurrentTick();
        // le résumé : les shops de l'île dont il gère les coffres, depuis son départ ; lu tout de suite (placeholders), écrit plus tard
        UUID ile = this.plugin.acces().ileGeree(id).orElse(null);
        this.plugin.arrierePlan().execute(() -> {
            DepotReglages.Reglages siens;
            DepotReglages.Absence absence;
            try {
                siens = this.depot.charger(id);
                absence = siens.resume() ? this.depot.lireAbsence(id, ile) : null;
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Résumé des shops de " + joueur.getName() + " illisible : " + e.getMessage());
                return;
            }
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                if (!joueur.isOnline()) {
                    return;
                }
                this.reglages.put(id, siens);
                if (absence != null) {
                    this.absences.put(id, absence);
                }
                long reste = DELAI_CONNEXION_TICKS - (this.plugin.getServer().getCurrentTick() - arrivee);
                this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> resumer(joueur, siens,
                        this.plugin.settings().absenceMessage() ? absence : null), Math.max(1, reste));
            });
        });
    }

    /**
     * Les ventes (ou les rachats) des shops pendant l'absence de ce joueur, en une ligne avec ses couleurs (textes.absence de
     * messages.yml) ; vide s'il n'y en a pas eu, s'il a éteint son résumé ou s'il n'est pas là.
     */
    public String absence(UUID joueur, boolean ventes) {
        DepotReglages.Absence absence = this.absences.get(joueur);
        int n = absence == null ? 0 : ventes ? absence.ventes() : absence.rachats();
        if (n == 0) {
            return "";
        }
        Messages m = this.plugin.messages();
        String cle = "textes.absence." + (ventes ? "ventes" : "rachats") + (absence.ile() ? "-banque" : "");
        return LegacyComponentSerializer.legacySection().serialize(m.texte(m.accord(cle, n), Map.of("n", Prix.ecrireEntier(n),
                "prix", Prix.ecrire(ventes ? absence.gainVentes() : absence.coutRachats()))));
    }

    private void resumer(Player joueur, DepotReglages.Reglages siens, DepotReglages.Absence absence) {
        if (!joueur.isOnline()) {
            return;
        }
        if (absence != null && absence.ventes() > 0) {
            // les ventes des shops d'une île vont dans sa banque
            String ventes = absence.ile() ? "info.absence.ventes-banque" : "info.absence.ventes";
            this.plugin.messages().envoyer(joueur, this.plugin.messages().accord(ventes, absence.ventes()), Map.of("n", String.valueOf(absence.ventes()),
                    "prix", Prix.ecrire(absence.gainVentes())));
        }
        if (absence != null && absence.rachats() > 0) {
            this.plugin.messages().envoyer(joueur, absence.ile() ? "info.absence.rachats-banque" : "info.absence.rachats",
                    Map.of("n", String.valueOf(absence.rachats()),
                    "prix", Prix.ecrire(absence.coutRachats())));
        }
        if (absence != null && (absence.ventes() > 0 || absence.rachats() > 0)) {
            // où voir le détail : l'historique, cliquable
            this.plugin.messages().envoyer(joueur, "info.absence.detail");
        }
        if (siens.alertes()) {
            // états déjà calculés pour les étiquettes : aucun stock relu au moment de la connexion
            int aVoir = 0;
            for (Shop shop : this.plugin.shopsGeres(joueur)) {
                if (this.plugin.etiquettes().aVoir(shop.id())) {
                    aVoir++;
                }
            }
            if (aVoir > 0) {
                this.plugin.messages().envoyer(joueur, this.plugin.messages().accord("alerte.shops-a-voir", aVoir), Map.of("n", String.valueOf(aVoir)));
            }
        }
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        UUID id = evenement.getPlayer().getUniqueId();
        this.reglages.remove(id);
        this.absences.remove(id);
        // le prochain résumé part de ce départ (ce qu'il a vu en direct n'y revient pas)
        if (this.plugin.acces().ileGeree(id).isPresent()) {
            this.plugin.arrierePlan().execute(() -> {
                try {
                    this.depot.noterDepart(id);
                } catch (Exception e) {
                    this.plugin.getLogger().log(Level.WARNING, "Départ de " + id + " non noté pour le résumé des shops : " + e.getMessage());
                }
            });
        }
    }
}
