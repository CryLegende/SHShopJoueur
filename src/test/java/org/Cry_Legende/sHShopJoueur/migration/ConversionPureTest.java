package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

    /**
     * Le contenu du coffre : les objets du shop gardent leur case dans le stock (les deux moitiés d'un double l'une après
     * l'autre), les autres vont aux objets à récupérer du propriétaire.
     */
    @Test
    void leCoffrePartageEntreStockEtRetours() {
        List<String> cases = new ArrayList<>(Arrays.asList(new String[54]));
        cases.set(0, "terre");
        cases.set(5, "pierre");
        cases.set(30, "terre");
        Repartition.Resultat<String> r = Repartition.repartir(cases, "terre"::equals, 54);
        assertEquals(54, r.stock().size());
        assertEquals("terre", r.stock().get(0));
        assertNull(r.stock().get(5));
        assertEquals("terre", r.stock().get(30));
        assertEquals(List.of("pierre"), r.retours());
    }

    /** Un coffre plus grand que le stock (ne devrait pas arriver) : rien n'est jeté, le surplus du shop va aux retours. */
    @Test
    void rienNeSePerdQuandLeStockEstPlusPetit() {
        List<String> cases = new ArrayList<>(Arrays.asList(new String[54]));
        cases.set(40, "terre");
        Repartition.Resultat<String> r = Repartition.repartir(cases, "terre"::equals, 27);
        assertEquals(27, r.stock().size());
        assertEquals(List.of("terre"), r.retours());
    }

    @Test
    void laFaceDeLEtiquette() {
        assertEquals(BlockFace.EAST, Faces.etiquette(BlockFace.EAST, BlockFace.NORTH));
        // pancarte posée sur le dessus : la face avant du coffre
        assertEquals(BlockFace.NORTH, Faces.etiquette(BlockFace.UP, BlockFace.NORTH));
        assertEquals(BlockFace.NORTH, Faces.etiquette(null, BlockFace.NORTH));
        // tonneau tourné vers le haut et pancarte au sol de travers : la direction cardinale la plus proche
        assertEquals(BlockFace.SOUTH, Faces.etiquette(BlockFace.SOUTH_SOUTH_WEST, BlockFace.UP));
        assertEquals(BlockFace.SOUTH, Faces.etiquette(null, BlockFace.UP));
    }
}
