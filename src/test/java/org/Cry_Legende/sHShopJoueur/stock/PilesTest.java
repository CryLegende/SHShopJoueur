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
    void compterParIdentite() {
        Pile[] cases = {terre(10), cleA(3), null, cleB(2), terre(64)};
        assertEquals(74, Piles.compter(cases, "id-terre"));
        assertEquals(5, Piles.compter(cases, "id-cle"));
        assertEquals(0, Piles.compter(cases, "id-autre"));
    }

    @Test
    void placePourUnObjetExact() {
        Pile[] cases = {terre(10), cleA(3), null, terre(64)};
        // 54 dans la pile de 10, 64 dans la case vide, rien dans la pile pleine ni dans la clé
        assertEquals(118, Piles.place(cases, "exact-terre", 64));
        assertEquals(61 + 64, Piles.place(cases, "exact-cle-a", 64));
        assertEquals(64, Piles.place(cases, "exact-cle-b", 64));
    }

    @Test
    void placeAvecUnePileMaximaleDe16() {
        Pile[] cases = {new Pile("exact-oeuf", "id-oeuf", 10, 16), null};
        assertEquals(6 + 16, Piles.place(cases, "exact-oeuf", 16));
    }

    @Test
    void retraitsDepuisLesDernieresCases() {
        Pile[] cases = {cleA(3), terre(5), cleB(2), cleA(1)};
        List<int[]> retraits = Piles.retraits(cases, "id-cle", 4);
        assertEquals(3, retraits.size());
        assertArrayEquals(new int[]{3, 1}, retraits.get(0));
        assertArrayEquals(new int[]{2, 2}, retraits.get(1));
        assertArrayEquals(new int[]{0, 1}, retraits.get(2));
    }

    @Test
    void retraitsLimitesAuStock() {
        Pile[] cases = {cleA(3), null};
        List<int[]> retraits = Piles.retraits(cases, "id-cle", 10);
        assertEquals(1, retraits.size());
        assertArrayEquals(new int[]{0, 3}, retraits.get(0));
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
    void stockVide() {
        Pile[] cases = new Pile[9];
        assertEquals(0, Piles.compter(cases, "id-terre"));
        assertEquals(9 * 64, Piles.place(cases, "exact-terre", 64));
        assertEquals(0, Piles.retraits(cases, "id-terre", 5).size());
    }
}
