package org.Cry_Legende.sHShopJoueur.echanges;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Échanges d'un même client avec un même shop, dans le même sens, regroupés le temps d'un message pour le propriétaire
 * (« 3 ventes de Terre à Fenoow »). Une vente versée dans la banque de l'île et une versée au porte-monnaie ne se
 * regroupent pas. Sûr depuis plusieurs fils.
 */
public final class Regroupement {

    /**
     * « achat » : le client a acheté au shop (une vente pour le propriétaire). Prix en centimes. « banque » : l'argent est
     * allé dans la banque de l'île.
     */
    public record Groupe(long shopId, UUID proprietaire, String client, boolean achat, boolean banque, String objet, int echanges,
                         long objets, long prix) {

        Groupe plus(int nouveauxObjets, long nouveauPrix) {
            return new Groupe(this.shopId, this.proprietaire, this.client, this.achat, this.banque, this.objet, this.echanges + 1,
                    this.objets + nouveauxObjets, this.prix + nouveauPrix);
        }
    }

    private final Map<String, Groupe> groupes = new LinkedHashMap<>();

    /** Ajoute un échange ; vrai s'il ouvre un nouveau groupe (le message partira après le délai de regroupement). */
    public synchronized boolean ajouter(long shopId, UUID proprietaire, String client, boolean achat, boolean banque, String objet,
                                        int objets, long prix) {
        String cle = shopId + "|" + proprietaire + "|" + client + "|" + achat + "|" + banque;
        Groupe present = this.groupes.get(cle);
        if (present == null) {
            this.groupes.put(cle, new Groupe(shopId, proprietaire, client, achat, banque, objet, 1, objets, prix));
            return true;
        }
        this.groupes.put(cle, present.plus(objets, prix));
        return false;
    }

    /** Les groupes à annoncer, dans l'ordre d'arrivée ; la file repart vide. */
    public synchronized List<Groupe> vider() {
        List<Groupe> tous = new ArrayList<>(this.groupes.values());
        this.groupes.clear();
        return tous;
    }
}
