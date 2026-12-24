package org.Cry_Legende.sHShopJoueur.integration;

import org.Cry_Legende.socle.Variables;
import org.bukkit.Bukkit;

import java.util.UUID;

/** Résolution des placeholders de PlaceholderAPI pour un joueur, connecté ou non. Chargée seulement quand PlaceholderAPI est là. */
public final class TextePapi {

    private TextePapi() {
    }

    public static String resoudre(UUID joueur, String texte) {
        return Variables.remplacer(Bukkit.getOfflinePlayer(joueur), texte);
    }
}
