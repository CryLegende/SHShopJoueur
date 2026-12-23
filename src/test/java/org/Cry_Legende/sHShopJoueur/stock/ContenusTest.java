package org.Cry_Legende.sHShopJoueur.stock;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Une réserve abîmée en base ne devient jamais une réserve vide : l'ancienne erreur l'enregistrait par-dessus la vraie à la
 * demande suivante.
 */
class ContenusTest {

    /** Une réserve de 40 objets puis 2, telle qu'elle est en base (les exemplaires n'ont pas à être de vrais objets ici). */
    static final byte[] BONNE = FormatReserve.ecrire(new int[]{40, 2}, paquet(new byte[]{7, 7, 7}, new byte[]{9}));

    static byte[] paquet(byte[]... objets) {
        java.nio.ByteBuffer t = java.nio.ByteBuffer.allocate(5 + Arrays.stream(objets).mapToInt(o -> 4 + o.length).sum());
        t.put((byte) 1).putInt(objets.length);
        for (byte[] objet : objets) {
            t.putInt(objet.length).put(objet);
        }
        return t.array();
    }

    /** Décode comme Stock.depuis, sans le jeu : le nombre d'objets, 0 quand il n'y a rien en base. */
    static Integer decoder(byte[] octets) {
        if (octets == null) {
            return 0;
        }
        FormatReserve.Lu lu = FormatReserve.lire(octets);
        FormatReserve.verifierObjets(lu.exemplaires());
        return Arrays.stream(lu.quantites()).sum();
    }

    @Test
    void uneReserveAbimeeResteIllisibleAChaqueDemande() {
        byte[] abimee = Arrays.copyOf(BONNE, BONNE.length - 3);
        Contenus<Integer> contenus = new Contenus<>();
        contenus.garder(Map.of(1L, abimee, 2L, BONNE));
        List<Throwable> signales = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            assertNull(contenus.lire(1, ContenusTest::decoder, signales::add), "jamais une réserve vide à sa place");
        }
        assertNull(contenus.dejaLu(1), "rien à enregistrer en base");
        assertEquals(1, signales.size(), "signalée une seule fois");
        assertEquals(1, contenus.nombreIllisibles());
        assertEquals(42, contenus.lire(2, ContenusTest::decoder, signales::add), "les autres shops n'en souffrent pas");
        assertEquals(1, signales.size());
    }

    /** Les octets restent là tant que la lecture n'a pas réussi : une erreur passagère du décodeur ne coûte rien. */
    @Test
    void lesOctetsRestentTantQueLaLectureNAPasReussi() {
        Contenus<Integer> contenus = new Contenus<>();
        contenus.garder(Map.of(1L, BONNE));
        assertNull(contenus.lire(1, octets -> {
            throw new IllegalStateException("panne");
        }, e -> { }));
        contenus.oublier(1);
        contenus.garder(Map.of(1L, BONNE));
        assertEquals(42, contenus.lire(1, ContenusTest::decoder, e -> { }));
        assertEquals(0, contenus.nombreIllisibles());
    }

    @Test
    void unShopSansRienEnBaseCommenceVide() {
        Contenus<Integer> contenus = new Contenus<>();
        assertEquals(0, contenus.lire(5, ContenusTest::decoder, e -> { }));
        assertEquals(0, contenus.dejaLu(5));
    }

    /** Décodée une seule fois, même demandée par plusieurs fils à la fois (vérification du démarrage et étiquettes). */
    @Test
    void uneReserveEstDecodeeUneFois() throws Exception {
        Contenus<Integer> contenus = new Contenus<>();
        contenus.garder(Map.of(1L, BONNE));
        java.util.concurrent.atomic.AtomicInteger lectures = new java.util.concurrent.atomic.AtomicInteger();
        try (var fils = java.util.concurrent.Executors.newFixedThreadPool(8)) {
            List<java.util.concurrent.Future<Integer>> demandes = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                demandes.add(fils.submit(() -> contenus.lire(1, octets -> {
                    lectures.incrementAndGet();
                    return decoder(octets);
                }, e -> { })));
            }
            for (var demande : demandes) {
                assertEquals(42, demande.get());
            }
        }
        assertEquals(1, lectures.get());
    }

    /** Longueurs et nombres abîmés : refusés avant que le serveur ne demande des tableaux de la taille de la mémoire. */
    @Test
    void desLongueursAbimeesSontRefusees() {
        byte[] bon = paquet(new byte[]{1, 2, 3});
        FormatReserve.verifierObjets(bon);
        byte[] nombreFou = bon.clone();
        nombreFou[1] = 0x7f;
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.verifierObjets(nombreFou));
        byte[] longueurFolle = bon.clone();
        longueurFolle[5] = 0x7f;
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.verifierObjets(longueurFolle));
        byte[] negative = bon.clone();
        negative[5] = (byte) 0xff;
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.verifierObjets(negative));
        assertThrows(IllegalArgumentException.class, () -> FormatReserve.verifierObjets(Arrays.copyOf(bon, 3)));
        // une version future du format appartient au serveur
        byte[] future = nombreFou.clone();
        future[0] = 2;
        FormatReserve.verifierObjets(future);
    }
}
