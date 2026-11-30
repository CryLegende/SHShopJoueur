package org.Cry_Legende.sHShopJoueur.etiquette;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Coupure des noms sur l'étiquette : deux lignes au plus, sans jamais déborder de la face du coffre. */
class MiseEnPageTest {

    static final Largeurs LARGEURS = AssetsTest.LARGEURS;
    /** Coffre simple : 96 pixels à l'échelle 0,34, l'icône et son espace prennent 13 pixels sur la première ligne. */
    static final MiseEnPage MISE_EN_PAGE = new MiseEnPage(LARGEURS, 96, 0.34, 0.26, 13);

    static List<Segment> blanc(String texte) {
        return List.of(new Segment(texte, "white", false));
    }

    static String texte(List<Segment> ligne) {
        StringBuilder s = new StringBuilder();
        ligne.forEach(seg -> s.append(seg.texte()));
        return s.toString();
    }

    /**
     * Un prix élevé (« Rachète 15 000 000 ») plus large que le nom : le texte rapetisse jusqu'à ce que la ligne du prix
     * tienne aussi, sinon son dernier chiffre passe à la ligne (seule la visée, plus large, le remettait en place).
     */
    @Test
    void unPrixLongTientSurSaLigne() {
        int prix = LARGEURS.largeur("Rachète 15 000 000", false);
        assertTrue(prix > 96, "le prix doit dépasser la largeur d'un coffre simple pour que l'essai serve : " + prix);
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Livre héroïque"), prix);
        assertTrue(r.largeurMax() >= prix, r.largeurMax() + " < " + prix);
        assertTrue(r.echelle() < 0.34, String.valueOf(r.echelle()));
        sansDebordement(r);
    }

    @Test
    void unNomCourtTientSurUneLigne() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Terre ×64"));
        assertEquals(1, r.lignes().size());
        assertEquals("Terre ×64", texte(r.lignes().getFirst()));
        assertEquals(0.34, r.echelle(), 1e-9);
    }

    static void sansDebordement(MiseEnPage.Resultat r) {
        assertTrue(r.lignes().size() <= 2, r.lignes().toString());
        for (int i = 0; i < r.lignes().size(); i++) {
            int largeur = LARGEURS.largeur(texte(r.lignes().get(i)), false) + (i == 0 ? 13 : 0);
            assertTrue(largeur <= r.largeurMax(), "ligne " + i + " : " + largeur + " > " + r.largeurMax());
        }
    }

    /** Ce que l'étiquette montre pour ce livre : son enchantement, sur deux lignes, un peu plus petit. */
    @Test
    void unNomLongPasseSurDeuxLignesSansDeborder() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Protection contre les projectiles IV"));
        sansDebordement(r);
        assertEquals(2, r.lignes().size());
        String tout = texte(r.lignes().get(0)) + " " + texte(r.lignes().get(1));
        assertEquals("Protection contre les projectiles IV", tout);
        assertTrue(r.echelle() < 0.34, "échelle " + r.echelle());
    }

    /** Review Focus du plan : 2 lignes, plus petit, puis « … », sans jamais déborder de la face du coffre. */
    @Test
    void leNomCompletDuLivreFinitParDesPointsSansDeborder() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Livre enchanté Protection contre les projectiles IV"));
        sansDebordement(r);
        assertEquals(2, r.lignes().size());
        assertTrue(texte(r.lignes().get(1)).endsWith("…"), texte(r.lignes().get(1)));
    }

    @Test
    void unNomTropLongRetrecitPuisFinitParDesPoints() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc(
                "Épée légendaire forgée dans les flammes éternelles du grand dragon de l'Est lointain"));
        assertEquals(2, r.lignes().size());
        assertEquals(0.26, r.echelle(), 1e-9);
        assertTrue(texte(r.lignes().get(1)).endsWith("…"), texte(r.lignes().get(1)));
        assertTrue(LARGEURS.largeur(texte(r.lignes().get(1)), false) <= r.largeurMax());
    }

    @Test
    void unNombreNeSeCoupeJamais() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Chèque de 100 000 SHCoins à encaisser"));
        for (List<Segment> ligne : r.lignes()) {
            String t = texte(ligne);
            assertTrue(!t.endsWith("100") && !t.startsWith("000"), r.lignes().toString());
        }
    }

    /** Un nom de plugin écrit « 100 000 » avec une espace ordinaire : le nombre reste entier quand même (vu en jeu). */
    @Test
    void unNombreAvecUneEspaceOrdinaireNeSeCoupePasNonPlus() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(blanc("Chèque de 100 000 SHCoins"));
        for (List<Segment> ligne : r.lignes()) {
            String t = texte(ligne);
            assertTrue(!t.endsWith("100") && !t.startsWith("000"), r.lignes().toString());
        }
    }

    @Test
    void lesCouleursEtLeGrasSuiventLesMots() {
        MiseEnPage.Resultat r = MISE_EN_PAGE.disposer(List.of(new Segment("Spawner à ", "white", false),
                new Segment("Squelette", "yellow", true)));
        List<Segment> toutes = r.lignes().stream().flatMap(List::stream).toList();
        assertTrue(toutes.stream().anyMatch(s -> s.texte().contains("Squelette") && s.couleur().equals("yellow") && s.gras()));
        assertTrue(toutes.stream().anyMatch(s -> s.texte().contains("Spawner") && s.couleur().equals("white")));
    }
}
