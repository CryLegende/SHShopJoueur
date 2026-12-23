package org.Cry_Legende.sHShopJoueur.stock;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Des contenus lus en base en octets et décodés une seule fois, à la première demande. Les octets restent gardés tant que le
 * contenu n'a pas été décodé en entier : un contenu abîmé est « illisible » à chaque demande, jamais remplacé par un contenu
 * vide, et son erreur n'est signalée qu'une fois. Sûr depuis plusieurs fils.
 */
final class Contenus<T> {

    /** Décode ces octets (null : rien en base) ; lève une exception s'ils sont abîmés. */
    interface Decodeur<T> {
        T decoder(byte[] octets);
    }

    private final Map<Long, byte[]> bruts = new ConcurrentHashMap<>();
    private final Map<Long, T> decodes = new ConcurrentHashMap<>();
    private final Set<Long> illisibles = ConcurrentHashMap.newKeySet();

    void garder(Map<Long, byte[]> contenus) {
        this.bruts.putAll(contenus);
    }

    /**
     * Le contenu décodé, ou null s'il est illisible ; « signaler » reçoit l'erreur la première fois. « decodeur » tourne sous
     * un verrou : il ne prend jamais celui d'un shop.
     */
    T lire(long id, Decodeur<T> decodeur, Consumer<Throwable> signaler) {
        T deja = this.decodes.get(id);
        if (deja != null || this.illisibles.contains(id)) {
            return deja;
        }
        Throwable[] erreur = new Throwable[1];
        T lu = this.decodes.computeIfAbsent(id, cle -> {
            T decode;
            try {
                decode = decodeur.decoder(this.bruts.get(cle));
            } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) {
                erreur[0] = e;
                return null;
            }
            this.bruts.remove(cle);
            return decode;
        });
        // signalé une fois sorti du verrou de la table
        if (erreur[0] != null && this.illisibles.add(id)) {
            signaler.accept(erreur[0]);
        }
        return lu;
    }

    /** Le contenu s'il a déjà été décodé, sinon null (illisible compris). */
    T dejaLu(long id) {
        return this.decodes.get(id);
    }

    Collection<T> dejaLus() {
        return this.decodes.values();
    }

    int nombreIllisibles() {
        return this.illisibles.size();
    }

    void oublier(long id) {
        this.decodes.remove(id);
        this.bruts.remove(id);
        this.illisibles.remove(id);
    }
}
