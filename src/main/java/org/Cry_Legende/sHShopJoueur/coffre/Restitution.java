package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotRetours;
import org.Cry_Legende.sHShopJoueur.stock.Pile;
import org.Cry_Legende.sHShopJoueur.stock.Piles;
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
 * fermeture, puis chaque minute tant qu'il reste quelque chose. Ce qui rentre dans l'inventaire est calculé d'abord,
 * la base est mise à jour ensuite, et seuls les objets retirés de la base sont donnés : un refus de la base ne donne
 * rien (réessayé plus tard), jamais deux fois. Ce qui ne rentre finalement pas retourne en base.
 */
public final class Restitution implements Listener {

    private static final long DELAI_CONNEXION_TICKS = 100;
    private static final long PERIODE_TICKS = 1200;

    /** Un retour : ce qu'on donne maintenant et ce qui reste en base. */
    private record Plan(long id, List<ItemStack> donnes, List<ItemStack> reste) {
    }

    private interface Ecriture {
        void faire() throws Exception;
    }

    private final SHShopJoueur plugin;
    private final DepotRetours depot;
    private final Set<UUID> enCours = ConcurrentHashMap.newKeySet();
    private final Set<UUID> enAttente = ConcurrentHashMap.newKeySet();
    /** Objets qui attendent encore chaque joueur connecté, mis à jour à chaque passage. */
    private final Map<UUID, Integer> objetsRestants = new ConcurrentHashMap<>();

    public Restitution(SHShopJoueur plugin, DepotRetours depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    /** Objets qui attendent ce joueur (connu dès le premier passage après sa connexion ; 0 sinon). */
    public int objetsEnAttente(UUID joueur) {
        return this.objetsRestants.getOrDefault(joueur, 0);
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
        this.objetsRestants.remove(evenement.getPlayer().getUniqueId());
    }

    /** Rend à ce joueur ce qui l'attend, autant que son inventaire en prend ; « annoncer » : dire ce qui reste. */
    public void rendre(Player joueur, boolean annoncer) {
        UUID id = joueur.getUniqueId();
        if (!this.enCours.add(id)) {
            // un rendu est déjà en route : celui-ci passera au prochain tour
            this.enAttente.add(id);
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
                this.objetsRestants.remove(id);
                this.enCours.remove(id);
                return;
            }
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> planifier(joueur, retours, annoncer));
        });
    }

    /** Sur le fil du serveur : ce qui rentre dans l'inventaire tel qu'il est maintenant. */
    private void planifier(Player joueur, List<DepotRetours.Retour> retours, boolean annoncer) {
        UUID id = joueur.getUniqueId();
        if (!joueur.isOnline()) {
            this.enCours.remove(id);
            return;
        }
        Pile[] cases = cases(joueur);
        List<Plan> plans = new ArrayList<>();
        int restants = 0;
        for (DepotRetours.Retour retour : retours) {
            ItemStack[] contenu;
            try {
                contenu = ItemStack.deserializeItemsFromBytes(retour.contenu());
            } catch (RuntimeException e) {
                this.plugin.getLogger().severe("Retour " + retour.id() + " de " + joueur.getName() + " illisible, gardé en base : "
                        + e.getMessage());
                continue;
            }
            List<ItemStack> donnes = new ArrayList<>();
            List<ItemStack> reste = new ArrayList<>();
            for (ItemStack objet : contenu) {
                if (objet == null || objet.isEmpty()) {
                    continue;
                }
                Pile pile = new Pile(this.plugin.lecteur().exacte(objet), "", objet.getAmount(), objet.getMaxStackSize());
                int rentre = Piles.combienRentrent(cases, List.of(pile));
                if (rentre > 0) {
                    poser(cases, pile, rentre);
                    donnes.add(objet.asQuantity(rentre));
                }
                if (rentre < objet.getAmount()) {
                    reste.add(objet.asQuantity(objet.getAmount() - rentre));
                    restants += objet.getAmount() - rentre;
                }
            }
            if (!donnes.isEmpty()) {
                plans.add(new Plan(retour.id(), donnes, reste));
            }
        }
        int enBase = restants;
        this.plugin.arrierePlan().execute(() -> ecrireEtDonner(joueur, plans, enBase, annoncer));
    }

    /** En arrière-plan : la base d'abord ; puis, sur le fil du serveur, les objets retirés de la base. */
    private void ecrireEtDonner(Player joueur, List<Plan> plans, int restants, boolean annoncer) {
        UUID id = joueur.getUniqueId();
        List<Plan> ecrits = new ArrayList<>();
        for (Plan plan : plans) {
            byte[] reste = plan.reste().isEmpty() ? null : ItemStack.serializeItemsAsBytes(plan.reste().toArray(ItemStack[]::new));
            Ecriture ecriture = reste == null ? () -> this.depot.supprimer(plan.id()) : () -> this.depot.remplacer(plan.id(), reste);
            try {
                ecriture.faire();
                ecrits.add(plan);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Retour " + plan.id() + " non mis à jour, rien donné (réessayé) : " + e.getMessage());
            }
        }
        boolean toutEcrit = ecrits.size() == plans.size();
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> donner(joueur, ecrits, restants, annoncer, toutEcrit));
    }

    private void donner(Player joueur, List<Plan> ecrits, int restants, boolean annoncer, boolean toutEcrit) {
        UUID id = joueur.getUniqueId();
        int rendus = 0;
        int coffres = 0;
        List<ItemStack> pasRentres = new ArrayList<>();
        for (Plan plan : ecrits) {
            for (ItemStack objet : plan.donnes()) {
                if (!joueur.isOnline()) {
                    pasRentres.add(objet);
                    continue;
                }
                Map<Integer, ItemStack> refuses = joueur.getInventory().addItem(objet.clone());
                int nonDonnes = refuses.values().stream().mapToInt(ItemStack::getAmount).sum();
                int donnes = objet.getAmount() - nonDonnes;
                if (CoffreBoutique.niveau(objet) > 0) {
                    coffres += donnes;
                } else {
                    rendus += donnes;
                }
                pasRentres.addAll(refuses.values());
            }
        }
        if (!pasRentres.isEmpty()) {
            // l'inventaire a changé entre le calcul et le don : ce qui ne rentre plus retourne en base
            byte[] octets = ItemStack.serializeItemsAsBytes(pasRentres.toArray(ItemStack[]::new));
            this.plugin.arrierePlan().execute(() -> {
                try {
                    this.depot.ajouter(id, octets, "reste");
                } catch (Exception e) {
                    this.plugin.getLogger().severe("Objets rendus à " + joueur.getName() + " qui ne rentraient plus, non remis en base : "
                            + e.getMessage());
                }
            });
        }
        int encore = restants + pasRentres.stream().mapToInt(ItemStack::getAmount).sum();
        if (joueur.isOnline()) {
            String cle = cleDuRendu(coffres, rendus);
            if (cle != null) {
                this.plugin.messages().envoyer(joueur, cle, Map.of("objets", String.valueOf(rendus), "coffres", String.valueOf(coffres)));
            }
            if (encore > 0 && (annoncer || rendus + coffres > 0)) {
                this.plugin.messages().envoyer(joueur, this.plugin.messages().accord("info.objets-en-attente", encore),
                        Map.of("objets", String.valueOf(encore)));
            }
        }
        if (encore > 0 && joueur.isOnline()) {
            this.objetsRestants.put(id, encore);
        } else {
            this.objetsRestants.remove(id);
        }
        if (encore > 0 || !toutEcrit) {
            this.enAttente.add(id);
        } else {
            this.enAttente.remove(id);
        }
        this.enCours.remove(id);
    }

    /**
     * Le message de ce qui vient d'être rendu : le Coffre boutique d'un shop retiré est nommé (« 1 objet de vos shops »
     * laissait croire à un objet de trop), les autres objets sont ceux mis de côté. Null si rien n'a été rendu.
     */
    static String cleDuRendu(int coffres, int objets) {
        if (coffres == 0 && objets == 0) {
            return null;
        }
        if (coffres == 0) {
            return objets == 1 ? "succes.objets-rendus-un" : "succes.objets-rendus";
        }
        String debut = coffres == 1 ? "succes.retour-coffre" : "succes.retour-coffres";
        return objets == 0 ? debut : objets == 1 ? debut + "-objet" : debut + "-objets";
    }

    private Pile[] cases(Player joueur) {
        ItemStack[] contenu = joueur.getInventory().getStorageContents();
        Pile[] cases = new Pile[contenu.length];
        for (int i = 0; i < contenu.length; i++) {
            ItemStack objet = contenu[i];
            if (objet != null && !objet.isEmpty()) {
                cases[i] = new Pile(this.plugin.lecteur().exacte(objet), "", objet.getAmount(), objet.getMaxStackSize());
            }
        }
        return cases;
    }

    private static void poser(Pile[] cases, Pile pile, int quantite) {
        for (int[] ajout : Piles.ajouts(cases, pile.exacte(), pile.max(), quantite)) {
            Pile present = cases[ajout[0]];
            cases[ajout[0]] = new Pile(pile.exacte(), "", (present == null ? 0 : present.quantite()) + ajout[1], pile.max());
        }
    }
}
