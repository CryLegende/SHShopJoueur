package org.Cry_Legende.sHShopJoueur.annuaire;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** L'index du marché : une ligne par objet, des plus échangés (joueurs différents sur 30 jours) aux moins échangés, meilleur prix de chaque côté. */
class MarcheTest {

    static Marche.Offre offre(long shop, String identite, int lot, long vente, long rachat, boolean venteOuverte, boolean rachatOuvert) {
        return new Marche.Offre(shop, identite, lot, vente, rachat, venteOuverte, rachatOuvert);
    }

    @Test
    void lesShopsDuMemeObjetSontRegroupesAvecLeMeilleurPrix() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "cle", 1, 6_500_000, -1, true, false),
                offre(2, "cle", 2, 12_000_000, -1, true, false),
                offre(3, "cle", 1, 5_000_000, 4_000_000, false, true)), Map.of(), id -> id);
        assertEquals(1, lignes.size());
        Marche.Ligne cle = lignes.getFirst();
        // 2 clés pour 120 000 = 60 000 l'unité, mieux que 65 000 ; le shop en rupture (50 000) ne compte pas
        assertEquals(2L, cle.meilleureVente());
        assertEquals(3L, cle.meilleurRachat());
        assertEquals(2, cle.shopsVente());
        assertEquals(1, cle.shopsRachat());
    }

    @Test
    void duPlusEchangeAuMoinsEchange() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "terre", 64, 100_000, -1, true, false),
                offre(2, "cle", 1, 6_500_000, -1, true, false),
                offre(3, "diamant", 1, 18_000, -1, true, false),
                offre(4, "diamant", 1, 19_000, -1, true, false)),
                Map.of("cle", new Marche.Stat(9, 40), "terre", new Marche.Stat(3, 12)), id -> id);
        assertEquals(List.of("cle", "terre", "diamant"), lignes.stream().map(Marche.Ligne::identite).toList());
        assertEquals(9, lignes.getFirst().joueurs());
    }

    /** Un joueur qui échange 500 fois (shop bidon, double compte) pèse moins que 3 joueurs différents. */
    @Test
    void leNombreDeJoueursPasseAvantLeNombreDEchanges() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "bidon", 1, 100, -1, true, false),
                offre(2, "vrai", 1, 100, -1, true, false)),
                Map.of("bidon", new Marche.Stat(1, 500), "vrai", new Marche.Stat(3, 3)), id -> id);
        assertEquals(List.of("vrai", "bidon"), lignes.stream().map(Marche.Ligne::identite).toList());
    }

    @Test
    void sansEchangeLePlusDeShopsPasseDevant() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "b", 1, 100, -1, true, false),
                offre(2, "a", 1, 100, -1, true, false),
                offre(3, "a", 1, 90, -1, true, false)), Map.of(), id -> id);
        assertEquals(List.of("a", "b"), lignes.stream().map(Marche.Ligne::identite).toList());
    }

    /** À égalité, l'ordre suit le nom que voit le joueur, pas la clé interne de l'objet. */
    @Test
    void aEgaliteParNom() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "exact|minecraft:apple|1", 1, 100, -1, true, false),
                offre(2, "exact|minecraft:zombie|2", 1, 100, -1, true, false)), Map.of(),
                id -> id.contains("zombie") ? "Abricot" : "Zèbre");
        assertEquals(List.of("exact|minecraft:zombie|2", "exact|minecraft:apple|1"),
                lignes.stream().map(Marche.Ligne::identite).toList());
    }

    @Test
    void unObjetQuePersonneNeVendNiNeRacheteNestPasListe() {
        List<Marche.Ligne> lignes = Marche.classer(List.of(offre(1, "x", 1, 100, -1, false, false)), Map.of(), id -> id);
        assertEquals(1, lignes.size());
        assertNull(lignes.getFirst().meilleureVente());
        assertNull(lignes.getFirst().meilleurRachat());
    }

    @Test
    void lePrixALUniteSeCompareSansArrondi() {
        // 3 pour 100 (33,33) contre 1 pour 34 : le lot de 3 est moins cher à l'unité
        List<Marche.Ligne> lignes = Marche.classer(List.of(
                offre(1, "o", 3, 100, -1, true, false),
                offre(2, "o", 1, 34, -1, true, false)), Map.of(), id -> id);
        assertEquals(1L, lignes.getFirst().meilleureVente());
    }
}
