package org.Cry_Legende.sHShopJoueur.boutique;

import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.Cry_Legende.sHShopJoueur.prix.PrixInvalide;

import java.util.Map;

/**
 * Vérifie ce que le joueur a tapé dans la fenêtre d'un shop : ce qu'il fait (vendre, racheter, les deux), la taille
 * du lot et les prix. Un refus donne la clé du message et ses variables.
 */
public final class SaisieCreation {

    public enum Mode { VEND, RACHETE, LES_DEUX }

    public record Resultat(boolean ok, int lot, long prixVente, long prixRachat, String cleErreur,
                           Map<String, String> variables) {

        static Resultat refus(String cle, Map<String, String> variables) {
            return new Resultat(false, 0, -1, -1, cle, variables);
        }
    }

    private SaisieCreation() {
    }

    /**
     * @param lotMax       objets que le stock du coffre peut contenir à son niveau (plafond du lot)
     * @param prixMax      prix maximum d'un lot, en centimes
     * @param rachatPlafonne le prix de rachat ne peut pas dépasser le prix de vente
     */
    public static Resultat valider(Mode mode, String lotSaisi, String venteSaisie, String rachatSaisi, int lotMax,
                                   long prixMax, boolean rachatPlafonne) {
        int lot;
        String texteLot = lotSaisi == null ? "" : lotSaisi.trim();
        try {
            lot = texteLot.isEmpty() ? 1 : Integer.parseInt(texteLot);
        } catch (NumberFormatException e) {
            lot = 0;
        }
        if (lot < 1 || lot > lotMax) {
            return Resultat.refus("erreur.lot-invalide", Map.of("max", String.valueOf(lotMax)));
        }
        long vente = -1;
        long rachat = -1;
        try {
            if (mode != Mode.RACHETE) {
                vente = lirePrix(venteSaisie, prixMax);
            }
            if (mode != Mode.VEND) {
                rachat = lirePrix(rachatSaisi, prixMax);
            }
        } catch (RefusPrix refus) {
            return Resultat.refus(refus.cle, refus.variables);
        }
        if (rachatPlafonne && vente >= 0 && rachat > vente) {
            return Resultat.refus("erreur.rachat-trop-haut", Map.of("vente", Prix.ecrire(vente), "rachat", Prix.ecrire(rachat)));
        }
        return new Resultat(true, lot, vente, rachat, null, Map.of());
    }

    private static long lirePrix(String saisie, long prixMax) {
        long prix;
        try {
            prix = Prix.lire(saisie);
        } catch (PrixInvalide e) {
            throw new RefusPrix(e.cleMessage(), Map.of("saisie", saisie == null ? "" : saisie.trim()));
        }
        if (prix > prixMax) {
            throw new RefusPrix("erreur.prix-trop-haut", Map.of("max", Prix.ecrire(prixMax)));
        }
        return prix;
    }

    private static final class RefusPrix extends RuntimeException {
        final String cle;
        final Map<String, String> variables;

        RefusPrix(String cle, Map<String, String> variables) {
            super(cle, null, false, false);
            this.cle = cle;
            this.variables = variables;
        }
    }
}
