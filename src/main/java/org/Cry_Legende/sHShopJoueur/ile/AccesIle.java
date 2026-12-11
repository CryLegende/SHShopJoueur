package org.Cry_Legende.sHShopJoueur.ile;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/**
 * Qui peut ouvrir le stock d'un shop : son propriétaire, le staff (shshopjoueur.bypass), et les membres ou coops de
 * l'île où il est posé qui ont le droit SuperiorSkyblock2 d'ouvrir les coffres (CHEST_ACCESS). Ceux-là ne peuvent pas
 * échanger avec ce shop (ils videraient le stock pour le revendre avec l'argent du propriétaire). Sans
 * SuperiorSkyblock2, seuls le propriétaire et le staff.
 */
public final class AccesIle {

    private final boolean superiorSkyblock;

    public AccesIle(Server serveur) {
        this.superiorSkyblock = serveur.getPluginManager().isPluginEnabled("SuperiorSkyblock2");
    }

    public boolean peutOuvrirLeStock(Player joueur, Shop shop, Location lieu) {
        if (joueur.getUniqueId().equals(shop.proprietaire()) || joueur.hasPermission(Permissions.BYPASS)) {
            return true;
        }
        return membreGerant(joueur, lieu);
    }

    /**
     * Membre ou coop de l'île de ce lieu avec le droit SuperiorSkyblock2 d'ouvrir les coffres : il gère les shops posés
     * là (stock, visée de gérant) sans en être le propriétaire. Sur le fil du serveur.
     */
    public boolean membreGerant(Player joueur, Location lieu) {
        return this.superiorSkyblock && Ssb.membreAvecCoffres(joueur, lieu);
    }

    /** Membre de l'île de ce lieu (son chef compris) : il voit les points de niveau des Coffres boutique posés là. */
    public boolean membre(Player joueur, Location lieu) {
        return this.superiorSkyblock && Ssb.membre(joueur, lieu);
    }

    /**
     * Le chef d'île (membre avec le droit de casser) peut retirer le shop d'un joueur qui n'est plus membre ni coop de
     * l'île où le shop est posé.
     */
    public boolean chefPeutRetirer(Player joueur, Shop shop, Location lieu) {
        return this.superiorSkyblock && Ssb.chefFaceAUnAncienMembre(joueur, shop, lieu);
    }

    public boolean superiorSkyblock() {
        return this.superiorSkyblock;
    }

    /** Le joueur peut venir sur l'île de ce lieu : île ouverte aux visiteurs (ou il en est membre) et pas banni. */
    /** Île fermée aux visiteurs à cet endroit (sans SuperiorSkyblock2 : jamais). Sur le fil du serveur. */
    public boolean ileFermee(org.Cry_Legende.sHShopJoueur.boutique.CleBloc bloc) {
        if (!this.superiorSkyblock) {
            return false;
        }
        org.bukkit.World monde = org.bukkit.Bukkit.getWorld(bloc.monde());
        return monde != null && Ssb.fermee(new Location(monde, bloc.x(), bloc.y(), bloc.z()));
    }

    public boolean peutVisiter(Player joueur, Location lieu) {
        if (joueur.hasPermission(Permissions.BYPASS)) {
            return true;
        }
        return !this.superiorSkyblock || Ssb.visiteAutorisee(joueur, lieu);
    }

    /** Une île : son numéro, le nom de son chef, et les lieux qui en font partie (tous ses mondes). */
    public record Ile(java.util.UUID id, String chef, java.util.function.Predicate<Location> contient) {
    }

    /** Numéro et chef de l'île d'un lieu. */
    public record IleDeLieu(java.util.UUID id, java.util.UUID chef) {
    }

    /** Numéro et chef de l'île de ce lieu (pas le spawn) ; vide hors d'une île ou sans SuperiorSkyblock2. Sûr depuis tous les fils. */
    public java.util.Optional<IleDeLieu> ileEtChefDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.ileEtChefDe(lieu) : java.util.Optional.empty();
    }

    /** Numéro de l'île de ce lieu (pas le spawn) ; vide hors d'une île ou sans SuperiorSkyblock2. Sûr depuis tous les fils. */
    public java.util.Optional<java.util.UUID> numeroIleDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.numeroIleDe(lieu) : java.util.Optional.empty();
    }

    /** Numéro de l'île de ce joueur (chef ou membre, connecté ou non) ; vide s'il n'en a pas. Sûr depuis tous les fils. */
    public java.util.Optional<java.util.UUID> numeroIleDuJoueur(java.util.UUID joueur) {
        return this.superiorSkyblock ? Ssb.numeroIleDuJoueur(joueur) : java.util.Optional.empty();
    }

    /** L'île de ce joueur (chef ou membre), d'après son pseudo ; vide s'il n'en a pas. Sur le fil du serveur. */
    public java.util.Optional<Ile> ileDuJoueur(String pseudo) {
        return this.superiorSkyblock ? Ssb.ileDuJoueur(pseudo) : java.util.Optional.empty();
    }

    /** L'île de ce lieu (pas le spawn) ; vide hors d'une île. Sur le fil du serveur. */
    public java.util.Optional<Ile> ileDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.ileDe(lieu) : java.util.Optional.empty();
    }

    /** Appels à SuperiorSkyblock2, dans une classe à part chargée seulement quand le plugin est là. */
    private static final class Ssb {

        private static volatile IslandPrivilege coffres;
        private static volatile IslandPrivilege casser;

        static java.util.Optional<Ile> ileDuJoueur(String pseudo) {
            SuperiorPlayer joueur = SuperiorSkyblockAPI.getPlayer(pseudo);
            Island ile = joueur == null ? null : joueur.getIsland();
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(vers(ile));
        }

        static java.util.Optional<IleDeLieu> ileEtChefDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            SuperiorPlayer chef = ile == null || ile.isSpawn() ? null : ile.getOwner();
            return chef == null ? java.util.Optional.empty() : java.util.Optional.of(new IleDeLieu(ile.getUniqueId(), chef.getUniqueId()));
        }

        static java.util.Optional<java.util.UUID> numeroIleDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(ile.getUniqueId());
        }

        static java.util.Optional<java.util.UUID> numeroIleDuJoueur(java.util.UUID joueur) {
            SuperiorPlayer membre = SuperiorSkyblockAPI.getPlayer(joueur);
            Island ile = membre == null ? null : membre.getIsland();
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(ile.getUniqueId());
        }

        static java.util.Optional<Ile> ileDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(vers(ile));
        }

        private static Ile vers(Island ile) {
            SuperiorPlayer chef = ile.getOwner();
            return new Ile(ile.getUniqueId(), chef == null ? "?" : chef.getName(), ile::isInside);
        }

        static boolean fermee(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile != null && ile.isLocked();
        }

        static boolean visiteAutorisee(Player joueur, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return true;
            }
            SuperiorPlayer visiteur = SuperiorSkyblockAPI.getPlayer(joueur);
            if (visiteur == null) {
                return false;
            }
            if (ile.isMember(visiteur) || ile.isCoop(visiteur)) {
                return true;
            }
            return !ile.isLocked() && !ile.isBanned(visiteur);
        }

        static boolean chefFaceAUnAncienMembre(Player joueur, Shop shop, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return false;
            }
            SuperiorPlayer chef = SuperiorSkyblockAPI.getPlayer(joueur);
            SuperiorPlayer proprietaire = SuperiorSkyblockAPI.getPlayer(shop.proprietaire());
            if (chef == null || !ile.isMember(chef)) {
                return false;
            }
            if (proprietaire != null && (ile.isMember(proprietaire) || ile.isCoop(proprietaire))) {
                return false;
            }
            IslandPrivilege privilege = casser;
            if (privilege == null) {
                privilege = IslandPrivilege.getByName("BREAK");
                casser = privilege;
            }
            return ile.hasPermission(chef, privilege);
        }

        static boolean membre(Player joueur, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return false;
            }
            SuperiorPlayer membre = SuperiorSkyblockAPI.getPlayer(joueur);
            return membre != null && ile.isMember(membre);
        }

        static boolean membreAvecCoffres(Player joueur, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return false;
            }
            SuperiorPlayer membre = SuperiorSkyblockAPI.getPlayer(joueur);
            if (membre == null || !(ile.isMember(membre) || ile.isCoop(membre))) {
                return false;
            }
            IslandPrivilege privilege = coffres;
            if (privilege == null) {
                privilege = IslandPrivilege.getByName("CHEST_ACCESS");
                coffres = privilege;
            }
            return ile.hasPermission(membre, privilege);
        }
    }
}
