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
 * les achats de la semaine relus toutes les 5 minutes en arrière-plan, et pour chaque objet son nom utile et un modèle.
 */
public final class Annuaire {

    private static final long RELECTURE_TICKS = 6000;

    private final SHShopJoueur plugin;
    private final DepotStats depot;
    private volatile Map<String, Marche.Stat> stats = Map.of();
    private final Map<String, Component> noms = new ConcurrentHashMap<>();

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
                this.stats = Map.copyOf(this.depot.achatsDeLaSemaine());
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Achats de la semaine illisibles : " + e.getMessage());
            }
        });
    }

    /** Noms oubliés (rechargement des noms ou d'objets.yml). */
    public void oublierNoms() {
        this.noms.clear();
    }

    /** Toutes les lignes du marché, de la plus achetée à la moins achetée. */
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
            boolean venteOuverte = vente >= 0 && (c == null || c.vente().etat() == EtatShop.OUVERT);
            boolean rachatOuvert = rachat >= 0 && (c == null || c.rachat().etat() == EtatShop.OUVERT);
            offres.add(new Marche.Offre(shop.id(), shop.identite(), lot, vente, rachat, venteOuverte, rachatOuvert));
        }
        return Marche.classer(offres, this.stats);
    }

    public Marche.Stat stat(String identite) {
        return this.stats.getOrDefault(identite, new Marche.Stat(0, 0));
    }

    /** Modèle d'un objet de la ligne (l'objet d'un de ses shops). */
    public ItemStack modele(Marche.Ligne ligne) {
        for (Long id : ligne.shops()) {
            Shop shop = this.plugin.registre().parId(id).orElse(null);
            if (shop != null) {
                return ServiceEchanges.modele(shop);
            }
        }
        return null;
    }

    /** Nom utile d'un objet, en couleurs, jamais en italique. */
    public Component nom(String identite, ItemStack modele) {
        return this.noms.computeIfAbsent(identite, k -> {
            FaitsObjet faits = this.plugin.lecteur().faits(modele);
            Identite id = this.plugin.lecteur().identite(modele);
            List<Segment> segments = NomUtile.de(faits, this.plugin.nomsFrancais(), id.famille() != null);
            TextComponent.Builder nom = Component.text();
            for (Segment s : segments) {
                Component morceau = Component.text(s.texte(), Composition.couleurPublique(s.couleur()));
                nom.append(s.gras() ? morceau.decorate(TextDecoration.BOLD) : morceau);
            }
            return nom.build().decoration(TextDecoration.ITALIC, false);
        });
    }

    /** Nom utile en texte simple (recherche par nom). */
    public String nomSimple(String identite, ItemStack modele) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(nom(identite, modele));
    }
}
