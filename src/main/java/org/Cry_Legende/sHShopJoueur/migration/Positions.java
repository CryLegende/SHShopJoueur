package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Pancartes à convertir, rangées par chunk (un chunk se charge une fois pour toutes ses pancartes). */
public final class Positions {

    public record Chunk(String monde, int cx, int cz) {
    }

    private Positions() {
    }

    public static Map<Chunk, List<CleBloc>> parChunk(Collection<CleBloc> pancartes) {
        Map<Chunk, List<CleBloc>> parChunk = new LinkedHashMap<>();
        for (CleBloc p : pancartes) {
            parChunk.computeIfAbsent(new Chunk(p.monde(), p.x() >> 4, p.z() >> 4), c -> new ArrayList<>()).add(p);
        }
        return parChunk;
    }

    /** Fichier de positions (scan des régions) : « monde x y z » par ligne ; lignes vides, # et illisibles ignorées. */
    public static List<CleBloc> lire(Stream<String> lignes) {
        List<CleBloc> positions = new ArrayList<>();
        lignes.forEach(ligne -> {
            String[] mots = ligne.trim().split("\\s+");
            if (mots.length != 4 || mots[0].startsWith("#")) {
                return;
            }
            try {
                positions.add(new CleBloc(mots[0], Integer.parseInt(mots[1]), Integer.parseInt(mots[2]), Integer.parseInt(mots[3])));
            } catch (NumberFormatException e) {
                // ligne illisible : ignorée
            }
        });
        return positions;
    }
}
