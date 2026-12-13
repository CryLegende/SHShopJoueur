package org.Cry_Legende.sHShopJoueur.echanges;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** L'argent d'un achat : banque de l'île où est le shop, sinon porte-monnaie du propriétaire, jamais perdu en silence. */
class EncaissementTest {

    private static final Logger LOG = Logger.getLogger("test");

    @Test
    void laBanqueDeLIleDAbord() {
        List<String> verse = new ArrayList<>();
        ServiceEchanges.Encaisse e = ServiceEchanges.encaisser(c -> verse.add("banque " + c), c -> verse.add("porte-monnaie " + c), 1_250, LOG);
        assertEquals(ServiceEchanges.Encaisse.BANQUE, e);
        assertEquals(List.of("banque 1250"), verse);
    }

    @Test
    void horsDUneIleLePorteMonnaie() {
        List<String> verse = new ArrayList<>();
        ServiceEchanges.Encaisse e = ServiceEchanges.encaisser(c -> false, c -> verse.add("porte-monnaie " + c), 1_250, LOG);
        assertEquals(ServiceEchanges.Encaisse.PORTE_MONNAIE, e);
        assertEquals(List.of("porte-monnaie 1250"), verse);
    }

    @Test
    void uneBanqueQuiLeveVersePorteMonnaie() {
        List<String> verse = new ArrayList<>();
        ServiceEchanges.Encaisse e = ServiceEchanges.encaisser(c -> {
            throw new IllegalStateException("île en chargement");
        }, c -> verse.add("porte-monnaie " + c), 99, LOG);
        assertEquals(ServiceEchanges.Encaisse.PORTE_MONNAIE, e);
        assertTrue(verse.contains("porte-monnaie 99"));
    }

    @Test
    void niLUnNiLAutreEstSignale() {
        assertEquals(ServiceEchanges.Encaisse.AUCUN, ServiceEchanges.encaisser(c -> false, c -> false, 99, LOG));
    }
}
