package org.Cry_Legende.sHShopJoueur;

import org.bukkit.permissions.Permission;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Les permissions du plugin, et celles de plugin.yml que le serveur ne connaît pas encore (chargement à chaud). */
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

    @SuppressWarnings("UnstableApiUsage")
    static void enregistrerManquantes(JavaPlugin plugin) {
        PluginManager gestionnaire = plugin.getServer().getPluginManager();
        for (Permission permission : plugin.getPluginMeta().getPermissions()) {
            if (gestionnaire.getPermission(permission.getName()) == null) {
                gestionnaire.addPermission(permission);
            }
        }
    }
}
