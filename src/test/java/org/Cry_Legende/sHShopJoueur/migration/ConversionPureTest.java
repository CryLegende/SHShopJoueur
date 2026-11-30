package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Ce que la conversion calcule sans le serveur : chunks à charger, partage du coffre, face de l'étiquette. */
class ConversionPureTest {

    @Test
    void lesPancartesRangeesParChunk() {
        CleBloc a = new CleBloc("SuperiorWorld", 2387, 100, 18);
        CleBloc b = new CleBloc("SuperiorWorld", 2390, 64, 30);
        CleBloc c = new CleBloc("SuperiorWorld", -1, 64, -1);
        Map<Positions.Chunk, List<CleBloc>> parChunk = Positions.parChunk(List.of(a, b, c));
        assertEquals(List.of(a, b), parChunk.get(new Positions.Chunk("SuperiorWorld", 149, 1)));
        assertEquals(List.of(c), parChunk.get(new Positions.Chunk("SuperiorWorld", -1, -1)));
        assertEquals(2, parChunk.size());
    }

    /**
     * Une pancarte au bord d'un chunk peut être contre un coffre du chunk voisin (et un coffre double à cheval sur deux
     * chunks) : ces chunks-là se chargent avant de lire le coffre, et eux seulement.
     */
    @Test
    void lesChunksAutourDUnBloc() {
        assertEquals(java.util.Set.of(new Positions.Chunk("w", 0, 0)), Positions.chunksAutour("w", 5, 9));
        assertEquals(java.util.Set.of(new Positions.Chunk("w", 0, 0), new Positions.Chunk("w", 1, 0)), Positions.chunksAutour("w", 15, 9));
        assertEquals(java.util.Set.of(new Positions.Chunk("w", 0, 0), new Positions.Chunk("w", -1, 0), new Positions.Chunk("w", 0, -1)),
                Positions.chunksAutour("w", 0, 0));
        assertEquals(java.util.Set.of(new Positions.Chunk("w", 124, 124), new Positions.Chunk("w", 124, 125)),
                Positions.chunksAutour("w", 1990, 1999));
    }

    /** Le rapport se nomme par rapport au dossier du serveur, que le dossier du plugin soit relatif ou absolu. */
    @Test
    void leCheminDuRapport() {
        java.nio.file.Path racine = java.nio.file.Path.of("").toAbsolutePath();
        assertEquals(java.nio.file.Path.of("plugins", "SHShopJoueur", "migration", "r.txt").toString(),
                AnnoncesMigration.cheminAffiche(java.nio.file.Path.of("plugins", "SHShopJoueur", "migration", "r.txt")));
        assertEquals(java.nio.file.Path.of("plugins", "x.txt").toString(),
                AnnoncesMigration.cheminAffiche(racine.resolve("plugins").resolve("x.txt")));
    }

    /** Fichier de positions sorti du scan des régions : « monde x y z » par ligne, lignes vides et # ignorées. */
    @Test
    void lesPositionsDuScan() {
        List<CleBloc> lues = Positions.lire(Stream.of("SuperiorWorld 1 64 -2", "", "# commentaire", "SuperiorWorld -15583 115 -33576",
                "illisible"));
        assertEquals(List.of(new CleBloc("SuperiorWorld", 1, 64, -2), new CleBloc("SuperiorWorld", -15583, 115, -33576)), lues);
    }

    private record Objet(String nom, int n) {
    }

    private static Repartition.Resultat<Objet> repartir(List<Objet> cases, int capacite) {
        return Repartition.repartir(cases, o -> o.nom().equals("terre"), capacite, Objet::n, (o, n) -> new Objet(o.nom(), n));
    }

    /**
     * Le contenu du coffre : les objets du shop vont à la réserve (les deux moitiés d'un double l'une après l'autre), les
     * autres aux objets à récupérer du propriétaire.
     */
    @Test
    void leCoffrePartageEntreReserveEtRetours() {
        List<Objet> cases = new ArrayList<>(Arrays.asList(new Objet[54]));
        cases.set(0, new Objet("terre", 64));
        cases.set(5, new Objet("pierre", 10));
        cases.set(30, new Objet("terre", 20));
        Repartition.Resultat<Objet> r = repartir(cases, 3456);
        assertEquals(List.of(new Objet("terre", 64), new Objet("terre", 20)), r.stock());
        assertEquals(List.of(new Objet("pierre", 10)), r.retours());
    }

    /** Plus d'objets du shop que la réserve n'en contient (piles de 99) : le surplus va aux retours, rien n'est jeté. */
    @Test
    void leSurplusDeLaReserveVaAuxRetours() {
        Repartition.Resultat<Objet> r = repartir(List.of(new Objet("terre", 99), new Objet("terre", 99), new Objet("terre", 5)), 150);
        assertEquals(List.of(new Objet("terre", 99), new Objet("terre", 51)), r.stock());
        assertEquals(List.of(new Objet("terre", 48), new Objet("terre", 5)), r.retours());
    }

    /** Un coffre double plein de piles de 64 tient tout entier dans une réserve de niveau IV. */
    @Test
    void unCoffreDoublePleinTientDansLeNiveauQuatre() {
        List<Objet> cases = new ArrayList<>();
        for (int i = 0; i < 54; i++) {
            cases.add(new Objet("terre", 64));
        }
        Repartition.Resultat<Objet> r = repartir(cases, 3456);
        assertEquals(54, r.stock().size());
        assertEquals(List.of(), r.retours());
    }
}
