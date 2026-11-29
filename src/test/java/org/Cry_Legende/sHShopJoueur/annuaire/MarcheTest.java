package org.Cry_Legende.sHShopJoueur.annuaire;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** L'index du marché : une ligne par objet, du plus acheté au moins acheté sur 7 jours, meilleur prix de chaque côté. */
class MarcheTest {

    static Marche.Offre offre(long shop, String identite, int lot, long vente, long rachat, boolean venteOuverte, boolean rachatOuvert) {
        return new Marche.Offre(shop, identite, lot, vente, rachat, venteOuverte, rachatOuvert);
    }

    @Test
    void lesShopsDuMemeObjetSontRegroupesAvecLeMeilleurPrix() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "cle", 1, 6_500_000, -1, true, false),
                offre(2, "cle", 2, 12_000_000, -1, true, false),
                offre(3, "cle", 1, 5_000_000, 4_000_000, false, true)), Map.of());
        assertEquals(1, lignes.size());
        Marche.Ligne cle = lignes.getFirst();
        // 2 clés pour 120 000 = 60 000 l'unité, mieux que 65 000 ; le shop en rupture (50 000) ne compte pas
        assertEquals(2L, cle.meilleureVente());
        assertEquals(3L, cle.meilleurRachat());
        assertEquals(2, cle.shopsVente());
        assertEquals(1, cle.shopsRachat());
    }

    @Test
    void duPlusAcheteAuMoinsAchete() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "terre", 64, 100_000, -1, true, false),
                offre(2, "cle", 1, 6_500_000, -1, true, false),
                offre(3, "diamant", 1, 18_000, -1, true, false),
                offre(4, "diamant", 1, 19_000, -1, true, false)),
                Map.of("cle", new Marche.Stat(40, 40), "terre", new Marche.Stat(12, 768)));
        assertEquals(List.of("cle", "terre", "diamant"), lignes.stream().map(Marche.Ligne::identite).toList());
        assertEquals(40, lignes.getFirst().achats());
    }

    @Test
    void sansAchatLePlusDeShopsPasseDevant() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "b", 1, 100, -1, true, false),
                offre(2, "a", 1, 100, -1, true, false),
                offre(3, "a", 1, 90, -1, true, false)), Map.of());
        assertEquals(List.of("a", "b"), lignes.stream().map(Marche.Ligne::identite).toList());
    }

    @Test
    void unObjetQuePersonneNeVendNiNeRacheteNestPasListe() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(offre(1, "x", 1, 100, -1, false, false)), Map.of());
        assertEquals(1, lignes.size());
        assertNull(lignes.getFirst().meilleureVente());
        assertNull(lignes.getFirst().meilleurRachat());
    }

    @Test
    void lePrixALUniteSeCompareSansArrondi() {
        // 3 pour 100 (33,33) contre 1 pour 34 : le lot de 3 est moins cher à l'unité
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "o", 3, 100, -1, true, false),
                offre(2, "o", 1, 34, -1, true, false)), Map.of());
        assertEquals(1L, lignes.getFirst().meilleureVente());
    }
}
