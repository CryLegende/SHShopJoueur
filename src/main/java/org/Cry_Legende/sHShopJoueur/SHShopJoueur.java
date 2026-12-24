package org.Cry_Legende.sHShopJoueur;

import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Clics;
import org.Cry_Legende.sHShopJoueur.coffre.Creation;
import org.Cry_Legende.sHShopJoueur.coffre.Fermeture;
import org.Cry_Legende.sHShopJoueur.coffre.Restitution;
import org.Cry_Legende.sHShopJoueur.donnees.DepotRetours;
import org.Cry_Legende.sHShopJoueur.menus.ConfigMenu;
import org.Cry_Legende.sHShopJoueur.menus.MenuMonShop;
import org.Cry_Legende.sHShopJoueur.coffre.Pose;
import org.Cry_Legende.sHShopJoueur.coffre.VueStock;
import org.Cry_Legende.sHShopJoueur.dialogues.DialogueConfirmation;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.Cry_Legende.sHShopJoueur.menus.ConfigBoutique;
import org.Cry_Legende.socle.DialogBlindness;
import org.Cry_Legende.sHShopJoueur.dialogues.DialogueCreation;
import org.Cry_Legende.sHShopJoueur.dialogues.DialogueTexte;
import org.Cry_Legende.sHShopJoueur.menus.Menus;
import org.Cry_Legende.sHShopJoueur.commandes.CommandeAdmin;
import org.Cry_Legende.sHShopJoueur.donnees.BaseDeDonnees;
import org.Cry_Legende.sHShopJoueur.donnees.DepotShops;
import org.Cry_Legende.sHShopJoueur.donnees.Ecrivain;
import org.Cry_Legende.sHShopJoueur.donnees.Journal;
import org.Cry_Legende.sHShopJoueur.donnees.Noms;
import org.Cry_Legende.sHShopJoueur.echanges.Economie;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.stock.Stocks;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;
import org.Cry_Legende.sHShopJoueur.objets.MoteurIdentite;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;

/** Shops des joueurs : Coffre boutique, stock par niveau, étiquette sur le coffre, liste « Shops joueurs ». */
public final class SHShopJoueur extends JavaPlugin implements Listener {

    /** Prix du /shop montré à côté de ceux des shops joueurs. */
    private final org.Cry_Legende.sHShopJoueur.integration.PrixDuShop prixDuShop = new org.Cry_Legende.sHShopJoueur.integration.PrixDuShop();

    /** Fichiers de contenu livrés dans le jar et copiés au premier démarrage. */
    private static final List<String> FICHIERS = List.of("messages.yml", "objets.yml", "menus/boutique.yml", "menus/mon-shop.yml",
            "menus/mes-shops.yml", "menus/historique.yml", "menus/reserve.yml",
            "categories.yml", "menus/annuaire.yml", "recherche.yml", "qui-vend.yml", "corrections.yml");

    private static SHShopJoueur instance;

    private volatile Settings settings;
    private volatile Messages messages;
    private volatile ConfigBoutique configBoutique;
    private volatile ConfigMenu configMonShop;
    private volatile org.Cry_Legende.sHShopJoueur.menus.ConfigReserve configReserve;
    private volatile ConfigMenu configMesShops;
    private volatile ConfigMenu configHistorique;
    private volatile ConfigMenu configMessages;
    private org.Cry_Legende.sHShopJoueur.annuaire.Visites visites;
    private volatile org.Cry_Legende.sHShopJoueur.integration.BatonsDeVente batonsDeVente;
    private volatile ConfigMenu configAnnuaire;
    private volatile org.Cry_Legende.sHShopJoueur.annuaire.Categories categories;
    private volatile org.Cry_Legende.sHShopJoueur.demandes.ConfigQuiVend configQuiVend;
    private org.Cry_Legende.sHShopJoueur.demandes.QuiVend quiVend;
    private org.Cry_Legende.sHShopJoueur.demandes.AlertesObjets alertesObjets;
    private org.Cry_Legende.sHShopJoueur.annuaire.Annuaire annuaire;
    private org.Cry_Legende.sHShopJoueur.annuaire.Teleportation teleportation;
    private org.Cry_Legende.sHShopJoueur.annuaire.Stand stand;
    private org.Cry_Legende.sHShopJoueur.donnees.DepotStats depotStats;
    private volatile org.Cry_Legende.sHShopJoueur.objets.NomsObjets nomsFrancais;
    private volatile org.Cry_Legende.sHShopJoueur.etiquette.Largeurs largeurs;
    private volatile org.Cry_Legende.sHShopJoueur.objets.Icones icones;
    private volatile org.Cry_Legende.sHShopJoueur.objets.NomsObjets nomsAnglais;
    private volatile org.Cry_Legende.sHShopJoueur.objets.RechercheFloue rechercheFloue;
    private volatile org.Cry_Legende.sHShopJoueur.etiquette.Composition.Textes textesEtiquettes;
    private org.Cry_Legende.sHShopJoueur.etiquette.Etiquettes etiquettes;
    private org.Cry_Legende.sHShopJoueur.coffre.RachatsInterdits rachatsInterdits;
    private Fermeture fermeture;
    private Restitution restitution;
    private DepotRetours retours;
    private AccesIle acces;
    private org.Cry_Legende.sHShopJoueur.ile.LimiteShops limiteShops;
    private org.Cry_Legende.sHShopJoueur.coffre.CoffresEnAttente coffresEnAttente;
    private org.Cry_Legende.sHShopJoueur.annuaire.PremierCoffre premierCoffre;
    private org.Cry_Legende.sHShopJoueur.echanges.Notifications notifications;
    private final Registre registre = new Registre();
    private LecteurObjet lecteur;
    private BaseDeDonnees base;
    private volatile org.Cry_Legende.sHShopJoueur.migration.ReglagesMigration reglagesMigration;
    private org.Cry_Legende.sHShopJoueur.migration.AnnoncesMigration annoncesMigration;
    private org.Cry_Legende.sHShopJoueur.migration.Conversion conversion;
    private org.Cry_Legende.sHShopJoueur.migration.Verrous verrous;
    private org.Cry_Legende.sHShopJoueur.migration.Reprise reprise;
    private DepotShops depot;
    private Ecrivain ecrivain;
    private Journal journal;
    private Noms noms;
    private Stocks stocks;
    private Economie economie;
    private ServiceEchanges echanges;
    private CommandeAdmin commandeAdmin;
    private DialogBlindness aveuglement;
    private DialogueCreation dialogueCreation;
    private DialogueTexte dialogueTexte;
    private Creation creation;
    private DialogueConfirmation dialogueConfirmation;
    private VueStock vueStock;
    private final ExecutorService arrierePlan = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SHShopJoueur-base");
        t.setDaemon(true);
        return t;
    });

    public static SHShopJoueur instance() {
        return instance;
    }

    public Settings settings() {
        return this.settings;
    }

    public Messages messages() {
        return this.messages;
    }

    public Registre registre() {
        return this.registre;
    }

    public LecteurObjet lecteur() {
        return this.lecteur;
    }

    public DepotShops depot() {
        return this.depot;
    }

    public Ecrivain ecrivain() {
        return this.ecrivain;
    }

    public Journal journal() {
        return this.journal;
    }

    public Noms noms() {
        return this.noms;
    }

    public Stocks stocks() {
        return this.stocks;
    }

    public Economie economie() {
        return this.economie;
    }

    public ServiceEchanges echanges() {
        return this.echanges;
    }

    public DialogueTexte dialogueTexte() {
        return this.dialogueTexte;
    }

    public DialogueCreation dialogueCreation() {
        return this.dialogueCreation;
    }

    public Creation creation() {
        return this.creation;
    }

    public ConfigBoutique configBoutique() {
        return this.configBoutique;
    }

    public ConfigMenu configMonShop() {
        return this.configMonShop;
    }

    public ConfigMenu configMessages() {
        return this.configMessages;
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.Visites visites() {
        return this.visites;
    }

    /** Les bâtons de vente de WildTools (SellSticks), ou null sans WildTools. */
    public org.Cry_Legende.sHShopJoueur.integration.BatonsDeVente batonsDeVente() {
        return this.batonsDeVente;
    }

    /** Les autres pages d'inventaire des joueurs, ou {@link org.Cry_Legende.sHShopJoueur.integration.Pages#SANS} sans SHInventoryPages. */
    public org.Cry_Legende.sHShopJoueur.integration.Pages pages() {
        return getServer().getPluginManager().isPluginEnabled("SHInventoryPages")
                ? org.Cry_Legende.sHShopJoueur.integration.LienPages.LIEN : org.Cry_Legende.sHShopJoueur.integration.Pages.SANS;
    }

    public ConfigMenu configMesShops() {
        return this.configMesShops;
    }

    public ConfigMenu configHistorique() {
        return this.configHistorique;
    }

    public org.Cry_Legende.sHShopJoueur.menus.ConfigReserve configReserve() {
        return this.configReserve;
    }

    public ConfigMenu configAnnuaire() {
        return this.configAnnuaire;
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.Categories categories() {
        return this.categories;
    }

    /** « Qui vend ? » dans le chat (qui-vend.yml). */
    public org.Cry_Legende.sHShopJoueur.demandes.ConfigQuiVend configQuiVend() {
        return this.configQuiVend;
    }

    /** « Prévenez-moi » : les objets que les joueurs attendent. */
    public org.Cry_Legende.sHShopJoueur.demandes.AlertesObjets alertesObjets() {
        return this.alertesObjets;
    }

    /**
     * Nom de l'objet d'un shop dans les messages : le même nom français que son étiquette et la liste des shops ; son identité
     * si l'objet ne se lit plus (retiré du jeu), pour que le shop puisse au moins se fermer.
     */
    public String nomObjet(Shop shop) {
        try {
            return nomObjet(shop.identite(), ServiceEchanges.modele(shop));
        } catch (RuntimeException e) {
            return shop.identite();
        }
    }

    /** Nom d'un objet dans les messages : le même nom français que les étiquettes et la liste des shops. */
    public String nomObjet(org.bukkit.inventory.ItemStack objet) {
        if (this.annuaire == null) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(objet.effectiveName());
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(this.annuaire.nomSansCache(objet));
    }

    /**
     * Un Coffre boutique qui entre dans la réserve d'un shop (ou devient l'objet d'un shop) redevient un coffre neuf de
     * son niveau : les réglages gardés d'un ancien shop et une description d'avant ne suivent pas. Tout autre objet passe tel quel.
     */
    private org.bukkit.inventory.ItemStack coffreVierge(org.bukkit.inventory.ItemStack objet) {
        int niveau = org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.niveau(objet);
        if (niveau <= 0 || niveau > this.settings.niveauMaximum()) {
            return objet;
        }
        return org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.creer(this.messages, this.settings, niveau, null, null);
    }

    /** Nom d'un objet avec ses couleurs, le même que sur son étiquette (fenêtres, menus). */
    public net.kyori.adventure.text.Component nomColore(org.bukkit.inventory.ItemStack objet) {
        return this.annuaire == null ? objet.effectiveName() : this.annuaire.nomSansCache(objet);
    }

    private String nomObjet(String identite, org.bukkit.inventory.ItemStack modele) {
        if (this.annuaire == null) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(modele.effectiveName());
        }
        return this.annuaire.nomSimple(identite, () -> modele);
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.Annuaire annuaire() {
        return this.annuaire;
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.Teleportation teleportation() {
        return this.teleportation;
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.Stand stand() {
        return this.stand;
    }

    public org.Cry_Legende.sHShopJoueur.donnees.DepotStats depotStats() {
        return this.depotStats;
    }

    public org.Cry_Legende.sHShopJoueur.objets.NomsObjets nomsFrancais() {
        return this.nomsFrancais;
    }

    public org.Cry_Legende.sHShopJoueur.objets.NomsObjets nomsAnglais() {
        return this.nomsAnglais;
    }

    /** Recherche d'objets par leur nom (recherche.yml). */
    public org.Cry_Legende.sHShopJoueur.objets.RechercheFloue rechercheFloue() {
        return this.rechercheFloue;
    }

    public org.Cry_Legende.sHShopJoueur.etiquette.Largeurs largeurs() {
        return this.largeurs;
    }

    public org.Cry_Legende.sHShopJoueur.objets.Icones icones() {
        return this.icones;
    }

    /** Les lignes d'une visée (section etiquettes.visee-client ou visee-gerant de messages.yml). */
    private static org.Cry_Legende.sHShopJoueur.etiquette.Composition.Visee visee(Messages m, String section) {
        return new org.Cry_Legende.sHShopJoueur.etiquette.Composition.Visee(m.brut(section + ".titre", Map.of()),
                m.brut(section + ".stock", Map.of()), m.brut(section + ".rachats", Map.of()),
                m.brut(section + ".rachats-limite", Map.of()), Map.of("place", m.brut(section + ".causes.place", Map.of()),
                        "argent", m.brut(section + ".causes.argent", Map.of())), m.liste(section + ".aide"),
                textes(m, section + ".direct", "achat", "vente", "les-deux"), textes(m, section + ".accroupi", "achat", "vente", "reglages"));
    }

    /** Les textes présents parmi ces clés d'une section de messages.yml (une clé absente ou vide n'est pas gardée). */
    private static Map<String, String> textes(Messages m, String section, String... cles) {
        Map<String, String> textes = new java.util.LinkedHashMap<>();
        for (String cle : cles) {
            String texte = m.brut(section + "." + cle, Map.of());
            if (!texte.isBlank()) {
                textes.put(cle, texte);
            }
        }
        return Map.copyOf(textes);
    }

    public org.Cry_Legende.sHShopJoueur.etiquette.Composition.Textes textesEtiquettes() {
        return this.textesEtiquettes;
    }

    public org.Cry_Legende.sHShopJoueur.etiquette.Etiquettes etiquettes() {
        return this.etiquettes;
    }

    public Fermeture fermeture() {
        return this.fermeture;
    }

    public BaseDeDonnees base() {
        return this.base;
    }

    public org.Cry_Legende.sHShopJoueur.migration.ReglagesMigration reglagesMigration() {
        return this.reglagesMigration;
    }

    public org.Cry_Legende.sHShopJoueur.migration.AnnoncesMigration annoncesMigration() {
        return this.annoncesMigration;
    }

    /** La reprise des shops ChestShop, ou null quand ChestShop n'est pas là. */
    /** Coffres et pancartes d'une reprise ChestShop pas encore sûre. */
    public org.Cry_Legende.sHShopJoueur.migration.Verrous verrous() {
        return this.verrous;
    }

    /** Reprise, au démarrage, des shops ChestShop repris pendant le dernier arrêt. */
    public org.Cry_Legende.sHShopJoueur.migration.Reprise reprise() {
        return this.reprise;
    }

    public org.Cry_Legende.sHShopJoueur.migration.Conversion conversion() {
        return this.conversion;
    }

    public Restitution restitution() {
        return this.restitution;
    }

    /** Coffres boutique posés pas encore réglés (leur étiquette). */
    public org.Cry_Legende.sHShopJoueur.coffre.CoffresEnAttente coffresEnAttente() {
        return this.coffresEnAttente;
    }

    public org.Cry_Legende.sHShopJoueur.annuaire.PremierCoffre premierCoffre() {
        return this.premierCoffre;
    }

    public AccesIle acces() {
        return this.acces;
    }

    /**
     * Le nom d'un shop pour les joueurs : celui de son île (« Île de <chef> » quand le chef ne lui en a pas donné), ou de
     * qui l'a posé pour un shop hors d'une île.
     */
    public String nomDuShop(Shop shop) {
        AccesIle.NomIle ile = this.acces == null ? null : this.acces.nomIle(shop);
        return ile == null ? this.noms.nom(shop.proprietaire()) : nomIle(ile);
    }

    /**
     * Les shops que ce joueur gère : ceux de l'île dont il a le droit d'ouvrir les coffres, plus ceux qu'il a posés hors
     * d'une île.
     */
    public List<Shop> shopsGeres(Player joueur) {
        List<Shop> shops = new java.util.ArrayList<>();
        this.acces.ileGeree(joueur.getUniqueId()).ifPresent(ile -> shops.addAll(this.registre.deIle(ile)));
        for (Shop shop : this.registre.deProprietaire(joueur.getUniqueId())) {
            if (!this.acces.aUneIle(shop) && !shops.contains(shop)) {
                shops.add(shop);
            }
        }
        return shops;
    }

    /** Le nom d'une île : celui donné par son chef (sans codes ni commandes), sinon « Île de <chef> ». */
    public String nomIle(AccesIle.NomIle ile) {
        String nom = ile.nom().replace("&", "").replace("§", "").replace('[', '(').replace(']', ')').trim();
        if (!nom.isEmpty()) {
            return nom;
        }
        return this.messages.brut("textes.ile-sans-nom", Map.of("chef", ile.chef() == null ? "?" : this.noms.nom(ile.chef())));
    }

    /**
     * Chaque shop appartient à l'île où il est posé : celle des shops qui n'en ont pas encore est retrouvée d'après leur
     * position puis écrite en base, et les échanges notés avant la reçoivent (une fois, sans effet ensuite).
     */
    private void rattacherAuxIles(AccesIle acces) {
        if (!acces.superiorSkyblock()) {
            return;
        }
        java.util.Map<Long, java.util.UUID> iles = new java.util.HashMap<>();
        for (Shop shop : this.registre.tous()) {
            if (shop.ile() != null) {
                continue;
            }
            org.bukkit.World monde = getServer().getWorld(shop.bloc().monde());
            if (monde == null) {
                continue;
            }
            acces.numeroIleDe(new org.bukkit.Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z())).ifPresent(ile -> {
                shop.ile(ile);
                iles.put(shop.id(), ile);
            });
        }
        this.arrierePlan.execute(() -> {
            try {
                this.depot.ecrireIles(iles);
                // échanges de shops retirés : île de qui les avait posés, seulement le démarrage où des shops ont reçu leur île
                int echanges = this.depot.completerIlesDesEchanges(joueur -> acces.numeroIleDuJoueur(joueur).orElse(null), !iles.isEmpty());
                if (!iles.isEmpty() || echanges > 0) {
                    getLogger().info(iles.size() + " shop(s) rattaché(s) à leur île, " + echanges + " échange(s) complété(s).");
                }
            } catch (Exception e) {
                getLogger().log(Level.WARNING, "Îles des shops non écrites en base (nouvel essai au prochain démarrage) : " + e.getMessage());
            }
        });
    }

    /** Limite de shops par île (limites.shops-par-ile) et compte des shops d'une île. */
    public org.Cry_Legende.sHShopJoueur.ile.LimiteShops limiteShops() {
        return this.limiteShops;
    }

    public DepotRetours retours() {
        return this.retours;
    }

    public org.Cry_Legende.sHShopJoueur.echanges.Notifications notifications() {
        return this.notifications;
    }

    public DialogueConfirmation dialogueConfirmation() {
        return this.dialogueConfirmation;
    }

    public VueStock vueStock() {
        return this.vueStock;
    }

    public ExecutorService arrierePlan() {
        return this.arrierePlan;
    }

    @Override
    public void onEnable() {
        instance = this;
        FilPrincipal.retenir();
        Permissions.enregistrerManquantes(this);
        saveDefaultConfig();
        for (String fichier : FICHIERS) {
            if (!new File(getDataFolder(), fichier).exists()) {
                saveResource(fichier, false);
            }
        }
        try {
            org.Cry_Legende.sHShopJoueur.objets.FichiersDuJeu.preparer(this);
        } catch (java.io.IOException e) {
            getLogger().warning("Fichiers du jeu (assets/) non préparés : " + e.getMessage());
        }
        try {
            recharger();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Configuration illisible, le plugin s'arrête : " + e.getMessage(), e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            this.base = BaseDeDonnees.ouvrir(this.settings.base());
            this.base.creerTables();
            this.depot = new DepotShops(this.base, this.settings.serveur());
            for (Shop shop : this.depot.chargerTous(getLogger()::warning)) {
                if (!this.registre.ajouter(shop)) {
                    getLogger().warning("Shop " + shop.id() + " laissé de côté : son coffre appartient déjà à un autre shop.");
                }
            }
            recalculerIdentites();
            this.stocks = new Stocks(this.lecteur, niveau -> this.settings.niveau(niveau).capacite());
            this.stocks.surIllisible(this::reserveIllisible);
            this.stocks.bruts(this.depot.chargerTousLesStocks());
            this.noms = new Noms(this.base, this.arrierePlan);
            this.noms.charger();
            this.coffresEnAttente = new org.Cry_Legende.sHShopJoueur.coffre.CoffresEnAttente(this,
                    new org.Cry_Legende.sHShopJoueur.donnees.DepotAttentes(this.base, this.settings.serveur()));
            this.coffresEnAttente.charger();
            this.premierCoffre = new org.Cry_Legende.sHShopJoueur.annuaire.PremierCoffre(this,
                    new org.Cry_Legende.sHShopJoueur.donnees.DepotPremiersCoffres(this.base, this.settings.serveur()));
            this.premierCoffre.charger();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Base de données injoignable, le plugin s'arrête : " + e.getMessage(), e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.journal = new Journal(new File(getDataFolder(), "ventes.log"), this.base, getLogger());
        this.ecrivain = new Ecrivain(this, this.registre, this.depot, id -> this.registre.parId(id).map(shop -> {
            synchronized (shop) {
                return this.stocks.octetsSiCharge(id);
            }
        }).orElse(null));
        this.stocks.ecrivain(this.ecrivain);
        this.ecrivain.demarrer(this.settings.ecritureSecondes());
        this.economie = Economie.depuis(getServer(), getLogger());
        AccesIle acces = new AccesIle(getServer());
        this.acces = acces;
        // un shop appartient à l'île où il est posé : son argent est celui de la banque de l'île
        this.echanges = new ServiceEchanges(this.economie, new org.Cry_Legende.sHShopJoueur.echanges.CaisseShop(acces, this.economie,
                getServer(), getLogger()), acces::deLIle, this.stocks, this.lecteur, this.journal, this.noms,
                this.settings.serveur(), this::nomObjet, this::nomDuShop, getLogger());
        rattacherAuxIles(acces);
        getServer().getPluginManager().registerEvents(this, this);
        this.commandeAdmin = new CommandeAdmin(this);
        getCommand("shshopjoueur").setExecutor(this.commandeAdmin);
        getCommand("shshopjoueur").setTabCompleter(this.commandeAdmin);
        this.aveuglement = new DialogBlindness(this, getConfig().getBoolean("aveugler-pendant-dialogues", true));
        this.dialogueCreation = new DialogueCreation(this.aveuglement, () -> this.messages);
        this.dialogueTexte = new DialogueTexte(this.aveuglement);
        this.creation = new Creation(this, this.dialogueCreation);
        getServer().getPluginManager().registerEvents(this.dialogueCreation, this);
        getServer().getPluginManager().registerEvents(this.dialogueTexte, this);
        getServer().getPluginManager().registerEvents(new Menus(), this);
        getServer().getPluginManager().registerEvents(new Pose(this, this.creation::apresPose), this);
        this.dialogueConfirmation = new DialogueConfirmation(this.aveuglement, this::surLeFilDuServeur);
        this.vueStock = new VueStock(this);
        getServer().getPluginManager().registerEvents(this.dialogueConfirmation, this);
        getServer().getPluginManager().registerEvents(this.vueStock, this);
        // sans PlaceholderAPI le texte reste tel quel : un nombre écrit en clair fonctionne, un placeholder est signalé
        boolean placeholders = getServer().getPluginManager().isPluginEnabled("PlaceholderAPI");
        this.limiteShops = new org.Cry_Legende.sHShopJoueur.ile.LimiteShops(this, new org.Cry_Legende.sHShopJoueur.ile.LimiteIle(
                getLogger(), placeholders ? org.Cry_Legende.sHShopJoueur.integration.TextePapi::resoudre : (chef, texte) -> texte));
        getServer().getPluginManager().registerEvents(new Clics(this, acces), this);
        getServer().getPluginManager().registerEvents(new org.Cry_Legende.sHShopJoueur.coffre.Protections(this, acces), this);
        org.Cry_Legende.sHShopJoueur.stock.PontEntonnoirs entonnoirs = new org.Cry_Legende.sHShopJoueur.stock.PontEntonnoirs(this, acces);
        getServer().getPluginManager().registerEvents(entonnoirs, this);
        entonnoirs.demarrer();
        if (acces.superiorSkyblock()) {
            getServer().getPluginManager().registerEvents(new org.Cry_Legende.sHShopJoueur.ile.SuppressionIle(this), this);
        }
        if (getServer().getPluginManager().isPluginEnabled("SHWorldEditJoueur")) {
            try {
                Class.forName("org.Cry_Legende.sHWorldEditJoueur.api.PlayerCutBlocksEvent");
                getServer().getPluginManager().registerEvents(new org.Cry_Legende.sHShopJoueur.coffre.CoupesShops(this), this);
            } catch (ClassNotFoundException | LinkageError e) {
                getLogger().warning("SHWorldEditJoueur sans PlayerCutBlocksEvent (1.4 demandé) : un /cut sur un shop ne le fermera pas proprement.");
            }
        }
        this.fermeture = new Fermeture(this);
        this.retours = new DepotRetours(this.base);
        this.restitution = new Restitution(this, this.retours);
        getServer().getPluginManager().registerEvents(this.restitution, this);
        this.restitution.demarrer();
        this.notifications = new org.Cry_Legende.sHShopJoueur.echanges.Notifications(this,
                new org.Cry_Legende.sHShopJoueur.donnees.DepotReglages(this.base));
        this.echanges.ecouter(this.notifications);
        getServer().getPluginManager().registerEvents(this.notifications, this);
        getCommand("cstoggle").setExecutor(new org.Cry_Legende.sHShopJoueur.commandes.CommandeJoueur(this));
        this.etiquettes = new org.Cry_Legende.sHShopJoueur.etiquette.Etiquettes(this);
        getServer().getPluginManager().registerEvents(this.etiquettes, this);
        getServer().getPluginManager().registerEvents(this.coffresEnAttente, this);
        this.echanges.ecouter((shop, echange, banque) -> this.etiquettes.redessiner(shop));
        this.stocks.surChangement(shop -> {
            this.etiquettes.redessiner(shop);
            this.vueStock.rafraichir(shop);
        });
        this.etiquettes.demarrer();
        this.depotStats = new org.Cry_Legende.sHShopJoueur.donnees.DepotStats(this.base, this.settings.serveur());
        this.annuaire = new org.Cry_Legende.sHShopJoueur.annuaire.Annuaire(this, this.depotStats);
        this.annuaire.demarrer();
        // rachat-interdit de config.yml : les shops déjà ouverts arrêtent de racheter ces objets, propriétaires prévenus
        this.rachatsInterdits = new org.Cry_Legende.sHShopJoueur.coffre.RachatsInterdits(this);
        getServer().getPluginManager().registerEvents(this.rachatsInterdits, this);
        this.rachatsInterdits.couper();
        this.visites = new org.Cry_Legende.sHShopJoueur.annuaire.Visites(this,
                new org.Cry_Legende.sHShopJoueur.donnees.DepotVisites(this.base, this.settings.serveur()));
        this.visites.demarrer();
        this.teleportation = new org.Cry_Legende.sHShopJoueur.annuaire.Teleportation(this);
        this.alertesObjets = new org.Cry_Legende.sHShopJoueur.demandes.AlertesObjets(this,
                new org.Cry_Legende.sHShopJoueur.donnees.DepotAlertes(this.base, this.settings.serveur()));
        getServer().getPluginManager().registerEvents(this.alertesObjets, this);
        this.alertesObjets.demarrer();
        this.quiVend = new org.Cry_Legende.sHShopJoueur.demandes.QuiVend(this);
        getServer().getPluginManager().registerEvents(this.quiVend, this);
        this.stand = new org.Cry_Legende.sHShopJoueur.annuaire.Stand(this);
        getServer().getPluginManager().registerEvents(this.stand, this);
        // les pancartes du stand dans les chunks déjà chargés (les autres à leur chargement)
        getServer().getScheduler().runTask(this, () -> this.stand.ecrirePancartes());
        getCommand("shopsjoueurs").setExecutor((expediteur, commande, etiquette, arguments) -> {
            if (!(expediteur instanceof org.bukkit.entity.Player joueur)) {
                this.messages.envoyer(expediteur, "erreur.console");
                return true;
            }
            if (!joueur.hasPermission(Permissions.USE)) {
                this.messages.envoyer(joueur, "erreur.permission");
                return true;
            }
            if (arguments.length == 2 && this.quiVend.clic(joueur, arguments[0], arguments[1])) {
                // un bouton de la réponse à « qui vend ? » ou d'une alerte
                return true;
            }
            if (arguments.length >= 1) {
                // /shopjoueur <pseudo> : les shops de l'île de ce joueur
                java.util.Optional<org.Cry_Legende.sHShopJoueur.ile.AccesIle.Ile> ile = this.acces.ileDuJoueur(arguments[0]);
                if (ile.isEmpty()) {
                    this.messages.envoyer(joueur, "erreur.ile-introuvable", Map.of("joueur", arguments[0]));
                    this.settings.sonRefus().jouer(joueur);
                    return true;
                }
                new org.Cry_Legende.sHShopJoueur.menus.MenuIle(this, joueur, ile.get(), 0, qui ->
                        new org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire(this, qui,
                                org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(qui)).ouvrir(joueur);
                return true;
            }
            new org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire(this, joueur,
                    org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(joueur);
            return true;
        });
        getCommand("shopsjoueurs").setTabCompleter((expediteur, commande, etiquette, arguments) -> {
            if (arguments.length != 1) {
                return List.of();
            }
            String debut = arguments[0].toLowerCase(java.util.Locale.ROOT);
            List<String> noms = new java.util.ArrayList<>();
            for (org.bukkit.entity.Player present : getServer().getOnlinePlayers()) {
                if ((!(expediteur instanceof org.bukkit.entity.Player qui) || qui.canSee(present))
                        && present.getName().toLowerCase(java.util.Locale.ROOT).startsWith(debut)) {
                    noms.add(present.getName());
                }
            }
            return noms;
        });
        getCommand("iteminfo").setExecutor((expediteur, commande, etiquette, arguments) -> {
            if (!(expediteur instanceof org.bukkit.entity.Player joueur)) {
                this.messages.envoyer(expediteur, "erreur.console");
                return true;
            }
            if (!joueur.hasPermission(Permissions.USE)) {
                this.messages.envoyer(joueur, "erreur.permission");
                return true;
            }
            org.bukkit.inventory.ItemStack enMain = joueur.getInventory().getItemInMainHand();
            if (enMain.isEmpty()) {
                this.messages.envoyer(joueur, "erreur.main-vide");
                return true;
            }
            new org.Cry_Legende.sHShopJoueur.menus.MenuItemInfo(this, joueur, enMain).ouvrir(joueur);
            return true;
        });
        getCommand("ventes").setExecutor((expediteur, commande, etiquette, arguments) -> {
            if (!(expediteur instanceof org.bukkit.entity.Player joueur)) {
                this.messages.envoyer(expediteur, "erreur.console");
                return true;
            }
            if (!joueur.hasPermission(Permissions.USE)) {
                this.messages.envoyer(joueur, "erreur.permission");
                return true;
            }
            org.Cry_Legende.sHShopJoueur.menus.MenuHistorique.ouvrir(this, joueur);
            return true;
        });
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new org.Cry_Legende.sHShopJoueur.integration.Placeholders(this).register();
        }
        if (getServer().getPluginManager().isPluginEnabled("SHShop")) {
            try {
                this.batonsDeVente = org.Cry_Legende.sHShopJoueur.integration.LienBatons.relier(this);
                getLogger().info("Bâtons de vente de SHShop reliés : ils vendent la réserve d'un shop.");
            } catch (RuntimeException | LinkageError e) {
                getLogger().log(Level.WARNING, "Bâtons de vente de SHShop non reliés (SHShop 1.1 ou plus attendu) : " + e);
            }
        }
        demarrerMigration();
        getServer().getScheduler().runTaskAsynchronously(this, this::verifierReserves);
        getLogger().info(this.messages.brut("textes.console-pret",
                Map.of("base", "oui", "shops", String.valueOf(this.registre.tous().size()),
                        "economie", this.economie.disponible() ? "oui" : "non")));
        // une fois le serveur lancé : les noms de recherche de la liste « Shops joueurs », peu à peu, et ceux de tous les objets
        getServer().getScheduler().runTaskLater(this, this.annuaire::preparerRecherche, 200L);
        getServer().getScheduler().runTaskLaterAsynchronously(this,
                () -> org.Cry_Legende.sHShopJoueur.objets.IndexObjets.reconnaissance(this, this.configQuiVend), 220L);
        mettreAJourFichiersDuJeu();
    }

    /** Au démarrage, hors du fil du serveur : toutes les réserves sont lues, et celles qui sont abîmées comptées. */
    private void verifierReserves() {
        java.util.Collection<Shop> shops = this.registre.tous();
        int illisibles = this.stocks.verifier(shops);
        if (illisibles == 0) {
            getLogger().info("Réserves vérifiées : " + shops.size() + ", aucune illisible.");
        } else {
            getLogger().severe("Réserves vérifiées : " + shops.size() + ", " + illisibles + " illisible(s). Leurs shops sont bloqués"
                    + " (voir les lignes « Réserve illisible »).");
        }
    }

    private void reserveIllisible(Shop shop, Throwable erreur) {
        getLogger().severe("Réserve illisible : shop " + shop.id() + " de " + nomDuShop(shop) + " (posé par "
                + this.noms.nom(shop.proprietaire()) + ") en " + shop.bloc().monde() + " " + shop.bloc().x() + ", " + shop.bloc().y() + ", "
                + shop.bloc().z() + ". Shop bloqué, ses données restent telles quelles en base (" + erreur + ").");
        if (this.etiquettes != null) {
            this.etiquettes.redessiner(shop);
        }
    }

    /**
     * Le serveur a changé de version du jeu : noms, police et icônes de assets/ sont refaits en arrière-plan d'après les
     * fichiers de la nouvelle version, puis relus ; les étiquettes et la recherche les prennent aussitôt.
     */
    private void mettreAJourFichiersDuJeu() {
        if (!org.Cry_Legende.sHShopJoueur.objets.FichiersDuJeu.aRefaire(this)) {
            return;
        }
        String version = org.Cry_Legende.sHShopJoueur.objets.FichiersDuJeu.versionDuServeur();
        getLogger().info("Fichiers du jeu : passage à la version " + version + ", noms, police et icônes refaits en arrière-plan.");
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            long debut = System.nanoTime();
            try {
                org.Cry_Legende.sHShopJoueur.objets.FichiersDuJeu.refaire(this);
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                getLogger().warning("Fichiers du jeu " + version + " non refaits (" + e.getMessage()
                        + ") : ceux d'avant restent, nouvel essai au prochain démarrage.");
                return;
            }
            long ms = (System.nanoTime() - debut) / 1_000_000;
            getServer().getScheduler().runTask(this, () -> {
                try {
                    appliquer(lireFichiersDuJeu());
                    getLogger().info("Fichiers du jeu " + version + " en place en " + ms + " ms.");
                } catch (Exception e) {
                    getLogger().warning("Fichiers du jeu " + version + " illisibles : " + e.getMessage());
                }
            });
        });
    }

    /** Ce que le plugin tire des fichiers du jeu (assets/), corrections du staff comprises. */
    private record FichiersJeu(org.Cry_Legende.sHShopJoueur.objets.NomsObjets francais, org.Cry_Legende.sHShopJoueur.objets.NomsObjets anglais,
                               org.Cry_Legende.sHShopJoueur.etiquette.Largeurs largeurs, org.Cry_Legende.sHShopJoueur.objets.Icones icones) {
    }

    private FichiersJeu lireFichiersDuJeu() throws Exception {
        YamlConfiguration corrections = new YamlConfiguration();
        corrections.options().pathSeparator('|');
        try {
            corrections.load(new File(getDataFolder(), "corrections.yml"));
        } catch (Exception e) {
            throw new Exception("corrections.yml : " + e.getMessage(), e);
        }
        try (InputStreamReader noms = lecteurAsset("assets/noms.yml"); InputStreamReader nomsAnglais = lecteurAsset("assets/noms-anglais.yml");
             InputStreamReader largeursFichier = lecteurAsset("assets/largeurs.yml"); InputStreamReader iconesFichier = lecteurAsset("assets/icones.yml")) {
            return new FichiersJeu(org.Cry_Legende.sHShopJoueur.objets.NomsObjets.charger(noms, corrections.getConfigurationSection("noms")),
                    org.Cry_Legende.sHShopJoueur.objets.NomsObjets.charger(nomsAnglais, corrections.getConfigurationSection("noms-anglais")),
                    org.Cry_Legende.sHShopJoueur.etiquette.Largeurs.charger(largeursFichier),
                    org.Cry_Legende.sHShopJoueur.objets.Icones.charger(iconesFichier, corrections.getConfigurationSection("icones")));
        } catch (Exception e) {
            throw new Exception("assets : " + e.getMessage(), e);
        }
    }

    /** Sur le fil du serveur : noms, police et icônes mis en place, étiquettes redessinées, noms de la liste oubliés. */
    private void appliquer(FichiersJeu jeu) {
        this.nomsFrancais = jeu.francais();
        this.nomsAnglais = jeu.anglais();
        this.largeurs = jeu.largeurs();
        this.icones = jeu.icones();
        org.Cry_Legende.sHShopJoueur.objets.IndexObjets.oublier();
        if (this.annuaire != null) {
            this.annuaire.oublierNoms();
        }
        if (this.etiquettes != null) {
            this.etiquettes.toutRedessiner();
        }
    }

    /**
     * Reprise des shops ChestShop : les shops restés entre les deux étapes sont finis à chaque démarrage ; la reprise
     * elle-même demande ChestShop (lancée par /shshopjoueur migration start, ou seule si migration.auto).
     */
    private void demarrerMigration() {
        org.Cry_Legende.sHShopJoueur.donnees.DepotMigration depotMigration =
                new org.Cry_Legende.sHShopJoueur.donnees.DepotMigration(this.base, this.settings.serveur());
        this.annoncesMigration = new org.Cry_Legende.sHShopJoueur.migration.AnnoncesMigration(this, depotMigration);
        getServer().getPluginManager().registerEvents(this.annoncesMigration, this);
        this.verrous = new org.Cry_Legende.sHShopJoueur.migration.Verrous(this);
        getServer().getPluginManager().registerEvents(this.verrous, this);
        this.reprise = new org.Cry_Legende.sHShopJoueur.migration.Reprise(this, depotMigration);
        // avant que le monde ne tourne : les coffres des reprises pas encore sûres ne bougent plus
        this.reprise.verrouiller();
        this.reprise.lancer();
        if (getServer().getPluginManager().isPluginEnabled("ChestShop")) {
            try {
                this.conversion = new org.Cry_Legende.sHShopJoueur.migration.Conversion(this, depotMigration);
                getServer().getPluginManager().registerEvents(new org.Cry_Legende.sHShopJoueur.migration.CreationChestShopBloquee(this), this);
                getServer().getPluginManager().registerEvents(new org.Cry_Legende.sHShopJoueur.migration.EchangeChestShopVerrouille(this.verrous), this);
                if (this.reglagesMigration.auto()) {
                    // après la reprise des shops du dernier arrêt
                    getServer().getScheduler().runTaskLater(this, () -> this.reprise.ensuite(
                            () -> this.conversion.demarrer(getServer().getConsoleSender())), 100L);
                }
            } catch (LinkageError e) {
                getLogger().warning("ChestShop sans les classes attendues : pas de reprise de ses shops (" + e.getMessage() + ")");
                this.conversion = null;
            }
        }
    }

    /** Chaque étape de l'arrêt se fait même si la précédente a échoué (la base se ferme toujours en dernier). */
    @Override
    public void onDisable() {
        // aucun menu ni stock ne reste ouvert sans le plugin pour annuler les clics
        arreter("fenêtres ouvertes", () -> {
            for (org.bukkit.entity.Player joueur : getServer().getOnlinePlayers()) {
                org.bukkit.inventory.InventoryHolder titulaire = joueur.getOpenInventory().getTopInventory().getHolder(false);
                if (titulaire instanceof org.Cry_Legende.sHShopJoueur.menus.Menu) {
                    joueur.closeInventory();
                }
            }
        });
        arreter("reprise ChestShop", () -> {
            if (this.conversion != null) {
                this.conversion.arreter();
            }
        });
        arreter("étiquettes", () -> {
            if (this.etiquettes != null) {
                this.etiquettes.arreter();
            }
        });
        arreter("fenêtres", () -> {
            if (this.aveuglement != null) {
                this.aveuglement.shutdown();
            }
        });
        arreter("enregistrement des shops", () -> {
            if (this.ecrivain != null) {
                this.ecrivain.vider();
            }
        });
        arreter("journal", () -> {
            if (this.journal != null) {
                this.journal.close();
            }
        });
        arreter("tâches en arrière-plan", () -> {
            this.arrierePlan.shutdown();
            try {
                this.arrierePlan.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        arreter("objets en route vers leur joueur", () -> {
            if (this.restitution != null) {
                this.restitution.arreter();
            }
        });
        arreter("base de données", () -> {
            if (this.base != null) {
                this.base.close();
            }
        });
        instance = null;
    }

    private void arreter(String etape, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Arrêt : " + etape + " : " + e.getMessage(), e);
        }
    }

    /** Fichier du dossier du plugin (assets/ : fichiers du jeu tenus à jour par FichiersDuJeu). */
    private InputStreamReader lecteurAsset(String nom) throws java.io.IOException {
        return new InputStreamReader(Files.newInputStream(new File(getDataFolder(), nom).toPath()), StandardCharsets.UTF_8);
    }

    /** Lance une action sur le fil du serveur : tout de suite si on y est déjà, au tick suivant sinon. */
    public void surLeFilDuServeur(Runnable action) {
        if (FilPrincipal.ici()) {
            action.run();
        } else {
            getServer().getScheduler().runTask(this, action);
        }
    }

    /**
     * Recalcule l'identité de chaque shop depuis son objet enregistré : de nouvelles règles d'objets.yml, ou une mise à
     * jour du jeu qui change la forme des objets, ne doivent pas faire perdre aux shops leur propre stock.
     */
    private void recalculerIdentites() {
        int changes = this.registre.recalculerIdentites(shop -> {
            try {
                return this.lecteur.identite(org.bukkit.inventory.ItemStack.deserializeBytes(shop.objet())).cle();
            } catch (RuntimeException e) {
                getLogger().warning("Objet du shop " + shop.id() + " illisible, identité enregistrée gardée : " + e.getMessage());
                return null;
            }
        });
        if (changes > 0) {
            getLogger().info(changes + " shops ont une nouvelle identité d'objet (règles d'objets.yml ou mise à jour du jeu).");
        }
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        if (this.noms != null) {
            this.noms.vu(evenement.getPlayer().getUniqueId(), evenement.getPlayer().getName());
        }
    }

    /** Nombre de fichiers relus par /shsj reload : config.yml et ceux copiés dans le dossier du plugin. */
    public static int fichiersRelus() {
        return FICHIERS.size() + 1 + org.Cry_Legende.sHShopJoueur.objets.FichiersDuJeu.FICHIERS.size();
    }

    /**
     * Relit config.yml et les fichiers de {@link #FICHIERS}. Un fichier illisible lève une exception qui nomme le fichier ; la
     * configuration en place reste alors active.
     */
    public void recharger() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        try (InputStream copie = getResource("config.yml")) {
            config.load(new File(getDataFolder(), "config.yml"));
            if (copie != null) {
                SHShopJoueurConfig.avecDefauts(config,
                        YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
        } catch (Exception e) {
            throw new Exception("config.yml : " + e.getMessage(), e);
        }
        Settings nouveauxReglages;
        try {
            nouveauxReglages = Settings.lire(config);
        } catch (IllegalArgumentException e) {
            throw new Exception("config.yml : " + e.getMessage(), e);
        }
        Messages nouveauxMessages;
        try (InputStream copie = getResource("messages.yml")) {
            nouveauxMessages = Messages.charger(new File(getDataFolder(), "messages.yml"), copie);
        } catch (Exception e) {
            throw new Exception("messages.yml : " + e.getMessage(), e);
        }
        ConfigBoutique nouveauMenuBoutique;
        try (InputStream copie = getResource("menus/boutique.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/boutique.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouveauMenuBoutique = ConfigBoutique.lire(fichier);
        } catch (Exception e) {
            throw new Exception("menus/boutique.yml : " + e.getMessage(), e);
        }
        ConfigMenu nouveauMonShop;
        try (InputStream copie = getResource("menus/mon-shop.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/mon-shop.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouveauMonShop = ConfigMenu.lire(fichier, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET);
        } catch (Exception e) {
            throw new Exception("menus/mon-shop.yml : " + e.getMessage(), e);
        }
        ConfigMenu nouveauMesShops;
        ConfigMenu nouveauxMessagesMenu;
        try (InputStream copie = getResource("menus/mes-shops.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/mes-shops.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouveauMesShops = ConfigMenu.lire(fichier, org.Cry_Legende.sHShopJoueur.menus.MenuMesShops.BOUTONS);
            org.bukkit.configuration.ConfigurationSection messagesMenu = fichier.getConfigurationSection("messages");
            if (messagesMenu == null) {
                throw new IllegalArgumentException("messages : section absente");
            }
            nouveauxMessagesMenu = ConfigMenu.lire(messagesMenu, org.Cry_Legende.sHShopJoueur.menus.MenuMessages.BOUTONS);
        } catch (Exception e) {
            throw new Exception("menus/mes-shops.yml : " + e.getMessage(), e);
        }
        ConfigMenu nouvelHistorique;
        try (InputStream copie = getResource("menus/historique.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/historique.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouvelHistorique = ConfigMenu.lire(fichier, org.Cry_Legende.sHShopJoueur.menus.MenuHistorique.BOUTONS);
        } catch (Exception e) {
            throw new Exception("menus/historique.yml : " + e.getMessage(), e);
        }
        org.Cry_Legende.sHShopJoueur.menus.ConfigReserve nouvelleReserve;
        try (InputStream copie = getResource("menus/reserve.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/reserve.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouvelleReserve = org.Cry_Legende.sHShopJoueur.menus.ConfigReserve.lire(fichier);
        } catch (Exception e) {
            throw new Exception("menus/reserve.yml : " + e.getMessage(), e);
        }
        FichiersJeu nouveauJeu = lireFichiersDuJeu();
        ConfigMenu nouvelAnnuaire;
        org.Cry_Legende.sHShopJoueur.annuaire.Categories nouvellesCategories;
        try (InputStream copie = getResource("menus/annuaire.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "menus/annuaire.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouvelAnnuaire = ConfigMenu.lire(fichier, org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire.BOUTONS);
        } catch (Exception e) {
            throw new Exception("menus/annuaire.yml : " + e.getMessage(), e);
        }
        try {
            YamlConfiguration categoriesFichier = new YamlConfiguration();
            categoriesFichier.load(new File(getDataFolder(), "categories.yml"));
            nouvellesCategories = org.Cry_Legende.sHShopJoueur.annuaire.Categories.lire(categoriesFichier, nom -> {
                org.bukkit.Material materiau = org.bukkit.Material.matchMaterial(nom);
                return materiau != null && materiau.isBlock();
            });
        } catch (Exception e) {
            throw new Exception("categories.yml : " + e.getMessage(), e);
        }
        org.Cry_Legende.sHShopJoueur.objets.RechercheFloue nouvelleRecherche;
        try (InputStream copie = getResource("recherche.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "recherche.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouvelleRecherche = org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.lire(fichier);
        } catch (Exception e) {
            throw new Exception("recherche.yml : " + e.getMessage(), e);
        }
        org.Cry_Legende.sHShopJoueur.demandes.ConfigQuiVend nouveauQuiVend;
        try (InputStream copie = getResource("qui-vend.yml")) {
            YamlConfiguration fichier = new YamlConfiguration();
            fichier.load(new File(getDataFolder(), "qui-vend.yml"));
            if (copie != null) {
                fichier.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
            nouveauQuiVend = org.Cry_Legende.sHShopJoueur.demandes.ConfigQuiVend.lire(fichier);
        } catch (Exception e) {
            throw new Exception("qui-vend.yml : " + e.getMessage(), e);
        }
        org.Cry_Legende.sHShopJoueur.migration.ReglagesMigration nouvelleMigration;
        try {
            nouvelleMigration = org.Cry_Legende.sHShopJoueur.migration.ReglagesMigration.lire(config.getConfigurationSection("migration"));
        } catch (IllegalArgumentException e) {
            throw new Exception("config.yml : " + e.getMessage(), e);
        }
        MoteurIdentite moteur;
        try (InputStreamReader lecteurFichier = new InputStreamReader(
                Files.newInputStream(new File(getDataFolder(), "objets.yml").toPath()), StandardCharsets.UTF_8)) {
            moteur = MoteurIdentite.charger(lecteurFichier);
        } catch (Exception e) {
            throw new Exception("objets.yml : " + e.getMessage(), e);
        }
        this.settings = nouveauxReglages;
        if (this.stocks != null && this.registre != null) {
            // les stocks déjà relus prennent la capacité de leur niveau telle qu'elle vient d'être lue
            this.stocks.recalibrer(this.registre.tous());
        }
        this.messages = nouveauxMessages;
        this.configBoutique = nouveauMenuBoutique;
        this.nomsFrancais = nouveauJeu.francais();
        this.nomsAnglais = nouveauJeu.anglais();
        this.rechercheFloue = nouvelleRecherche;
        this.configQuiVend = nouveauQuiVend;
        this.largeurs = nouveauJeu.largeurs();
        this.icones = nouveauJeu.icones();
        this.textesEtiquettes = new org.Cry_Legende.sHShopJoueur.etiquette.Composition.Textes(
                nouveauxMessages.brut("etiquettes.vend", Map.of()), nouveauxMessages.brut("etiquettes.rachete", Map.of()),
                nouveauxMessages.brut("etiquettes.rupture", Map.of()), nouveauxMessages.brut("etiquettes.plein", Map.of()),
                nouveauxMessages.brut("etiquettes.sans-argent", Map.of()), nouveauxMessages.brut("etiquettes.pause", Map.of()),
                nouveauxMessages.brut("etiquettes.limite", Map.of()), visee(nouveauxMessages, "etiquettes.visee-client"),
                visee(nouveauxMessages, "etiquettes.visee-gerant"), nouveauxMessages.brut("etiquettes.visee-gerant.titre-membre", Map.of()),
                nouveauxMessages.brut("etiquettes.unitaire", Map.of()), nouveauxMessages.liste("etiquettes.attente"));
        if (this.etiquettes != null) {
            this.etiquettes.toutRedessiner();
        }
        this.configMonShop = nouveauMonShop;
        this.reglagesMigration = nouvelleMigration;
        this.configMesShops = nouveauMesShops;
        this.configHistorique = nouvelHistorique;
        this.configMessages = nouveauxMessagesMenu;
        this.configReserve = nouvelleReserve;
        this.configAnnuaire = nouvelAnnuaire;
        this.categories = nouvellesCategories;
        if (this.stand != null) {
            // textes ou pancartes du stand changés par /shsj reload
            getServer().getScheduler().runTask(this, () -> this.stand.ecrirePancartes());
        }
        org.Cry_Legende.sHShopJoueur.objets.IndexObjets.oublier();
        if (this.annuaire != null) {
            this.annuaire.oublierNoms();
        }
        if (this.lecteur == null) {
            this.lecteur = new LecteurObjet(moteur);
            this.lecteur.pourReserve(this::coffreVierge);
        } else {
            this.lecteur.changerMoteur(moteur);
            recalculerIdentites();
            if (this.stocks != null) {
                this.stocks.reidentifier();
            }
            if (this.alertesObjets != null) {
                this.alertesObjets.reidentifier();
            }
        }
        if (this.rachatsInterdits != null) {
            this.rachatsInterdits.couper();
        }
    }

    public org.Cry_Legende.sHShopJoueur.integration.PrixDuShop prixDuShop() {
        return this.prixDuShop;
    }
}
