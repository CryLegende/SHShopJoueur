package org.Cry_Legende.sHShopJoueur.coffre;

import org.Cry_Legende.sHShopJoueur.Settings;

import java.util.List;
import java.util.Optional;

/** Passer un Coffre boutique au niveau suivant : possible, trop cher pour l'instant, ou déjà au maximum. */
public final class Amelioration {

    public enum Raison { OK, ARGENT, MAXIMUM }

    /** « suivant » : le niveau visé (null au maximum). */
    public record Decision(Raison raison, Settings.Niveau suivant) {

        public boolean ok() {
            return this.raison == Raison.OK;
        }
    }

    private Amelioration() {
    }

    public static Decision decider(List<Settings.Niveau> niveaux, int actuel, long soldeProprietaire) {
        Optional<Settings.Niveau> suivant = Niveaux.suivant(niveaux, actuel);
        if (suivant.isEmpty()) {
            return new Decision(Raison.MAXIMUM, null);
        }
        if (soldeProprietaire < suivant.get().coutCentimes()) {
            return new Decision(Raison.ARGENT, suivant.get());
        }
        return new Decision(Raison.OK, suivant.get());
    }
}
