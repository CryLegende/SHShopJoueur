package org.Cry_Legende.sHShopJoueur.migration;

import java.util.List;

/**
 * Ce que devient, au démarrage, un shop repris pas encore sûr (ECRIT : jamais ouvert ; FINI : ouvert, monde pas encore
 * enregistré depuis). Le monde se lit bloc par bloc (le coffre gardé, puis l'autre moitié d'un coffre double) : deux
 * moitiés dans deux chunks ont pu être enregistrées à des moments différents. La seconde étape vide le coffre, en fait un
 * coffre simple marqué du numéro du shop et retire l'autre moitié, d'un coup, une fois le shop noté fini : un bloc marqué
 * ou retiré dit que la seconde étape est sur le disque pour lui.
 */
public final class DecisionReprise {

    public enum EtatBloc {
        /** Seconde étape sur le disque : coffre marqué du shop, ou autre moitié retirée. */
        NEUF,
        /** Comme copié à la reprise : ses objets sont dans le stock, il se vide. */
        PAREIL,
        /** Ni l'un ni l'autre : monde plus ancien que la copie, ou coffre changé malgré le verrou. */
        AUTRE
    }

    public enum Suite {
        /** Ce qui est comme copié se vide, le coffre devient simple, le shop est fini. */
        FINIR,
        /** La reprise est défaite (shop, stock, objets à récupérer) : le coffre et sa pancarte ChestShop restent. */
        ANNULER,
        /** Rien d'automatique : coffre verrouillé jusqu'au démarrage suivant, le staff regarde. */
        LAISSER
    }

    private DecisionReprise() {
    }

    /**
     * @param marque     le bloc porte la marque de ce shop
     * @param conteneur  le bloc est un conteneur (coffre, tonneau)
     * @param empreinte  empreinte de son contenu maintenant (null s'il n'est pas un conteneur)
     * @param copie      empreinte de son contenu copié à la reprise
     */
    public static EtatBloc etat(boolean marque, boolean conteneur, String empreinte, String copie) {
        if (marque || !conteneur) {
            return EtatBloc.NEUF;
        }
        return empreinte != null && empreinte.equals(copie) ? EtatBloc.PAREIL : EtatBloc.AUTRE;
    }

    public static Suite decider(List<EtatBloc> blocs) {
        boolean neuf = blocs.contains(EtatBloc.NEUF);
        boolean autre = blocs.contains(EtatBloc.AUTRE);
        if (!autre) {
            // tout comme copié, ou en partie déjà fini : les objets de ce qui est encore comme copié sont dans le stock
            return Suite.FINIR;
        }
        // rien de la seconde étape sur le disque : le monde fait foi et la reprise se refait sur lui ; une moitié déjà
        // vidée et l'autre plus ancienne que la copie : défaire perdrait la première, finir doublerait la seconde
        return neuf ? Suite.LAISSER : Suite.ANNULER;
    }
}
