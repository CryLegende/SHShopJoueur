package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;

/**
 * Ce que devient, au démarrage, un shop repris pas encore sûr (ECRIT : jamais ouvert ; FINI : ouvert, monde pas encore
 * enregistré depuis). La pancarte ChestShop est retirée avant la première écriture en base : si elle est revenue, le
 * monde sur le disque date d'avant la reprise, et c'est lui qui fait foi dès que le coffre n'est plus celui copié.
 */
public final class DecisionReprise {

    public enum Suite {
        /** Coffre comme à la reprise : il se vide, le shop est fini. */
        VIDER_ET_FINIR,
        /** Le shop est fini, le coffre reste tel quel. */
        FINIR,
        /** La reprise est défaite (shop, stock, objets à récupérer) : le coffre et sa pancarte ChestShop restent. */
        ANNULER
    }

    private DecisionReprise() {
    }

    /**
     * @param pancarte la pancarte ChestShop est revenue avec le monde
     * @param pareil   le coffre est celui copié à la reprise, case par case
     */
    public static Suite decider(DepotMigration.Etat etat, boolean pancarte, boolean pareil) {
        if (pareil) {
            return Suite.VIDER_ET_FINIR;
        }
        if (pancarte) {
            return Suite.ANNULER;
        }
        // monde d'après la première étape. La seconde ne vide le coffre qu'une fois le shop noté fini : un shop jamais
        // ouvert (ECRIT) n'a jamais été vidé, s'il a changé c'est le coffre qui fait foi ; un shop ouvert (FINI) a pu être
        // vidé puis recevoir des objets (entonnoirs), ils restent et rejoignent le stock
        return etat == DepotMigration.Etat.FINI ? Suite.FINIR : Suite.ANNULER;
    }
}
