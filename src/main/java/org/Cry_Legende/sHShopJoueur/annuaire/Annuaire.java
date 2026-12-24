package org.Cry_Legende.sHShopJoueur.annuaire;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.etiquette.Composition;
import org.Cry_Legende.sHShopJoueur.etiquette.NomUtile;
import org.Cry_Legende.sHShopJoueur.etiquette.Segment;
import org.Cry_Legende.sHShopJoueur.objets.FaitsObjet;
import org.Cry_Legende.sHShopJoueur.objets.Identite;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Le marché vu par l'annuaire : les offres de tous les shops (état de leur étiquette pour savoir s'ils peuvent échanger),
 * l'activité des 30 derniers jours relue toutes les 5 minutes en arrière-plan, et pour chaque objet son nom utile et
 * un modèle.
 */
public final class Annuaire {

    private static final long RELECTURE_TICKS = 6000;
    /** Objets lus par tick pour préparer la recherche (≈ 0,1 ms chacun). */
    private static final int OBJETS_PREPARES_PAR_TICK = 10;
    /** La liste du marché sert telle quelle pendant ce temps à tous ceux qui l'ouvrent ou la feuillettent. */
    private static final int LISTE_TICKS = 20;

    private final SHShopJoueur plugin;
    private final DepotStats depot;
    private volatile DepotStats.Activite activite = new DepotStats.Activite(Map.of(), 0);
    private final Map<String, Component> noms = new ConcurrentHashMap<>();
    private final Map<String, org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.Document> documents = new ConcurrentHashMap<>();
    private org.bukkit.scheduler.BukkitTask preparation;
    private List<Marche.Ligne> liste = List.of();
    private int listeLe = -1;

    public Annuaire(SHShopJoueur plugin, DepotStats depot) {
        this.plugin = plugin;
        this.depot = depot;
    }

    public void demarrer() {
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::relire, 40L, RELECTURE_TICKS);
    }

    private void relire() {
        this.plugin.arrierePlan().execute(() -> {
            try {
                DepotStats.Activite lue = this.depot.activite();
                this.activite = new DepotStats.Activite(Map.copyOf(lue.parIdentite()), lue.achatsSemaine());
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Activité du marché illisible : " + e.getMessage());
            }
        });
    }

    /** Noms oubliés (rechargement des noms ou d'objets.yml), puis relus peu à peu pour la recherche. */
    public void oublierNoms() {
        this.noms.clear();
        this.documents.clear();
        this.listeLe = -1;
        preparerRecherche();
    }

    /**
     * Lit en avance, quelques objets par tick, les noms de recherche de toutes les lignes du marché : la première recherche
     * après un démarrage ou un rechargement ne lit plus tous les objets d'un coup.
     */
    public void preparerRecherche() {
        if (this.preparation != null) {
            this.preparation.cancel();
        }
        java.util.Iterator<Marche.Ligne> reste = lignes().iterator();
        this.preparation = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, () -> {
            for (int i = 0; i < OBJETS_PREPARES_PAR_TICK && reste.hasNext(); i++) {
                documentRecherche(reste.next());
            }
            if (!reste.hasNext() && this.preparation != null) {
                this.preparation.cancel();
                this.preparation = null;
            }
        }, 1L, 1L);
    }

    /**
     * Tous les noms sous lesquels on cherche l'objet d'une ligne : son nom utile, puis ses noms français et anglais du jeu,
     * son identifiant, son nom donné, ses enchantements… (retenus jusqu'au prochain rechargement).
     */
    public org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.Document documentRecherche(Marche.Ligne ligne) {
        org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.Document deja = this.documents.get(ligne.identite());
        if (deja != null) {
            return deja;
        }
        ItemStack modele = modele(ligne);
        String nom = nomSimple(ligne.identite(), () -> modele);
        List<String> autres = modele == null ? List.of()
                : org.Cry_Legende.sHShopJoueur.objets.NomsRecherche.de(this.plugin.lecteur().faits(modele), this.plugin.nomsFrancais(),
                this.plugin.nomsAnglais());
        org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.Document document = this.plugin.rechercheFloue().document(nom, autres, List.of());
        this.documents.put(ligne.identite(), document);
        return document;
    }

    /**
     * Toutes les lignes du marché, de la plus échangée à la moins échangée (voir Marche), telles qu'elles étaient il y a une
     * seconde au plus : chaque page de chaque menu la demande, et la refaire lit tous les shops et leurs îles. Sur le fil du
     * serveur.
     */
    public List<Marche.Ligne> lignes() {
        int tick = this.plugin.getServer().getCurrentTick();
        if (this.listeLe < 0 || tick - this.listeLe >= LISTE_TICKS) {
            this.liste = java.util.Collections.unmodifiableList(marche());
            this.listeLe = tick;
        }
        return this.liste;
    }

    private List<Marche.Ligne> marche() {
        List<Marche.Offre> offres = new ArrayList<>();
        for (Shop shop : this.plugin.registre().tous()) {
            if (shop.retire() || shop.enFermeture() || shop.type() != Shop.Type.JOUEUR) {
                continue;
            }
            Composition.Contenu c = this.plugin.etiquettes().contenu(shop.id());
            int lot;
            long vente;
            long rachat;
            synchronized (shop) {
                lot = shop.lot();
                vente = shop.prixVente();
                rachat = shop.prixRachat();
            }
            // une île fermée aux visiteurs ne donne pas le meilleur prix (personne d'autre ne peut y aller)
            boolean ileOuverte = !this.plugin.acces().ileFermee(shop.bloc());
            boolean venteOuverte = ileOuverte && vente >= 0 && (c == null || c.vente().etat() == EtatShop.OUVERT);
            boolean rachatOuvert = ileOuverte && rachat >= 0 && (c == null || c.rachat().etat() == EtatShop.OUVERT);
            offres.add(new Marche.Offre(shop.id(), shop.identite(), lot, vente, rachat, venteOuverte, rachatOuvert));
        }
        return Marche.classer(offres, this.activite.parIdentite(), this::nomSimple);
    }

    /** Nom utile en texte simple d'une identité qui a au moins un shop (son modèle n'est lu qu'une fois). */
    public String nomSimple(String identite) {
        return nomSimple(identite, () -> {
            for (Shop shop : this.plugin.registre().parIdentite(identite)) {
                try {
                    return ServiceEchanges.modele(shop);
                } catch (RuntimeException e) {
                    // objet de ce shop illisible : un autre shop de la même identité donne le modèle
                }
            }
            return null;
        });
    }

    /** Modèle d'un objet de la ligne (l'objet d'un de ses shops). */
    public ItemStack modele(Marche.Ligne ligne) {
        for (Long id : ligne.shops()) {
            Shop shop = this.plugin.registre().parId(id).orElse(null);
            if (shop != null) {
                try {
                    return ServiceEchanges.modele(shop);
                } catch (RuntimeException e) {
                    // objet de ce shop illisible : un autre shop de la ligne donne le modèle
                }
            }
        }
        return null;
    }

    /**
     * Nom utile de l'objet des shops de cette identité (le modèle doit être l'objet d'un shop), retenu pour la suite : un
     * objet quelconque de la même famille (renommé, en main) ne doit pas le donner à tous.
     */
    public Component nom(String identite, ItemStack modeleDuShop) {
        return this.noms.computeIfAbsent(identite, k -> nomSansCache(modeleDuShop));
    }

    /** Nom utile de cet objet-ci, sans rien retenir (objet en main, objet choisi pour un nouveau shop). */
    public Component nomSansCache(ItemStack objet) {
        FaitsObjet faits = this.plugin.lecteur().faits(objet);
        Identite id = this.plugin.lecteur().identite(objet);
        List<Segment> segments = NomUtile.de(faits, this.plugin.nomsFrancais(), id.famille() != null);
        TextComponent.Builder nom = Component.text();
        for (Segment s : segments) {
            Component morceau = Component.text(s.texte(), Composition.couleurPublique(s.couleur()));
            nom.append(s.gras() ? morceau.decorate(TextDecoration.BOLD) : morceau);
        }
        return nom.build().decoration(TextDecoration.ITALIC, false);
    }

    /** Nom utile en texte simple (recherche par nom) ; le modèle n'est lu que si le nom n'est pas encore connu. */
    public String nomSimple(String identite, java.util.function.Supplier<ItemStack> modeleDuShop) {
        Component nom = this.noms.get(identite);
        if (nom == null) {
            ItemStack modele = modeleDuShop.get();
            if (modele == null) {
                return "";
            }
            nom = nom(identite, modele);
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(nom);
    }

    /** Achats aux shops sur 7 jours, tout le serveur (relu toutes les 5 minutes). */
    public int achatsSemaine() {
        return this.activite.achatsSemaine();
    }

    /** Un shop où acheter un objet maintenant : le prix d'un objet, en centimes, et ce qu'il en a. */
    public record Vendeur(Shop shop, long prix, int stock) {
    }

    /**
     * Les shops où ce joueur peut acheter cet objet maintenant, du moins cher au plus cher (à prix égal, le mieux garni) : ni
     * ceux de son île, ni un shop en pause, vide ou bloqué, ni celui d'une île où il ne peut pas aller. Sur le fil du serveur.
     */
    public List<Vendeur> vendeurs(Player joueur, String identite) {
        List<Vendeur> vendeurs = new ArrayList<>();
        for (Shop shop : this.plugin.registre().parIdentite(identite)) {
            long prixLot;
            int lot;
            synchronized (shop) {
                prixLot = shop.retire() || shop.enFermeture() || shop.enPause() ? -1 : shop.prixVente();
                lot = shop.lot();
            }
            if (prixLot < 0 || shop.type() != Shop.Type.JOUEUR) {
                continue;
            }
            int stock = this.plugin.stocks().stock(shop).compter(identite);
            World monde = stock > 0 ? this.plugin.getServer().getWorld(shop.bloc().monde()) : null;
            if (monde != null && !this.plugin.acces().deLIle(joueur.getUniqueId(), shop) && this.plugin.acces().peutVisiter(joueur,
                    new Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z()))) {
                vendeurs.add(new Vendeur(shop, Lots.prixAchat(prixLot, lot, 1), stock));
            }
        }
        vendeurs.sort(Comparator.comparingLong(Vendeur::prix).thenComparing(Comparator.comparingInt(Vendeur::stock).reversed())
                .thenComparingLong(v -> v.shop().id()));
        return vendeurs;
    }
}
