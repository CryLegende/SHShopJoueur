package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** Vue figée de menus/boutique.yml (cases et objets du menu du visiteur). */
public record ConfigBoutique(int lignes, Material fond, int caseInfos, Material objetInfos, int caseObjet, Cote acheter,
                             Cote vendre, Material impossible, Material impossibleTout) {

    /**
     * Un côté du menu, de la case la plus proche de l'objet à la plus loin : deux quantités fixes (objets), un nombre
     * précis tapé dans une fenêtre, puis tout.
     */
    public record Cote(List<Integer> cases, List<Integer> quantites, Material objet, Material objetNombre, Material objetTout) {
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
        List<Integer> quantites = c.getIntegerList(cle + ".quantites");
        if (cases.size() != 4) {
            throw new IllegalArgumentException(cle + ".cases : 4 cases attendues (deux quantités, un nombre précis, tout)");
        }
        if (quantites.size() != 2 || quantites.stream().anyMatch(n -> n <= 0)) {
            throw new IllegalArgumentException(cle + ".quantites : 2 nombres d'objets plus grands que 0 attendus");
        }
        for (int caseMenu : cases) {
            if (caseMenu < 0 || caseMenu >= lignes * 9) {
                throw new IllegalArgumentException(cle + ".cases : la case " + caseMenu + " sort du menu");
            }
        }
        return new Cote(List.copyOf(cases), List.copyOf(quantites), materiau(c, cle + ".objet"), materiau(c, cle + ".objet-nombre"),
                materiau(c, cle + ".objet-tout"));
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
