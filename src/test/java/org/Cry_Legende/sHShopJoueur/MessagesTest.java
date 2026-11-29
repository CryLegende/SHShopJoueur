package org.Cry_Legende.sHShopJoueur;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessagesTest {

    @Test
    void remplaceLesVariablesConnues() {
        assertEquals("Prix 1 500 SHCoins", Messages.remplacer("Prix {prix} SHCoins", Map.of("prix", "1 500")));
    }

    @Test
    void laisseLesAccoladesInconnues() {
        assertEquals("Texte {inconnu} reste", Messages.remplacer("Texte {inconnu} reste", Map.of("prix", "1")));
    }

    @Test
    void accoladeSansFin() {
        assertEquals("Ouvert {prix", Messages.remplacer("Ouvert {prix", Map.of("prix", "1")));
    }

    @Test
    void plusieursFoisLaMemeVariable() {
        assertEquals("a-a", Messages.remplacer("{x}-{x}", Map.of("x", "a")));
    }
}
