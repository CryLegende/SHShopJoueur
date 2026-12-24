package org.Cry_Legende.sHShopJoueur.prix;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculs sur les lots : un shop vend ou rachète « lot » objets pour « prix du lot ». Pour une partie de lot, le
 * centime entamé est toujours à la charge de celui qui paie : le client qui achète paie le centime supérieur, le
 * propriétaire qui rachète paie le centime inférieur. Ainsi un lot découpé ne coûte jamais moins (et ne rapporte jamais
 * plus) que le lot entier, et rien ne part gratuitement d'un shop qui a un prix.
 */
public final class Lots {

    private static final BigDecimal HORS_DE_PORTEE = BigDecimal.valueOf(Long.MAX_VALUE);

    private Lots() {
    }

    /** Ce que paie un client pour « objets » objets d'un lot de « lot » objets vendu « prixLot » centimes. */
    public static long prixAchat(long prixLot, int lot, int objets) {
        return prorata(prixLot, lot, objets, RoundingMode.CEILING);
    }

    /** Ce que touche un client qui vend « objets » objets à un shop qui rachète « lot » objets « prixLot » centimes. */
    public static long prixRachat(long prixLot, int lot, int objets) {
        return prorata(prixLot, lot, objets, RoundingMode.FLOOR);
    }

    /** Le plus petit nombre d'objets dont le rachat rapporte au moins un centime (1 pour un shop gratuit). */
    public static int minimumPaye(long prixLot, int lot) {
        if (prixLot <= 0) {
            return 1;
        }
        long minimum = (lot + prixLot - 1) / prixLot;
        return (int) Math.max(1, Math.min(lot, minimum));
    }

    /** Nombre de lots complets dans « objets » objets. */
    public static int lotsComplets(int objets, int lot) {
        return objets / lot;
    }

    /** Un montant plus grand que tout ce qui se compte (prix énorme multiplié par la place d'une réserve) : hors de portée. */
    private static long prorata(long prixLot, int lot, int objets, RoundingMode arrondi) {
        BigDecimal prix = BigDecimal.valueOf(prixLot).multiply(BigDecimal.valueOf(objets)).divide(BigDecimal.valueOf(lot), 0, arrondi);
        return prix.compareTo(HORS_DE_PORTEE) >= 0 ? Long.MAX_VALUE : prix.longValueExact();
    }
}
