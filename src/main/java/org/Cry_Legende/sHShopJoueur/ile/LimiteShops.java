package org.Cry_Legende.sHShopJoueur.ile;

import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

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

    /**
     * Le coffre d'un shop ramassé, reposé sur l'île d'où il vient tant qu'elle porte moins de shops qu'avant le ramassage,
     * est un déplacement et non un shop de plus : une île au-dessus de sa limite peut déplacer ses shops, sans jamais dépasser
     * le plus grand de sa limite et du nombre qu'elle portait déjà. Un coffre neuf, venu d'une autre île ou sans marque ne
     * connaît que la limite.
     */
    static boolean deplacement(CoffreBoutique.Marque marque, UUID ileDuLieu, int compteActuel) {
        return marque != null && marque.ile().equals(ileDuLieu) && compteActuel < marque.compte();
    }

    /** Peut-on poser un shop de plus : sous la limite, ou déplacement d'un shop ramassé. */
    static boolean autorise(int compteActuel, int limite, CoffreBoutique.Marque marque, UUID ileDuLieu) {
        return compteActuel < limite || deplacement(marque, ileDuLieu, compteActuel);
    }

    /**
     * Vide si ce joueur peut poser ce Coffre boutique à cet endroit, sinon le compte et la limite de l'île. Sûr depuis tous
     * les fils.
     */
    public Optional<Depassement> depassement(Player joueur, Location lieu, ItemStack coffre) {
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
        return autorise(compte, limite, CoffreBoutique.marque(coffre), ile.get().id()) ? Optional.empty()
                : Optional.of(new Depassement(compte, limite));
    }

    /** Shops posés sur cette île (Coffres boutique pas encore réglés compris). Sûr depuis tous les fils. */
    public int compter(UUID ile) {
        return this.comptes.compter(ile);
    }

    /** Shops posés sur l'île de ce joueur (chef ou membre), 0 s'il n'a pas d'île. Sûr depuis tous les fils. */
    public int compteDuJoueur(UUID joueur) {
        return this.plugin.acces().numeroIleDuJoueur(joueur).map(this.comptes::compter).orElse(0);
    }

    /** Île où ce shop est posé, null hors d'une île : écrite sur son coffre quand il est ramassé. */
    public UUID ileDe(Shop shop) {
        return this.comptes.ileDe(shop);
    }

    /** Île qui contient ce bloc, null hors d'une île. */
    public UUID ileDuBloc(CleBloc bloc) {
        World monde = this.plugin.getServer().getWorld(bloc.monde());
        return monde == null ? null
                : this.plugin.acces().numeroIleDe(new Location(monde, bloc.x(), bloc.y(), bloc.z())).orElse(null);
    }
}
