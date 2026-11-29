package org.Cry_Legende.sHShopJoueur.stock;

import org.junit.jupiter.api.Test;

import static org.Cry_Legende.sHShopJoueur.stock.PontEntonnoirs.Cible;
import static org.Cry_Legende.sHShopJoueur.stock.PontEntonnoirs.Sens;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Ce qu'un entonnoir trouve quand il cherche un inventaire sur un shop. */
class PontEntonnoirsTest {

    @Test
    void unEntonnoirQuiRemplitLeShopRangeDansLeStock() {
        assertEquals(Cible.STOCK, PontEntonnoirs.decider(Sens.REMPLIR, false, false));
        assertEquals(Cible.STOCK, PontEntonnoirs.decider(Sens.REMPLIR, true, false));
    }

    @Test
    void unEntonnoirSousLeShopNePrendQueSiLaSortieParLeBasEstActivee() {
        assertEquals(Cible.STOCK, PontEntonnoirs.decider(Sens.VIDER, true, false));
        assertEquals(Cible.RIEN, PontEntonnoirs.decider(Sens.VIDER, false, false));
    }

    @Test
    void unShopQuiFermeNePrendNiNeDonneRien() {
        assertEquals(Cible.RIEN, PontEntonnoirs.decider(Sens.REMPLIR, true, true));
        assertEquals(Cible.RIEN, PontEntonnoirs.decider(Sens.VIDER, true, true));
    }
}
