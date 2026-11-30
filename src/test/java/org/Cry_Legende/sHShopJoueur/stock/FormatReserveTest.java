package org.Cry_Legende.sHShopJoueur.stock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormatReserveTest {

    @Test
    void lesQuantitesEtLesExemplairesFontLAllerRetour() {
        byte[] exemplaires = {1, 0, 0, 0, 2, 9, 9};
        byte[] octets = FormatReserve.ecrire(new int[]{1234, 17280}, exemplaires);
        assertTrue(FormatReserve.estReserve(octets));
        FormatReserve.Lu lu = FormatReserve.lire(octets);
        assertArrayEquals(new int[]{1234, 17280}, lu.quantites());
        assertArrayEquals(exemplaires, lu.exemplaires());
    }

    /** L'ancien stock (inventaire au format du serveur, qui commence par sa version) n'est pas pris pour une réserve. */
    @Test
    void unAncienStockNEstPasUneReserve() {
        assertFalse(FormatReserve.estReserve(new byte[]{1, 0, 0, 0, 27, 0, 0, 0, 0}));
        assertFalse(FormatReserve.estReserve(new byte[0]));
        assertFalse(FormatReserve.estReserve(null));
    }

    @Test
    void uneReserveVideSeRelit() {
        FormatReserve.Lu lu = FormatReserve.lire(FormatReserve.ecrire(new int[0], new byte[0]));
        assertArrayEquals(new int[0], lu.quantites());
    }

    @Test
    void desOctetsCoupesSontRefuses() {
        byte[] octets = FormatReserve.ecrire(new int[]{5, 6}, new byte[]{1, 2});
        byte[] coupe = java.util.Arrays.copyOf(octets, 9);
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.lire(coupe));
    }

    @Test
    void uneQuantiteNegativeEstRefusee() {
        byte[] octets = FormatReserve.ecrire(new int[]{-3}, new byte[]{1});
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.lire(octets));
    }
}
