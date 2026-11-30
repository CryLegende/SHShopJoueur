package org.Cry_Legende.sHShopJoueur.stock;

import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.Ecrivain;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;

/**
 * Les stocks des shops. Au démarrage, le contenu brut de chaque stock est lu en une requête ; un stock n'est relu qu'à sa
 * première utilisation. Les stocks modifiés sont signalés à l'écriture.
 */
public final class Stocks {

    private final LecteurObjet lecteur;
    private final IntUnaryOperator capaciteDuNiveau;
    private final Map<Long, byte[]> bruts = new ConcurrentHashMap<>();
    private final Map<Long, Stock> charges = new ConcurrentHashMap<>();
    private volatile Ecrivain ecrivain;
    private volatile java.util.function.Consumer<Shop> surChangement = shop -> { };

    public Stocks(LecteurObjet lecteur, IntUnaryOperator capaciteDuNiveau) {
        this.lecteur = lecteur;
        this.capaciteDuNiveau = capaciteDuNiveau;
    }

    public void ecrivain(Ecrivain ecrivain) {
        this.ecrivain = ecrivain;
    }

    /** Appelé à chaque stock modifié (étiquette à redessiner). */
    public void surChangement(java.util.function.Consumer<Shop> action) {
        this.surChangement = action;
    }

    /** Contenus bruts lus en base au démarrage. */
    public void bruts(Map<Long, byte[]> contenus) {
        this.bruts.putAll(contenus);
    }

    /** Le stock d'un shop (créé vide s'il n'existe pas encore), à la capacité de son niveau. */
    public Stock stock(Shop shop) {
        int capacite = this.capaciteDuNiveau.applyAsInt(shop.niveau());
        return this.charges.computeIfAbsent(shop.id(), id -> Stock.depuis(id, this.bruts.remove(id), capacite, this.lecteur));
    }

    /** Les stocks déjà relus reprennent la capacité de leur niveau (réglages relus). */
    public void recalibrer(java.util.Collection<Shop> shops) {
        for (Shop shop : shops) {
            Stock stock = this.charges.get(shop.id());
            if (stock != null) {
                stock.capacite(this.capaciteDuNiveau.applyAsInt(shop.niveau()));
            }
        }
    }

    /** Règles d'objets relues : les stocks déjà relus reprennent l'identité de leurs objets. */
    public void reidentifier() {
        for (Stock stock : this.charges.values()) {
            stock.reidentifier();
        }
    }

    /**
     * Le stock de ce shop sera enregistré au prochain passage, sans rien redessiner (entonnoir, pendant le déplacement :
     * un arrêt du serveur juste après ne doit pas perdre ce qui a bougé).
     */
    public void marquerAEnregistrer(long shopId) {
        Ecrivain e = this.ecrivain;
        if (e != null) {
            e.marquerStock(shopId);
        }
    }

    /** Le stock de ce shop a changé : il sera enregistré au prochain passage. */
    public void marquer(Shop shop) {
        Ecrivain e = this.ecrivain;
        if (e != null) {
            e.marquerStock(shop.id());
        }
        this.surChangement.accept(shop);
    }

    /** Contenu d'un stock chargé, ou null s'il n'a pas été ouvert depuis le démarrage (rien à enregistrer). */
    public byte[] octetsSiCharge(long shopId) {
        Stock stock = this.charges.get(shopId);
        return stock == null ? null : stock.serialiser();
    }

    public void oublier(long shopId) {
        this.charges.remove(shopId);
        this.bruts.remove(shopId);
    }
}
