package org.Cry_Legende.sHShopJoueur.stock;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;

/**
 * Octets d'une réserve en base : « SHR » et la version 1, le nombre de variantes, la quantité de chacune, puis leurs
 * exemplaires (un objet chacun) au format du serveur, que le jeu remet à jour après une mise à jour. L'ancien stock
 * (un inventaire au format du serveur, qui commence par sa propre version) ne commence jamais par « SHR ».
 */
final class FormatReserve {

    private static final byte[] ENTETE = {'S', 'H', 'R', 1};
    /** Version des paquets d'objets du serveur (ItemStack.serializeItemsAsBytes) dont la forme est connue ici. */
    private static final byte VERSION_OBJETS = 1;

    /** Ce qu'une réserve contient : les quantités et les octets des exemplaires, dans le même ordre. */
    record Lu(int[] quantites, byte[] exemplaires) {
    }

    private FormatReserve() {
    }

    static boolean estReserve(byte[] octets) {
        if (octets == null || octets.length < ENTETE.length) {
            return false;
        }
        for (int i = 0; i < ENTETE.length; i++) {
            if (octets[i] != ENTETE[i]) {
                return false;
            }
        }
        return true;
    }

    static byte[] ecrire(int[] quantites, byte[] exemplaires) {
        ByteBuffer tampon = ByteBuffer.allocate(ENTETE.length + 4 + quantites.length * 4 + exemplaires.length);
        tampon.put(ENTETE).putInt(quantites.length);
        for (int q : quantites) {
            tampon.putInt(q);
        }
        return tampon.put(exemplaires).array();
    }

    /**
     * Vérifie la forme d'un paquet d'objets du serveur (nombre d'objets, longueur de chacun) avant de le lui donner : une
     * longueur abîmée lui ferait demander un tableau de la taille de la mémoire. Une autre version que celle connue ici est
     * laissée au serveur.
     */
    static void verifierObjets(byte[] octets) {
        ByteBuffer tampon = ByteBuffer.wrap(octets);
        try {
            if (tampon.get() != VERSION_OBJETS) {
                return;
            }
            int n = tampon.getInt();
            if (n < 0 || n > tampon.remaining() / 4) {
                throw new IllegalArgumentException("nombre d'objets illisible : " + n);
            }
            for (int i = 0; i < n; i++) {
                int longueur = tampon.getInt();
                if (longueur < 0 || longueur > tampon.remaining()) {
                    throw new IllegalArgumentException("objet " + (i + 1) + " sur " + n + " coupé");
                }
                tampon.position(tampon.position() + longueur);
            }
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("objets coupés", e);
        }
    }

    static Lu lire(byte[] octets) {
        if (!estReserve(octets)) {
            throw new IllegalArgumentException("pas une réserve");
        }
        try {
            ByteBuffer tampon = ByteBuffer.wrap(octets, ENTETE.length, octets.length - ENTETE.length);
            int n = tampon.getInt();
            if (n < 0 || n > tampon.remaining() / 4) {
                throw new IllegalArgumentException("nombre de variantes illisible : " + n);
            }
            int[] quantites = new int[n];
            for (int i = 0; i < n; i++) {
                quantites[i] = tampon.getInt();
                if (quantites[i] < 0) {
                    throw new IllegalArgumentException("quantité négative : " + quantites[i]);
                }
            }
            byte[] exemplaires = new byte[tampon.remaining()];
            tampon.get(exemplaires);
            if (n > 0 && exemplaires.length == 0) {
                throw new IllegalArgumentException("exemplaires absents");
            }
            return new Lu(quantites, exemplaires);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("réserve coupée", e);
        }
    }
}
