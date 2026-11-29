package org.Cry_Legende.sHShopJoueur.etiquette;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le texte d'une étiquette : toujours 6 lignes (un mur de shops reste aligné), la visée en ajoute au-dessus. */
class CompositionTest {

    static final Composition.Textes TEXTES = new Composition.Textes("&aVend", "&bRachète", "&cRupture", "&6Plein",
            "&6Plus de SHCoins", "&7En pause",
            List.of("&fShop de {proprietaire}", "&7En stock &f{stock}", "&eClic droit &7menu, &eaccroupi &7achat direct"),
            "&8{unitaire} l'unité");

    static final Settings.Niveau NIVEAU_3 = new Settings.Niveau(3, 3, 3_000_000, "aqua");

    static String texte(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    static Composition.Contenu terre(Composition.Cote vente, Composition.Cote rachat) {
        return new Composition.Contenu(NIVEAU_3, 6, null, List.of(List.of(new Segment("Terre ×64", "white", false))),
                vente, rachat);
    }

    @Test
    void sixLignesJaugeNomEtPrix() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.OUVERT, 100_000),
                new Composition.Cote(EtatShop.OUVERT, 50_000)), TEXTES));
        String[] lignes = t.split("\n", -1);
        assertEquals(6, lignes.length, t);
        assertEquals("●●●       ○○○", lignes[0]);
        assertEquals("Terre ×64", lignes[2].trim());
        assertEquals("Vend 1 000", lignes[4]);
        assertEquals("Rachète 500", lignes[5]);
    }

    @Test
    void lEtatRemplaceLePrixDuCoteConcerne() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.RUPTURE, 100_000),
                new Composition.Cote(EtatShop.SANS_ARGENT, 50_000)), TEXTES));
        String[] lignes = t.split("\n", -1);
        assertEquals("Rupture", lignes[4]);
        assertEquals("Plus de SHCoins", lignes[5]);
    }

    @Test
    void unSeulCoteGardeLaHauteur() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.OUVERT, 100_000),
                new Composition.Cote(EtatShop.ABSENT, -1)), TEXTES));
        assertEquals(6, t.split("\n", -1).length, t);
    }

    @Test
    void enPauseUneSeuleLigne() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.PAUSE, 100_000),
                new Composition.Cote(EtatShop.PAUSE, 50_000)), TEXTES));
        String[] lignes = t.split("\n", -1);
        assertEquals("En pause", lignes[4]);
        assertEquals(6, lignes.length);
    }

    @Test
    void laViseeAjouteDesLignesAuDessus() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.OUVERT, 100_000), new Composition.Cote(EtatShop.ABSENT, -1));
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 1_563, -1), TEXTES));
        String[] lignes = t.split("\n", -1);
        assertTrue(lignes.length > 6, t);
        assertEquals("Shop de Monfleur", lignes[0]);
        assertTrue(t.contains("1 500"), t);
        assertTrue(t.contains("15,63 l'unité"), t);
        assertTrue(t.endsWith(texte(Composition.etiquette(c, TEXTES))), t);
    }
}
