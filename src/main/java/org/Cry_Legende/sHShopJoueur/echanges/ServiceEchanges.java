package org.Cry_Legende.sHShopJoueur.echanges;

import org.Cry_Legende.socle.Dons;
import org.Cry_Legende.sHShopJoueur.FilPrincipal;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.Journal;
import org.Cry_Legende.sHShopJoueur.donnees.Noms;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.stock.Pile;
import org.Cry_Legende.sHShopJoueur.stock.Piles;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.Cry_Legende.sHShopJoueur.stock.Stocks;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;
import java.util.logging.Logger;

import static org.Cry_Legende.sHShopJoueur.echanges.CalculEchange.Raison;

/**
 * Achats et ventes. Chaque échange se fait sur le fil du serveur, sous le verrou du shop (décision et exécution avec
 * les mêmes lot et prix), dans cet ordre : l'argent de celui qui paie d'abord, puis les objets, puis l'argent de celui
 * qui est payé (à la vente, le client est payé avant de donner ses objets : son porte-monnaie peut refuser). La place se
 * compte pour les objets réellement échangés (plusieurs variantes d'une même famille), ce qui
 * ne trouve quand même pas de place revient d'où il venait et le prix suit la quantité réellement passée. L'argent du
 * shop est celui de la banque de son île (voir {@link Caisse}) : un achat y est versé, un rachat y est pris. Les membres
 * et coops de l'île n'échangent pas avec ses shops.
 */
public final class ServiceEchanges {

    /**
     * Prévenu après chaque échange réussi (notifications, étiquette). « banque » : l'argent est allé dans la banque de
     * l'île (achat) ou en est sorti (rachat).
     */
    public interface Ecouteur {
        void apres(Shop shop, Journal.Echange echange, boolean banque);
    }

    /**
     * L'argent d'un shop : la banque de son île, ou le porte-monnaie de celui qui l'a posé pour un shop hors d'une île.
     * En centimes, sur le fil du serveur.
     */
    public interface Caisse {
        /** Ce que le shop peut dépenser en rachats. */
        long solde(Shop shop);

        /** Verse l'argent d'une vente du shop et dit où il est allé. */
        Encaisse encaisser(Shop shop, long centimes);

        /** Prend de quoi payer un rachat ; faux si l'argent manque (rien n'est pris). */
        boolean payer(Shop shop, long centimes);

        /** L'argent de ce shop est celui de la banque de son île (et non un porte-monnaie). */
        boolean banque(Shop shop);
    }

    /** Membre ou coop de l'île d'un shop : il n'échange pas avec lui. */
    public interface DeLIle {
        boolean test(UUID joueur, Shop shop);
    }

    /** Où est allé l'argent qu'un shop encaisse. */
    public enum Encaisse {
        BANQUE,
        PORTE_MONNAIE,
        /** Ni l'un ni l'autre : écrit au journal du serveur, à rembourser à la main. */
        AUCUN
    }

    /**
     * L'argent qu'un shop encaisse : banque de son île, sinon porte-monnaie de qui l'a posé. Une banque qui lève une erreur
     * compte comme un refus : l'argent va alors au porte-monnaie, il n'est jamais perdu.
     */
    public static Encaisse encaisser(LongPredicate banque, LongPredicate porteMonnaie, long centimes, Logger logger) {
        try {
            if (banque.test(centimes)) {
                return Encaisse.BANQUE;
            }
        } catch (RuntimeException | LinkageError e) {
            logger.warning("Banque de l'île indisponible (" + e + ") : " + centimes + " centimes versés au porte-monnaie.");
        }
        return porteMonnaie.test(centimes) ? Encaisse.PORTE_MONNAIE : Encaisse.AUCUN;
    }

    /**
     * Le lot et le prix que le client a vus dans le menu : si le propriétaire les a changés depuis, l'échange est
     * refusé (PRIX_CHANGE) au lieu de passer à un prix que le client n'a pas lu. null quand rien n'a été affiché
     * (achat accroupi, au prix de l'étiquette).
     */
    public record Vu(int lot, long prixLot, int objetsMax) {
    }

    public record Resultat(Raison raison, int objets, long prix) {

        public boolean ok() {
            return this.raison == Raison.OK;
        }

        static Resultat refus(Raison raison) {
            return new Resultat(raison, 0, 0);
        }
    }

    private final Economie economie;
    private final Caisse caisse;
    private final DeLIle deLIle;
    private final Stocks stocks;
    private final LecteurObjet lecteur;
    private final Journal journal;
    private final Noms noms;
    private final String serveur;
    private final java.util.function.Function<Shop, String> nomObjet;
    private final java.util.function.Function<Shop, String> nomShop;
    private final Logger logger;
    private final List<Ecouteur> ecouteurs = new CopyOnWriteArrayList<>();
    private volatile boolean pause;

    public ServiceEchanges(Economie economie, Caisse caisse, DeLIle deLIle, Stocks stocks, LecteurObjet lecteur, Journal journal,
                           Noms noms, String serveur, java.util.function.Function<Shop, String> nomObjet,
                           java.util.function.Function<Shop, String> nomShop, Logger logger) {
        this.economie = economie;
        this.caisse = caisse;
        this.deLIle = deLIle;
        this.stocks = stocks;
        this.lecteur = lecteur;
        this.journal = journal;
        this.noms = noms;
        this.serveur = serveur;
        this.nomObjet = nomObjet;
        this.nomShop = nomShop;
        this.logger = logger;
    }

    public void ecouter(Ecouteur ecouteur) {
        this.ecouteurs.add(ecouteur);
    }

    /** Coupe ou rouvre tous les échanges du serveur (commande du staff). */
    public void pause(boolean enPause) {
        this.pause = enPause;
    }

    public boolean enPause() {
        return this.pause;
    }

    /** Ce qui limite les échanges d'un client avec un shop à cet instant (boutons du menu). « soldeShop » : la caisse du shop. */
    public record Entrees(int stock, int placeClient, long soldeClient, int objetsClient, int placeShop,
                          long soldeShop) {
    }

    /** Ce que la caisse du shop (banque de son île) peut dépenser en rachats, en centimes. Sur le fil du serveur. */
    public long soldeShop(Shop shop) {
        return this.caisse.solde(shop);
    }

    /** Raison qui empêche tout échange de ce client avec ce shop, ou null s'il peut essayer. */
    public Raison refusGeneral(Player client, Shop shop) {
        if (this.pause) {
            return Raison.EN_PAUSE;
        }
        if (!this.economie.disponible()) {
            return Raison.ECONOMIE_ABSENTE;
        }
        synchronized (shop) {
            if (shop.retire() || shop.enFermeture()) {
                return Raison.SHOP_FERME;
            }
            if (this.stocks.stock(shop).illisible()) {
                return Raison.SHOP_BLOQUE;
            }
        }
        if (this.deLIle.test(client.getUniqueId(), shop)) {
            return Raison.PROPRE_SHOP;
        }
        return null;
    }

    /** Les mêmes limites que celles d'un vrai échange, sans rien toucher. */
    public Entrees entrees(Player client, Shop shop) {
        FilPrincipal.verifier("Un aperçu d'échange");
        synchronized (shop) {
            Stock stock = this.stocks.stock(shop);
            List<Pile> objetsDuStock = stock.ordreDeRetrait(shop.identite());
            List<Pile> objetsDuClient = piles(client.getInventory(), shop.identite());
            long soldeShop = shop.rachete() ? this.caisse.solde(shop) : 0;
            return new Entrees(total(objetsDuStock), Piles.combienRentrent(cases(client.getInventory()), objetsDuStock),
                    // la réserve compte à l'unité : tout ce qui tient dans sa place rentre, quelle que soit la variante
                    this.economie.solde(client), total(objetsDuClient), Math.min(total(objetsDuClient), stock.place()),
                    soldeShop);
        }
    }

    /** Le client achète « objets » objets au shop (tout s'échange à l'unité). */
    public Resultat acheter(Player client, Shop shop, int objets, Vu vu) {
        FilPrincipal.verifier("Un achat");
        if (this.pause) {
            return Resultat.refus(Raison.EN_PAUSE);
        }
        if (!this.economie.disponible()) {
            return Resultat.refus(Raison.ECONOMIE_ABSENTE);
        }
        synchronized (shop) {
            if (shop.retire() || shop.enFermeture()) {
                return Resultat.refus(Raison.SHOP_FERME);
            }
            if (vu != null && (vu.lot() != shop.lot() || vu.prixLot() != shop.prixVente())) {
                return Resultat.refus(Raison.PRIX_CHANGE);
            }
            if (this.deLIle.test(client.getUniqueId(), shop)) {
                return Resultat.refus(Raison.PROPRE_SHOP);
            }
            Stock stock = this.stocks.stock(shop);
            if (stock.illisible()) {
                return Resultat.refus(Raison.SHOP_BLOQUE);
            }
            ItemStack modele = modele(shop);
            List<Pile> objetsDuStock = stock.ordreDeRetrait(shop.identite());
            int stockObjets = total(objetsDuStock);
            int placeClient = Piles.combienRentrent(cases(client.getInventory()), objetsDuStock);
            if (vu != null) {
                // jamais plus que ce que le bouton montrait
                placeClient = Math.min(placeClient, vu.objetsMax());
            }
            CalculEchange.Decision d = CalculEchange.achatObjets(shop, objets, stockObjets, placeClient, this.economie.solde(client));
            if (!d.ok()) {
                return Resultat.refus(d.raison());
            }
            if (!this.economie.retirer(client, d.prix())) {
                return Resultat.refus(Raison.ARGENT_CLIENT);
            }
            List<ItemStack> pris = stock.retirer(shop.identite(), d.objets());
            int donnes = 0;
            for (ItemStack objet : pris) {
                Map<Integer, ItemStack> reste = client.getInventory().addItem(objet.clone());
                int nonDonnes = reste.values().stream().mapToInt(ItemStack::getAmount).sum();
                donnes += objet.getAmount() - nonDonnes;
                // ce qui ne rentre pas chez le client revient tel quel, même dans une réserve relue au-delà de sa capacité
                stock.remettre(List.copyOf(reste.values()));
            }
            long prix = donnes == d.objets() ? d.prix() : Lots.prixAchat(shop.prixVente(), shop.lot(), donnes);
            if (prix < d.prix()) {
                this.economie.deposer(client, d.prix() - prix);
            }
            Encaisse encaisse = this.caisse.encaisser(shop, prix);
            if (encaisse == Encaisse.AUCUN) {
                this.logger.severe("Argent non versé au shop " + shop.id() + " (" + prix
                        + " centimes) après un achat de " + client.getName() + " : à rembourser à la main.");
            }
            this.stocks.marquer(shop);
            terminer(shop, client, true, donnes, prix, modele, encaisse == Encaisse.BANQUE);
            return new Resultat(Raison.OK, donnes, prix);
        }
    }

    /** Le client vend « objets » objets au shop (tout s'échange à l'unité). */
    public Resultat vendre(Player client, Shop shop, int objets, Vu vu) {
        FilPrincipal.verifier("Une vente");
        if (this.pause) {
            return Resultat.refus(Raison.EN_PAUSE);
        }
        if (!this.economie.disponible()) {
            return Resultat.refus(Raison.ECONOMIE_ABSENTE);
        }
        synchronized (shop) {
            if (shop.retire() || shop.enFermeture()) {
                return Resultat.refus(Raison.SHOP_FERME);
            }
            if (vu != null && (vu.lot() != shop.lot() || vu.prixLot() != shop.prixRachat())) {
                return Resultat.refus(Raison.PRIX_CHANGE);
            }
            if (this.deLIle.test(client.getUniqueId(), shop)) {
                return Resultat.refus(Raison.PROPRE_SHOP);
            }
            Stock stock = this.stocks.stock(shop);
            if (stock.illisible()) {
                return Resultat.refus(Raison.SHOP_BLOQUE);
            }
            ItemStack modele = modele(shop);
            List<Pile> objetsDuClient = piles(client.getInventory(), shop.identite());
            int objetsClient = total(objetsDuClient);
            if (vu != null) {
                // jamais plus que ce que le bouton montrait
                objetsClient = Math.min(objetsClient, vu.objetsMax());
            }
            int placeShop = Math.min(total(objetsDuClient), stock.place());
            CalculEchange.Decision d = CalculEchange.venteObjets(shop, objets, objetsClient, placeShop, this.caisse.solde(shop));
            if (!d.ok()) {
                return Resultat.refus(d.raison());
            }
            // l'argent d'abord : la caisse du shop paie, le client reçoit. Un porte-monnaie qui refuse (plafond d'argent) annule la
            // vente avant qu'un seul objet n'ait bougé
            if (!this.caisse.payer(shop, d.prix())) {
                return Resultat.refus(Raison.ARGENT_PROPRIETAIRE);
            }
            if (!this.economie.deposer(client, d.prix())) {
                rendreALaCaisse(shop, d.prix());
                return Resultat.refus(Raison.VERSEMENT_REFUSE);
            }
            List<ItemStack> pris = retirer(client.getInventory(), shop.identite(), d.objets());
            int ranges = 0;
            for (ItemStack objet : pris) {
                int reste = stock.ajouter(objet);
                ranges += objet.getAmount() - reste;
                if (reste > 0) {
                    Dons.donner(client, objet.asQuantity(reste));
                }
            }
            long prix = ranges == d.objets() ? d.prix() : Lots.prixRachat(shop.prixRachat(), shop.lot(), ranges);
            if (prix < d.prix()) {
                // des objets n'ont pas trouvé de place : leur prix repart du client vers la caisse
                if (this.economie.retirer(client, d.prix() - prix)) {
                    rendreALaCaisse(shop, d.prix() - prix);
                } else {
                    prix = d.prix();
                }
            }
            // ce qui a été racheté compte dans la limite fixée par le propriétaire
            shop.consommerRachat(ranges);
            this.stocks.marquer(shop);
            terminer(shop, client, false, ranges, prix, modele, this.caisse.banque(shop));
            return new Resultat(Raison.OK, ranges, prix);
        }
    }

    /** L'argent d'un rachat qui n'a pas eu lieu, ou pas en entier, revient à la caisse du shop. */
    private void rendreALaCaisse(Shop shop, long centimes) {
        if (this.caisse.encaisser(shop, centimes) == Encaisse.AUCUN) {
            this.logger.severe("Argent d'un rachat non rendu au shop " + shop.id() + " (" + centimes + " centimes) : à rembourser à la main.");
        }
    }

    private void terminer(Shop shop, Player client, boolean achat, int objets, long prix, ItemStack modele, boolean banque) {
        if (objets <= 0) {
            return;
        }
        Journal.Echange echange = new Journal.Echange(System.currentTimeMillis(), this.serveur, shop.id(),
                client.getUniqueId(), client.getName(), shop.proprietaire(), this.nomShop.apply(shop), achat,
                objets, prix, shop.identite(), this.nomObjet.apply(shop),
                shop.bloc(), Bukkit.getPlayer(shop.proprietaire()) != null, shop.ile());
        this.journal.echange(echange);
        for (Ecouteur ecouteur : this.ecouteurs) {
            ecouteur.apres(shop, echange, banque);
        }
    }

    /** L'objet du shop tel qu'il a été choisi (sa quantité vaut 1). */
    public static ItemStack modele(Shop shop) {
        return ItemStack.deserializeBytes(shop.objet());
    }

    /** Les cases de l'inventaire (sans l'armure ni la seconde main), pour compter la place comme le jeu range. */
    /** Combien de ces objets, pris dans l'ordre, trouvent place dans l'inventaire de ce joueur (retrait de la réserve). */
    public int placeChez(org.bukkit.entity.Player joueur, List<Pile> objets) {
        return Piles.combienRentrent(cases(joueur.getInventory()), objets);
    }

    private Pile[] cases(PlayerInventory inventaire) {
        ItemStack[] contenu = inventaire.getStorageContents();
        Pile[] cases = new Pile[contenu.length];
        for (int i = 0; i < contenu.length; i++) {
            ItemStack objet = contenu[i];
            if (objet != null && !objet.isEmpty()) {
                cases[i] = new Pile(this.lecteur.exacte(objet), "", objet.getAmount(), objet.getMaxStackSize());
            }
        }
        return cases;
    }

    /** Les objets de cette identité dans l'inventaire, dans l'ordre où « retirer » les prend. */
    private List<Pile> piles(PlayerInventory inventaire, String identite) {
        List<Pile> piles = new ArrayList<>();
        for (ItemStack objet : inventaire.getStorageContents()) {
            if (objet != null && !objet.isEmpty() && this.lecteur.identite(objet).cle().equals(identite)) {
                piles.add(new Pile(this.lecteur.exacte(objet), identite, objet.getAmount(), objet.getMaxStackSize()));
            }
        }
        return piles;
    }

    private static int total(List<Pile> piles) {
        int total = 0;
        for (Pile pile : piles) {
            total += pile.quantite();
        }
        return total;
    }

    /**
     * Retire de l'inventaire « quantite » objets de cette identité et les rend. Seules les cases prises sont réécrites :
     * le reste de l'inventaire n'est jamais remis à une copie d'avant (un objet ramassé pendant ce temps reste là).
     */
    private List<ItemStack> retirer(PlayerInventory inventaire, String identite, int quantite) {
        List<ItemStack> pris = new ArrayList<>();
        ItemStack[] contenu = inventaire.getStorageContents();
        int reste = quantite;
        for (int i = 0; i < contenu.length && reste > 0; i++) {
            ItemStack objet = contenu[i];
            if (objet == null || objet.isEmpty() || !this.lecteur.identite(objet).cle().equals(identite)) {
                continue;
            }
            int n = Math.min(reste, objet.getAmount());
            pris.add(objet.asQuantity(n));
            reste -= n;
            inventaire.setItem(i, objet.getAmount() == n ? null : objet.asQuantity(objet.getAmount() - n));
        }
        return pris;
    }
}
