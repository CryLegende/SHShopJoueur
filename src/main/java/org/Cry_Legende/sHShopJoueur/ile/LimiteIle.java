package org.Cry_Legende.sHShopJoueur.ile;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Limite par île donnée par un texte de config.yml (limites.shops-par-ile) : le texte est résolu pour le chef de l'île et
 * doit donner un entier supérieur ou égal à 0. Un texte qui ne donne pas un entier est signalé une seule fois dans la
 * console et n'impose aucune limite. Sûr depuis plusieurs fils.
 */
public final class LimiteIle {

    /** Résolution des placeholders d'un texte pour le chef d'une île. */
    @FunctionalInterface
    public interface Resolveur {
        String resoudre(UUID chef, String texte);
    }

    private final Logger journal;
    private final Resolveur resolveur;
    private final Set<String> signales = ConcurrentHashMap.newKeySet();

    public LimiteIle(Logger journal, Resolveur resolveur) {
        this.journal = journal;
        this.resolveur = resolveur;
    }

    /** L'entier supérieur ou égal à 0 écrit dans ce texte (espaces autour permis), ou null s'il n'y en a pas. */
    public static Integer analyser(String texte) {
        if (texte == null) {
            return null;
        }
        String net = texte.trim();
        if (net.isEmpty()) {
            return null;
        }
        try {
            int valeur = Integer.parseInt(net);
            return valeur < 0 ? null : valeur;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * La limite de l'île de ce chef.
     *
     * @param modele texte de la config, vide pour ne rien imposer
     * @return la limite, ou null s'il n'y en a pas (texte vide, ou qui ne donne pas un entier)
     */
    public Integer pour(String modele, UUID chef) {
        if (modele == null || modele.isEmpty()) {
            return null;
        }
        String resolu;
        try {
            resolu = this.resolveur.resoudre(chef, modele);
        } catch (RuntimeException e) {
            resolu = null;
        }
        Integer valeur = analyser(resolu);
        if (valeur == null && this.signales.add(modele)) {
            this.journal.warning("limites.shops-par-ile « " + modele + " » ne donne pas un nombre entier"
                    + (resolu == null ? "" : " (résultat : « " + resolu + " »)") + " : pas de limite par île.");
        }
        return valeur;
    }
}
