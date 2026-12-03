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
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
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

    private final SHShopJoueur plugin;
    private final DepotStats depot;
    private volatile DepotStats.Activite activite = new DepotStats.Activite(Map.of(), 0);
    private final Map<String, Component> noms = new ConcurrentHashMap<>();
    private final Map<String, org.Cry_Legende.sHShopJoueur.objets.RechercheFloue.Document> documents = new ConcurrentHashMap<>();
    private org.bukkit.scheduler.BukkitTask preparation;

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

    /** Toutes les lignes du marché, de la plus échangée à la moins échangée (voir Marche). */
    public List<Marche.Ligne> lignes() {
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

    public Marche.Stat stat(String identite) {
        return this.activite.parIdentite().getOrDefault(identite, Marche.Stat.AUCUNE);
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

    /**
     * Le meilleur shop de cette identité où ce joueur peut aller maintenant : le moins cher pour acheter, le meilleur rachat
     * pour vendre ; un shop sur une île qui lui est fermée passe au suivant.
     */
    public java.util.Optional<Shop> meilleurPour(org.bukkit.entity.Player joueur, String identite, boolean rachat) {
        List<OrdreShops.Offre> offres = new ArrayList<>();
        java.util.Map<Long, Shop> parId = new java.util.HashMap<>();
        for (Shop shop : this.plugin.registre().parIdentite(identite)) {
            if (shop.retire() || shop.enFermeture() || shop.type() != Shop.Type.JOUEUR) {
                continue;
            }
            Composition.Contenu c = this.plugin.etiquettes().contenu(shop.id());
            long vente;
            long prixRachat;
            int lot;
            synchronized (shop) {
                lot = shop.lot();
                vente = shop.prixVente();
                prixRachat = shop.prixRachat();
            }
            boolean venteOuverte = vente >= 0 && (c == null || c.vente().etat() == EtatShop.OUVERT);
            boolean rachatOuvert = prixRachat >= 0 && (c == null || c.rachat().etat() == EtatShop.OUVERT);
            if (rachat ? !rachatOuvert : !venteOuverte) {
                continue;
            }
            parId.put(shop.id(), shop);
            offres.add(new OrdreShops.Offre(shop.id(), venteOuverte ? org.Cry_Legende.sHShopJoueur.prix.Lots.prixAchat(vente, lot, 1) : -1,
                    rachatOuvert ? org.Cry_Legende.sHShopJoueur.prix.Lots.prixRachat(prixRachat, lot, 1) : -1));
        }
        for (Long id : OrdreShops.trier(offres, rachat)) {
            Shop shop = parId.get(id);
            org.bukkit.World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
            if (monde != null && this.plugin.acces().peutVisiter(joueur,
                    new org.bukkit.Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z()))) {
                return java.util.Optional.of(shop);
            }
        }
        return java.util.Optional.empty();
    }
}
