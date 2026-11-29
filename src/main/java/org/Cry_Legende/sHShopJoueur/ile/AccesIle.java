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
        return this.superiorSkyblock && Ssb.membreAvecCoffres(joueur, lieu);
    }

    /** Appels à SuperiorSkyblock2, dans une classe à part chargée seulement quand le plugin est là. */
    private static final class Ssb {

        private static volatile IslandPrivilege coffres;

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
