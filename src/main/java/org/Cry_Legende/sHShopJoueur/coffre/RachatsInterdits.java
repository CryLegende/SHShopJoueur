package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Section rachat-interdit de config.yml appliquée aux shops déjà ouverts : au démarrage et à chaque /shsj reload, un shop
 * qui rachète un objet interdit arrête de le racheter (sa vente reste). Son propriétaire est prévenu tout de suite s'il
 * est là, sinon à sa prochaine connexion (avis gardés dans avis-rachat.yml jusqu'à ce qu'il les lise). Le fichier est lu une
 * fois, au démarrage, et récrit en arrière-plan quand un avis arrive ou est lu.
 */
public final class RachatsInterdits implements Listener {

    private final SHShopJoueur plugin;
    private final File fichier;
    /** Avis pas encore lus, par gérant (sur le fil du serveur). */
    private final Map<UUID, List<String>> enAttente = new LinkedHashMap<>();

    public RachatsInterdits(SHShopJoueur plugin) {
        this.plugin = plugin;
        this.fichier = new File(plugin.getDataFolder(), "avis-rachat.yml");
        if (this.fichier.exists()) {
            YamlConfiguration lu = YamlConfiguration.loadConfiguration(this.fichier);
            for (String cle : lu.getKeys(false)) {
                try {
                    this.enAttente.put(UUID.fromString(cle), new ArrayList<>(lu.getStringList(cle)));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("avis-rachat.yml : « " + cle + " » n'est pas un numéro de joueur, ignoré.");
                }
            }
        }
    }

    /** Coupe le rachat interdit de chaque shop ; rend le nombre de shops coupés. Sur le fil du serveur. */
    public int couper() {
        Map<UUID, List<String>> avis = new LinkedHashMap<>();
        int coupes = 0;
        for (Shop shop : this.plugin.registre().tous()) {
            boolean coupe;
            boolean vend;
            synchronized (shop) {
                coupe = shop.rachete() && this.plugin.settings().rachatInterdit(shop.identite());
                vend = shop.vend();
                if (coupe) {
                    shop.prix(shop.lot(), shop.prixVente(), -1);
                    shop.limiteRachat(-1);
                }
            }
            if (!coupe) {
                continue;
            }
            coupes++;
            String nom = this.plugin.nomObjet(shop);
            // prévenus : les gérants de l'île du shop
            for (UUID gerant : this.plugin.acces().gerants(shop)) {
                avis.computeIfAbsent(gerant, u -> new ArrayList<>()).add((vend ? "+" : "-") + nom);
            }
            if (this.plugin.etiquettes() != null) {
                this.plugin.etiquettes().redessiner(shop);
            }
        }
        if (coupes == 0) {
            return 0;
        }
        this.plugin.getLogger().info("Rachat interdit : " + coupes + " shop(s) ne rachètent plus leur objet ("
                + avis.size() + " gérant(s) prévenus).");
        avis.forEach((gerant, lignes) -> this.enAttente.computeIfAbsent(gerant, u -> new ArrayList<>()).addAll(lignes));
        ecrire();
        for (UUID proprietaire : avis.keySet()) {
            Player present = this.plugin.getServer().getPlayer(proprietaire);
            if (present != null) {
                livrer(present);
            }
        }
        return coupes;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void connexion(PlayerJoinEvent evenement) {
        Player joueur = evenement.getPlayer();
        // après les messages d'arrivée, pour qu'il le voie
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
            if (joueur.isOnline()) {
                livrer(joueur);
            }
        }, 80L);
    }

    private void livrer(Player joueur) {
        List<String> lignes = this.enAttente.remove(joueur.getUniqueId());
        if (lignes == null || lignes.isEmpty()) {
            return;
        }
        this.plugin.messages().envoyer(joueur, "info.rachat-coupe");
        boolean videAuMoinsUn = false;
        for (String ligne : lignes) {
            boolean vend = ligne.startsWith("+");
            videAuMoinsUn |= !vend;
            String nom = ligne.length() > 1 ? ligne.substring(1) : ligne;
            joueur.sendMessage(this.plugin.messages().texte(vend ? "info.rachat-coupe-ligne" : "info.rachat-coupe-ligne-vide",
                    Map.of("objet", nom)));
        }
        if (videAuMoinsUn) {
            joueur.sendMessage(this.plugin.messages().texte("info.rachat-coupe-conseil", Map.of()));
        }
        ecrire();
    }

    /** Récrit le fichier en arrière-plan, d'un coup (fichier voisin puis remplacement). */
    private void ecrire() {
        YamlConfiguration copie = new YamlConfiguration();
        this.enAttente.forEach((gerant, lignes) -> copie.set(gerant.toString(), List.copyOf(lignes)));
        this.plugin.arrierePlan().execute(() -> {
            File voisin = new File(this.fichier.getParentFile(), this.fichier.getName() + ".tmp");
            try {
                copie.save(voisin);
                Files.move(voisin.toPath(), this.fichier.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                this.plugin.getLogger().log(Level.WARNING, "avis-rachat.yml non enregistré : " + e.getMessage(), e);
            }
        });
    }
}
