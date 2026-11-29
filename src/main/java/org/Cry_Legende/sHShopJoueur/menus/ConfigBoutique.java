package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** Vue figée de menus/boutique.yml (cases et objets du menu du visiteur). */
public record ConfigBoutique(int lignes, Material fond, int caseInfos, Material objetInfos, int caseObjet, Cote acheter,
                             Cote vendre, Material impossible, Material impossibleTout) {

    /** Un côté du menu : 3 boutons de lots puis le bouton « tout ». */
    public record Cote(List<Integer> cases, List<Integer> lots, Material objet, Material objetTout) {
    }

    public static ConfigBoutique lire(ConfigurationSection c) {
        int lignes = c.getInt("lignes");
        if (lignes < 1 || lignes > 6) {
            throw new IllegalArgumentException("lignes doit aller de 1 à 6");
        }
        return new ConfigBoutique(lignes, materiau(c, "fond"), caseMenu(c, "infos.case", lignes), materiau(c, "infos.objet"),
                caseMenu(c, "objet", lignes), cote(c, "acheter", lignes), cote(c, "vendre", lignes),
                materiau(c, "impossible"), materiau(c, "impossible-tout"));
    }

    private static Cote cote(ConfigurationSection c, String cle, int lignes) {
        List<Integer> cases = c.getIntegerList(cle + ".cases");
        List<Integer> lots = c.getIntegerList(cle + ".lots");
        if (cases.size() != 4) {
            throw new IllegalArgumentException(cle + ".cases : 4 cases attendues (1 lot, 5 lots, 10 lots, tout)");
        }
        if (lots.size() != 3 || lots.stream().anyMatch(n -> n <= 0)) {
            throw new IllegalArgumentException(cle + ".lots : 3 nombres de lots plus grands que 0 attendus");
        }
        for (int caseMenu : cases) {
            if (caseMenu < 0 || caseMenu >= lignes * 9) {
                throw new IllegalArgumentException(cle + ".cases : la case " + caseMenu + " sort du menu");
            }
        }
        return new Cote(List.copyOf(cases), List.copyOf(lots), materiau(c, cle + ".objet"), materiau(c, cle + ".objet-tout"));
    }

    private static int caseMenu(ConfigurationSection c, String cle, int lignes) {
        int valeur = c.getInt(cle, -1);
        if (valeur < 0 || valeur >= lignes * 9) {
            throw new IllegalArgumentException(cle + " : case de 0 à " + (lignes * 9 - 1) + " attendue");
        }
        return valeur;
    }

    private static Material materiau(ConfigurationSection c, String cle) {
        String texte = c.getString(cle);
        Material materiau = texte == null ? null : Material.matchMaterial(texte);
        if (materiau == null || materiau == Material.AIR) {
            throw new IllegalArgumentException(cle + " : objet inconnu « " + texte + " »");
        }
        return materiau;
    }
}
