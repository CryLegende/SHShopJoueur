package org.Cry_Legende.sHShopJoueur;

/** Les permissions du plugin que le code demande (toutes déclarées dans plugin.yml). */
public final class Permissions {

    /** Acheter, vendre, ouvrir la liste des shops. */
    public static final String USE = "shshopjoueur.use";
    /** Poser un Coffre boutique. */
    public static final String CREATE = "shshopjoueur.create";
    /** Ouvrir, régler et retirer n'importe quel shop (staff). */
    public static final String BYPASS = "shshopjoueur.bypass";
    /** Poser des Coffres boutique au-delà de la limite de shops de l'île (staff). */
    public static final String BYPASS_LIMITE = "shshopjoueur.bypass.limite";

    private Permissions() {
    }
}
