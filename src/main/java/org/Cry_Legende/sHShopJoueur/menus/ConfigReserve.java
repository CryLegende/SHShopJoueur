package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Le menu de la réserve (menus/reserve.yml) : ses boutons, et les cases où se montrent les variantes de l'objet du shop.
 * Seul le bouton « vide », montré à la place des variantes, peut partager leurs cases.
 */
public record ConfigReserve(ConfigMenu menu, List<Integer> variantes) {

    public static final List<String> BOUTONS = List.of("infos", "vide", "precedent", "suivant", "deposer", "retirer-pile",
            "retirer-tout", "retirer-nombre");

    /** « fichier » : son nom, pour la console. */
    public static ConfigReserve lire(ConfigurationSection c, String fichier, Logger logger) {
        ConfigMenu menu = ConfigMenu.lire(c, BOUTONS, Set.of(), fichier, logger);
        List<Integer> variantes = c.getIntegerList("variantes");
        if (variantes.isEmpty()) {
            throw new IllegalArgumentException("variantes : au moins une case");
        }
        Set<Integer> vues = new HashSet<>();
        for (int caseMenu : variantes) {
            if (caseMenu < 0 || caseMenu >= menu.lignes() * 9) {
                throw new IllegalArgumentException("variantes : case " + caseMenu + " hors du menu (0 à " + (menu.lignes() * 9 - 1) + ")");
            }
            if (!vues.add(caseMenu)) {
                throw new IllegalArgumentException("variantes : case " + caseMenu + " écrite deux fois");
            }
            for (String bouton : BOUTONS) {
                if (!bouton.equals("vide") && menu.caseDe(bouton) == caseMenu) {
                    throw new IllegalArgumentException("variantes : case " + caseMenu + " déjà prise par le bouton " + bouton);
                }
            }
        }
        return new ConfigReserve(menu, List.copyOf(new ArrayList<>(variantes)));
    }
}
