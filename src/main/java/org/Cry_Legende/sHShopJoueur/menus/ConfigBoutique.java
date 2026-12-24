package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.function.Function;
import java.util.logging.Logger;

/** Vue figée de menus/boutique.yml (cases et objets du menu du visiteur). */
public record ConfigBoutique(int lignes, Material fond, int caseInfos, Material objetInfos, int caseObjet, Cote acheter,
                             Cote vendre, Material impossible, Material impossibleTout) {

    /**
     * Un côté du menu, de la case la plus proche de l'objet à la plus loin : deux quantités fixes (objets), un nombre
     * précis tapé dans une fenêtre, puis tout.
     */
    public record Cote(List<Integer> cases, List<Integer> quantites, Material objet, Material objetNombre, Material objetTout) {
    }

    /** « fichier » : son nom, pour la console. */
    public static ConfigBoutique lire(ConfigurationSection c, String fichier, Logger logger) {
        int lignes = c.getInt("lignes");
        if (lignes < 1 || lignes > 6) {
            throw new IllegalArgumentException("lignes doit aller de 1 à 6");
        }
        Function<String, Material> objet = cle -> ObjetDeMenu.lire(c, cle, fichier + " (" + cle + ")", logger);
        return new ConfigBoutique(lignes, objet.apply("fond"), caseMenu(c, "infos.case", lignes), objet.apply("infos.objet"),
                caseMenu(c, "objet", lignes), cote(c, "acheter", lignes, objet), cote(c, "vendre", lignes, objet),
                objet.apply("impossible"), objet.apply("impossible-tout"));
    }

    private static Cote cote(ConfigurationSection c, String cle, int lignes, Function<String, Material> objet) {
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
        return new Cote(List.copyOf(cases), List.copyOf(quantites), objet.apply(cle + ".objet"), objet.apply(cle + ".objet-nombre"),
                objet.apply(cle + ".objet-tout"));
    }

    private static int caseMenu(ConfigurationSection c, String cle, int lignes) {
        int valeur = c.getInt(cle, -1);
        if (valeur < 0 || valeur >= lignes * 9) {
            throw new IllegalArgumentException(cle + " : case de 0 à " + (lignes * 9 - 1) + " attendue");
        }
        return valeur;
    }
}
