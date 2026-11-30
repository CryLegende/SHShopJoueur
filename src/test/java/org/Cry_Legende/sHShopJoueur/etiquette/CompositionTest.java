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
            "&6Plus de SHCoins", "&7En pause", "&6Rachat terminé",
            new Composition.Visee("&fShop de {proprietaire}", "&7En stock &f{stock}", "&7Rachète encore &f{rachats}",
                    "&7Rachète encore &f{rachats}", java.util.Map.of("place", "place dans la réserve", "argent", "SHCoins du propriétaire"), List.of("&eClic droit &7menu", "&eAccroupi &7achat direct")),
            new Composition.Visee("&6Votre shop", "&7Stock &f{stock}&8/&f{capacite}", "&7Rachète encore &f{rachats} &8({cause})",
                    "&7Rachète encore &f{rachats} &8(limite {limite})", java.util.Map.of("place", "place dans la réserve", "argent", "vos SHCoins"), List.of("&eClic droit &7stock", "&eAccroupi &7réglages")),
            "&6Shop de {proprietaire} &8(gérant)", "&8{unitaire} l'unité",
            List.of("&6Coffre boutique", "&7Clic droit pour le préparer"));

    static final Settings.Niveau NIVEAU_3 = new Settings.Niveau(3, 1728, 3_000_000, "aqua");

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

    /** Hors de l'île, pas de points de niveau : la ligne reste (même hauteur que les étiquettes voisines), vide. */
    @Test
    void sansJaugeLaPremiereLigneEstVide() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.OUVERT, 100_000),
                new Composition.Cote(EtatShop.OUVERT, 50_000)), TEXTES, false));
        String[] lignes = t.split("\n", -1);
        assertEquals(6, lignes.length, t);
        assertEquals("", lignes[0].trim());
        assertTrue(!t.contains("●") && !t.contains("○"), t);
        assertEquals("Vend 1 000", lignes[4].replace(' ', ' '));
    }

    @Test
    void laViseeDUnVisiteurNAPasDeJauge() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.OUVERT, 100_000), new Composition.Cote(EtatShop.ABSENT, -1));
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 1_728, -1, -1, 1_563, -1,
                Composition.Role.CLIENT, null), TEXTES, false));
        assertTrue(!t.contains("●") && !t.contains("○"), t);
        assertTrue(t.endsWith(texte(Composition.etiquette(c, TEXTES, false))), t);
    }

    @Test
    void unCoffrePoseVuDeLExterieurNAPasDeJauge() {
        String t = texte(Composition.attente(NIVEAU_3, 6, TEXTES, false));
        assertEquals(6, t.split("\n", -1).length, t);
        assertTrue(!t.contains("●") && !t.contains("○"), t);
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
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 1_728, -1, -1, 1_563, -1,
                Composition.Role.CLIENT, null), TEXTES));
        String[] lignes = t.split("\n", -1);
        assertTrue(lignes.length > 6, t);
        assertEquals("Shop de Monfleur", lignes[0]);
        assertTrue(t.contains("1 500"), t);
        assertTrue(t.contains("15,63 l'unité"), t);
        assertTrue(t.endsWith(texte(Composition.etiquette(c, TEXTES))), t);
    }

    /** Un shop qui rachète seulement : le client voit ce qu'il rachète encore, pas le stock. */
    @Test
    void unShopDeRachatMontreCeQuIlRacheteEncore() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.ABSENT, -1), new Composition.Cote(EtatShop.OUVERT, 50_000));
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", -1, 1_728, 320, 500, -1, 781,
                Composition.Role.CLIENT, null), TEXTES)).replace('\u00a0', ' ');
        assertTrue(t.contains("Rachète encore 320"), t);
        assertTrue(!t.contains("En stock") && !t.contains("limite"), t);
    }

    /** Le propriétaire voit son stock sur sa capacité, ce qu'il rachète encore et sa limite, et quoi cliquer pour gérer. */
    @Test
    void laViseeDuProprietaire() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.OUVERT, 100_000), new Composition.Cote(EtatShop.OUVERT, 50_000));
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 1_728, 228, 500, 1_563, 781,
                Composition.Role.PROPRIETAIRE, "limite"), TEXTES)).replace('\u00a0', ' ');
        String[] lignes = t.split("\n", -1);
        assertEquals("Votre shop", lignes[0]);
        assertTrue(t.contains("Stock 1 500/1 728"), t);
        assertTrue(t.contains("Rachète encore 228 (limite 500)"), t);
        assertTrue(t.contains("Clic droit stock") && t.contains("Accroupi réglages"), t);
        assertTrue(!t.contains("menu"), t);
    }

    /** « Rachète encore 34 (sans limite) » trompait : le propriétaire voit ce qui arrête vraiment le rachat. */
    @Test
    void leProprietaireVoitCeQuiArreteLeRachat() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.ABSENT, -1), new Composition.Cote(EtatShop.OUVERT, 50_000));
        String argent = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 3_456, 34, -1, -1, 781,
                Composition.Role.PROPRIETAIRE, "argent"), TEXTES)).replace(' ', ' ');
        assertTrue(argent.contains("Rachète encore 34 (vos SHCoins)"), argent);
        assertTrue(!argent.contains("sans limite"), argent);
        String place = texte(Composition.visee(c, new Composition.Details("Monfleur", 3_422, 3_456, 34, -1, -1, 781,
                Composition.Role.PROPRIETAIRE, "place"), TEXTES)).replace(' ', ' ');
        assertTrue(place.contains("Rachète encore 34 (place dans la réserve)"), place);
    }

    /** Un membre de l'île qui gère le shop voit à qui il est. */
    @Test
    void unMembreGerantVoitLeProprietaire() {
        Composition.Contenu c = terre(new Composition.Cote(EtatShop.OUVERT, 100_000), new Composition.Cote(EtatShop.ABSENT, -1));
        String t = texte(Composition.visee(c, new Composition.Details("Monfleur", 1_500, 1_728, -1, -1, -1, -1,
                Composition.Role.MEMBRE, null), TEXTES));
        assertEquals("Shop de Monfleur (gérant)", t.split("\n", -1)[0]);
        assertTrue(!t.contains("Rachète"), t);
    }

    @Test
    void limiteDeRachatAtteinte() {
        String t = texte(Composition.etiquette(terre(new Composition.Cote(EtatShop.ABSENT, -1),
                new Composition.Cote(EtatShop.LIMITE, 50_000)), TEXTES));
        assertEquals("Rachat terminé", t.split("\n", -1)[4]);
    }

    /** Un Coffre boutique posé mais pas encore réglé : sa jauge, son nom et quoi faire, sur 6 lignes comme un shop. */
    @Test
    void coffrePoseMaisPasEncoreRegle() {
        String t = texte(Composition.attente(NIVEAU_3, 6, TEXTES));
        String[] lignes = t.split("\n", -1);
        assertEquals(6, lignes.length, t);
        assertEquals("●●●       ○○○", lignes[0]);
        assertEquals("Coffre boutique", lignes[2]);
        assertEquals("Clic droit pour le préparer", lignes[3]);
    }
}
