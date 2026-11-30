package org.Cry_Legende.sHShopJoueur.objets;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Recherche d'un objet par ce qu'un joueur tape : nom français, nom anglais, identifiant (« minecraft: » accepté) ou nom
 * d'un objet SkyHand, sans accents ni majuscules. Un nom exact d'un seul objet le choisit ; sinon les objets dont un nom
 * contient tous les mots tapés sont proposés (ceux qui commencent par le texte d'abord, puis les noms les plus courts).
 */
public final class Recherche<T> {

    /** Un objet cherchable : ce qu'il est, son nom montré, et tous ses noms (français, anglais, identifiant, nom donné). */
    public record Entree<T>(T objet, String libelle, List<String> noms) {
    }

    /** exact : l'objet choisi (ou null) ; candidats : ceux qui ressemblent, quand rien n'est exact. */
    public record Resultat<T>(T exact, List<T> candidats) {
    }

    private record Indexee<T>(Entree<T> entree, List<String> noms) {
    }

    private final List<Indexee<T>> entrees;

    public Recherche(List<Entree<T>> entrees) {
        List<Indexee<T>> indexees = new ArrayList<>(entrees.size());
        for (Entree<T> e : entrees) {
            Set<String> noms = new LinkedHashSet<>();
            for (String nom : e.noms()) {
                String n = normaliser(nom);
                if (!n.isEmpty()) {
                    noms.add(n);
                }
            }
            indexees.add(new Indexee<>(e, List.copyOf(noms)));
        }
        this.entrees = indexees;
    }

    public Resultat<T> chercher(String texte, int maximum) {
        String n = normaliser(texte);
        if (n.isEmpty()) {
            return new Resultat<>(null, List.of());
        }
        List<Indexee<T>> exacts = this.entrees.stream().filter(e -> e.noms().contains(n)).toList();
        if (exacts.size() == 1) {
            return new Resultat<>(exacts.getFirst().entree().objet(), List.of());
        }
        String[] mots = n.split(" ");
        List<Indexee<T>> proches = new ArrayList<>();
        for (Indexee<T> e : this.entrees) {
            for (String nom : e.noms()) {
                if (contientTous(nom, mots)) {
                    proches.add(e);
                    break;
                }
            }
        }
        proches.sort(Comparator.<Indexee<T>>comparingInt(e -> e.noms().stream().anyMatch(nom -> nom.startsWith(n)) ? 0 : 1)
                .thenComparingInt(e -> normaliser(e.entree().libelle()).length())
                .thenComparing(e -> normaliser(e.entree().libelle())));
        return new Resultat<>(null, proches.stream().limit(Math.max(0, maximum)).map(e -> e.entree().objet()).toList());
    }

    private static boolean contientTous(String nom, String[] mots) {
        for (String mot : mots) {
            if (!nom.contains(mot)) {
                return false;
            }
        }
        return true;
    }

    /** Minuscules, sans accents, « minecraft: » retiré, tirets et soulignés en espaces, espaces simples. */
    public static String normaliser(String texte) {
        if (texte == null) {
            return "";
        }
        String t = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
        if (t.startsWith("minecraft:")) {
            t = t.substring("minecraft:".length());
        }
        t = t.replace('_', ' ').replace('-', ' ').replace(':', ' ').replace(' ', ' ');
        return t.replaceAll("\\s+", " ").trim();
    }
}
