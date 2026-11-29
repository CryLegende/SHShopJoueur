package org.Cry_Legende.sHShopJoueur.echanges;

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
 * Ce que le propriétaire apprend de ses shops : les ventes et rachats en direct (regroupés sur 5 secondes par client),
 * une alerte par heure et par shop quand un shop tombe en rupture, est plein ou ne peut plus racheter, et à la
 * connexion le résumé de ce qui s'est passé pendant son absence. Chacun des trois s'éteint ; /cstoggle éteint le direct.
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
    public void apres(Shop shop, Journal.Echange echange) {
        UUID proprietaire = shop.proprietaire();
        Player present = this.plugin.getServer().getPlayer(proprietaire);
        if (present == null) {
            return;
        }
        DepotReglages.Reglages siens = reglages(proprietaire);
        if (siens.direct() && this.regroupement.ajouter(shop.id(), proprietaire, echange.nomClient(), echange.achat(),
                echange.nomObjet(), echange.objets(), echange.prix())) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, this::annoncer, REGROUPEMENT_TICKS);
        }
        if (siens.alertes()) {
            String cle = alerte(shop, echange.achat());
            if (cle != null && this.alertes.peutAlerter(shop.id(), System.currentTimeMillis())) {
                this.plugin.messages().envoyer(present, cle, Map.of("objet", echange.nomObjet()));
            }
        }
    }

    private void annoncer() {
        for (Regroupement.Groupe g : this.regroupement.vider()) {
            Player present = this.plugin.getServer().getPlayer(g.proprietaire());
            if (present == null) {
                continue;
            }
            String cle = g.achat() ? (g.echanges() == 1 ? "info.ventes.une" : "info.ventes.plusieurs")
                    : (g.echanges() == 1 ? "info.rachats.un" : "info.rachats.plusieurs");
            this.plugin.messages().envoyer(present, cle, Map.of("n", String.valueOf(g.echanges()),
                    "objets", Prix.ecrireEntier(g.objets()), "objet", g.objet(), "client", g.client(), "prix", Prix.ecrire(g.prix())));
        }
    }

    /** Clé du message d'alerte si ce shop vient de tomber dans un état à signaler, sinon null. */
    private String alerte(Shop shop, boolean achat) {
        Stock stock = this.plugin.stocks().stock(shop);
        boolean partiel = this.plugin.settings().ventesPartielles();
        if (achat) {
            return EtatShop.vente(shop, stock.compter(shop.identite()), partiel) == EtatShop.RUPTURE ? "alerte.rupture" : null;
        }
        long solde = this.plugin.economie().solde(this.plugin.getServer().getOfflinePlayer(shop.proprietaire()));
        return switch (EtatShop.rachat(shop, stock.place(ServiceEchanges.modele(shop)), solde, partiel)) {
            case PLEIN -> "alerte.plein";
            case SANS_ARGENT -> "alerte.sans-argent";
            default -> null;
        };
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        UUID id = joueur.getUniqueId();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (!joueur.isOnline()) {
                return;
            }
            this.plugin.arrierePlan().execute(() -> {
                DepotReglages.Reglages siens;
                DepotReglages.Absence absence = null;
                try {
                    siens = this.depot.charger(id);
                    this.reglages.put(id, siens);
                    if (siens.resume()) {
                        absence = this.depot.lireAbsence(id);
                    }
                } catch (Exception e) {
                    this.plugin.getLogger().log(Level.WARNING, "Résumé des shops de " + joueur.getName() + " illisible : " + e.getMessage());
                    return;
                }
                DepotReglages.Absence lue = absence;
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> resumer(joueur, siens, lue));
            });
        }, DELAI_CONNEXION_TICKS);
    }

    private void resumer(Player joueur, DepotReglages.Reglages siens, DepotReglages.Absence absence) {
        if (!joueur.isOnline()) {
            return;
        }
        if (absence != null && absence.ventes() > 0) {
            this.plugin.messages().envoyer(joueur, "info.absence.ventes", Map.of("n", String.valueOf(absence.ventes()),
                    "prix", Prix.ecrire(absence.gainVentes())));
        }
        if (absence != null && absence.rachats() > 0) {
            this.plugin.messages().envoyer(joueur, "info.absence.rachats", Map.of("n", String.valueOf(absence.rachats()),
                    "prix", Prix.ecrire(absence.coutRachats())));
        }
        if (siens.alertes()) {
            boolean partiel = this.plugin.settings().ventesPartielles();
            long solde = this.plugin.economie().solde(joueur);
            int aVoir = 0;
            for (Shop shop : this.plugin.registre().deProprietaire(joueur.getUniqueId())) {
                Stock stock = this.plugin.stocks().stock(shop);
                EtatShop vente = EtatShop.vente(shop, stock.compter(shop.identite()), partiel);
                EtatShop rachat = EtatShop.rachat(shop, stock.place(ServiceEchanges.modele(shop)), solde, partiel);
                if (vente == EtatShop.RUPTURE || rachat == EtatShop.PLEIN || rachat == EtatShop.SANS_ARGENT) {
                    aVoir++;
                }
            }
            if (aVoir > 0) {
                this.plugin.messages().envoyer(joueur, "alerte.shops-a-voir", Map.of("n", String.valueOf(aVoir)));
            }
        }
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.reglages.remove(evenement.getPlayer().getUniqueId());
    }
}
