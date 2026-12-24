package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.ile.LimiteShops;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pose d'un Coffre boutique : le bloc est marqué (niveau, joueur) puis le choix de l'objet s'ouvre, ou le shop est
 * reposé tel quel si le coffre garde des réglages. Un Coffre boutique ne se colle jamais à un coffre voisin pour
 * former un coffre double (sauf les coffres doubles venus des anciens shops ChestShop).
 */
public final class Pose implements Listener {

    /** Ce qui suit la pose (choix de l'objet, ou réouverture d'un shop ramassé). */
    public interface Suite {
        void apresPose(Player joueur, Block bloc, int niveau, ReglagesSauves reglages);
    }

    private static final List<BlockFace> COTES = List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

    private final SHShopJoueur plugin;
    private final Suite suite;

    public Pose(SHShopJoueur plugin, Suite suite) {
        this.plugin = plugin;
        this.suite = suite;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pose(BlockPlaceEvent evenement) {
        Block bloc = evenement.getBlockPlaced();
        if (bloc.getType() != Material.CHEST && bloc.getType() != Material.TRAPPED_CHEST) {
            return;
        }
        int niveau = CoffreBoutique.niveau(evenement.getItemInHand());
        if (niveau <= 0) {
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> separerDesShops(bloc));
            return;
        }
        Player joueur = evenement.getPlayer();
        if (!joueur.hasPermission(Permissions.CREATE)) {
            evenement.setCancelled(true);
            this.plugin.messages().envoyer(joueur, "erreur.permission");
            return;
        }
        // un shop appartient à l'île où il est posé : seul qui gère ses coffres (CHEST_ACCESS) en pose un
        if (!this.plugin.acces().peutSurIle(joueur, this.plugin.limiteShops().ileDuBloc(CleBloc.de(bloc)),
                org.Cry_Legende.sHShopJoueur.ile.AccesIle.Droit.GERER)) {
            evenement.setCancelled(true);
            this.plugin.settings().sonRefus().jouer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.pose-droit-ile");
            return;
        }
        // limite de shops de l'île : seule la pose d'un shop de plus est refusée (pas un shop ramassé reposé sur son île),
        // le joueur garde son Coffre boutique
        Optional<LimiteShops.Depassement> depasse = this.plugin.limiteShops().depassement(joueur, bloc.getLocation(), evenement.getItemInHand());
        if (depasse.isPresent()) {
            evenement.setCancelled(true);
            this.plugin.settings().sonRefus().jouer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.limite-shops-ile", Map.of(
                    "nombre", String.valueOf(depasse.get().compte()), "limite", String.valueOf(depasse.get().limite())));
            return;
        }
        ReglagesSauves reglages = CoffreBoutique.reglages(evenement.getItemInHand());
        CoffreBoutique.marquerBloc(bloc, niveau, joueur.getUniqueId());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (!estCoffreBoutique(bloc)) {
                return;
            }
            rendreSimple(bloc);
            // une étiquette dès la pose : sinon, pas encore réglé, il ressemble à un coffre ordinaire
            this.plugin.coffresEnAttente().poser(bloc, niveau, joueur.getUniqueId());
            this.suite.apresPose(joueur, bloc, niveau, reglages);
        });
    }

    /** Un coffre ordinaire posé contre un Coffre boutique reste un coffre simple, et le shop aussi. */
    private void separerDesShops(Block bloc) {
        if (bloc.getType() != Material.CHEST && bloc.getType() != Material.TRAPPED_CHEST) {
            return;
        }
        for (BlockFace cote : COTES) {
            Block voisin = bloc.getRelative(cote);
            if (estCoffreBoutique(voisin) && !estCoffreDoubleVenuDeChestShop(voisin)) {
                rendreSimple(voisin);
                rendreSimple(bloc);
            }
        }
    }

    private boolean estCoffreBoutique(Block bloc) {
        return (bloc.getType() == Material.CHEST || bloc.getType() == Material.TRAPPED_CHEST)
                && (CoffreBoutique.niveauDuBloc(bloc) > 0 || this.plugin.registre().parBloc(CleBloc.de(bloc)).isPresent());
    }

    private boolean estCoffreDoubleVenuDeChestShop(Block bloc) {
        Optional<Shop> shop = this.plugin.registre().parBloc(CleBloc.de(bloc));
        return shop.isPresent() && shop.get().bloc2() != null;
    }

    /** Remet un coffre (et la moitié à laquelle il était collé) en coffre simple. */
    static void rendreSimple(Block bloc) {
        if (!(bloc.getBlockData() instanceof Chest donnees) || donnees.getType() == Chest.Type.SINGLE) {
            return;
        }
        BlockFace versAutreMoitie = autreMoitie(donnees);
        donnees.setType(Chest.Type.SINGLE);
        bloc.setBlockData(donnees, false);
        Block autre = bloc.getRelative(versAutreMoitie);
        if (autre.getBlockData() instanceof Chest donneesAutre && donneesAutre.getType() != Chest.Type.SINGLE) {
            donneesAutre.setType(Chest.Type.SINGLE);
            autre.setBlockData(donneesAutre, false);
        }
    }

    /** Côté où se trouve l'autre moitié d'un coffre double (vue de face : « gauche » est à la droite du coffre). */
    private static BlockFace autreMoitie(Chest donnees) {
        BlockFace face = donnees.getFacing();
        BlockFace droiteDuCoffre = switch (face) {
            case NORTH -> BlockFace.EAST;
            case SOUTH -> BlockFace.WEST;
            case EAST -> BlockFace.SOUTH;
            default -> BlockFace.NORTH;
        };
        return donnees.getType() == Chest.Type.LEFT ? droiteDuCoffre : droiteDuCoffre.getOppositeFace();
    }
}
