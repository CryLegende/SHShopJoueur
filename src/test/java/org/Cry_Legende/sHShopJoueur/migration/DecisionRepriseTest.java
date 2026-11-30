package org.Cry_Legende.sHShopJoueur.migration;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.EtatBloc.AUTRE;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.EtatBloc.NEUF;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.EtatBloc.PAREIL;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.ANNULER;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.FINIR;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.LAISSER;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Au démarrage, un shop repris pas encore sûr, bloc par bloc (le coffre gardé, puis l'autre moitié d'un coffre double) :
 * les deux moitiés peuvent être dans deux chunks enregistrés à des moments différents.
 */
class DecisionRepriseTest {

    @Test
    void lEtatDUnBloc() {
        // la marque du shop sur le coffre : la seconde étape (vidé, coffre simple) est sur le disque
        assertEquals(NEUF, DecisionReprise.etat(true, true, "a", "b"));
        // plus un conteneur : l'autre moitié retirée
        assertEquals(NEUF, DecisionReprise.etat(false, false, null, "b"));
        assertEquals(PAREIL, DecisionReprise.etat(false, true, "b", "b"));
        assertEquals(AUTRE, DecisionReprise.etat(false, true, "a", "b"));
    }

    /** Tout comme copié à la reprise (seconde étape jamais sur le disque) : le coffre se vide, le shop est fini. */
    @Test
    void toutCommeALaRepriseFinit() {
        assertEquals(FINIR, DecisionReprise.decider(List.of(PAREIL)));
        assertEquals(FINIR, DecisionReprise.decider(List.of(PAREIL, PAREIL)));
    }

    /**
     * Une partie du monde enregistrée après la seconde étape : ce qui est encore comme copié se vide (ses objets sont dans
     * le stock), rien n'est défait. Défaire perdrait les objets d'une moitié déjà vidée.
     */
    @Test
    void secondeEtapeEnPartieSurLeDisqueFinit() {
        assertEquals(FINIR, DecisionReprise.decider(List.of(NEUF)));
        assertEquals(FINIR, DecisionReprise.decider(List.of(NEUF, PAREIL)));
        assertEquals(FINIR, DecisionReprise.decider(List.of(PAREIL, NEUF)));
        assertEquals(FINIR, DecisionReprise.decider(List.of(NEUF, NEUF)));
    }

    /**
     * Rien de la seconde étape sur le disque et un coffre qui n'est plus celui copié (monde plus ancien, ou changé malgré
     * le verrou) : le monde fait foi, la reprise est défaite et se refait sur lui.
     */
    @Test
    void mondeDAvantEtCoffreChangeAnnule() {
        assertEquals(ANNULER, DecisionReprise.decider(List.of(AUTRE)));
        assertEquals(ANNULER, DecisionReprise.decider(List.of(PAREIL, AUTRE)));
        assertEquals(ANNULER, DecisionReprise.decider(List.of(AUTRE, PAREIL)));
    }

    /** Monde mélangé (une moitié finie, l'autre qui n'est plus celle copiée) : rien d'automatique, coffre verrouillé, le staff regarde. */
    @Test
    void mondeMelangeLaisse() {
        assertEquals(LAISSER, DecisionReprise.decider(List.of(NEUF, AUTRE)));
        assertEquals(LAISSER, DecisionReprise.decider(List.of(AUTRE, NEUF)));
    }
}
