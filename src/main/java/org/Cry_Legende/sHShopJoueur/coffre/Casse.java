package org.Cry_Legende.sHShopJoueur.coffre;

/**
 * Ce qui arrive quand quelqu'un casse un shop. Qui peut le retirer (gérant de l'île avec le droit de casser, ou staff) le
 * casse s'il est vide, et le shop se ferme comme avec « Fermer et ramasser » ; sinon il doit d'abord le vider ou le fermer
 * depuis « Mon shop ». Personne d'autre ne casse un shop.
 */
public final class Casse {

    public enum Issue { FERMER, VIDER_D_ABORD, REFUS }

    private Casse() {
    }

    public static Issue decider(boolean peutRetirer, boolean stockVide) {
        if (!peutRetirer) {
            return Issue.REFUS;
        }
        return stockVide ? Issue.FERMER : Issue.VIDER_D_ABORD;
    }
}
