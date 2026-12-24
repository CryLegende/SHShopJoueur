package org.Cry_Legende.sHShopJoueur.stock;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PilesTest {

    static Pile terre(int n) {
        return new Pile("exact-terre", "id-terre", n, 64);
    }

    static Pile cleA(int n) {
        return new Pile("exact-cle-a", "id-cle", n, 64);
    }

    static Pile cleB(int n) {
        // même clé (même identité) avec une autre description : autre pile exacte
        return new Pile("exact-cle-b", "id-cle", n, 64);
    }

    @Test
    void ajoutsCompletentDAbordLesPilesExistantes() {
        Pile[] cases = {null, terre(60), cleA(5), terre(64), null};
        List<int[]> ajouts = Piles.ajouts(cases, "exact-terre", 64, 70);
        assertEquals(3, ajouts.size());
        assertArrayEquals(new int[]{1, 4}, ajouts.get(0));
        assertArrayEquals(new int[]{0, 64}, ajouts.get(1));
        assertArrayEquals(new int[]{4, 2}, ajouts.get(2));
    }

    @Test
    void ajoutsLimitesALaPlace() {
        Pile[] cases = {terre(64), null};
        List<int[]> ajouts = Piles.ajouts(cases, "exact-terre", 64, 200);
        assertEquals(1, ajouts.size());
        assertArrayEquals(new int[]{1, 64}, ajouts.get(0));
    }

    /** Une vente au shop peut mélanger plusieurs variantes de la même clé : la place se compte pour ce mélange. */
    @Test
    void placePourUnMelangeDeVariantes() {
        Pile[] cases = {cleA(60), null};
        // le client donne d'abord 10 clés B (case vide) puis 10 clés A (4 complètent la pile, plus de case libre)
        assertEquals(14, Piles.combienRentrent(cases, List.of(cleB(10), cleA(10))));
        // dans l'autre ordre : 4 A complètent la pile, 6 A prennent la case vide, les B ne rentrent plus
        assertEquals(10, Piles.combienRentrent(cases, List.of(cleA(10), cleB(10))));
    }

    @Test
    void placePourUnMelangeQuiRentreEntier() {
        Pile[] cases = {null, null, terre(10)};
        assertEquals(84, Piles.combienRentrent(cases, List.of(cleA(64), cleB(20))));
        assertEquals(0, Piles.combienRentrent(new Pile[]{terre(64)}, List.of(cleA(3))));
    }

    @Test
    void inventaireVide() {
        assertEquals(9 * 64, Piles.combienRentrent(new Pile[9], List.of(terre(64 * 12))));
        assertEquals(0, Piles.combienRentrent(new Pile[9], List.of()));
    }

    /** Des œufs (piles de 16) complètent une pile entamée puis prennent une case, jamais plus. */
    @Test
    void unePileMaximaleDe16() {
        Pile[] cases = {new Pile("exact-oeuf", "id-oeuf", 10, 16), null};
        assertEquals(6 + 16, Piles.combienRentrent(cases, List.of(new Pile("exact-oeuf", "id-oeuf", 64, 16))));
    }
}
