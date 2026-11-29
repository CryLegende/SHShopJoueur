package org.Cry_Legende.sHShopJoueur.coffre;

/**
 * Ce que fait un clic sur un shop. Le gestionnaire (propriétaire, membre de l'île qui a le droit d'ouvrir les coffres,
 * staff) range son stock au clic droit et règle son shop accroupi ; le visiteur ouvre le menu au clic droit, achète un
 * lot accroupi au clic droit et en vend un accroupi au clic gauche. Le reste est laissé au jeu (casser, frapper).
 */
public final class Routage {

    public enum Role { GESTIONNAIRE, VISITEUR }

    public enum Clic { DROIT, GAUCHE }

    public enum Action { OUVRIR_STOCK, MON_SHOP, MENU_VISITEUR, ACHETER_UN_LOT, VENDRE_UN_LOT, RIEN }

    private Routage() {
    }

    public static Action decider(Role role, boolean accroupi, Clic clic) {
        if (role == Role.GESTIONNAIRE) {
            if (clic == Clic.GAUCHE) {
                return Action.RIEN;
            }
            return accroupi ? Action.MON_SHOP : Action.OUVRIR_STOCK;
        }
        if (clic == Clic.DROIT) {
            return accroupi ? Action.ACHETER_UN_LOT : Action.MENU_VISITEUR;
        }
        return accroupi ? Action.VENDRE_UN_LOT : Action.RIEN;
    }
}
