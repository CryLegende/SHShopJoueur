package org.Cry_Legende.sHShopJoueur.stock;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReserveTest {

    private static int terre(Reserve<String> r, int n) {
        return r.ajouter("terre", "exact-terre", "id-terre", 64, n);
    }

    private static int cleA(Reserve<String> r, int n) {
        return r.ajouter("cle-a", "exact-cle-a", "id-cle", 64, n);
    }

    private static int cleB(Reserve<String> r, int n) {
        return r.ajouter("cle-b", "exact-cle-b", "id-cle", 64, n);
    }

    @Test
    void deposeJusquaLaCapaciteEnUnites() {
        Reserve<String> r = new Reserve<>(192);
        assertEquals(150, terre(r, 150));
        assertEquals(42, terre(r, 100));
        assertEquals(192, r.total());
        assertEquals(0, r.place());
        assertEquals(1, r.lignes().size());
    }

    /** « Compte en unité » : 192 épées tiennent dans 192 de capacité, même si une épée ne s'empile pas. */
    @Test
    void uneUniteEstUnObjetQuelleQueSoitSaPile() {
        Reserve<String> r = new Reserve<>(192);
        assertEquals(192, r.ajouter("epee", "exact-epee", "id-epee", 1, 500));
        assertEquals(192, r.compter("id-epee"));
    }

    @Test
    void lesVariantesRestentSepareesEtSeComptentEnsemble() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        cleB(r, 5);
        cleA(r, 3);
        assertEquals(2, r.lignes().size());
        assertEquals(13, r.lignes().get(0).quantite());
        assertEquals("cle-a", r.lignes().get(0).exemplaire());
        assertEquals(18, r.compter("id-cle"));
        assertEquals(0, r.compter("id-terre"));
    }

    @Test
    void retireLesDernieresVariantesDabord() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        cleB(r, 5);
        List<Reserve.Ligne<String>> pris = r.retirer("id-cle", 7);
        assertEquals(2, pris.size());
        assertEquals("cle-b", pris.get(0).exemplaire());
        assertEquals(5, pris.get(0).quantite());
        assertEquals("cle-a", pris.get(1).exemplaire());
        assertEquals(2, pris.get(1).quantite());
        assertEquals(8, r.compter("id-cle"));
        assertEquals(1, r.lignes().size());
    }

    @Test
    void retirerPlusQueLaReserveRendCeQuIlYA() {
        Reserve<String> r = new Reserve<>(1000);
        terre(r, 30);
        List<Reserve.Ligne<String>> pris = r.retirer("id-terre", 100);
        assertEquals(30, pris.stream().mapToInt(Reserve.Ligne::quantite).sum());
        assertEquals(0, r.total());
    }

    @Test
    void retirerUneVariantePrecise() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        cleB(r, 5);
        List<Reserve.Ligne<String>> pris = r.retirerExacte("exact-cle-a", 4);
        assertEquals(1, pris.size());
        assertEquals(4, pris.getFirst().quantite());
        assertEquals(6, r.lignes().get(0).quantite());
        assertEquals(5, r.lignes().get(1).quantite());
    }

    @Test
    void ordreDeRetraitEnPilesDeCalcul() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        cleB(r, 5);
        terre(r, 3);
        assertEquals(List.of(new Pile("exact-cle-b", "id-cle", 5, 64), new Pile("exact-cle-a", "id-cle", 10, 64)),
                r.ordreDeRetrait("id-cle"));
    }

    /** Un stock relu au-delà de sa capacité (ancien coffre plus grand) garde tout, mais ne prend plus rien. */
    @Test
    void unStockReluAuDelaDeLaCapaciteGardeTout() {
        Reserve<String> r = new Reserve<>(192);
        r.charger("terre", "exact-terre", "id-terre", 64, 300);
        assertEquals(300, r.total());
        assertEquals(0, r.place());
        assertEquals(0, terre(r, 10));
        r.retirer("id-terre", 200);
        assertEquals(92, r.place());
    }

    @Test
    void agrandirDonneDeLaPlace() {
        Reserve<String> r = new Reserve<>(192);
        terre(r, 192);
        r.capacite(576);
        assertEquals(384, r.place());
        assertEquals(576, r.capacite());
    }

    @Test
    void viderRendToutEtLaisseVide() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        terre(r, 64);
        List<Reserve.Ligne<String>> tout = r.vider();
        assertEquals(74, tout.stream().mapToInt(Reserve.Ligne::quantite).sum());
        assertEquals(0, r.total());
        assertEquals(1000, r.place());
    }

    /** Règles d'objets relues : chaque variante reprend sa clé et son identité, deux variantes devenues identiques se regroupent. */
    @Test
    void reidentifierRegroupeEtRecompte() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        cleB(r, 5);
        terre(r, 3);
        r.reidentifier(e -> e.startsWith("cle") ? "exact-cle" : "exact-" + e, e -> e.startsWith("cle") ? "id-cles" : "id-" + e);
        assertEquals(2, r.lignes().size());
        assertEquals(15, r.compter("id-cles"));
        assertEquals(0, r.compter("id-cle"));
        assertEquals(3, r.compter("id-terre"));
        assertEquals(18, r.total());
    }

    /** Sans identité (menu de la réserve), tout se retire, même une variante d'une autre identité après une relecture. */
    @Test
    void sansIdentiteToutSeRetire() {
        Reserve<String> r = new Reserve<>(1000);
        cleA(r, 10);
        terre(r, 5);
        assertEquals(List.of(new Pile("exact-terre", "id-terre", 5, 64), new Pile("exact-cle-a", "id-cle", 10, 64)),
                r.ordreDeRetrait(null));
        List<Reserve.Ligne<String>> pris = r.retirer(null, 7);
        assertEquals("terre", pris.get(0).exemplaire());
        assertEquals(5, pris.get(0).quantite());
        assertEquals(2, pris.get(1).quantite());
        assertEquals(8, r.total());
    }

    @Test
    void uneQuantiteNulleOuNegativeNeChangeRien() {
        Reserve<String> r = new Reserve<>(100);
        assertEquals(0, terre(r, 0));
        assertEquals(0, terre(r, -5));
        r.charger("terre", "exact-terre", "id-terre", 64, 0);
        assertEquals(0, r.total());
        assertTrue(r.lignes().isEmpty());
        assertTrue(r.retirer("id-terre", 0).isEmpty());
        assertTrue(r.retirer("id-terre", -3).isEmpty());
    }
}
