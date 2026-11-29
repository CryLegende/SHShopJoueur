package org.Cry_Legende.sHShopJoueur.coffre;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.SaisieCreation;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.dialogues.DialogueCreation;
import org.Cry_Legende.sHShopJoueur.menus.MenuChoixObjet;
import org.Cry_Legende.sHShopJoueur.objets.Identite;
import org.Cry_Legende.sHShopJoueur.objets.RegleFamille;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Création d'un shop sur un Coffre boutique posé : choix de l'objet, fenêtre, enregistrement en base, puis le shop
 * apparaît. Un coffre ramassé avec ses réglages rouvre son shop sans rien demander.
 */
public final class Creation {

    /** Joueur qui doit cliquer un autre shop pour en copier l'objet. */
    private record CopieEnAttente(CleBloc bloc, int niveau, long expire) {
    }

    private static final long DUREE_COPIE_MS = 30_000;

    private final SHShopJoueur plugin;
    private final DialogueCreation dialogue;
    private final Map<UUID, CopieEnAttente> copies = new ConcurrentHashMap<>();

    public Creation(SHShopJoueur plugin, DialogueCreation dialogue) {
        this.plugin = plugin;
        this.dialogue = dialogue;
    }

    /** Juste après la pose d'un Coffre boutique. */
    public void apresPose(Player joueur, Block bloc, int niveau, ReglagesSauves reglages) {
        if (reglages != null) {
            ItemStack modele;
            try {
                modele = ItemStack.deserializeBytes(reglages.objet());
            } catch (RuntimeException e) {
                this.plugin.messages().envoyer(joueur, "erreur.reglages-illisibles");
                choisirObjet(joueur, CleBloc.de(bloc), niveau);
                return;
            }
            enregistrer(joueur, CleBloc.de(bloc), niveau, modele, reglages.lot(), reglages.prixVente(), reglages.prixRachat(),
                    "succes.shop-reinstalle");
            return;
        }
        choisirObjet(joueur, CleBloc.de(bloc), niveau);
    }

    /** Ouvre le choix de l'objet pour un Coffre boutique posé mais pas encore réglé. */
    public void choisirObjet(Player joueur, CleBloc bloc, int niveau) {
        new MenuChoixObjet(this.plugin, this, joueur, bloc, niveau).ouvrir(joueur);
    }

    /** Le joueur a choisi l'objet : la fenêtre s'ouvre. */
    public void objetChoisi(Player joueur, CleBloc bloc, int niveau, ItemStack objet) {
        ItemStack modele = objet.asOne();
        Identite identite = this.plugin.lecteur().identite(modele);
        this.dialogue.ouvrir(joueur, () -> corps(modele, identite), new DialogueCreation.Valeurs(SaisieCreation.Mode.VEND, "1", "", ""),
                false, (qui, mode, lot, vente, rachat) -> {
                    SaisieCreation.Resultat r = SaisieCreation.valider(mode, lot, vente, rachat, lotMaximum(niveau, modele),
                            this.plugin.settings().prixMaxCentimes(), this.plugin.settings().rachatPlafonne());
                    if (r.ok()) {
                        this.dialogue.patienter(qui);
                        enregistrer(qui, bloc, niveau, modele, r.lot(), r.prixVente(), r.prixRachat(), "succes.shop-ouvert");
                    }
                    return r;
                });
    }

    /** « Comme un autre shop » : le prochain shop cliqué dans les 30 secondes donne son objet. */
    public void commencerCopie(Player joueur, CleBloc bloc, int niveau) {
        this.copies.put(joueur.getUniqueId(), new CopieEnAttente(bloc, niveau, System.currentTimeMillis() + DUREE_COPIE_MS));
        joueur.closeInventory();
        this.plugin.messages().envoyer(joueur, "info.copie-cliquez-un-shop");
    }

    /** Vrai si ce joueur doit encore cliquer le shop à copier (le clic lui est réservé). */
    public boolean enCopie(UUID joueur) {
        CopieEnAttente copie = this.copies.get(joueur);
        return copie != null && copie.expire() >= System.currentTimeMillis();
    }

    /**
     * Changement des prix d'un shop ouvert : la même fenêtre qu'à la création, remplie avec les réglages actuels.
     * Seuls le propriétaire et le staff règlent un shop ; un membre qui range le stock ne le peut pas.
     */
    public void modifierPrix(Player joueur, Shop shop) {
        if (!joueur.getUniqueId().equals(shop.proprietaire()) && !joueur.hasPermission(org.Cry_Legende.sHShopJoueur.Permissions.BYPASS)) {
            this.plugin.messages().envoyer(joueur, "info.reglage-proprietaire-seul");
            return;
        }
        ItemStack modele = ItemStack.deserializeBytes(shop.objet());
        Identite identite = this.plugin.lecteur().identite(modele);
        int lot;
        long vente;
        long rachat;
        synchronized (shop) {
            lot = shop.lot();
            vente = shop.prixVente();
            rachat = shop.prixRachat();
        }
        SaisieCreation.Mode mode = vente >= 0 && rachat >= 0 ? SaisieCreation.Mode.LES_DEUX
                : vente >= 0 ? SaisieCreation.Mode.VEND : SaisieCreation.Mode.RACHETE;
        DialogueCreation.Valeurs valeurs = new DialogueCreation.Valeurs(mode, String.valueOf(lot),
                vente >= 0 ? Prix.ecrire(vente) : "", rachat >= 0 ? Prix.ecrire(rachat) : "");
        this.dialogue.ouvrir(joueur, () -> corps(modele, identite), valeurs, true, (qui, m, l, v, r) -> {
            SaisieCreation.Resultat resultat = SaisieCreation.valider(m, l, v, r, lotMaximum(shop.niveau(), modele),
                    this.plugin.settings().prixMaxCentimes(), this.plugin.settings().rachatPlafonne());
            if (resultat.ok()) {
                if (shop.retire()) {
                    this.dialogue.fermer(qui);
                    this.plugin.messages().envoyer(qui, "erreur.coffre-disparu");
                    return resultat;
                }
                shop.prix(resultat.lot(), resultat.prixVente(), resultat.prixRachat());
                this.dialogue.fermer(qui);
                this.plugin.etiquettes().redessiner(shop);
                this.plugin.messages().envoyer(qui, "succes.prix-changes", Map.of("objet", nom(modele)));
            }
            return resultat;
        });
    }

    /** Si ce joueur attend de copier un shop, prend l'objet de celui-ci et rend true. */
    public boolean copierSiEnAttente(Player joueur, Shop source) {
        CopieEnAttente copie = this.copies.remove(joueur.getUniqueId());
        if (copie == null || copie.expire() < System.currentTimeMillis()) {
            return false;
        }
        objetChoisi(joueur, copie.bloc(), copie.niveau(), ItemStack.deserializeBytes(source.objet()));
        return true;
    }

    /** Objet du dernier shop ouvert par ce joueur, s'il en a un. */
    public Optional<ItemStack> objetDuDernierShop(UUID joueur) {
        return this.plugin.registre().deProprietaire(joueur).stream().max(Comparator.comparingLong(Shop::creeLe))
                .map(s -> ItemStack.deserializeBytes(s.objet()));
    }

    /** Objets que le stock de ce niveau peut contenir (plafond du lot), au plus 3 456. */
    public int lotMaximum(int niveau, ItemStack modele) {
        int lignes = this.plugin.settings().niveau(niveau).lignes();
        return Math.min(3456, lignes * 9 * Math.max(1, modele.getMaxStackSize()));
    }

    private List<Component> corps(ItemStack modele, Identite identite) {
        List<Component> lignes = new ArrayList<>();
        Map<String, String> v = Map.of("objet", nom(modele));
        lignes.add(this.plugin.messages().texte("dialogues.creation.objet", v));
        String famille = identite.famille() == null ? null : this.plugin.lecteur().moteur().familles().stream()
                .filter(f -> f.id().equals(identite.famille())).map(RegleFamille::nom).findFirst().orElse(null);
        lignes.add(famille == null ? this.plugin.messages().texte("dialogues.creation.accepte-exact", Map.of())
                : this.plugin.messages().texte("dialogues.creation.accepte-famille", Map.of("famille", famille)));
        return lignes;
    }

    /** Nom lisible d'un objet (en attendant les noms français des étiquettes). */
    public static String nom(ItemStack objet) {
        return PlainTextComponentSerializer.plainText().serialize(objet.effectiveName());
    }

    private void enregistrer(Player joueur, CleBloc bloc, int niveau, ItemStack modele, int lot, long vente, long rachat,
                             String cleSucces) {
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        Block bloque = monde == null ? null : monde.getBlockAt(bloc.x(), bloc.y(), bloc.z());
        if (bloque == null || bloque.getType() != Material.CHEST || CoffreBoutique.niveauDuBloc(bloque) <= 0
                || this.plugin.registre().parBloc(bloc).isPresent()) {
            this.dialogue.fermer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        BlockFace face = bloque.getBlockData() instanceof Directional d ? d.getFacing() : BlockFace.NORTH;
        byte[] objet = modele.serializeAsBytes();
        String identite = this.plugin.lecteur().identite(modele).cle();
        UUID proprietaire = joueur.getUniqueId();
        this.plugin.arrierePlan().execute(() -> {
            long id;
            try {
                id = this.plugin.depot().inserer(proprietaire, bloc, null, face, objet, identite, lot, vente, rachat, niveau,
                        Shop.Type.JOUEUR, "NOUVEAU");
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Shop non enregistré : " + e.getMessage(), e);
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    this.dialogue.fermer(joueur);
                    this.plugin.messages().envoyer(joueur, "erreur.base");
                });
                return;
            }
            long maintenant = System.currentTimeMillis();
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                Shop shop = new Shop(id, proprietaire, bloc, null, face, objet, identite, lot, vente, rachat, niveau,
                        false, false, false, Shop.Type.JOUEUR, maintenant, maintenant);
                // le coffre a pu être cassé, ou un autre shop posé dessus, pendant l'enregistrement
                if (bloque.getType() != Material.CHEST || CoffreBoutique.niveauDuBloc(bloque) <= 0
                        || !this.plugin.registre().ajouter(shop)) {
                    this.plugin.ecrivain().supprimer(id, ok -> { });
                    this.dialogue.fermer(joueur);
                    this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
                    return;
                }
                CoffreBoutique.lierShop(bloque, id);
                this.plugin.stocks().stock(shop);
                this.plugin.etiquettes().afficher(shop);
                this.dialogue.fermer(joueur);
                this.plugin.messages().envoyer(joueur, cleSucces, Map.of("objet", nom(modele),
                        "vente", vente >= 0 ? Prix.ecrire(vente) : "-", "rachat", rachat >= 0 ? Prix.ecrire(rachat) : "-"));
            });
        });
    }
}
