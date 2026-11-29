package org.Cry_Legende.sHShopJoueur.annuaire;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Obtenir un Coffre boutique (décision 1 A : un éclat d'écho pour tout le monde, réglable dans coffre.prix) : depuis
 * « Shops joueurs », « Mes shops », ou un bloc du stand du spawn (stand.blocs). Le prix est pris seulement si le coffre
 * trouve sa place dans l'inventaire.
 */
public final class Stand implements Listener {

    private final SHShopJoueur plugin;

    public Stand(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** « 1 Éclat d'écho », « 1 Éclat d'écho et 500 SHCoins », ou « gratuit ». */
    public String prix() {
        Settings.PrixCoffre prix = this.plugin.settings().prixCoffre();
        List<String> morceaux = new ArrayList<>();
        prix.objets().forEach((materiau, quantite) -> {
            String nom = this.plugin.nomsFrancais().objet(materiau.getKey().getKey());
            morceaux.add(quantite + " " + (nom != null ? nom : materiau.name().toLowerCase(Locale.ROOT)));
        });
        if (prix.centimes() > 0) {
            morceaux.add(Prix.ecrire(prix.centimes()) + " SHCoins");
        }
        return morceaux.isEmpty() ? this.plugin.messages().brut("menus.stand.gratuit", Map.of()) : String.join(" et ", morceaux);
    }

    public List<Component> description() {
        return this.plugin.messages().lignes("menus.stand.description", Map.of("prix", prix()));
    }

    /** Paie et donne un Coffre boutique niveau I ; un refus donne sa raison. */
    public void acheter(Player joueur) {
        Messages m = this.plugin.messages();
        Settings.PrixCoffre prix = this.plugin.settings().prixCoffre();
        for (Map.Entry<Material, Integer> e : prix.objets().entrySet()) {
            if (!joueur.getInventory().containsAtLeast(ItemStack.of(e.getKey()), e.getValue())) {
                m.envoyer(joueur, "erreur.coffre-prix", Map.of("prix", prix()));
                this.plugin.settings().sonRefus().jouer(joueur);
                return;
            }
        }
        if (prix.centimes() > 0 && this.plugin.economie().solde(joueur) < prix.centimes()) {
            m.envoyer(joueur, "erreur.coffre-prix", Map.of("prix", prix()));
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        if (joueur.getInventory().firstEmpty() < 0) {
            m.envoyer(joueur, "erreur.inventaire-plein");
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        if (prix.centimes() > 0 && !this.plugin.economie().retirer(joueur, prix.centimes())) {
            m.envoyer(joueur, "erreur.coffre-prix", Map.of("prix", prix()));
            return;
        }
        for (Map.Entry<Material, Integer> e : prix.objets().entrySet()) {
            joueur.getInventory().removeItem(ItemStack.of(e.getKey(), e.getValue()));
        }
        joueur.getInventory().addItem(CoffreBoutique.creer(m, this.plugin.settings(), 1, null, null));
        m.envoyer(joueur, "succes.coffre-obtenu", Map.of("prix", prix()));
        this.plugin.settings().sonValidation().jouer(joueur);
    }

    /** Un bloc du stand ouvre la confirmation d'achat. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void clic(PlayerInteractEvent evenement) {
        if (evenement.getAction() != Action.RIGHT_CLICK_BLOCK || evenement.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block bloc = evenement.getClickedBlock();
        if (bloc == null || !estDuStand(bloc)) {
            return;
        }
        evenement.setCancelled(true);
        Player joueur = evenement.getPlayer();
        this.plugin.surLeFilDuServeur(() -> {
            Messages m = this.plugin.messages();
            this.plugin.dialogueConfirmation().demander(joueur,
                    List.of(m.texte("dialogues.confirmation.titre", Map.of()), m.texte("menus.stand.question", Map.of("prix", prix()))),
                    m.texte("menus.stand.oui", Map.of()), m.texte("dialogues.confirmation.non", Map.of()), this::acheter, qui -> { });
        });
    }

    private boolean estDuStand(Block bloc) {
        String cle = bloc.getWorld().getName() + "," + bloc.getX() + "," + bloc.getY() + "," + bloc.getZ();
        return this.plugin.settings().standBlocs().contains(cle);
    }
}
