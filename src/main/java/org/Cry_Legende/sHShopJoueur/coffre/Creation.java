package org.Cry_Legende.sHShopJoueur.coffre;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.SaisieCreation;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.Cry_Legende.sHShopJoueur.dialogues.DialogueCreation;
import org.Cry_Legende.sHShopJoueur.menus.MenuChoixObjet;
import org.Cry_Legende.sHShopJoueur.objets.Identite;
import org.Cry_Legende.sHShopJoueur.objets.RegleFamille;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Création d'un shop sur un Coffre boutique posé : choix de l'objet, fenêtre, enregistrement en base, puis le shop
 * apparaît. Un coffre ramassé avec ses réglages rouvre son shop sans rien demander.
 */
public final class Creation {

    /** Où va l'objet choisi dans « Que voulez-vous vendre ou racheter ? » : un Coffre boutique à régler, ou un shop qui change d'objet. */
    public interface Choix {
        void choisi(Player joueur, ItemStack objet);

        /** Rouvre le choix de l'objet (retour depuis les résultats d'une recherche). */
        void rouvrir(Player joueur);
    }

    /** Rendu à la fenêtre quand elle est déjà fermée et le refus déjà dit : elle ne doit pas se rouvrir. */
    private static final SaisieCreation.Resultat DEJA_DIT = new SaisieCreation.Resultat(true, 1, -1, -1, null, Map.of());

    private final SHShopJoueur plugin;
    private final DialogueCreation dialogue;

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
            long rachatGarde = reglages.prixRachat();
            if (rachatGarde >= 0 && interdit(this.plugin.lecteur().identite(modele).cle())) {
                // le rachat de cet objet a été fermé depuis : le shop revient sans rachat, ou demande un prix de vente
                rachatGarde = -1;
                if (reglages.prixVente() < 0) {
                    this.plugin.messages().envoyer(joueur, "info.rachat-interdit-reglage");
                    objetChoisi(joueur, CleBloc.de(bloc), niveau, modele);
                    return;
                }
            }
            if (rachatGarde >= 0 && !this.plugin.acces().peutSurIle(joueur, this.plugin.limiteShops().ileDuBloc(CleBloc.de(bloc)),
                    AccesIle.Droit.RACHETER)) {
                // le rachat dépense la banque de cette île : sans le droit d'en retirer, les prix sont à refaire
                this.plugin.messages().envoyer(joueur, "erreur.rachat-droit");
                objetChoisi(joueur, CleBloc.de(bloc), niveau, modele);
                return;
            }
            enregistrer(joueur, CleBloc.de(bloc), modele, reglages.lot(), reglages.prixVente(), rachatGarde,
                    "succes.shop-reinstalle");
            return;
        }
        choisirObjet(joueur, CleBloc.de(bloc), niveau);
    }

    /** Un Coffre boutique posé se prépare par celui qui l'a posé, ou par le staff. */
    static boolean peutPreparer(Player joueur, UUID poseur) {
        return joueur.getUniqueId().equals(poseur) || joueur.hasPermission(Permissions.BYPASS);
    }

    /** Ouvre le choix de l'objet pour un Coffre boutique posé mais pas encore réglé. */
    public void choisirObjet(Player joueur, CleBloc bloc, int niveau) {
        new MenuChoixObjet(this.plugin, pourCoffre(bloc, niveau), joueur).ouvrir(joueur);
    }

    public Choix pourCoffre(CleBloc bloc, int niveau) {
        return new Choix() {
            @Override
            public void choisi(Player joueur, ItemStack objet) {
                objetChoisi(joueur, bloc, niveau, objet);
            }

            @Override
            public void rouvrir(Player joueur) {
                choisirObjet(joueur, bloc, niveau);
            }
        };
    }

    public Choix pourShop(Shop shop) {
        return new Choix() {
            @Override
            public void choisi(Player joueur, ItemStack objet) {
                nouvelObjet(joueur, shop, objet);
            }

            @Override
            public void rouvrir(Player joueur) {
                changerObjet(joueur, shop);
            }
        };
    }

    /**
     * « Changer l'objet » dans « Mon shop » : le même choix qu'à la création (inventaire ou recherche), puis la fenêtre des
     * prix. Seuls les gérants de l'île (droit d'ouvrir ses coffres) et le staff changent l'objet d'un shop.
     */
    public void changerObjet(Player joueur, Shop shop) {
        if (!this.plugin.acces().gere(joueur, shop)) {
            this.plugin.messages().envoyer(joueur, "info.reglage-droit-ile");
            return;
        }
        if (shop.retire() || shop.enFermeture()) {
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        if (this.plugin.stocks().stock(shop).illisible()) {
            this.plugin.settings().sonRefus().jouer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.reserve-illisible");
            return;
        }
        new MenuChoixObjet(this.plugin, pourShop(shop), joueur).ouvrir(joueur);
    }

    /** Le nouvel objet est choisi : la fenêtre des prix, qui prévient si la réserve va être rendue. */
    private void nouvelObjet(Player joueur, Shop shop, ItemStack objet) {
        if (shop.retire() || shop.enFermeture()) {
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        ItemStack modele = objet.asOne();
        Identite identite = this.plugin.lecteur().identite(modele);
        String ancienneIdentite = shop.identite();
        boolean memeObjet = identite.cle().equals(ancienneIdentite);
        int stock = this.plugin.stocks().stock(shop).total();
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
        // tout s'échange à l'unité : le prix montré est celui d'un objet (un shop repris d'une pancarte « 64 pour 1 000 »
        // montre 15,63 et passe à l'unité s'il l'enregistre)
        DialogueCreation.Valeurs valeurs = memeObjet
                ? new DialogueCreation.Valeurs(mode, "1", vente >= 0 ? Prix.ecrire(Lots.prixAchat(vente, lot, 1)) : "",
                        rachat >= 0 ? Prix.ecrire(Lots.prixRachat(rachat, lot, 1)) : "")
                : new DialogueCreation.Valeurs(mode, "1", "", "");
        this.dialogue.ouvrir(joueur, () -> {
            List<Component> lignes = new ArrayList<>(corps(modele, identite));
            if (!memeObjet && stock > 0) {
                lignes.add(this.plugin.messages().texte("dialogues.creation.reserve-rendue", Map.of("stock", Prix.ecrireEntier(stock))));
            }
            return lignes;
        }, valeurs, memeObjet, (qui, m, l, v, r) -> {
            if (!encoreLeSien(qui, shop, ancienneIdentite)) {
                return DEJA_DIT;
            }
            SaisieCreation.Resultat resultat = sansRachatInterdit(SaisieCreation.valider(m, l, v, r,
                    lotMaximum(shop.niveau(), modele), this.plugin.settings().prixMaxCentimes(), this.plugin.settings().rachatPlafonne()),
                    identite.cle());
            // un autre objet racheté, c'est un nouveau rachat : il demande le droit de retirer de la banque
            resultat = memeObjet ? sansRachatNonPermis(qui, shop, resultat)
                    : resultat.ok() && resultat.prixRachat() >= 0 && !this.plugin.acces().peut(qui, shop, AccesIle.Droit.RACHETER)
                    ? rachatNonPermis() : resultat;
            if (resultat.ok()) {
                this.dialogue.patienter(qui);
                appliquerNouvelObjet(qui, shop, modele, identite.cle(), resultat);
            }
            return resultat;
        }, interdit(identite.cle()));
    }

    /**
     * Le shop prend son nouvel objet. Même identité (même objet pour les shops) : seuls l'exemplaire et les prix
     * changent, la réserve reste. Sinon la réserve est rendue au propriétaire (« Objets à récupérer ») et le shop repart
     * vide, en une transaction ; pendant l'enregistrement plus aucun échange ne passe, et si la base refuse tout revient
     * comme avant. Le nouvel état est posé en mémoire avant l'enregistrement : une copie prise pour l'écriture régulière
     * ne peut plus remettre l'ancien objet après.
     */
    private void appliquerNouvelObjet(Player qui, Shop shop, ItemStack modele, String identite, SaisieCreation.Resultat r) {
        byte[] objet = modele.serializeAsBytes();
        String nom = this.plugin.nomObjet(modele);
        if (identite.equals(shop.identite())) {
            if (shop.retire() || shop.enFermeture()) {
                this.dialogue.fermer(qui);
                this.plugin.messages().envoyer(qui, "erreur.coffre-disparu");
                return;
            }
            shop.objet(objet);
            shop.prix(r.lot(), r.prixVente(), r.prixRachat());
            this.dialogue.fermer(qui);
            this.plugin.etiquettes().redessiner(shop);
            this.plugin.messages().envoyer(qui, "succes.objet-change", Map.of("objet", nom));
            return;
        }
        UUID proprietaire = this.plugin.acces().destinataire(qui, shop);
        if (!shop.commencerFermeture()) {
            this.dialogue.fermer(qui);
            this.plugin.messages().envoyer(qui, "erreur.coffre-disparu");
            return;
        }
        this.plugin.vueStock().fermerPour(shop);
        org.Cry_Legende.sHShopJoueur.stock.Stock stock = this.plugin.stocks().stock(shop);
        byte[] ancienObjet;
        String ancienneIdentite;
        int ancienLot;
        long ancienneVente;
        long ancienRachat;
        int ancienneLimite;
        synchronized (shop) {
            ancienObjet = shop.objet();
            ancienneIdentite = shop.identite();
            ancienLot = shop.lot();
            ancienneVente = shop.prixVente();
            ancienRachat = shop.prixRachat();
            ancienneLimite = shop.limiteRachat();
        }
        List<ItemStack> copieStock = stock.vider();
        byte[] rendu;
        try {
            rendu = copieStock.isEmpty() ? null : ItemStack.serializeItemsAsBytes(copieStock.toArray(ItemStack[]::new));
        } catch (RuntimeException e) {
            // un objet de la réserve ne s'écrit pas : rien n'a changé, elle revient et le shop reste comme il est
            this.plugin.getLogger().log(Level.SEVERE, "Objet du shop " + shop.id() + " non changé, réserve illisible", e);
            stock.remettre(copieStock);
            this.plugin.stocks().marquer(shop);
            shop.annulerFermeture();
            this.dialogue.fermer(qui);
            this.plugin.messages().envoyer(qui, "erreur.base");
            return;
        }
        int objetsRendus = copieStock.stream().mapToInt(ItemStack::getAmount).sum();
        shop.objet(objet);
        this.plugin.registre().changerIdentite(shop, identite);
        shop.prix(r.lot(), r.prixVente(), r.prixRachat());
        shop.limiteRachat(-1);
        this.plugin.ecrivain().changerObjet(shop.id(), proprietaire, rendu, "changement-objet", objet, identite, r.lot(),
                r.prixVente(), r.prixRachat(), retour -> this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    if (retour < 0) {
                        // la base a refusé : le shop reprend son objet, ses prix et sa réserve, à enregistrer de nouveau
                        shop.objet(ancienObjet);
                        this.plugin.registre().changerIdentite(shop, ancienneIdentite);
                        shop.prix(ancienLot, ancienneVente, ancienRachat);
                        shop.limiteRachat(ancienneLimite);
                        stock.remettre(copieStock);
                        shop.aEnregistrer();
                        this.plugin.stocks().marquer(shop);
                        shop.annulerFermeture();
                        this.plugin.etiquettes().redessiner(shop);
                        if (qui.isOnline()) {
                            this.dialogue.fermer(qui);
                            this.plugin.messages().envoyer(qui, "erreur.base");
                        }
                        return;
                    }
                    shop.annulerFermeture();
                    this.plugin.etiquettes().redessiner(shop);
                    this.plugin.journal().mouvement(shop.id(), qui.getUniqueId(), "changement", ancienneIdentite, objetsRendus);
                    if (qui.isOnline()) {
                        this.dialogue.fermer(qui);
                        this.plugin.messages().envoyer(qui, objetsRendus > 0 ? "succes.objet-change-reserve" : "succes.objet-change",
                                Map.of("objet", nom, "stock", Prix.ecrireEntier(objetsRendus)));
                    }
                    Player present = this.plugin.getServer().getPlayer(proprietaire);
                    if (present != null && objetsRendus > 0) {
                        this.plugin.restitution().rendre(present, true);
                    }
                }));
    }

    /** Le joueur a choisi l'objet : la fenêtre s'ouvre. */
    public void objetChoisi(Player joueur, CleBloc bloc, int niveau, ItemStack objet) {
        ItemStack modele = objet.asOne();
        Identite identite = this.plugin.lecteur().identite(modele);
        this.dialogue.ouvrir(joueur, () -> corps(modele, identite), new DialogueCreation.Valeurs(SaisieCreation.Mode.VEND, "1", "", ""),
                false, (qui, mode, lot, vente, rachat) -> {
                    SaisieCreation.Resultat r = sansRachatInterdit(SaisieCreation.valider(mode, lot, vente, rachat, lotMaximum(niveau, modele),
                            this.plugin.settings().prixMaxCentimes(), this.plugin.settings().rachatPlafonne()), identite.cle());
                    if (r.ok() && r.prixRachat() >= 0
                            && !this.plugin.acces().peutSurIle(qui, this.plugin.limiteShops().ileDuBloc(bloc), AccesIle.Droit.RACHETER)) {
                        r = rachatNonPermis();
                    }
                    if (r.ok()) {
                        this.dialogue.patienter(qui);
                        enregistrer(qui, bloc, modele, r.lot(), r.prixVente(), r.prixRachat(), "succes.shop-ouvert");
                    }
                    return r;
                }, interdit(identite.cle()));
    }

    /**
     * Changement des prix d'un shop ouvert : la même fenêtre qu'à la création, remplie avec les réglages actuels.
     * Seuls les gérants de l'île (droit d'ouvrir ses coffres) et le staff règlent un shop ; fixer ou monter un prix de rachat
     * demande en plus le droit de retirer de la banque de l'île.
     */
    public void modifierPrix(Player joueur, Shop shop) {
        if (!this.plugin.acces().gere(joueur, shop)) {
            this.plugin.messages().envoyer(joueur, "info.reglage-droit-ile");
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
        DialogueCreation.Valeurs valeurs = new DialogueCreation.Valeurs(mode, "1",
                vente >= 0 ? Prix.ecrire(Lots.prixAchat(vente, lot, 1)) : "", rachat >= 0 ? Prix.ecrire(Lots.prixRachat(rachat, lot, 1)) : "");
        String identiteDuShop = shop.identite();
        this.dialogue.ouvrir(joueur, () -> corps(modele, identite), valeurs, true, (qui, m, l, v, r) -> {
            if (!encoreLeSien(qui, shop, identiteDuShop)) {
                return DEJA_DIT;
            }
            SaisieCreation.Resultat resultat = sansRachatNonPermis(qui, shop, sansRachatInterdit(SaisieCreation.valider(m, l, v, r,
                    lotMaximum(shop.niveau(), modele), this.plugin.settings().prixMaxCentimes(), this.plugin.settings().rachatPlafonne()),
                    identiteDuShop));
            if (resultat.ok()) {
                shop.prix(resultat.lot(), resultat.prixVente(), resultat.prixRachat());
                this.dialogue.fermer(qui);
                this.plugin.etiquettes().redessiner(shop);
                this.plugin.messages().envoyer(qui, "succes.prix-changes", Map.of("objet", this.plugin.nomObjet(modele)));
            }
            return resultat;
        }, interdit(identiteDuShop));
    }

    /**
     * Quand le joueur valide une fenêtre ouverte un peu plus tôt : il gère toujours ce shop (il a pu quitter l'île ou perdre
     * ses droits) et le shop propose toujours l'objet que la fenêtre montrait (un autre gérant a pu le changer). Sinon la
     * fenêtre se ferme et le refus est dit. Un client peut renvoyer un clic d'une fenêtre fermée : tout se revérifie ici.
     */
    private boolean encoreLeSien(Player qui, Shop shop, String identite) {
        String refus = refusDeReglage(this.plugin.acces().gere(qui, shop), shop, identite);
        if (refus == null) {
            return true;
        }
        this.dialogue.fermer(qui);
        this.plugin.settings().sonRefus().jouer(qui);
        this.plugin.messages().envoyer(qui, refus);
        return false;
    }

    /** Clé du message de refus d'un réglage validé, ou null s'il passe. « identite » : l'objet que la fenêtre montrait. */
    public static String refusDeReglage(boolean gere, Shop shop, String identite) {
        if (!gere) {
            return "info.reglage-droit-ile";
        }
        synchronized (shop) {
            if (shop.retire() || shop.enFermeture()) {
                return "erreur.coffre-disparu";
            }
            return identite.equals(shop.identite()) ? null : "erreur.shop-change";
        }
    }

    /** Vrai si aucun shop ne peut racheter cet objet (rachat-interdit de config.yml). */
    private boolean interdit(String identite) {
        return this.plugin.settings().rachatInterdit(identite);
    }

    /** Refuse un prix de rachat pour un objet que les shops ne rachètent pas (la fenêtre ne le propose déjà plus). */
    private SaisieCreation.Resultat sansRachatInterdit(SaisieCreation.Resultat r, String identite) {
        if (r.ok() && r.prixRachat() >= 0 && interdit(identite)) {
            return new SaisieCreation.Resultat(false, 0, -1, -1, "erreur.rachat-interdit", Map.of());
        }
        return r;
    }

    /**
     * Fixer un prix de rachat, ou monter celui d'un objet, dépense la banque de l'île : refusé sans le droit d'en retirer
     * (WITHDRAW_MONEY). Garder ou baisser le prix reste permis.
     */
    private SaisieCreation.Resultat sansRachatNonPermis(Player joueur, Shop shop, SaisieCreation.Resultat r) {
        if (!r.ok() || r.prixRachat() < 0 || this.plugin.acces().peut(joueur, shop, AccesIle.Droit.RACHETER)) {
            return r;
        }
        long avant;
        int lotAvant;
        synchronized (shop) {
            avant = shop.prixRachat();
            lotAvant = shop.lot();
        }
        boolean monte = avant < 0 || Lots.prixRachat(r.prixRachat(), r.lot(), 1) > Lots.prixRachat(avant, lotAvant, 1);
        return monte ? rachatNonPermis() : r;
    }

    private static SaisieCreation.Resultat rachatNonPermis() {
        return new SaisieCreation.Resultat(false, 0, -1, -1, "erreur.rachat-droit", Map.of());
    }

    /** Plafond du lot : ce que la réserve de ce niveau contient, au plus 3 456. */
    public int lotMaximum(int niveau, ItemStack modele) {
        return Math.min(3456, this.plugin.settings().niveau(niveau).capacite());
    }

    private List<Component> corps(ItemStack modele, Identite identite) {
        List<Component> lignes = new ArrayList<>();
        lignes.add(this.plugin.messages().texteAvec("dialogues.creation.objet", Map.of(), "objet", this.plugin.nomColore(modele)));
        String famille = identite.famille() == null ? null : this.plugin.lecteur().moteur().familles().stream()
                .filter(f -> f.id().equals(identite.famille())).map(RegleFamille::nom).findFirst().orElse(null);
        lignes.add(famille == null ? this.plugin.messages().texte("dialogues.creation.accepte-exact", Map.of())
                : this.plugin.messages().texte("dialogues.creation.accepte-famille", Map.of("famille", famille)));
        return lignes;
    }

    /**
     * Enregistre le shop, puis le fait apparaître. Tout est relu sur le coffre posé là maintenant : pendant que la fenêtre
     * était ouverte, le coffre a pu être ramassé et un autre, d'un autre niveau, posé à sa place.
     */
    private void enregistrer(Player joueur, CleBloc bloc, ItemStack modele, int lot, long vente, long rachat, String cleSucces) {
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        Block bloque = monde == null ? null : monde.getBlockAt(bloc.x(), bloc.y(), bloc.z());
        int niveau = bloque == null || bloque.getType() != Material.CHEST ? 0 : CoffreBoutique.niveauDuBloc(bloque);
        if (niveau <= 0 || !peutPreparer(joueur, CoffreBoutique.poseurDuBloc(bloque)) || this.plugin.registre().parBloc(bloc).isPresent()) {
            this.dialogue.fermer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        UUID ile = this.plugin.limiteShops().ileDuBloc(bloc);
        if (!this.plugin.acces().peutSurIle(joueur, ile, AccesIle.Droit.GERER)) {
            // le shop serait à cette île : le même droit qu'à la pose, s'il l'a perdu depuis
            this.dialogue.fermer(joueur);
            this.plugin.settings().sonRefus().jouer(joueur);
            this.plugin.messages().envoyer(joueur, "erreur.pose-droit-ile");
            return;
        }
        BlockFace face = bloque.getBlockData() instanceof Directional d ? d.getFacing() : BlockFace.NORTH;
        byte[] objet = modele.serializeAsBytes();
        String identite = this.plugin.lecteur().identite(modele).cle();
        UUID proprietaire = joueur.getUniqueId();
        this.plugin.arrierePlan().execute(() -> {
            long id;
            try {
                id = this.plugin.depot().inserer(proprietaire, ile, bloc, null, face, objet, identite, lot, vente, rachat, niveau,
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
                shop.ile(ile);
                // le coffre a pu être cassé, ou un autre shop posé dessus, pendant l'enregistrement
                if (bloque.getType() != Material.CHEST || CoffreBoutique.niveauDuBloc(bloque) != niveau
                        || !this.plugin.registre().ajouter(shop)) {
                    this.plugin.ecrivain().supprimer(id, ok -> { });
                    this.dialogue.fermer(joueur);
                    this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
                    return;
                }
                CoffreBoutique.lierShop(bloque, id);
                this.plugin.coffresEnAttente().oublier(CleBloc.de(bloque));
                this.plugin.stocks().stock(shop);
                this.plugin.etiquettes().afficher(shop);
                this.dialogue.fermer(joueur);
                this.plugin.messages().envoyer(joueur, cleSucces, Map.of("objet", this.plugin.nomObjet(modele),
                        "vente", vente >= 0 ? Prix.ecrire(vente) : "-", "rachat", rachat >= 0 ? Prix.ecrire(rachat) : "-"));
            });
        });
    }
}
