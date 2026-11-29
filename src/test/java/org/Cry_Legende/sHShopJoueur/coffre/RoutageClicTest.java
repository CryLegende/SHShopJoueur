package org.Cry_Legende.sHShopJoueur.coffre;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.coffre.Routage.Action;
import static org.Cry_Legende.sHShopJoueur.coffre.Routage.Clic;
import static org.Cry_Legende.sHShopJoueur.coffre.Routage.Role;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** La table des clics sur un shop (plan de la phase 2, tâche 4). */
class RoutageClicTest {

    @Test
    void leGestionnaireRangeSonStockOuRegleSonShop() {
        assertEquals(Action.OUVRIR_STOCK, Routage.decider(Role.GESTIONNAIRE, false, Clic.DROIT));
        assertEquals(Action.MON_SHOP, Routage.decider(Role.GESTIONNAIRE, true, Clic.DROIT));
    }

    @Test
    void leClicGaucheDuGestionnaireResteAuJeu() {
        assertEquals(Action.RIEN, Routage.decider(Role.GESTIONNAIRE, false, Clic.GAUCHE));
        assertEquals(Action.RIEN, Routage.decider(Role.GESTIONNAIRE, true, Clic.GAUCHE));
    }

    @Test
    void leVisiteurOuvreLeMenuOuEchangeAccroupi() {
        assertEquals(Action.MENU_VISITEUR, Routage.decider(Role.VISITEUR, false, Clic.DROIT));
        assertEquals(Action.ACHETER_UN_LOT, Routage.decider(Role.VISITEUR, true, Clic.DROIT));
        assertEquals(Action.VENDRE_UN_LOT, Routage.decider(Role.VISITEUR, true, Clic.GAUCHE));
    }

    @Test
    void leClicGaucheDuVisiteurDebout() {
        assertEquals(Action.RIEN, Routage.decider(Role.VISITEUR, false, Clic.GAUCHE));
    }
}
