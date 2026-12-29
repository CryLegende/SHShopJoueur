package org.Cry_Legende.sHShopJoueur.etiquette;

import com.google.gson.JsonElement;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.boutique.Attente;
import org.Cry_Legende.sHShopJoueur.boutique.ChunksDuMonde;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.CleChunk;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.CalculEchange;
import org.Cry_Legende.sHShopJoueur.objets.FaitsObjet;
import org.Cry_Legende.sHShopJoueur.objets.Icones;
import org.Cry_Legende.sHShopJoueur.objets.Identite;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.Cry_Legende.socle.Murs;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Les étiquettes des shops : une entité texte par shop, construite mais jamais ajoutée au monde, envoyée par paquets
 * à chaque joueur qui reçoit le chunk du shop et retirée quand il l'oublie. Le texte se met à jour (au plus toutes
 * les 10 ticks par shop) après un échange, un changement de stock, de prix, de pause ou de niveau, et seulement si ce
 * qu'il montre a changé. Le joueur qui vise un shop reçoit la même entité avec le texte agrandi ; les autres ne voient
 * rien bouger.
 * <p>
 * Derrière un mur, l'étiquette reste chez le joueur sans être dessinée et ne lui est plus tenue à jour ; le serveur le dit en
 * avance sur ses pas ({@link Murs}), et il la retrouve à jour avant de passer le coin.
 */
public final class Etiquettes implements Listener {

    private static final int LARGEUR_SIMPLE = 96;
    private static final int LARGEUR_DOUBLE = 186;
    private static final int ICONE = 13;
    private static final double PORTEE_VISEE = 6.0;
    private static final int FOND_DU_JEU = 0x40000000;
    private static final long SOLDE_MS = 30_000;
    private static final int PREPARATION_PAR_TICK = 20;

    /** Ce qui est montré pour un shop : numéro d'entité fixe, paquets prêts, contenu pour la visée. */
    private static final class Vue {
        final int id;
        final UUID uuid;
        /** Ce qu'elle dit : un shop, ou un Coffre boutique pas encore réglé. */
        volatile Shop shop;
        volatile Attente attente;
        /** Version de tous : sans les points de niveau. */
        volatile Object apparition;
        volatile Object retrait;
        volatile Object donnees;
        volatile Component texte;
        /** Version des membres de l'île : avec les points de niveau. */
        volatile Object apparitionMembre;
        volatile Object donneesMembre;
        volatile Component texteMembre;
        volatile Composition.Contenu contenu;
        volatile Placement placement;
        volatile float echelle;
        volatile int largeurLigne;
        /** Ce qui a servi à la dessiner : tant que rien n'en change, elle reste telle quelle (null : à refaire). */
        volatile Entrees entrees;

        Vue(int id, UUID uuid) {
            this.id = id;
            this.uuid = uuid;
        }
    }

    /**
     * Tout ce dont dépend l'étiquette d'un shop (sa place ne change jamais) : l'objet, le niveau, l'état et le prix à
     * l'unité de chaque côté, et les réglages, textes, noms, largeurs, icônes et règles d'objets en service. Une
     * étiquette se redessine souvent pour rien (entonnoirs, coup d'œil sur les rachats) : ces entrées comparées évitent
     * de refaire le texte et les paquets quand rien ne change.
     */
    record Entrees(byte[] objet, int niveau, Composition.Cote vente, Composition.Cote rachat, Object reglages, Object textes,
                   Object noms, Object largeurs, Object icones, Object regles) {

        /** Mêmes valeurs, et mêmes objets pour l'objet du shop et tout ce qui vient des fichiers (remplacés au rechargement). */
        boolean memes(Entrees autres) {
            return autres != null && this.objet == autres.objet && this.niveau == autres.niveau && this.vente.equals(autres.vente)
                    && this.rachat.equals(autres.rachat) && this.reglages == autres.reglages && this.textes == autres.textes
                    && this.noms == autres.noms && this.largeurs == autres.largeurs && this.icones == autres.icones
                    && this.regles == autres.regles;
        }
    }

    private record Solde(long centimes, long jusqua) {
    }

    private final SHShopJoueur plugin;
    private final Paquets paquets;
    private final Map<Long, Vue> vues = new ConcurrentHashMap<>();
    private final Set<Long> aRedessiner = ConcurrentHashMap.newKeySet();
    /** Rafraîchissements de fond (rachat : argent du propriétaire), au plus REFRAICHIS_PAR_PASSE à chaque passage. */
    private final Set<Long> aRafraichir = ConcurrentHashMap.newKeySet();
    private static final int RAFRAICHIS_PAR_PASSE = 40;
    private final Map<UUID, Long> visees = new ConcurrentHashMap<>();
    /** Accroupi ou non au moment de la dernière visée envoyée : l'aide change avec lui. */
    private final Map<UUID, Boolean> accroupis = new ConcurrentHashMap<>();
    /** Étiquettes des Coffres boutique posés pas encore réglés, par place. */
    private final Map<CleBloc, Vue> vuesAttente = new ConcurrentHashMap<>();
    private final Map<UUID, Solde> soldes = new ConcurrentHashMap<>();
    /** Ce que les murs cachent à chacun, et les étiquettes par le numéro sous lequel ils y sont connus : celui de leur entité. */
    private final Murs murs;
    private final Map<Integer, Vue> parNumero = new ConcurrentHashMap<>();
    private List<?> sansDessin;
    private Iterator<Shop> preparation = List.<Shop>of().iterator();
    private volatile boolean echecSignale;

    public Etiquettes(SHShopJoueur plugin) {
        this.plugin = plugin;
        this.murs = new Murs(plugin);
        Paquets p = null;
        try {
            p = new Paquets();
        } catch (ReflectiveOperationException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Étiquettes des shops désactivées (paquets du serveur introuvables) : " + e);
        }
        this.paquets = p;
    }

    public void demarrer() {
        if (this.paquets == null) {
            return;
        }
        this.preparation = new ArrayList<>(this.plugin.registre().tous()).iterator();
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::preparer, 1L, 1L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::redessinerMarques, 10L, 10L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::viser, 4L, 4L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::voiler, 1L, 1L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::rafraichirRachats, 600L, 600L);
    }

    /** Arrêt : toutes les étiquettes sont retirées chez les joueurs (un rechargement à chaud les renvoie). */
    public void arreter() {
        if (this.paquets == null) {
            return;
        }
        for (Map.Entry<Long, Vue> e : this.vues.entrySet()) {
            this.plugin.registre().parId(e.getKey()).ifPresent(shop -> effacer(spectateurs(shop), e.getValue()));
        }
        this.vues.clear();
        List.copyOf(this.vuesAttente.keySet()).forEach(this::retirerAttente);
    }

    /** Un shop vient d'ouvrir : son étiquette apparaît chez ceux qui voient son chunk. */
    public void afficher(Shop shop) {
        if (this.paquets == null) {
            return;
        }
        Vue vue = construire(shop);
        if (vue != null) {
            for (Player joueur : spectateurs(shop)) {
                montrer(joueur, vue, apparition(joueur, shop, vue));
            }
        }
    }

    /** Un shop ferme : son étiquette disparaît. */
    public void retirer(Shop shop) {
        Vue vue = this.vues.remove(shop.id());
        this.aRedessiner.remove(shop.id());
        if (vue != null && this.paquets != null) {
            this.parNumero.remove(vue.id);
            effacer(spectateurs(shop), vue);
        }
    }

    /** Contenu connu de l'étiquette d'un shop (états de vente et de rachat), ou null s'il n'a pas encore été dessiné. */
    public Composition.Contenu contenu(long shopId) {
        Vue vue = this.vues.get(shopId);
        return vue == null ? null : vue.contenu;
    }

    /** Vrai si l'étiquette connue de ce shop montre une rupture, un stock plein ou plus de SHCoins pour racheter. */
    public boolean aVoir(long shopId) {
        Vue vue = this.vues.get(shopId);
        Composition.Contenu c = vue == null ? null : vue.contenu;
        return c != null && (c.vente().etat() == EtatShop.RUPTURE || c.rachat().etat() == EtatShop.PLEIN || c.rachat().etat() == EtatShop.LIMITE
                || c.rachat().etat() == EtatShop.SANS_ARGENT);
    }

    /** Le contenu d'un shop a changé : son étiquette sera redessinée au prochain passage. */
    public void redessiner(Shop shop) {
        this.aRedessiner.add(shop.id());
    }

    /** Toutes les étiquettes seront redessinées (rechargement des textes ou des assets). */
    public void toutRedessiner() {
        // refaites en entier, même si leurs entrées n'ont pas changé
        this.vues.values().forEach(vue -> vue.entrees = null);
        this.vues.keySet().forEach(this.aRedessiner::add);
        // étiquettes des Coffres boutique pas encore réglés : refaites avec les nouveaux textes
        for (CleBloc bloc : List.copyOf(this.vuesAttente.keySet())) {
            this.plugin.coffresEnAttente().attente(bloc).ifPresent(this::afficherAttente);
        }
    }

    @EventHandler
    public void chunkRecu(PlayerChunkLoadEvent evenement) {
        if (this.paquets == null) {
            return;
        }
        Player joueur = evenement.getPlayer();
        CleChunk cleChunk = new CleChunk(evenement.getWorld().getName(), evenement.getChunk().getX(), evenement.getChunk().getZ());
        for (Attente attente : this.plugin.coffresEnAttente().dansChunk(cleChunk)) {
            Vue vue = this.vuesAttente.get(attente.bloc());
            if (vue != null && vue.apparition != null) {
                montrer(joueur, vue, apparitionAttente(joueur, attente, vue));
            } else {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    // un coffre cassé ou réglé pendant un arrêt : l'attente est oubliée
                    if (!this.plugin.coffresEnAttente().toujoursLa(attente)) {
                        return;
                    }
                    Vue construite = this.vuesAttente.containsKey(attente.bloc()) ? this.vuesAttente.get(attente.bloc())
                            : construireAttente(attente);
                    if (construite != null && joueur.isOnline()) {
                        montrer(joueur, construite, apparitionAttente(joueur, attente, construite));
                    }
                });
            }
        }
        Collection<Shop> shops = this.plugin.registre().dansChunk(cleChunk);
        for (Shop shop : shops) {
            Vue vue = this.vues.get(shop.id());
            if (vue != null && vue.apparition != null) {
                montrer(joueur, vue, apparition(joueur, shop, vue));
            } else {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    Vue construite = this.vues.containsKey(shop.id()) ? this.vues.get(shop.id()) : construire(shop);
                    if (construite != null && joueur.isOnline()) {
                        montrer(joueur, construite, apparition(joueur, shop, construite));
                    }
                });
            }
        }
    }

    @EventHandler
    public void chunkOublie(PlayerChunkUnloadEvent evenement) {
        if (this.paquets == null) {
            return;
        }
        CleChunk cleChunk = new CleChunk(evenement.getWorld().getName(), evenement.getChunk().getX(), evenement.getChunk().getZ());
        for (Shop shop : this.plugin.registre().dansChunk(cleChunk)) {
            Vue vue = this.vues.get(shop.id());
            if (vue != null) {
                effacer(List.of(evenement.getPlayer()), vue);
            }
        }
        for (Attente attente : this.plugin.coffresEnAttente().dansChunk(cleChunk)) {
            Vue vue = this.vuesAttente.get(attente.bloc());
            if (vue != null) {
                effacer(List.of(evenement.getPlayer()), vue);
            }
        }
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.visees.remove(evenement.getPlayer().getUniqueId());
        this.accroupis.remove(evenement.getPlayer().getUniqueId());
        this.murs.oublier(evenement.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ tâches

    /** Après le démarrage, quelques étiquettes par tick sont préparées : un joueur qui arrive au marché les a déjà. */
    private void preparer() {
        for (int i = 0; i < PREPARATION_PAR_TICK && this.preparation.hasNext(); i++) {
            Shop shop = this.preparation.next();
            if (!shop.retire() && !this.vues.containsKey(shop.id())) {
                construire(shop);
            }
        }
    }

    private void redessinerMarques() {
        // les rafraîchissements de fond passent après ceux d'un échange, quelques-uns à la fois
        int fond = 0;
        for (java.util.Iterator<Long> it = this.aRafraichir.iterator(); it.hasNext() && fond < RAFRAICHIS_PAR_PASSE; fond++) {
            this.aRedessiner.add(it.next());
            it.remove();
        }
        if (this.aRedessiner.isEmpty()) {
            return;
        }
        for (Long id : List.copyOf(this.aRedessiner)) {
            this.aRedessiner.remove(id);
            this.plugin.registre().parId(id).ifPresent(shop -> {
                Vue ancienne = this.vues.get(id);
                Component avant = ancienne == null ? null : ancienne.texte;
                Component avantMembre = ancienne == null ? null : ancienne.texteMembre;
                Placement placementAvant = ancienne == null ? null : ancienne.placement;
                float echelleAvant = ancienne == null ? 0 : ancienne.echelle;
                Vue vue = construire(shop);
                if (vue == null) {
                    return;
                }
                boolean deplacee = placementAvant != null && !placementAvant.equals(vue.placement);
                if (deplacee || echelleAvant != vue.echelle || avant == null) {
                    for (Player joueur : spectateurs(shop)) {
                        montrer(joueur, vue, apparition(joueur, shop, vue));
                    }
                    // l'étiquette renvoyée est la normale : qui vise ce shop retrouve la sienne
                    reviser(shop, vue);
                } else if (!vue.texte.equals(avant) || !java.util.Objects.equals(vue.texteMembre, avantMembre)) {
                    for (Player joueur : spectateurs(shop)) {
                        if (this.murs.cache(joueur, vue.id)) {
                            // il l'aura en la revoyant
                            continue;
                        }
                        // comparés en valeur : deux Long du même numéro ne sont pas le même objet
                        envoyer(joueur, id.equals(this.visees.get(joueur.getUniqueId()))
                                ? donneesVisee(joueur, shop, vue, this.accroupis.getOrDefault(joueur.getUniqueId(), false))
                                : donnees(joueur, shop, vue));
                    }
                } else {
                    // l'étiquette n'a pas changé, mais la visée compte le stock et ce qui se rachète encore
                    reviser(shop, vue);
                }
            });
        }
    }

    /** Ceux qui visent ce shop reçoivent de nouveau leur visée (stock, rachats), les autres rien. */
    private void reviser(Shop shop, Vue vue) {
        if (this.visees.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Long> e : this.visees.entrySet()) {
            if (e.getValue().longValue() != shop.id()) {
                continue;
            }
            Player joueur = this.plugin.getServer().getPlayer(e.getKey());
            if (joueur != null) {
                envoyer(joueur, donneesVisee(joueur, shop, vue, this.accroupis.getOrDefault(e.getKey(), false)));
            }
        }
    }

    /** Les shops de rachat dépendent de l'argent du propriétaire, qui change ailleurs : un coup d'œil toutes les 30 s. */
    private void rafraichirRachats() {
        // seulement là où un joueur peut être (chunk chargé) ; une étiquette loin de tous se refait quand on s'approche
        for (Long id : this.plugin.entonnoirs().charges()) {
            if (this.vues.containsKey(id)) {
                this.plugin.registre().parId(id).filter(Shop::rachete).ifPresent(s -> this.aRafraichir.add(id));
            }
        }
    }

    /**
     * Qui vise quel shop : le visé reçoit le texte agrandi, l'ancien visé redevient normal. S'accroupir ou se relever
     * en visant le même shop renvoie sa visée : l'aide dit alors ce que fait chaque clic.
     */
    private void viser() {
        for (Player joueur : this.plugin.getServer().getOnlinePlayers()) {
            try {
                viserPour(joueur);
            } catch (RuntimeException e) {
                // un shop dont la visée échoue ne prive pas les joueurs suivants de la leur
                signaler("Visée d'un shop par " + joueur.getName() + " impossible", e);
            }
        }
    }

    private void viserPour(Player joueur) {
        UUID id = joueur.getUniqueId();
        Long avant = this.visees.get(id);
        Long maintenant = shopVise(joueur);
        boolean accroupi = joueur.isSneaking();
        if (java.util.Objects.equals(avant, maintenant)
                && (maintenant == null || java.util.Objects.equals(this.accroupis.get(id), accroupi))) {
            return;
        }
        if (avant != null && !avant.equals(maintenant)) {
            this.visees.remove(id);
            Vue vue = this.vues.get(avant);
            if (vue != null && vue.donnees != null && !this.murs.cache(joueur, vue.id)) {
                Optional<Shop> quitte = this.plugin.registre().parId(avant);
                envoyer(joueur, quitte.isPresent() ? donnees(joueur, quitte.get(), vue) : vue.donnees);
            }
        }
        if (maintenant != null) {
            Optional<Shop> shop = this.plugin.registre().parId(maintenant);
            Vue vue = this.vues.get(maintenant);
            if (shop.isPresent() && vue != null) {
                this.visees.put(id, maintenant);
                this.accroupis.put(id, accroupi);
                envoyer(joueur, donneesVisee(joueur, shop.get(), vue, accroupi));
            }
        } else {
            this.accroupis.remove(id);
        }
    }

    /** Une panne d'étiquette se répète à chaque passage : elle est dite une fois par démarrage. */
    private void signaler(String quoi, RuntimeException e) {
        if (!this.echecSignale) {
            this.echecSignale = true;
            this.plugin.getLogger().log(Level.WARNING, quoi, e);
        }
    }

    private Long shopVise(Player joueur) {
        Location lieu = joueur.getLocation();
        int cx = lieu.getBlockX() >> 4;
        int cz = lieu.getBlockZ() >> 4;
        ChunksDuMonde chunks = this.plugin.registre().chunksDe(joueur.getWorld());
        boolean proche = false;
        for (int dx = -1; dx <= 1 && !proche; dx++) {
            for (int dz = -1; dz <= 1 && !proche; dz++) {
                proche = chunks.contient(cx + dx, cz + dz);
            }
        }
        if (!proche) {
            return null;
        }
        RayTraceResult touche = joueur.rayTraceBlocks(PORTEE_VISEE);
        Block bloc = touche == null ? null : touche.getHitBlock();
        if (bloc == null) {
            return null;
        }
        return this.plugin.registre().parBloc(CleBloc.de(bloc)).map(Shop::id).orElse(null);
    }

    // ------------------------------------------------------------------ construction

    /**
     * L'étiquette d'un shop, refaite si l'une de ses entrées a changé depuis la dernière fois ; sinon la même, intacte
     * (ses textes égaux : l'appelant n'envoie rien). null si elle ne peut pas être faite (monde absent, objet illisible).
     */
    private Vue construire(Shop shop) {
        try {
            Settings settings = this.plugin.settings();
            int lot;
            long vente;
            long rachat;
            int niveau;
            byte[] objet;
            synchronized (shop) {
                lot = shop.lot();
                vente = shop.prixVente();
                rachat = shop.prixRachat();
                niveau = shop.niveau();
                objet = shop.objet();
            }
            Stock stock = this.plugin.stocks().stock(shop);
            // les prix à l'unité : tout s'échange à l'unité (un shop repris d'une pancarte garde son prix exact au prorata)
            // un shop bloqué (réserve illisible) se montre en pause : personne n'y échange
            boolean bloque = stock.illisible();
            Composition.Cote coteVente = new Composition.Cote(bloque && vente >= 0 ? EtatShop.PAUSE
                    : EtatShop.vente(shop, stock.compter(shop.identite())), vente >= 0 ? Lots.prixAchat(vente, lot, 1) : vente);
            Composition.Cote coteRachat = rachat >= 0
                    ? new Composition.Cote(bloque ? EtatShop.PAUSE : EtatShop.rachat(shop, stock.place(), solde(shop)), Lots.prixRachat(rachat, lot, 1))
                    : new Composition.Cote(EtatShop.ABSENT, -1);
            Entrees entrees = new Entrees(objet, niveau, coteVente, coteRachat, settings, this.plugin.textesEtiquettes(),
                    this.plugin.nomsFrancais(), this.plugin.largeurs(), this.plugin.icones(), this.plugin.lecteur().moteur());
            Vue ancienne = this.vues.get(shop.id());
            if (ancienne != null && entrees.memes(ancienne.entrees)) {
                return ancienne;
            }
            World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
            if (monde == null) {
                return null;
            }
            // l'objet lu une seule fois pour l'icône et le nom
            ItemStack modele = ItemStack.deserializeBytes(objet);
            FaitsObjet faits = this.plugin.lecteur().faits(modele);
            Composition.Contenu contenu = new Composition.Contenu(settings.niveau(niveau), settings.niveauMaximum(),
                    icone(faits, modele), List.of(), coteVente, coteRachat);
            boolean double_ = Placement.large(shop.bloc(), shop.bloc2(), shop.face());
            double echelleBase = double_ ? settings.echelleDouble() : settings.echelle();
            double echelleMin = settings.echelleMinimum() * echelleBase / settings.echelle();
            MiseEnPage miseEnPage = new MiseEnPage(this.plugin.largeurs(), double_ ? LARGEUR_DOUBLE : LARGEUR_SIMPLE, echelleBase,
                    echelleMin, ICONE);
            // un prix élevé peut être plus large que le nom : il doit tenir sur sa ligne lui aussi
            int largeurPrix = Composition.textesCotes(contenu, this.plugin.textesEtiquettes()).stream()
                    .mapToInt(ligne -> this.plugin.largeurs().largeur(ligne, false)).max().orElse(0);
            MiseEnPage.Resultat page = miseEnPage.disposer(nom(modele, faits), largeurPrix);
            contenu = new Composition.Contenu(contenu.niveau(), contenu.niveauMaximum(), contenu.icone(), page.lignes(),
                    contenu.vente(), contenu.rachat());
            // deux versions : les points de niveau pour les membres de l'île, sans eux pour tous les autres
            Component texte = Composition.etiquette(contenu, this.plugin.textesEtiquettes(), false);
            Component texteMembre = Composition.etiquette(contenu, this.plugin.textesEtiquettes(), true);
            Placement placement = Placement.de(shop.bloc(), shop.bloc2(), shop.face(), shop.conteneur());
            TextDisplay entite = entite(monde, placement, texte, (float) page.echelle(), page.largeurMax() + 4);
            TextDisplay entiteMembre = entite(monde, placement, texteMembre, (float) page.echelle(), page.largeurMax() + 4);
            int id = ancienne != null ? ancienne.id : entite.getEntityId();
            UUID uuid = ancienne != null ? ancienne.uuid : entite.getUniqueId();
            // paquets faits avant de toucher à la vue : une erreur en route laisse l'ancienne étiquette entière
            Object apparition = this.paquets.apparition(entite, id, uuid, placement.x(), placement.y(), placement.z(),
                    placement.yaw(), 0f);
            Object apparitionMembre = this.paquets.apparition(entiteMembre, id, uuid, placement.x(), placement.y(),
                    placement.z(), placement.yaw(), 0f);
            Object donnees = this.paquets.donnees(entite, id);
            Object donneesMembre = this.paquets.donnees(entiteMembre, id);
            Object retrait = this.paquets.retrait(id);
            Vue vue = ancienne != null ? ancienne : new Vue(id, uuid);
            vue.apparition = apparition;
            vue.apparitionMembre = apparitionMembre;
            vue.donnees = donnees;
            vue.donneesMembre = donneesMembre;
            vue.retrait = retrait;
            vue.texte = texte;
            vue.texteMembre = texteMembre;
            vue.contenu = contenu;
            vue.placement = placement;
            vue.echelle = (float) page.echelle();
            vue.largeurLigne = page.largeurMax() + 4;
            vue.entrees = entrees;
            vue.shop = shop;
            this.vues.put(shop.id(), vue);
            this.parNumero.put(vue.id, vue);
            return vue;
        } catch (RuntimeException e) {
            signaler("Étiquette du shop " + shop.id() + " impossible à construire", e);
            return null;
        }
    }

    /**
     * La visée de ce joueur : celle d'un client (stock si le shop vend, ce qu'il rachète encore), ou celle de qui gère le
     * shop (propriétaire, membre de l'île qui a le droit d'ouvrir les coffres : stock sur capacité, limite de rachat).
     */
    private Object donneesVisee(Player joueur, Shop shop, Vue vue, boolean accroupi) {
        int lot;
        long vente;
        long rachat;
        int limite;
        int enStock;
        int place;
        int capacite;
        synchronized (shop) {
            lot = shop.lot();
            vente = shop.prixVente();
            rachat = shop.prixRachat();
            limite = shop.limiteRachat();
            Stock stock = this.plugin.stocks().stock(shop);
            enStock = stock.compter(shop.identite());
            place = stock.place();
            capacite = stock.capacite();
        }
        Composition.Role role = role(joueur, shop);
        CalculEchange.Rachats possibles = rachat >= 0 ? CalculEchange.rachats(shop, place, solde(shop)) : null;
        int rachats = possibles == null ? -1 : possibles.objets();
        String cause = possibles == null ? null : switch (possibles.cause()) {
            case LIMITE -> "limite";
            case PLEIN -> "place";
            default -> "argent";
        };
        Composition.Details details = new Composition.Details(this.plugin.nomDuShop(shop),
                role == Composition.Role.CLIENT && vente < 0 ? -1 : enStock, capacite, rachats, limite,
                -1, -1, role, cause, 1, vente >= 0, rachat >= 0, accroupi);
        Component texte = Composition.visee(vue.contenu, details, this.plugin.textesEtiquettes(),
                voitLaJauge(joueur, shop.bloc(), shop.proprietaire()));
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null) {
            return vue.donnees;
        }
        // largeur doublée pour la visée ; jamais 200, la valeur par défaut du jeu, qui ne serait pas envoyée au client ;
        // un fond gris derrière le texte agrandi pour qu'il se lise sur n'importe quel décor
        TextDisplay agrandie = entite(monde, vue.placement, texte, vue.echelle, vue.largeurLigne * 2 + 1);
        int fond = this.plugin.settings().fondVisee();
        // le fond du jeu, lui aussi, ne serait pas envoyé
        agrandie.setBackgroundColor(Color.fromARGB(fond == FOND_DU_JEU ? fond + 1 : fond));
        return this.paquets.donnees(agrandie, vue.id);
    }

    /** Les points de niveau d'un Coffre boutique : pour son propriétaire et les membres de l'île où il est posé. */
    private boolean voitLaJauge(Player joueur, CleBloc bloc, UUID proprietaire) {
        if (joueur.getUniqueId().equals(proprietaire)) {
            return true;
        }
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        return monde != null && this.plugin.acces() != null
                && this.plugin.acces().membre(joueur, new Location(monde, bloc.x(), bloc.y(), bloc.z()));
    }

    private Object apparition(Player joueur, Shop shop, Vue vue) {
        return voitLaJauge(joueur, shop.bloc(), shop.proprietaire()) && vue.apparitionMembre != null ? vue.apparitionMembre : vue.apparition;
    }

    private Object donnees(Player joueur, Shop shop, Vue vue) {
        return voitLaJauge(joueur, shop.bloc(), shop.proprietaire()) && vue.donneesMembre != null ? vue.donneesMembre : vue.donnees;
    }

    private Object apparitionAttente(Player joueur, Attente attente, Vue vue) {
        return voitLaJauge(joueur, attente.bloc(), attente.proprietaire()) && vue.apparitionMembre != null
                ? vue.apparitionMembre : vue.apparition;
    }

    /** Gérant du shop (membre ou coop de son île qui en ouvre les coffres), ou client (le staff le voit comme un client). */
    private Composition.Role role(Player joueur, Shop shop) {
        return this.plugin.acces() != null && this.plugin.acces().gerant(joueur, shop) ? Composition.Role.PROPRIETAIRE
                : Composition.Role.CLIENT;
    }

    private TextDisplay entite(World monde, Placement placement, Component texte, float echelle, int largeurLigne) {
        TextDisplay entite = monde.createEntity(new Location(monde, placement.x(), placement.y(), placement.z(), placement.yaw(), 0f),
                TextDisplay.class);
        entite.text(texte);
        entite.setLineWidth(largeurLigne);
        entite.setBillboard(Display.Billboard.FIXED);
        entite.setAlignment(TextDisplay.TextAlignment.CENTER);
        entite.setShadowed(true);
        entite.setSeeThrough(false);
        entite.setDefaultBackground(false);
        entite.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        entite.setBrightness(new Display.Brightness(15, 15));
        entite.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(echelle, echelle, echelle),
                new Quaternionf()));
        // jamais exactement 64 blocs, la distance du jeu : elle ne serait pas envoyée, et une étiquette cachée par un mur le resterait
        entite.setViewRange(Math.nextUp(this.plugin.settings().etiquettesDistance() / 64f));
        entite.setDisplayWidth(1f);
        entite.setDisplayHeight(1f);
        return entite;
    }

    private List<Segment> nom(ItemStack modele, FaitsObjet faits) {
        Identite identite = this.plugin.lecteur().identite(modele);
        return new ArrayList<>(NomUtile.de(faits, this.plugin.nomsFrancais(), identite.famille() != null));
    }

    /** Icône d'un objet : sa vraie tête pour une tête texturée (lucky blocks, décorations), sinon son sprite du jeu. */
    private Component icone(FaitsObjet faits, ItemStack modele) {
        JsonElement proprietes = faits.element("components/minecraft:profile/properties");
        if (proprietes != null && proprietes.isJsonArray()) {
            for (JsonElement p : proprietes.getAsJsonArray()) {
                if (p.isJsonObject() && "textures".equals(texte(p, "name")) && texte(p, "value") != null) {
                    return Component.object(ObjectContents.playerHead().profileProperty(
                            PlayerHeadObjectContents.property("textures", texte(p, "value"))).hat(true).build());
                }
            }
        }
        Icones.Icone icone = this.plugin.icones().de(modele.getType().getKey().getKey());
        return icone == null ? null : Component.object(ObjectContents.sprite(Key.key(icone.atlas()), Key.key(icone.sprite())));
    }

    private static String texte(JsonElement objet, String cle) {
        JsonElement e = objet.getAsJsonObject().get(cle);
        return e == null || !e.isJsonPrimitive() ? null : e.getAsString();
    }

    /** Ce que la caisse du shop (banque de son île) peut payer, relu au plus toutes les SOLDE_MS par île. */
    private long solde(Shop shop) {
        UUID cle = shop.ile() != null ? shop.ile() : shop.proprietaire();
        long maintenant = System.currentTimeMillis();
        Solde connu = this.soldes.get(cle);
        if (connu != null && connu.jusqua() > maintenant) {
            return connu.centimes();
        }
        long centimes = this.plugin.echanges().soldeShop(shop);
        this.soldes.put(cle, new Solde(centimes, maintenant + SOLDE_MS));
        return centimes;
    }

    // ------------------------------------------------------------------ envoi

    private Collection<Player> spectateurs(Shop shop) {
        return spectateurs(shop.bloc());
    }

    private Collection<Player> spectateurs(CleBloc bloc) {
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        if (monde == null) {
            return List.of();
        }
        try {
            return monde.getPlayersSeeingChunk(bloc.x() >> 4, bloc.z() >> 4);
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    // ------------------------------------------------------------------ Coffres boutique pas encore réglés

    /** Un Coffre boutique vient d'être posé : son étiquette (jauge, « Coffre boutique », quoi faire) apparaît. */
    public void afficherAttente(Attente attente) {
        if (this.paquets == null) {
            return;
        }
        Vue vue = construireAttente(attente);
        if (vue != null) {
            for (Player joueur : spectateurs(attente.bloc())) {
                montrer(joueur, vue, apparitionAttente(joueur, attente, vue));
            }
        }
    }

    /** Le Coffre boutique est réglé (son étiquette de shop la remplace) ou cassé : son étiquette disparaît. */
    public void retirerAttente(CleBloc bloc) {
        Vue vue = this.vuesAttente.remove(bloc);
        if (vue != null && this.paquets != null) {
            this.parNumero.remove(vue.id);
            effacer(spectateurs(bloc), vue);
        }
    }

    private Vue construireAttente(Attente attente) {
        try {
            Settings settings = this.plugin.settings();
            Component texte = Composition.attente(settings.niveau(attente.niveau()), settings.niveauMaximum(),
                    this.plugin.textesEtiquettes(), false);
            Component texteMembre = Composition.attente(settings.niveau(attente.niveau()), settings.niveauMaximum(),
                    this.plugin.textesEtiquettes(), true);
            Placement placement = Placement.de(attente.bloc(), null, attente.face());
            World monde = this.plugin.getServer().getWorld(attente.bloc().monde());
            if (monde == null) {
                return null;
            }
            Vue ancienne = this.vuesAttente.get(attente.bloc());
            float echelle = (float) settings.echelle();
            TextDisplay entite = entite(monde, placement, texte, echelle, LARGEUR_SIMPLE + 4);
            TextDisplay entiteMembre = entite(monde, placement, texteMembre, echelle, LARGEUR_SIMPLE + 4);
            Vue vue = ancienne != null ? ancienne : new Vue(entite.getEntityId(), entite.getUniqueId());
            vue.apparition = this.paquets.apparition(entite, vue.id, vue.uuid, placement.x(), placement.y(), placement.z(),
                    placement.yaw(), 0f);
            vue.apparitionMembre = this.paquets.apparition(entiteMembre, vue.id, vue.uuid, placement.x(), placement.y(),
                    placement.z(), placement.yaw(), 0f);
            vue.donnees = this.paquets.donnees(entite, vue.id);
            vue.donneesMembre = this.paquets.donnees(entiteMembre, vue.id);
            vue.retrait = this.paquets.retrait(vue.id);
            vue.texte = texte;
            vue.texteMembre = texteMembre;
            vue.placement = placement;
            vue.echelle = echelle;
            vue.largeurLigne = LARGEUR_SIMPLE + 4;
            vue.attente = attente;
            this.vuesAttente.put(attente.bloc(), vue);
            this.parNumero.put(vue.id, vue);
            return vue;
        } catch (RuntimeException e) {
            this.plugin.getLogger().log(Level.WARNING, "Étiquette du Coffre boutique en " + attente.bloc() + " impossible à construire", e);
            return null;
        }
    }

    /** L'étiquette apparaît chez ce joueur ; un mur peut l'y cacher (la place d'un coffre double, de quelque côté qu'il soit). */
    private void montrer(Player joueur, Vue vue, Object apparition) {
        envoyer(joueur, apparition);
        Placement p = vue.placement;
        this.murs.poser(joueur, vue.id, p.x() - 1, p.y(), p.z() - 1, p.x() + 1, p.y() + 1, p.z() + 1);
    }

    private void effacer(Collection<Player> joueurs, Vue vue) {
        for (Player joueur : joueurs) {
            envoyer(joueur, vue.retrait);
            this.murs.retirer(joueur, vue.id);
        }
    }

    /** Chaque tick : une étiquette qu'un mur vient de cacher à un joueur n'est plus dessinée, celle qu'il va revoir revient à jour. */
    private void voiler() {
        for (Player joueur : this.plugin.getServer().getOnlinePlayers()) {
            int[] numeros = this.murs.changements(joueur);
            if (numeros.length == 0) {
                continue;
            }
            List<Object> envois = new ArrayList<>(numeros.length);
            for (int numero : numeros) {
                Vue vue = this.parNumero.get(numero);
                Object envoi = vue == null ? null
                        : this.murs.cache(joueur, numero) ? this.paquets.donnees(sansDessin(joueur), numero)
                        : vue.shop != null ? donnees(joueur, vue.shop, vue)
                        : voitLaJauge(joueur, vue.attente.bloc(), vue.attente.proprietaire()) ? vue.donneesMembre : vue.donnees;
                if (envoi != null) {
                    envois.add(envoi);
                }
            }
            if (!envois.isEmpty()) {
                envoyer(joueur, this.paquets.ensemble(envois));
            }
        }
    }

    private List<?> sansDessin(Player joueur) {
        if (this.sansDessin == null) {
            this.sansDessin = this.paquets.cachee(joueur.getWorld().createEntity(joueur.getLocation(), TextDisplay.class));
        }
        return this.sansDessin;
    }

    private void envoyer(Player joueur, Object paquet) {
        if (paquet == null || this.paquets == null) {
            return;
        }
        try {
            this.paquets.envoyer(joueur, paquet);
        } catch (RuntimeException e) {
            signaler("Envoi d'une étiquette impossible", e);
        }
    }
}
