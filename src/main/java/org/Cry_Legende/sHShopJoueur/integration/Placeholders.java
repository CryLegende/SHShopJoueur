package org.Cry_Legende.sHShopJoueur.integration;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Placeholders (PlaceholderAPI) : %shshopjoueur_shops% (shops du joueur), %shshopjoueur_shops_serveur% (tous les shops),
 * %shshopjoueur_achats_semaine% (achats aux shops sur 7 jours, tout le serveur), %shshopjoueur_retours% (objets qui
 * attendent le joueur, rendus dès qu'il a de la place), %shshopjoueur_ile_shops% (shops posés sur l'île du joueur,
 * Coffres boutique pas encore réglés compris). Enregistré seulement avec PlaceholderAPI.
 */
public final class Placeholders extends PlaceholderExpansion {

    private final SHShopJoueur plugin;

    public Placeholders(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shshopjoueur";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public @NotNull String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer joueur, @NotNull String parametre) {
        return switch (parametre) {
            case "shops" -> joueur == null ? "0" : String.valueOf(this.plugin.registre().deProprietaire(joueur.getUniqueId()).size());
            case "shops_serveur" -> String.valueOf(this.plugin.registre().taille());
            case "achats_semaine" -> String.valueOf(this.plugin.annuaire().achatsSemaine());
            case "ile_shops" -> joueur == null || this.plugin.limiteShops() == null ? "0"
                    : String.valueOf(this.plugin.limiteShops().compteDuJoueur(joueur.getUniqueId()));
            case "retours" -> joueur == null ? "0" : String.valueOf(this.plugin.restitution().objetsEnAttente(joueur.getUniqueId()));
            default -> null;
        };
    }
}
