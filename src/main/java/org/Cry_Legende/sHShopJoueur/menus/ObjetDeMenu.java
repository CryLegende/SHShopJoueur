package org.Cry_Legende.sHShopJoueur.menus;

import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.logging.Logger;

/**
 * L'objet d'un bouton, écrit dans un fichier de menu. Un nom que le jeu ne connaît pas (faute de frappe, objet renommé par une
 * mise à jour) est dit en console et l'objet livré avec le plugin prend sa place : le menu s'ouvre quand même.
 */
public final class ObjetDeMenu {

    private ObjetDeMenu() {
    }

    /** « cle » : sa place dans cette section ; « ou » : le fichier et la clé, pour la console. Jamais null. */
    public static Material lire(ConfigurationSection c, String cle, String ou, Logger logger) {
        Material materiau = NomsJeu.materiau(c.getString(cle), logger, ou);
        if (materiau == null || materiau == Material.AIR) {
            ConfigurationSection livre = c.getDefaultSection();
            materiau = livre == null ? null : NomsJeu.materiau(livre.getString(cle), null, ou);
        }
        return materiau == null || materiau == Material.AIR ? Material.STONE : materiau;
    }
}
