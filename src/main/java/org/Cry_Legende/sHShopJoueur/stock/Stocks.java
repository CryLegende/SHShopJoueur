package org.Cry_Legende.sHShopJoueur.stock;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.Ecrivain;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

/**
 * Les stocks des shops. Au démarrage, le contenu brut de chaque stock est lu en une requête ; un stock n'est transformé
 * en inventaire qu'à sa première utilisation (sur le fil du serveur). Les stocks modifiés sont signalés à l'écriture.
 */
public final class Stocks {

    private final LecteurObjet lecteur;
    private final IntUnaryOperator lignesDuNiveau;
    private final Supplier<Component> titre;
    private final Map<Long, byte[]> bruts = new ConcurrentHashMap<>();
    private final Map<Long, Stock> charges = new ConcurrentHashMap<>();
    private volatile Ecrivain ecrivain;
    private volatile java.util.function.Consumer<Shop> surChangement = shop -> { };

    public Stocks(LecteurObjet lecteur, IntUnaryOperator lignesDuNiveau, Supplier<Component> titre) {
        this.lecteur = lecteur;
        this.lignesDuNiveau = lignesDuNiveau;
        this.titre = titre;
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

    /** Le stock d'un shop (créé vide s'il n'existe pas encore). À appeler sur le fil du serveur. */
    public Stock stock(Shop shop) {
        int lignes = this.lignesDuNiveau.applyAsInt(shop.niveau());
        return this.charges.computeIfAbsent(shop.id(),
                id -> Stock.depuis(id, this.bruts.remove(id), lignes, this.titre.get(), this.lecteur));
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
