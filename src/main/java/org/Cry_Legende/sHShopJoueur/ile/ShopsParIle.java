package org.Cry_Legende.sHShopJoueur.ile;

import org.Cry_Legende.sHShopJoueur.boutique.Attente;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Nombre de shops posés sur une île : les shops des joueurs du registre et les Coffres boutique posés pas encore réglés
 * (un shop en train de naître compte déjà). L'île d'un shop est cherchée une fois puis gardée sur le shop ; un shop hors
 * de toute île (spawn) ne compte pour aucune. Sûr depuis plusieurs fils : le registre et les attentes sont concurrents.
 */
public final class ShopsParIle {

    private final Registre registre;
    private final Supplier<Collection<Attente>> attentes;
    private final Function<CleBloc, UUID> ileDuBloc;

    /**
     * @param ileDuBloc numéro de l'île qui contient ce bloc, null hors d'une île
     */
    public ShopsParIle(Registre registre, Supplier<Collection<Attente>> attentes, Function<CleBloc, UUID> ileDuBloc) {
        this.registre = registre;
        this.attentes = attentes;
        this.ileDuBloc = ileDuBloc;
    }

    public int compter(UUID ile) {
        int[] total = {0};
        this.registre.pourChaque(shop -> {
            if (shop.type() == Shop.Type.JOUEUR && ile.equals(ileDe(shop))) {
                total[0]++;
            }
        });
        for (Attente attente : this.attentes.get()) {
            if (ile.equals(this.ileDuBloc.apply(attente.bloc()))) {
                total[0]++;
            }
        }
        return total[0];
    }

    /** Île du shop : celle gardée sur lui, sinon cherchée (null hors d'une île). */
    public UUID ileDe(Shop shop) {
        UUID connue = shop.ile();
        if (connue != null) {
            return connue;
        }
        UUID trouvee = this.ileDuBloc.apply(shop.bloc());
        if (trouvee != null) {
            shop.ile(trouvee);
        }
        return trouvee;
    }
}
