package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Attente;
import org.Cry_Legende.sHShopJoueur.boutique.Attentes;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.CleChunk;
import org.Cry_Legende.sHShopJoueur.donnees.DepotAttentes;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Les Coffres boutique posés mais pas encore réglés : sans eux, un Coffre boutique posé ressemble à un coffre ordinaire.
 * Chacun a son étiquette (jauge, « Coffre boutique », quoi faire) jusqu'à ce qu'il devienne un shop ou soit cassé.
 * Gardés en base pour revenir après un redémarrage ; un coffre disparu pendant un arrêt est oublié quand son chunk arrive.
 * Les événements arrivent sur plusieurs fils (régions) : le registre est concurrent.
 */
public final class CoffresEnAttente implements Listener {

    private final SHShopJoueur plugin;
    private final DepotAttentes depot;
    private final Attentes attentes = new Attentes();

    public CoffresEnAttente(SHShopJoueur plugin, DepotAttentes depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    /** Au démarrage, avant les étiquettes. */
    public void charger() throws SQLException {
        this.depot.charger().forEach(this.attentes::ajouter);
    }

    public List<Attente> dansChunk(CleChunk chunk) {
        return this.attentes.dansChunk(chunk);
    }

    public Optional<Attente> attente(CleBloc bloc) {
        return this.attentes.a(bloc);
    }

    /** Tous les Coffres boutique posés pas encore réglés (copie). */
    public java.util.Collection<Attente> attentes() {
        return this.attentes.toutes();
    }

    /** Un Coffre boutique vient d'être posé (bloc déjà marqué) : en attente jusqu'à son réglage. Sur le fil du serveur. */
    public void poser(Block bloc, int niveau, UUID proprietaire) {
        BlockFace face = bloc.getBlockData() instanceof Directional d ? d.getFacing() : BlockFace.SOUTH;
        Attente attente = new Attente(CleBloc.de(bloc), proprietaire, niveau, face);
        this.attentes.ajouter(attente);
        this.plugin.etiquettes().afficherAttente(attente);
        // un coffre posé compte comme eu : le premier coffre offert n'est plus pour ce joueur
        this.plugin.premierCoffre().noter(proprietaire, false);
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.ajouter(attente);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Coffre boutique en " + attente.bloc() + " pas noté en attente", e);
            }
        });
    }

    /** Devenu un shop, ou cassé : plus en attente, son étiquette part. */
    public void oublier(CleBloc bloc) {
        if (this.attentes.retirer(bloc).isEmpty()) {
            return;
        }
        this.plugin.etiquettes().retirerAttente(bloc);
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.retirer(bloc);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Coffre boutique en " + bloc + " pas retiré des attentes", e);
            }
        });
    }

    /**
     * Le bloc est toujours un Coffre boutique pas réglé ; sinon l'attente est oubliée. Un shop enregistré juste avant un arrêt
     * peut exister sans que son bloc porte encore son numéro. Sur le fil du serveur, chunk chargé.
     */
    public boolean toujoursLa(Attente attente) {
        World monde = this.plugin.getServer().getWorld(attente.bloc().monde());
        if (monde == null) {
            return false;
        }
        Block bloc = monde.getBlockAt(attente.bloc().x(), attente.bloc().y(), attente.bloc().z());
        boolean la = bloc.getType() == Material.CHEST && CoffreBoutique.niveauDuBloc(bloc) > 0 && CoffreBoutique.shopDuBloc(bloc) < 0
                && this.plugin.registre().parBloc(attente.bloc()).isEmpty();
        if (!la) {
            oublier(attente.bloc());
        }
        return la;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void casse(BlockBreakEvent evenement) {
        CleBloc cle = CleBloc.de(evenement.getBlock());
        if (this.attentes.a(cle).isPresent()) {
            oublier(cle);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explosion(EntityExplodeEvent evenement) {
        for (Block bloc : evenement.blockList()) {
            CleBloc cle = CleBloc.de(bloc);
            if (this.attentes.a(cle).isPresent()) {
                oublier(cle);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void explosionBloc(BlockExplodeEvent evenement) {
        for (Block bloc : evenement.blockList()) {
            CleBloc cle = CleBloc.de(bloc);
            if (this.attentes.a(cle).isPresent()) {
                oublier(cle);
            }
        }
    }
}
