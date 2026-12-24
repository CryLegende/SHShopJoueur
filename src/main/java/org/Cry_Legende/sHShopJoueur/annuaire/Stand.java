package org.Cry_Legende.sHShopJoueur.annuaire;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.socle.Dons;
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
 * Obtenir un Coffre boutique (500 points d'expérience, réglable dans coffre.prix) : depuis « Shops joueurs », « Mes
 * shops », ou un bloc du stand du spawn (stand.blocs). Le prix est pris seulement si le coffre trouve sa place dans
 * l'inventaire. Le premier coffre d'un joueur est offert après 4 h de jeu (coffre.premier-offert, {@link PremierCoffre}).
 */
public final class Stand implements Listener {

    /**
     * Blocs du stand et chunks de ses pancartes, lus une fois pour des réglages donnés : chaque clic droit et chaque
     * chunk chargé du serveur les consultent.
     */
    private record Lieux(Settings reglages, java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleBloc> blocs,
                         java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleChunk> chunksPancartes) {

        static Lieux de(Settings reglages) {
            java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleBloc> blocs = new java.util.HashSet<>();
            for (String cle : reglages.standBlocs()) {
                blocs.add(bloc(cle));
            }
            java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleChunk> chunks = new java.util.HashSet<>();
            for (String cle : reglages.standPancartes()) {
                chunks.add(bloc(cle).chunk());
            }
            return new Lieux(reglages, java.util.Set.copyOf(blocs), java.util.Set.copyOf(chunks));
        }

        /** « monde,x,y,z » tel que les réglages le gardent. */
        private static org.Cry_Legende.sHShopJoueur.boutique.CleBloc bloc(String cle) {
            String[] m = cle.split(",");
            return new org.Cry_Legende.sHShopJoueur.boutique.CleBloc(m[0], Integer.parseInt(m[1]), Integer.parseInt(m[2]),
                    Integer.parseInt(m[3]));
        }
    }

    private final SHShopJoueur plugin;
    private volatile Lieux lieux;

    public Stand(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    /** Les lieux du stand pour les réglages en service (relus après un /shsj reload). */
    private Lieux lieux() {
        Settings reglages = this.plugin.settings();
        Lieux connus = this.lieux;
        if (connus == null || connus.reglages() != reglages) {
            connus = Lieux.de(reglages);
            this.lieux = connus;
        }
        return connus;
    }

    /** « 500 XP », « 1 Éclat d'écho et 500 SHCoins », ou « gratuit ». */
    public String prix() {
        Settings.PrixCoffre prix = this.plugin.settings().prixCoffre();
        Messages m = this.plugin.messages();
        List<String> morceaux = new ArrayList<>();
        prix.objets().forEach((materiau, quantite) -> {
            String nom = this.plugin.nomsFrancais().objet(materiau.getKey().getKey());
            morceaux.add(m.brut("menus.stand.prix-objet", Map.of("quantite", String.valueOf(quantite),
                    "objet", nom != null ? nom : materiau.name().toLowerCase(Locale.ROOT))));
        });
        if (prix.xp() > 0) {
            morceaux.add(m.brut("menus.stand.prix-xp", Map.of("xp", Prix.ecrireEntier(prix.xp()))));
        }
        if (prix.centimes() > 0) {
            morceaux.add(m.brut("menus.stand.prix-shcoins", Map.of("montant", Prix.ecrire(prix.centimes()))));
        }
        return morceaux.isEmpty() ? m.brut("menus.stand.gratuit", Map.of()) : String.join(m.brut("menus.stand.prix-et", Map.of()), morceaux);
    }

    /** Le bouton des menus : le prix, « offert » pour son premier coffre, ou quand le premier devient offert. */
    public List<Component> description(Player joueur) {
        String cle = switch (this.plugin.premierCoffre().etat(joueur)) {
            case OFFERT -> "menus.stand.description-offert";
            case PLUS_TARD -> "menus.stand.description-plus-tard";
            case PAYANT -> "menus.stand.description";
        };
        return this.plugin.messages().lignes(cle, Map.of("prix", prix()));
    }

    /**
     * Donne un Coffre boutique niveau I : offert si c'est le premier du joueur (relu ici), sinon payé ; un refus donne sa
     * raison. « annonceOffert » : la fenêtre a dit « offert » ; si entre-temps il ne l'est plus (un coffre posé, un shop),
     * rien n'est payé sans une nouvelle fenêtre qui dit le prix.
     */
    private void acheter(Player joueur, boolean annonceOffert) {
        Messages m = this.plugin.messages();
        if (this.plugin.premierCoffre().etat(joueur) == PremierCoffre.Etat.OFFERT) {
            offrir(joueur);
            return;
        }
        if (annonceOffert) {
            m.envoyer(joueur, "erreur.coffre-plus-offert", Map.of("prix", prix()));
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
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
        this.plugin.premierCoffre().noter(joueur.getUniqueId(), false);
        m.envoyer(joueur, "succes.coffre-obtenu", Map.of("prix", prix()));
        this.plugin.settings().sonValidation().jouer(joueur);
    }

    private void offrir(Player joueur) {
        Messages m = this.plugin.messages();
        ItemStack coffre = CoffreBoutique.creer(m, this.plugin.settings(), 1, null, null);
        if (!joueur.getInventory().addItem(coffre.clone()).isEmpty()) {
            m.envoyer(joueur, "erreur.inventaire-plein");
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        this.plugin.premierCoffre().noter(joueur.getUniqueId(), true);
        m.envoyer(joueur, "succes.coffre-offert");
        this.plugin.settings().sonValidation().jouer(joueur);
    }

    private void rendre(Player joueur, List<ItemStack> objets) {
        Dons.donner(joueur, objets);
    }

    /** La confirmation, la même depuis le stand et depuis les menus ; elle dit si le coffre est offert, ou quand il le sera. */
    public void demander(Player joueur) {
        Messages m = this.plugin.messages();
        List<Component> lignes = new ArrayList<>();
        lignes.add(m.texte("dialogues.confirmation.titre", Map.of()));
        PremierCoffre.Etat etat = this.plugin.premierCoffre().etat(joueur);
        if (etat == PremierCoffre.Etat.OFFERT) {
            lignes.add(m.texte("menus.stand.question-offert", Map.of()));
        } else {
            lignes.add(m.texte("menus.stand.question", Map.of("prix", prix())));
            if (etat == PremierCoffre.Etat.PLUS_TARD) {
                lignes.add(m.texte("menus.stand.question-plus-tard", Map.of()));
            }
        }
        this.plugin.dialogueConfirmation().demander(joueur, lignes, m.texte("menus.stand.oui", Map.of()),
                m.texte("dialogues.confirmation.non", Map.of()), qui -> acheter(qui, etat == PremierCoffre.Etat.OFFERT), qui -> { });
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
        java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleChunk> chunks = lieux().chunksPancartes();
        if (chunks.isEmpty()) {
            return;
        }
        org.bukkit.Chunk chunk = evenement.getChunk();
        if (chunks.contains(new org.Cry_Legende.sHShopJoueur.boutique.CleChunk(chunk.getWorld().getName(), chunk.getX(), chunk.getZ()))) {
            this.plugin.surLeFilDuServeur(this::ecrirePancartes);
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
        java.util.Set<org.Cry_Legende.sHShopJoueur.boutique.CleBloc> blocs = lieux().blocs();
        return !blocs.isEmpty() && blocs.contains(org.Cry_Legende.sHShopJoueur.boutique.CleBloc.de(bloc));
    }
}
