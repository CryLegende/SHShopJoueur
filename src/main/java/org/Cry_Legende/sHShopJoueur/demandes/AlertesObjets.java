package org.Cry_Legende.sHShopJoueur.demandes;

import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Annuaire;
import org.Cry_Legende.sHShopJoueur.donnees.DepotAlertes;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * « Prévenez-moi » : un joueur attend un objet qu'aucun shop ne vend. Les objets attendus par les joueurs présents sont
 * regardés toutes les quelques secondes (alertes-objets de config.yml) : quoi qu'il se soit passé (shop créé, prix posé,
 * réserve remplie, pause levée, île rouverte), le premier shop où le joueur peut acheter l'objet lui vaut un message, un son
 * et la fin de son alerte. Un joueur absent garde la sienne et l'apprend à sa connexion si l'objet est encore en vente. Les
 * shops de sa propre île ne comptent pas.
 */
public final class AlertesObjets implements Listener {

    /** Après les messages d'arrivée. */
    private static final long DELAI_CONNEXION_TICKS = 120;

    private final SHShopJoueur plugin;
    private final DepotAlertes depot;
    private final ListeAlertes liste = new ListeAlertes();
    /** Joueurs arrivés depuis assez longtemps pour lire un message. */
    private final Set<UUID> presents = ConcurrentHashMap.newKeySet();
    private int secondes;

    public AlertesObjets(SHShopJoueur plugin, DepotAlertes depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public void demarrer() {
        this.plugin.getServer().getOnlinePlayers().forEach(joueur -> this.presents.add(joueur.getUniqueId()));
        this.plugin.arrierePlan().execute(this::charger);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::chaqueSeconde, 20L, 20L);
    }

    /** Une alerte posée avant cet instant a fait son temps. */
    private long limite() {
        return System.currentTimeMillis() - this.plugin.settings().alertes().dureeMs();
    }

    private void charger() {
        List<DepotAlertes.Ligne> lignes;
        try {
            lignes = this.depot.charger(limite());
        } catch (Exception e) {
            this.plugin.getLogger().log(Level.WARNING, "Alertes des joueurs illisibles (relues au prochain démarrage) : " + e.getMessage());
            return;
        }
        List<ListeAlertes.Alerte> lues = new ArrayList<>();
        for (DepotAlertes.Ligne ligne : lignes) {
            try {
                ItemStack modele = ItemStack.deserializeBytes(ligne.objet());
                lues.add(new ListeAlertes.Alerte(ligne.joueur(), ligne.identite(), this.plugin.lecteur().identite(modele).cle(), modele,
                        ligne.poseeLe()));
            } catch (RuntimeException e) {
                this.plugin.getLogger().warning("Alerte de " + ligne.joueur() + " sur " + ligne.identite() + " laissée de côté, objet illisible : "
                        + e.getMessage());
            }
        }
        this.liste.charger(lues);
        this.plugin.getLogger().info("Alertes « Prévenez-moi » : " + lues.size() + " en attente.");
    }

    /** Règles d'objets relues : les objets attendus reprennent leur identité. */
    public void reidentifier() {
        this.liste.reidentifier(alerte -> this.plugin.lecteur().identite(alerte.modele()).cle());
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (joueur.isOnline()) {
                this.presents.add(joueur.getUniqueId());
            }
        }, DELAI_CONNEXION_TICKS);
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.presents.remove(evenement.getPlayer().getUniqueId());
    }

    private void chaqueSeconde() {
        if (++this.secondes < this.plugin.settings().alertes().verificationSecondes()) {
            return;
        }
        this.secondes = 0;
        if (this.plugin.echanges().enPause()) {
            return;
        }
        long limite = limite();
        for (UUID id : this.presents) {
            List<ListeAlertes.Alerte> siennes = this.liste.duJoueur(id, limite);
            Player joueur = siennes.isEmpty() ? null : this.plugin.getServer().getPlayer(id);
            if (joueur == null || !joueur.hasPermission(Permissions.USE)) {
                continue;
            }
            for (ListeAlertes.Alerte alerte : siennes) {
                List<Annuaire.Vendeur> vendeurs = this.plugin.annuaire().vendeurs(joueur, alerte.identite());
                if (!vendeurs.isEmpty() && oublier(id, alerte.identite())) {
                    annoncer(joueur, alerte, vendeurs.getFirst());
                }
            }
        }
    }

    private void annoncer(Player joueur, ListeAlertes.Alerte alerte, Annuaire.Vendeur vendeur) {
        Messages m = this.plugin.messages();
        joueur.sendMessage(m.chatAvec("succes.alerte-en-vente", Map.of("objet", this.plugin.nomObjet(alerte.modele()),
                "prix", Prix.ecrire(vendeur.prix()), "ile", this.plugin.nomDuShop(vendeur.shop())), QuiVend.boutonAller(m, vendeur.shop())));
        this.plugin.settings().sonValidation().jouer(joueur);
    }

    public boolean attend(Player joueur, String identite) {
        return this.liste.attend(joueur.getUniqueId(), identite, limite());
    }

    /** Les objets que ce joueur attend, du plus ancien au plus récent. */
    public List<ListeAlertes.Alerte> duJoueur(Player joueur) {
        return this.liste.duJoueur(joueur.getUniqueId(), limite());
    }

    /** Les objets attendus par les joueurs, des plus demandés aux moins demandés. */
    public List<ListeAlertes.Demande> demandes() {
        return this.liste.demandes(limite());
    }

    /** Jours qu'il reste à cette alerte, au moins 1. */
    public long joursRestants(ListeAlertes.Alerte alerte) {
        return Math.max(1, (alerte.poseeLe() - limite() + 86_399_999L) / 86_400_000L);
    }

    /** « Prévenez-moi » : le joueur attend cet objet, et on le lui dit (ou pourquoi c'est impossible). Sur le fil du serveur. */
    public void poser(Player joueur, ItemStack objet) {
        ItemStack modele = objet.asOne();
        String identite = this.plugin.lecteur().identite(modele).cle();
        int maximum = this.plugin.settings().alertes().maximum();
        ListeAlertes.Alerte alerte = new ListeAlertes.Alerte(joueur.getUniqueId(), identite, identite, modele, System.currentTimeMillis());
        Map<String, String> v = Map.of("objet", this.plugin.nomObjet(modele), "max", String.valueOf(maximum));
        switch (this.liste.poser(alerte, maximum, limite())) {
            case DEJA -> this.plugin.messages().envoyer(joueur, "info.alerte-deja", v);
            case MAXIMUM -> {
                this.plugin.settings().sonRefus().jouer(joueur);
                joueur.sendMessage(this.plugin.messages().chatAvec("erreur.alertes-maximum", v,
                        this.plugin.messages().bouton("info.vendeurs.bouton-alertes", QuiVend.COMMANDE + " alerte liste")));
            }
            case POSEE -> {
                this.plugin.settings().sonClic().jouer(joueur);
                this.plugin.messages().envoyer(joueur, "succes.alerte-posee", v);
                DepotAlertes.Ligne ligne = new DepotAlertes.Ligne(alerte.joueur(), identite, modele.serializeAsBytes(), alerte.poseeLe());
                this.plugin.arrierePlan().execute(() -> {
                    try {
                        this.depot.ajouter(ligne);
                    } catch (Exception e) {
                        this.plugin.getLogger().log(Level.WARNING, "Alerte de " + ligne.joueur() + " non enregistrée (perdue au redémarrage) : "
                                + e.getMessage());
                    }
                });
            }
        }
    }

    /** Le joueur n'attend plus cet objet ; faux s'il ne l'attendait pas (ou plus). */
    public boolean oublier(UUID joueur, String identite) {
        ListeAlertes.Alerte retiree = this.liste.retirer(joueur, identite);
        if (retiree == null) {
            return false;
        }
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.retirer(joueur, retiree.cle());
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Alerte de " + joueur + " non effacée de la base (elle peut revenir une fois) : "
                        + e.getMessage());
            }
        });
        return true;
    }

    /** Le bouton « Prévenez-moi » d'un menu : pose l'alerte, ou la retire si le joueur attend déjà cet objet. */
    public void basculer(Player joueur, ItemStack objet) {
        if (oublier(joueur.getUniqueId(), this.plugin.lecteur().identite(objet).cle())) {
            this.plugin.settings().sonClic().jouer(joueur);
        } else {
            poser(joueur, objet);
        }
    }
}
