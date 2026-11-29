package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotRetours;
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
 * Rend aux joueurs ce qui les attend (stock d'un shop fermé, Coffre boutique ramassé) : à la connexion, juste après une
 * fermeture, puis chaque minute tant qu'il reste quelque chose et que l'inventaire n'avait pas la place. Les objets
 * sont donnés avant que la base soit mise à jour : un arrêt brutal remet aussi l'inventaire du joueur en arrière, donc
 * rien n'est jamais perdu ni donné deux fois.
 */
public final class Restitution implements Listener {

    private static final long DELAI_CONNEXION_TICKS = 100;
    private static final long PERIODE_TICKS = 1200;

    private final SHShopJoueur plugin;
    private final DepotRetours depot;
    private final Set<UUID> enCours = ConcurrentHashMap.newKeySet();
    private final Set<UUID> enAttente = ConcurrentHashMap.newKeySet();

    public Restitution(SHShopJoueur plugin, DepotRetours depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public void demarrer() {
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, () -> {
            for (UUID id : List.copyOf(this.enAttente)) {
                Player joueur = this.plugin.getServer().getPlayer(id);
                if (joueur != null) {
                    rendre(joueur, false);
                }
            }
        }, PERIODE_TICKS, PERIODE_TICKS);
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (joueur.isOnline()) {
                rendre(joueur, true);
            }
        }, DELAI_CONNEXION_TICKS);
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.enAttente.remove(evenement.getPlayer().getUniqueId());
    }

    /** Rend à ce joueur ce qui l'attend, autant que son inventaire en prend ; « annoncer » : dire ce qui reste. */
    public void rendre(Player joueur, boolean annoncer) {
        UUID id = joueur.getUniqueId();
        if (!this.enCours.add(id)) {
            return;
        }
        this.plugin.arrierePlan().execute(() -> {
            List<DepotRetours.Retour> retours;
            try {
                retours = this.depot.duJoueur(id);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Retours de " + joueur.getName() + " illisibles : " + e.getMessage());
                this.enCours.remove(id);
                return;
            }
            if (retours.isEmpty()) {
                this.enAttente.remove(id);
                this.enCours.remove(id);
                return;
            }
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> donner(joueur, retours, annoncer));
        });
    }

    private void donner(Player joueur, List<DepotRetours.Retour> retours, boolean annoncer) {
        UUID id = joueur.getUniqueId();
        if (!joueur.isOnline()) {
            this.enCours.remove(id);
            return;
        }
        int rendus = 0;
        int restants = 0;
        List<Runnable> ecritures = new ArrayList<>();
        for (DepotRetours.Retour retour : retours) {
            ItemStack[] contenu;
            try {
                contenu = ItemStack.deserializeItemsFromBytes(retour.contenu());
            } catch (RuntimeException e) {
                this.plugin.getLogger().severe("Retour " + retour.id() + " de " + joueur.getName() + " illisible, gardé en base : "
                        + e.getMessage());
                continue;
            }
            List<ItemStack> reste = new ArrayList<>();
            for (ItemStack objet : contenu) {
                if (objet == null || objet.isEmpty()) {
                    continue;
                }
                Map<Integer, ItemStack> pasRentres = joueur.getInventory().addItem(objet.clone());
                int nonDonnes = pasRentres.values().stream().mapToInt(ItemStack::getAmount).sum();
                rendus += objet.getAmount() - nonDonnes;
                restants += nonDonnes;
                reste.addAll(pasRentres.values());
            }
            long numero = retour.id();
            if (reste.isEmpty()) {
                ecritures.add(() -> ecrire(() -> this.depot.supprimer(numero), numero));
            } else {
                byte[] octets = ItemStack.serializeItemsAsBytes(reste.toArray(ItemStack[]::new));
                ecritures.add(() -> ecrire(() -> this.depot.remplacer(numero, octets), numero));
            }
        }
        if (rendus > 0) {
            this.plugin.messages().envoyer(joueur, "succes.objets-rendus", Map.of("objets", String.valueOf(rendus)));
        }
        if (restants > 0) {
            if (annoncer || rendus > 0) {
                this.plugin.messages().envoyer(joueur, "info.objets-en-attente", Map.of("objets", String.valueOf(restants)));
            }
            this.enAttente.add(id);
        } else {
            this.enAttente.remove(id);
        }
        this.plugin.arrierePlan().execute(() -> {
            for (Runnable ecriture : ecritures) {
                ecriture.run();
            }
            this.enCours.remove(id);
        });
    }

    private interface Ecriture {
        void faire() throws Exception;
    }

    private void ecrire(Ecriture ecriture, long numero) {
        try {
            ecriture.faire();
        } catch (Exception e) {
            this.plugin.getLogger().severe("Retour " + numero + " donné mais pas mis à jour en base (à vérifier) : " + e.getMessage());
        }
    }
}
