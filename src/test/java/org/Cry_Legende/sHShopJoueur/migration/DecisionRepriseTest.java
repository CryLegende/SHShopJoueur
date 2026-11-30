package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration.Etat;
import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.ANNULER;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.FINIR;
import static org.Cry_Legende.sHShopJoueur.migration.DecisionReprise.Suite.VIDER_ET_FINIR;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Au démarrage, un shop repris pas encore sûr. La pancarte ChestShop est retirée avant la première écriture : si elle est
 * revenue, le monde sur le disque date d'avant la reprise et c'est lui qui fait foi quand le coffre n'est plus le même.
 */
class DecisionRepriseTest {

    @Test
    void coffreCommeALaRepriseSeVide() {
        for (Etat etat : new Etat[]{Etat.ECRIT, Etat.FINI}) {
            for (boolean pancarte : new boolean[]{true, false}) {
                assertEquals(VIDER_ET_FINIR, DecisionReprise.decider(etat, pancarte, true, false), etat + " " + pancarte);
            }
        }
    }

    /** Monde d'avant la reprise et coffre qui n'est plus celui copié : la reprise est défaite, le coffre ChestShop reste. */
    @Test
    void pancarteRevenueEtCoffreChangeAnnule() {
        for (Etat etat : new Etat[]{Etat.ECRIT, Etat.FINI}) {
            assertEquals(ANNULER, DecisionReprise.decider(etat, true, false, false), etat.name());
            // même vide : le coffre copié avait des objets que ce monde-là n'a jamais vus partir
            assertEquals(ANNULER, DecisionReprise.decider(etat, true, false, true), etat.name());
        }
    }

    /** Coffre vidé par la seconde étape, arrêt avant qu'elle ne soit notée. */
    @Test
    void ecritCoffreVideFinit() {
        assertEquals(FINIR, DecisionReprise.decider(Etat.ECRIT, false, false, true));
    }

    /** Shop jamais ouvert (ECRIT) et coffre changé quand même : le coffre fait foi, la reprise est défaite. */
    @Test
    void ecritCoffreChangeAnnule() {
        assertEquals(ANNULER, DecisionReprise.decider(Etat.ECRIT, false, false, false));
    }

    /** Shop déjà ouvert (FINI) : ce qui est dans le coffre y est arrivé après (entonnoir), il reste et rejoint le stock. */
    @Test
    void finiGardeCeQuiEstArriveDepuis() {
        assertEquals(FINIR, DecisionReprise.decider(Etat.FINI, false, false, false));
        assertEquals(FINIR, DecisionReprise.decider(Etat.FINI, false, false, true));
    }
}
