package org.Cry_Legende.sHShopJoueur.coffre;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Réglages d'un shop gardés dans le Coffre boutique ramassé : l'objet, le lot et les deux prix (-1 = ce côté est
 * fermé). Reposé ailleurs, le coffre rouvre le même shop sans redemander.
 */
public record ReglagesSauves(byte[] objet, int lot, long prixVente, long prixRachat) {

    private static final int VERSION = 1;

    public byte[] ecrire() {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (DataOutputStream d = new DataOutputStream(sortie)) {
            d.writeByte(VERSION);
            d.writeInt(this.objet.length);
            d.write(this.objet);
            d.writeInt(this.lot);
            d.writeLong(this.prixVente);
            d.writeLong(this.prixRachat);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return sortie.toByteArray();
    }

    /** Relit des réglages ; null si les octets sont absents ou illisibles. */
    public static ReglagesSauves lire(byte[] octets) {
        if (octets == null) {
            return null;
        }
        try (DataInputStream d = new DataInputStream(new ByteArrayInputStream(octets))) {
            if (d.readByte() != VERSION) {
                return null;
            }
            int taille = d.readInt();
            if (taille <= 0 || taille > octets.length) {
                return null;
            }
            byte[] objet = d.readNBytes(taille);
            return new ReglagesSauves(objet, d.readInt(), d.readLong(), d.readLong());
        } catch (IOException e) {
            return null;
        }
    }
}
