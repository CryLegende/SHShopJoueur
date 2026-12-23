package org.Cry_Legende.sHShopJoueur.stock;

import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.Ecrivain;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;

/**
 * Les stocks des shops. Au démarrage, le contenu brut de chaque stock est lu en une requête ; un stock n'est relu qu'à sa
 * première utilisation. Les stocks modifiés sont signalés à l'écriture. Une réserve abîmée en base bloque son shop : à sa
 * place, un stock où rien n'entre et d'où rien ne sort ({@link Stock#illisible()}), et rien n'est écrit en base.
 */
public final class Stocks {

    private final LecteurObjet lecteur;
    private final IntUnaryOperator capaciteDuNiveau;
    private final Contenus<Stock> contenus = new Contenus<>();
    /** Ce que trouvent ceux qui cherchent la réserve d'un shop bloqué. */
    private final Map<Long, Stock> bloques = new ConcurrentHashMap<>();
    private volatile Ecrivain ecrivain;
    private volatile java.util.function.Consumer<Shop> surChangement = shop -> { };
    private volatile java.util.function.BiConsumer<Shop, Throwable> surIllisible = (shop, erreur) -> { };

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

    /** Appelé une fois pour chaque shop dont la réserve ne se lit pas, avec l'erreur. */
    public void surIllisible(java.util.function.BiConsumer<Shop, Throwable> action) {
        this.surIllisible = action;
    }

    /** Contenus bruts lus en base au démarrage. */
    public void bruts(Map<Long, byte[]> octets) {
        this.contenus.garder(octets);
    }

    /** Le stock d'un shop (créé vide s'il n'existe pas encore), à la capacité de son niveau ; bloqué si sa réserve est illisible. */
    public Stock stock(Shop shop) {
        long id = shop.id();
        Stock deja = this.contenus.dejaLu(id);
        if (deja != null) {
            return deja;
        }
        // lue avant de décoder : elle prend le verrou du shop
        int capacite = this.capaciteDuNiveau.applyAsInt(shop.niveau());
        Stock lu = this.contenus.lire(id, octets -> Stock.depuis(id, octets, capacite, this.lecteur),
                erreur -> this.surIllisible.accept(shop, erreur));
        return lu != null ? lu : this.bloques.computeIfAbsent(id, cle -> Stock.bloque(cle, this.lecteur));
    }

    /** Lit toutes ces réserves et rend le nombre d'illisibles. Hors du fil du serveur : rien n'est relu ensuite. */
    public int verifier(java.util.Collection<Shop> shops) {
        shops.forEach(this::stock);
        return this.contenus.nombreIllisibles();
    }

    /** Les stocks déjà relus reprennent la capacité de leur niveau (réglages relus). */
    public void recalibrer(java.util.Collection<Shop> shops) {
        for (Shop shop : shops) {
            Stock stock = this.contenus.dejaLu(shop.id());
            if (stock != null) {
                stock.capacite(this.capaciteDuNiveau.applyAsInt(shop.niveau()));
            }
        }
    }

    /** Règles d'objets relues : les stocks déjà relus reprennent l'identité de leurs objets. */
    public void reidentifier() {
        for (Stock stock : this.contenus.dejaLus()) {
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

    /** Contenu d'un stock chargé, ou null s'il n'a pas été ouvert depuis le démarrage ou s'il est illisible (rien à enregistrer). */
    public byte[] octetsSiCharge(long shopId) {
        Stock stock = this.contenus.dejaLu(shopId);
        return stock == null ? null : stock.serialiser();
    }

    public void oublier(long shopId) {
        this.contenus.oublier(shopId);
        this.bloques.remove(shopId);
    }
}
