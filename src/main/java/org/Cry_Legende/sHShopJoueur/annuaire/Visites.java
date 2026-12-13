package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.DepotVisites;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Les visites des shops par « Shops joueurs » : comptées à l'arrivée devant le shop (pas pour son propriétaire), montrées
 * dans « Mon shop » et « Mes shops », et annoncées au propriétaire connecté s'il a gardé ce message (Mes shops,
 * Messages de vos shops).
 */
public final class Visites {

    private final SHShopJoueur plugin;
    private final DepotVisites depot;
    private final CompteurVisites compteur = new CompteurVisites();

    public Visites(SHShopJoueur plugin, DepotVisites depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    /** Relit les visites en arrière-plan ; celles notées entre-temps s'y ajoutent. */
    public void demarrer() {
        this.plugin.arrierePlan().execute(() -> {
            try {
                long maintenant = System.currentTimeMillis();
                DepotVisites.Lu lu = this.depot.lire(maintenant);
                this.compteur.charger(lu.totaux(), lu.recentes(), maintenant);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Visites des shops illisibles : " + e.getMessage());
            }
        });
    }

    public CompteurVisites.Compte compte(Shop shop) {
        return this.compteur.compte(shop.id(), System.currentTimeMillis());
    }

    /** Ce joueur vient d'arriver devant ce shop par « Shops joueurs ». Sur le fil du serveur. */
    public void arrivee(Player visiteur, Shop shop) {
        // les membres de l'île du shop ne comptent pas comme visiteurs
        if (this.plugin.acces().deLIle(visiteur.getUniqueId(), shop)) {
            return;
        }
        long maintenant = System.currentTimeMillis();
        if (!this.compteur.noter(shop.id(), visiteur.getUniqueId(), maintenant)) {
            return;
        }
        long shopId = shop.id();
        UUID joueur = visiteur.getUniqueId();
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.ajouter(shopId, joueur, maintenant);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Visite du shop " + shopId + " non enregistrée : " + e.getMessage());
            }
        });
        for (UUID gerant : this.plugin.acces().gerants(shop)) {
            Player present = this.plugin.getServer().getPlayer(gerant);
            if (present != null && this.plugin.notifications().reglages(gerant).visites()) {
                this.plugin.messages().envoyer(present, "info.visite", Map.of("joueur", visiteur.getName(), "objet", this.plugin.nomObjet(shop)));
            }
        }
    }

    /** Un shop retiré oublie ses visites (en mémoire ; la base garde l'historique). */
    public void oublier(Shop shop) {
        this.compteur.oublier(shop.id());
    }
}
