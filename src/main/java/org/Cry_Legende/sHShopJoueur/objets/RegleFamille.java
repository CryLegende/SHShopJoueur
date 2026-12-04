package org.Cry_Legende.sHShopJoueur.objets;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Une famille d'objets.yml : à quoi on la reconnaît (identifiants d'objet, chemins et valeurs attendues, « * » pour
 * « présent ») et quels chemins font l'identité de l'objet dans un shop. « anciens » donne, pour un chemin, celui où
 * l'ancienne forme du même objet range la même valeur : il est lu quand le chemin manque, si bien que l'ancien et le
 * nouvel objet ont la même identité.
 */
public record RegleFamille(String id, String nom, Set<String> materiaux, Map<String, String> conditions,
                           List<String> identite, Map<String, String> anciens) {

    public RegleFamille(String id, String nom, Set<String> materiaux, Map<String, String> conditions, List<String> identite) {
        this(id, nom, materiaux, conditions, identite, Map.of());
    }

    boolean reconnait(FaitsObjet faits) {
        if (!this.materiaux.isEmpty() && !this.materiaux.contains(faits.materiau())) {
            return false;
        }
        for (Map.Entry<String, String> condition : this.conditions.entrySet()) {
            String valeur = valeur(faits, condition.getKey());
            if (valeur == null || !condition.getValue().equals("*") && !condition.getValue().equals(valeur)) {
                return false;
            }
        }
        return true;
    }

    /** Valeur d'un chemin de l'objet, ou de son ancien chemin quand l'objet a encore l'ancienne forme. */
    String valeur(FaitsObjet faits, String chemin) {
        String valeur = faits.valeur(chemin);
        if (valeur == null) {
            String ancien = this.anciens.get(chemin);
            if (ancien != null) {
                valeur = faits.valeur(ancien);
            }
        }
        return valeur;
    }
}
