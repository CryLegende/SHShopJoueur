package org.Cry_Legende.sHShopJoueur;

import org.bukkit.permissions.Permission;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/** Les permissions de plugin.yml que le serveur ne connaît pas encore (premier chargement à chaud par PlugMan). */
final class Permissions {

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
