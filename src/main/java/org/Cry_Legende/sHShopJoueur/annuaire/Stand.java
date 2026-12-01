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
 * Obtenir un Coffre boutique (500 points d'expérience pour tout le monde, réglable dans coffre.prix) : depuis « Shops
 * joueurs », « Mes shops », ou un bloc du stand du spawn (stand.blocs). Le prix est pris seulement si le coffre trouve
 * sa place dans l'inventaire.
 */
public final class Stand implements Listener {

    private final SHShopJoueur plugin;

    public Stand(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** « 500 XP », « 1 Éclat d'écho et 500 SHCoins », ou « gratuit ». */
    public String prix() {
        Settings.PrixCoffre prix = this.plugin.settings().prixCoffre();
        List<String> morceaux = new ArrayList<>();
        prix.objets().forEach((materiau, quantite) -> {
            String nom = this.plugin.nomsFrancais().objet(materiau.getKey().getKey());
            morceaux.add(quantite + " " + (nom != null ? nom : materiau.name().toLowerCase(Locale.ROOT)));
        });
        if (prix.xp() > 0) {
            morceaux.add(Prix.ecrireEntier(prix.xp()) + " XP");
        }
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
        if (prix.xp() > 0 && joueur.calculateTotalExperiencePoints() < prix.xp()) {
            m.envoyer(joueur, "erreur.coffre-xp", Map.of("xp", Prix.ecrireEntier(prix.xp()),
                    "vous", Prix.ecrireEntier(joueur.calculateTotalExperiencePoints())));
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        if (prix.centimes() > 0 && this.plugin.economie().solde(joueur) < prix.centimes()) {
            m.envoyer(joueur, "erreur.coffre-prix", Map.of("prix", prix()));
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        // le paiement d'abord (il peut libérer une case), puis le coffre ; s'il ne rentre pas, tout est rendu
        List<ItemStack> payes = new ArrayList<>();
        for (Map.Entry<Material, Integer> e : prix.objets().entrySet()) {
            ItemStack paiement = ItemStack.of(e.getKey(), e.getValue());
            payes.add(paiement);
            joueur.getInventory().removeItem(paiement.clone());
        }
        ItemStack coffre = CoffreBoutique.creer(m, this.plugin.settings(), 1, null, null);
        if (!joueur.getInventory().addItem(coffre.clone()).isEmpty()) {
            rendre(joueur, payes);
            m.envoyer(joueur, "erreur.inventaire-plein");
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        if (prix.centimes() > 0 && !this.plugin.economie().retirer(joueur, prix.centimes())) {
            joueur.getInventory().removeItem(coffre.clone());
            rendre(joueur, payes);
            m.envoyer(joueur, "erreur.coffre-prix", Map.of("prix", prix()));
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        if (prix.xp() > 0) {
            // tout le reste est payé : l'XP part en dernier (rien ne peut plus échouer après)
            joueur.setExperienceLevelAndProgress(Math.max(0, joueur.calculateTotalExperiencePoints() - prix.xp()));
        }
        m.envoyer(joueur, "succes.coffre-obtenu", Map.of("prix", prix()));
        this.plugin.settings().sonValidation().jouer(joueur);
    }

    private void rendre(Player joueur, List<ItemStack> objets) {
        for (ItemStack reste : joueur.getInventory().addItem(objets.toArray(ItemStack[]::new)).values()) {
            joueur.getWorld().dropItemNaturally(joueur.getLocation(), reste);
        }
    }

    /** La confirmation d'achat, la même depuis le stand et depuis les menus. */
    public void demander(Player joueur) {
        Messages m = this.plugin.messages();
        this.plugin.dialogueConfirmation().demander(joueur,
                List.of(m.texte("dialogues.confirmation.titre", Map.of()), m.texte("menus.stand.question", Map.of("prix", prix()))),
                m.texte("menus.stand.oui", Map.of()), m.texte("dialogues.confirmation.non", Map.of()), this::acheter, qui -> { });
    }

    /**
     * Les pancartes du stand (stand.pancartes) reçoivent les 4 lignes de menus.stand.pancarte, cirées : au démarrage pour
     * les chunks déjà chargés, puis quand leur chunk se charge. Une pancarte déjà à jour n'est pas réécrite.
     */
    public void ecrirePancartes() {
        for (String cle : this.plugin.settings().standPancartes()) {
            String[] m = cle.split(",");
            org.bukkit.World monde = this.plugin.getServer().getWorld(m[0]);
            if (monde != null && monde.isChunkLoaded(Integer.parseInt(m[1]) >> 4, Integer.parseInt(m[3]) >> 4)) {
                ecrire(monde.getBlockAt(Integer.parseInt(m[1]), Integer.parseInt(m[2]), Integer.parseInt(m[3])));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void chunk(org.bukkit.event.world.ChunkLoadEvent evenement) {
        if (this.plugin.settings().standPancartes().isEmpty()) {
            return;
        }
        org.bukkit.Chunk chunk = evenement.getChunk();
        String monde = chunk.getWorld().getName();
        for (String cle : this.plugin.settings().standPancartes()) {
            String[] m = cle.split(",");
            if (m[0].equals(monde) && Integer.parseInt(m[1]) >> 4 == chunk.getX() && Integer.parseInt(m[3]) >> 4 == chunk.getZ()) {
                this.plugin.surLeFilDuServeur(this::ecrirePancartes);
                return;
            }
        }
    }

    private void ecrire(Block bloc) {
        if (!(bloc.getState() instanceof org.bukkit.block.Sign pancarte)) {
            return;
        }
        List<Component> lignes = this.plugin.messages().lignes("menus.stand.pancarte", Map.of("prix", prix()));
        org.bukkit.block.sign.SignSide face = pancarte.getSide(org.bukkit.block.sign.Side.FRONT);
        boolean change = !pancarte.isWaxed();
        for (int i = 0; i < 4; i++) {
            Component ligne = i < lignes.size() ? lignes.get(i) : Component.empty();
            if (!ligne.equals(face.line(i))) {
                face.line(i, ligne);
                change = true;
            }
        }
        if (change) {
            pancarte.setWaxed(true);
            pancarte.update(true, false);
        }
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
        this.plugin.surLeFilDuServeur(() -> demander(joueur));
    }

    private boolean estDuStand(Block bloc) {
        String cle = bloc.getWorld().getName() + "," + bloc.getX() + "," + bloc.getY() + "," + bloc.getZ();
        return this.plugin.settings().standBlocs().contains(cle);
    }
}
