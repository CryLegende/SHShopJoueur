package org.Cry_Legende.sHShopJoueur.coffre;

/**
 * Ce qui arrive quand quelqu'un casse un shop. Le propriétaire (ou le staff) le casse s'il est vide, et le shop se
 * ferme comme avec « Fermer et ramasser » ; sinon il doit d'abord le vider ou le fermer depuis « Mon shop ». Le chef
 * d'île retire le shop d'un joueur qui a quitté l'île : tout ce qu'il contenait revient à son propriétaire. Personne
 * d'autre ne casse un shop.
 */
public final class Casse {

    public enum Issue { FERMER, VIDER_D_ABORD, RETIRER_POUR_LE_PROPRIETAIRE, REFUS }

    private Casse() {
    }

    public static Issue decider(boolean proprietaireOuStaff, boolean stockVide, boolean chefPeutRetirer) {
        if (proprietaireOuStaff) {
            return stockVide ? Issue.FERMER : Issue.VIDER_D_ABORD;
        }
        return chefPeutRetirer ? Issue.RETIRER_POUR_LE_PROPRIETAIRE : Issue.REFUS;
    }
}
