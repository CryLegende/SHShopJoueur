package org.Cry_Legende.sHShopJoueur.etiquette;

import java.util.ArrayList;
import java.util.List;

/**
 * Coupe le nom d'un objet pour l'étiquette, avec la largeur exacte de chaque lettre : deux lignes au plus, la première
 * laisse la place de l'icône. Si le nom ne tient pas, l'étiquette rapetisse pas à pas (la ligne s'allonge d'autant)
 * jusqu'à l'échelle minimale, puis la dernière ligne finit par « … ». On coupe entre les mots ; l'espace insécable ne
 * se coupe jamais (« 100 000 »). Les couleurs et le gras suivent leurs lettres.
 */
public final class MiseEnPage {

    private static final double PAS = 0.02;
    private static final String POINTS = "…";

    /** Lignes du nom, échelle retenue et largeur d'une ligne à cette échelle (pixels de la police). */
    public record Resultat(List<List<Segment>> lignes, double echelle, int largeurMax) {
    }

    private record Lettre(int code, String couleur, boolean gras) {
    }

    private final Largeurs largeurs;
    private final int largeurBase;
    private final double echelle;
    private final double echelleMinimum;
    private final int largeurIcone;

    /** « largeurBase » : pixels d'une ligne à l'échelle « echelle » ; « largeurIcone » : icône et espace, ligne 1. */
    public MiseEnPage(Largeurs largeurs, int largeurBase, double echelle, double echelleMinimum, int largeurIcone) {
        this.largeurs = largeurs;
        this.largeurBase = largeurBase;
        this.echelle = echelle;
        this.echelleMinimum = Math.min(echelle, echelleMinimum);
        this.largeurIcone = largeurIcone;
    }

    public Resultat disposer(List<Segment> nom) {
        return disposer(nom, 0);
    }

    /**
     * « largeurAutres » : la plus large des autres lignes qui doivent tenir chacune sur une ligne (prix, état), en pixels :
     * le texte rapetisse aussi pour elles, sinon leur dernier mot passerait à la ligne.
     */
    public Resultat disposer(List<Segment> nom, int largeurAutres) {
        List<Lettre> lettres = lettres(nom);
        for (double s = this.echelle; s > this.echelleMinimum + 1e-9; s = arrondir(s - PAS)) {
            int largeurMax = largeurA(s);
            if (largeurMax < largeurAutres) {
                continue;
            }
            List<List<Lettre>> lignes = couper(lettres, largeurMax);
            if (lignes != null) {
                return new Resultat(segments(lignes), s, largeurMax);
            }
        }
        int largeurMax = Math.max(largeurA(this.echelleMinimum), largeurAutres);
        List<List<Lettre>> lignes = couper(lettres, largeurMax);
        if (lignes == null) {
            lignes = tronquer(lettres, largeurMax);
        }
        return new Resultat(segments(lignes), this.echelleMinimum, largeurMax);
    }

    private int largeurA(double s) {
        return (int) Math.floor(this.largeurBase * this.echelle / s);
    }

    private static double arrondir(double s) {
        return Math.round(s * 1000) / 1000.0;
    }

    private int limite(int ligne, int largeurMax) {
        return ligne == 0 ? largeurMax - this.largeurIcone : largeurMax;
    }

    private int largeur(List<Lettre> lettres) {
        int total = 0;
        for (Lettre l : lettres) {
            total += this.largeurs.avance(l.code(), l.gras());
        }
        return total;
    }

    /** Coupure entre les mots sur deux lignes au plus, ou null si le nom ne tient pas sans être tronqué. */
    private List<List<Lettre>> couper(List<Lettre> lettres, int largeurMax) {
        List<List<Lettre>> mots = mots(lettres);
        List<List<Lettre>> lignes = new ArrayList<>();
        List<Lettre> courante = new ArrayList<>();
        for (List<Lettre> mot : mots) {
            List<Lettre> essai = new ArrayList<>(courante);
            if (!essai.isEmpty()) {
                essai.add(espaceApres(courante));
            }
            essai.addAll(mot);
            if (largeur(essai) <= limite(lignes.size(), largeurMax)) {
                courante = essai;
                continue;
            }
            if (courante.isEmpty() || lignes.size() == 1) {
                return null;
            }
            lignes.add(courante);
            courante = new ArrayList<>(mot);
            if (largeur(courante) > limite(lignes.size(), largeurMax)) {
                return null;
            }
        }
        if (!courante.isEmpty()) {
            lignes.add(courante);
        }
        return lignes.size() <= 2 ? lignes : null;
    }

    /** Échelle minimale atteinte : la première ligne se remplit mot à mot, la seconde finit par « … ». */
    private List<List<Lettre>> tronquer(List<Lettre> lettres, int largeurMax) {
        List<List<Lettre>> mots = mots(lettres);
        List<Lettre> premiere = new ArrayList<>();
        int i = 0;
        for (; i < mots.size(); i++) {
            List<Lettre> essai = new ArrayList<>(premiere);
            if (!essai.isEmpty()) {
                essai.add(espaceApres(premiere));
            }
            essai.addAll(mots.get(i));
            if (largeur(essai) > limite(0, largeurMax)) {
                break;
            }
            premiere = essai;
        }
        List<Lettre> reste = new ArrayList<>();
        for (int j = i; j < mots.size(); j++) {
            if (!reste.isEmpty()) {
                reste.add(espaceApres(reste));
            }
            reste.addAll(mots.get(j));
        }
        if (premiere.isEmpty()) {
            // un seul mot plus long que la ligne : il est coupé lettre par lettre
            while (!reste.isEmpty() && largeur(premiere) + this.largeurs.avance(reste.getFirst().code(), reste.getFirst().gras())
                    <= limite(0, largeurMax)) {
                premiere.add(reste.removeFirst());
            }
        }
        if (reste.isEmpty()) {
            return List.of(premiere);
        }
        Lettre modele = reste.getLast();
        Lettre points = new Lettre(POINTS.codePointAt(0), modele.couleur(), modele.gras());
        while (!reste.isEmpty() && largeur(reste) + this.largeurs.avance(points.code(), points.gras()) > largeurMax) {
            reste.removeLast();
        }
        while (!reste.isEmpty() && reste.getLast().code() == ' ') {
            reste.removeLast();
        }
        reste.add(points);
        return List.of(premiere, reste);
    }

    private static Lettre espaceApres(List<Lettre> ligne) {
        Lettre derniere = ligne.getLast();
        return new Lettre(' ', derniere.couleur(), derniere.gras());
    }

    /** Espace entre des milliers (« 100 000 ») : elle ne coupe pas, même ordinaire. */
    private static boolean entreMilliers(List<Lettre> lettres, int i) {
        if (i == 0 || !Character.isDigit(lettres.get(i - 1).code())) {
            return false;
        }
        for (int k = 1; k <= 3; k++) {
            if (i + k >= lettres.size() || !Character.isDigit(lettres.get(i + k).code())) {
                return false;
            }
        }
        return i + 4 >= lettres.size() || !Character.isDigit(lettres.get(i + 4).code());
    }

    private static List<List<Lettre>> mots(List<Lettre> lettres) {
        List<List<Lettre>> mots = new ArrayList<>();
        List<Lettre> mot = new ArrayList<>();
        for (int i = 0; i < lettres.size(); i++) {
            Lettre l = lettres.get(i);
            if (l.code() == ' ' && entreMilliers(lettres, i)) {
                mot.add(l);
                continue;
            }
            if (l.code() == ' ') {
                if (!mot.isEmpty()) {
                    mots.add(mot);
                    mot = new ArrayList<>();
                }
            } else {
                mot.add(l);
            }
        }
        if (!mot.isEmpty()) {
            mots.add(mot);
        }
        return mots;
    }

    private static List<Lettre> lettres(List<Segment> nom) {
        List<Lettre> lettres = new ArrayList<>();
        for (Segment s : nom) {
            s.texte().codePoints().forEach(c -> lettres.add(new Lettre(c, s.couleur(), s.gras())));
        }
        return lettres;
    }

    private static List<List<Segment>> segments(List<List<Lettre>> lignes) {
        List<List<Segment>> sortie = new ArrayList<>();
        for (List<Lettre> ligne : lignes) {
            List<Segment> segments = new ArrayList<>();
            StringBuilder texte = new StringBuilder();
            Lettre style = null;
            for (Lettre l : ligne) {
                if (style != null && (!style.couleur().equals(l.couleur()) || style.gras() != l.gras())) {
                    segments.add(new Segment(texte.toString(), style.couleur(), style.gras()));
                    texte.setLength(0);
                }
                style = l;
                texte.appendCodePoint(l.code());
            }
            if (style != null) {
                segments.add(new Segment(texte.toString(), style.couleur(), style.gras()));
            }
            sortie.add(List.copyOf(segments));
        }
        return List.copyOf(sortie);
    }
}
