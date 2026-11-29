package org.Cry_Legende.sHShopJoueur.objets;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Une famille d'objets.yml : à quoi on la reconnaît (identifiants d'objet, chemins et valeurs attendues, « * » pour
 * « présent ») et quels chemins font l'identité de l'objet dans un shop.
 */
public record RegleFamille(String id, String nom, Set<String> materiaux, Map<String, String> conditions,
                           List<String> identite) {

    boolean reconnait(FaitsObjet faits) {
        if (!this.materiaux.isEmpty() && !this.materiaux.contains(faits.materiau())) {
            return false;
        }
        for (Map.Entry<String, String> condition : this.conditions.entrySet()) {
            String valeur = faits.valeur(condition.getKey());
            if (valeur == null || !condition.getValue().equals("*") && !condition.getValue().equals(valeur)) {
                return false;
            }
        }
        return true;
    }
}
