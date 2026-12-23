package org.Cry_Legende.sHShopJoueur.boutique;

import java.util.Arrays;
import java.util.stream.LongStream;

/**
 * Les chunks d'un monde qui portent au moins un shop, en une table de nombres remplacée à chaque changement. La question se
 * pose à chaque entonnoir du serveur et à chaque regard : elle ne prend ni verrou, ni mémoire, ni nom de monde à comparer.
 */
public final class ChunksDuMonde {

    /** Case libre : aucun chunk n'a ce numéro, les coordonnées du jeu s'arrêtent bien avant. */
    private static final long LIBRE = Long.MIN_VALUE;

    /** Chaque chunk est dans la première case libre à partir de sa case de départ. Taille : une puissance de 2, à moitié pleine au plus. */
    private volatile long[] cases = {LIBRE, LIBRE};

    private static long cle(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    /** Les bits du haut du produit : toute la clé y compte, les îles alignées sur une grille ne tombent pas dans la même case. */
    private static int depart(long cle, int taille) {
        return (int) (cle * 0x9E3779B97F4A7C15L >>> Long.numberOfLeadingZeros(taille - 1));
    }

    /** Vrai si un shop a un bloc dans ce chunk (coordonnées de chunk). */
    public boolean contient(int x, int z) {
        long[] table = this.cases;
        long cle = cle(x, z);
        int i = depart(cle, table.length);
        while (table[i] != LIBRE) {
            if (table[i] == cle) {
                return true;
            }
            i = i + 1 & table.length - 1;
        }
        return false;
    }

    /** Note si ce chunk porte un shop. La table se refait seulement quand la réponse change : premier shop d'un chunk, ou dernier retiré. */
    synchronized void noter(int x, int z, boolean porte) {
        if (contient(x, z) == porte) {
            return;
        }
        long cle = cle(x, z);
        LongStream autres = Arrays.stream(this.cases).filter(c -> c != LIBRE && c != cle);
        long[] cles = (porte ? LongStream.concat(autres, LongStream.of(cle)) : autres).toArray();
        long[] table = new long[Integer.highestOneBit(Math.max(1, cles.length)) * 4];
        Arrays.fill(table, LIBRE);
        for (long c : cles) {
            int i = depart(c, table.length);
            while (table[i] != LIBRE) {
                i = i + 1 & table.length - 1;
            }
            table[i] = c;
        }
        this.cases = table;
    }
}
