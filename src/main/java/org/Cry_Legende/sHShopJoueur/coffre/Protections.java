package org.Cry_Legende.sHShopJoueur.coffre;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Un shop ne se casse jamais comme un coffre normal : le propriétaire casse un shop vide (il se ferme et tout lui
 * revient), le chef d'île retire celui d'un ancien membre (tout revient au propriétaire), les explosions et les mobs
 * ne le touchent pas. Un Coffre boutique posé mais pas encore réglé rend l'objet Coffre boutique de son niveau.
 */
public final class Protections implements Listener {

    private static final Title.Times RAPIDE = Title.Times.times(Duration.ZERO, Duration.ofMillis(1500), Duration.ofMillis(300));

    private final SHShopJoueur plugin;
    private final AccesIle acces;

    public Protections(SHShopJoueur plugin, AccesIle acces) {
        this.plugin = plugin;
        this.acces = acces;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void casse(BlockBreakEvent evenement) {
        Block bloc = evenement.getBlock();
        if (!Blocs.porteShop(bloc.getType())) {
            return;
        }
        Optional<Shop> trouve = this.plugin.registre().parBloc(CleBloc.de(bloc));
        if (trouve.isEmpty()) {
            long ancien = CoffreBoutique.shopDuBloc(bloc);
            if (CoffreBoutique.niveauDuBloc(bloc) > 0 && ancien >= 0 && this.plugin.registre().parId(ancien).isPresent()) {
                // coffre d'un shop qui ferme : il disparaît tout seul
                evenement.setCancelled(true);
            }
            // sinon : coffre resté d'un shop disparu, il se casse comme un coffre ordinaire
            return;
        }
        evenement.setCancelled(true);
        Shop shop = trouve.get();
        Player joueur = evenement.getPlayer();
        this.plugin.surLeFilDuServeur(() -> {
            if (shop.retire() || shop.enFermeture()) {
                return;
            }
            // retirer un shop : gérer les coffres de l'île et pouvoir y casser (le chef a tout, le staff aussi)
            boolean peutRetirer = this.acces.peut(joueur, shop, AccesIle.Droit.RETIRER);
            boolean vide = this.plugin.stocks().stock(shop).vide();
            switch (Casse.decider(peutRetirer, vide)) {
                case FERMER -> this.plugin.fermeture().fermer(joueur, shop, "casse");
                case VIDER_D_ABORD -> refuser(joueur, "protections.vider-d-abord", Map.of());
                case REFUS -> {
                    String nom = this.plugin.nomDuShop(shop);
                    refuser(joueur, "protections.pas-a-vous", Map.of("ile", nom, "proprietaire", nom));
                }
            }
        });
    }

    /**
     * Coffre boutique pas encore réglé cassé : le coffre ordinaire qui tombe redevient le Coffre boutique de son niveau ;
     * ce que des entonnoirs y avaient mis tombe aussi, rien n'est perdu. Avant tous les autres plugins (LOWEST) : un
     * ramassage automatique ou un enchantement qui prend le butin à la place du sol prend déjà le bon objet.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void objetsDuCoffreNonRegle(org.bukkit.event.block.BlockDropItemEvent evenement) {
        if (!(evenement.getBlockState() instanceof org.bukkit.block.TileState etat)) {
            return;
        }
        Integer niveau = etat.getPersistentDataContainer().get(CoffreBoutique.NIVEAU, org.bukkit.persistence.PersistentDataType.INTEGER);
        if (niveau == null || niveau <= 0 || etat.getPersistentDataContainer().has(CoffreBoutique.SHOP)) {
            return;
        }
        // le coffre rendu porte l'île d'où il vient et ce qu'elle portait de shops : le reposer sur cette île est un déplacement
        // tant qu'elle en porte moins (limite de shops par île). Le coffre cassé est déjà oublié des attentes : il compte en plus.
        org.Cry_Legende.sHShopJoueur.boutique.CleBloc cle = org.Cry_Legende.sHShopJoueur.boutique.CleBloc.de(bloc(evenement));
        java.util.UUID ile = this.plugin.limiteShops().ileDuBloc(cle);
        int compteAvant = ile == null ? 0 : this.plugin.limiteShops().compter(ile)
                + (this.plugin.coffresEnAttente().attente(cle).isPresent() ? 0 : 1);
        Component nom = etat instanceof org.bukkit.Nameable nomme ? nomme.customName() : null;
        for (org.bukkit.entity.Item objet : evenement.getItems()) {
            ItemStack pile = objet.getItemStack();
            if (!coffreDuBloc(pile, nom)) {
                continue;
            }
            ItemStack rendu = CoffreBoutique.creer(this.plugin.messages(), this.plugin.settings(), niveau, null, null, ile, compteAvant);
            if (nom != null) {
                rendu.editMeta(meta -> meta.customName(nom));
            }
            if (pile.getAmount() > 1) {
                objet.setItemStack(pile.asQuantity(pile.getAmount() - 1));
                bloc(evenement).getWorld().dropItemNaturally(bloc(evenement).getLocation().add(0.5, 0.5, 0.5), rendu);
            } else {
                objet.setItemStack(rendu);
            }
            return;
        }
    }

    /** L'objet du coffre cassé lui-même : un coffre sans rien d'autre que le nom donné au bloc (enclume), jamais son contenu. */
    private static boolean coffreDuBloc(ItemStack pile, Component nom) {
        if (pile.getType() != Material.CHEST) {
            return false;
        }
        if (!pile.hasItemMeta()) {
            return nom == null;
        }
        org.bukkit.inventory.meta.ItemMeta meta = pile.getItemMeta();
        return nom != null && nom.equals(meta.customName()) && meta.getPersistentDataContainer().isEmpty();
    }

    private static Block bloc(org.bukkit.event.block.BlockDropItemEvent evenement) {
        return evenement.getBlock();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosion(EntityExplodeEvent evenement) {
        evenement.blockList().removeIf(this::protege);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosionDeBloc(BlockExplodeEvent evenement) {
        evenement.blockList().removeIf(this::protege);
    }

    /** Wither, ravageur, mobs qui changent un bloc. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void changement(EntityChangeBlockEvent evenement) {
        if (protege(evenement.getBlock())) {
            evenement.setCancelled(true);
        }
    }

    private boolean protege(Block bloc) {
        return Blocs.porteShop(bloc.getType())
                && (this.plugin.registre().parBloc(CleBloc.de(bloc)).isPresent() || CoffreBoutique.niveauDuBloc(bloc) > 0);
    }

    private void refuser(Player joueur, String cle, Map<String, String> variables) {
        Component raison = this.plugin.messages().texte(cle, variables);
        joueur.showTitle(Title.title(Component.empty(), raison, RAPIDE));
        this.plugin.settings().sonRefus().jouer(joueur);
    }
}
