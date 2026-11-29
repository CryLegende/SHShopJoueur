package org.Cry_Legende.sHShopJoueur.echanges;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Une alerte de stock (rupture, plein, plus d'argent pour racheter) au plus une fois par période et par shop. */
public final class Alertes {

    private final long periodeMs;
    private final Map<Long, Long> dernieres = new ConcurrentHashMap<>();

    public Alertes(long periodeMs) {
        this.periodeMs = periodeMs;
    }

    /** Vrai (et l'heure est retenue) si ce shop n'a pas eu d'alerte depuis une période. */
    public boolean peutAlerter(long shopId, long maintenant) {
        boolean[] accepte = {false};
        this.dernieres.compute(shopId, (id, derniere) -> {
            if (derniere == null || maintenant - derniere >= this.periodeMs) {
                accepte[0] = true;
                return maintenant;
            }
            return derniere;
        });
        return accepte[0];
    }
}
