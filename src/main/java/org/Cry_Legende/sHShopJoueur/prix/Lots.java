package org.Cry_Legende.sHShopJoueur.prix;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Calculs sur les lots : un shop vend ou rachète « lot » objets pour « prix du lot ». */
public final class Lots {

    private Lots() {
    }

    /** Prix de « objets » objets quand le lot de « lot » objets coûte « prixLot » centimes (arrondi au centime). */
    public static long prix(long prixLot, int lot, int objets) {
        return BigDecimal.valueOf(prixLot).multiply(BigDecimal.valueOf(objets))
                .divide(BigDecimal.valueOf(lot), 0, RoundingMode.HALF_UP).longValueExact();
    }

    /** Nombre de lots complets dans « objets » objets. */
    public static int lotsComplets(int objets, int lot) {
        return objets / lot;
    }
}
