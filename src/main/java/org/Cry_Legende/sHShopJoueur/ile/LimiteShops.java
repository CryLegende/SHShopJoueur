package org.Cry_Legende.sHShopJoueur.ile;

import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Limite de shops par île (limites.shops-par-ile de config.yml), appliquée à la pose d'un Coffre boutique : l'île est celle
 * du lieu, le compte celui des shops posés sur cette île, la limite celle de son chef. Hors île, sans SuperiorSkyblock2
 * ou sans limite écrite, rien n'est limité ; rien n'est jamais retiré, seule la pose d'un shop de plus est refusée.
 */
public final class LimiteShops {

    /** Une pose refusée : shops déjà là et limite de l'île. */
    public record Depassement(int compte, int limite) {
    }

    private final SHShopJoueur plugin;
    private final ShopsParIle comptes;
    private final LimiteIle limites;

    public LimiteShops(SHShopJoueur plugin, LimiteIle limites) {
        this.plugin = plugin;
        this.limites = limites;
        this.comptes = new ShopsParIle(plugin.registre(), () -> plugin.coffresEnAttente().attentes(), this::ileDuBloc);
    }

    /** Vide si ce joueur peut poser un shop de plus à cet endroit, sinon le compte et la limite de l'île. Sûr depuis tous les fils. */
    public Optional<Depassement> depassement(Player joueur, Location lieu) {
        String modele = this.plugin.settings().limiteShopsParIle();
        if (modele.isEmpty() || joueur.hasPermission(Permissions.BYPASS_LIMITE)) {
            return Optional.empty();
        }
        Optional<AccesIle.IleDeLieu> ile = this.plugin.acces().ileEtChefDe(lieu);
        if (ile.isEmpty()) {
            return Optional.empty();
        }
        Integer limite = this.limites.pour(modele, ile.get().chef());
        if (limite == null) {
            return Optional.empty();
        }
        int compte = this.comptes.compter(ile.get().id());
        return compte >= limite ? Optional.of(new Depassement(compte, limite)) : Optional.empty();
    }

    /** Shops posés sur l'île de ce joueur (chef ou membre), 0 s'il n'a pas d'île. Sûr depuis tous les fils. */
    public int compteDuJoueur(UUID joueur) {
        return this.plugin.acces().numeroIleDuJoueur(joueur).map(this.comptes::compter).orElse(0);
    }

    private UUID ileDuBloc(org.Cry_Legende.sHShopJoueur.boutique.CleBloc bloc) {
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        return monde == null ? null
                : this.plugin.acces().numeroIleDe(new Location(monde, bloc.x(), bloc.y(), bloc.z())).orElse(null);
    }
}
