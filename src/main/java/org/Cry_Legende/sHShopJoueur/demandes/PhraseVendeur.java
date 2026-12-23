package org.Cry_Legende.sHShopJoueur.demandes;

import org.Cry_Legende.sHShopJoueur.objets.RechercheFloue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lit une phrase du chat qui cherche un vendeur (« qui vend du miel ? », « qqn a 2 hopper à vendre ? ») et rend le nom de
 * l'objet demandé, débarrassé des quantités, du prix proposé et des mots de politesse. Tout le vocabulaire vient de
 * qui-vend.yml. Une phrase ne compte que si elle commence par une de ses formes, après des mots sans importance
 * (« salut », « est-ce que ») : « Zelphar qui vend de la terre » ne demande rien. Texte pur, sans objet du jeu : dire si
 * le nom rendu est vraiment un objet revient à {@link org.Cry_Legende.sHShopJoueur.objets.Reconnaissance}.
 */
public final class PhraseVendeur {

    /** Un objet demandé, tel qu'il est écrit ; « achat » : la phrase parle d'acheter ou de vendre (et pas seulement de chercher). */
    public record Demande(String objet, boolean achat) {
    }

    /** Une forme de phrase : les mots avant l'objet, ceux d'après (aucun : l'objet va jusqu'au bout). */
    private record Forme(String[] avant, String[] apres, boolean unObjet, boolean achat) {
    }

    private static final String OBJET = "{objet}";
    private static final String UN_OBJET = "{un-objet}";
    private static final String QUI = "{qui}";
    /** Le plus long message du chat. */
    private static final int LONGUEUR_MAX = 256;

    /** Fins de phrase ; une virgule ou un point entre deux chiffres (2,5k) n'en est pas une. */
    private static final Pattern COUPURES = Pattern.compile("[!?;:\\n()\"«»…]|[.,](?!\\d)");
    private static final Pattern NOMBRE = Pattern.compile("\\d+[km]?");
    private static final Pattern FOIS = Pattern.compile("x\\d+|\\d+x");
    /** Annoncent un prix quand un nombre suit (« à 500 », « pour moins de 10k »). */
    private static final Set<String> PRIX = Set.of("a", "pour", "contre", "max", "maxi", "maximum", "environ", "moins", "de");
    /** Séparent deux objets demandés. */
    private static final Set<String> ET_OU = Set.of("et", "ou");
    /** Une chose précise, déjà connue de celui qui parle : « {un-objet} » n'en veut pas. */
    private static final Set<String> DEFINIS = Set.of("le", "la", "les", "l");
    private static final Set<String> ARTICLES = Set.of("de", "du", "des", "d", "le", "la", "les", "l", "un", "une");

    private final Map<String, List<Forme>> formes = new HashMap<>();
    private final Map<String, List<String[]>> ignores;
    private final Map<String, List<String[]>> silences;

    /**
     * @param phrases  formes de phrase, « {objet} » (ou « {un-objet} ») à la place de l'objet, « {qui} » pour un des mots de « qui »
     * @param qui      façons d'écrire « quelqu'un »
     * @param ignores  mots et expressions sans importance
     * @param silences mots qui, à côté de l'objet, montrent que la phrase ne cherche pas un vendeur
     */
    public PhraseVendeur(Collection<String> phrases, Collection<String> qui, Collection<String> ignores, Collection<String> silences) {
        this.ignores = parPremierMot(ignores);
        this.silences = parPremierMot(silences);
        for (String phrase : phrases) {
            Set<String> variantes = new LinkedHashSet<>();
            if (phrase.contains(QUI)) {
                qui.forEach(mot -> variantes.add(phrase.replace(QUI, mot)));
            } else {
                variantes.add(phrase);
            }
            variantes.forEach(this::ajouter);
        }
        // la forme la plus longue d'abord : « qui a … à vendre » avant « qui a … »
        this.formes.values().forEach(liste -> liste.sort(Comparator.<Forme>comparingInt(f -> f.avant().length)
                .thenComparingInt(f -> f.apres().length).reversed()));
    }

    private void ajouter(String phrase) {
        boolean unObjet = phrase.contains(UN_OBJET);
        String marque = unObjet ? UN_OBJET : OBJET;
        int place = phrase.indexOf(marque);
        if (place < 0) {
            throw new IllegalArgumentException("« " + phrase + " » : " + OBJET + " ou " + UN_OBJET + " attendu");
        }
        String[] avant = mots(phrase.substring(0, place));
        String[] apres = mots(phrase.substring(place + marque.length()));
        if (avant.length == 0) {
            throw new IllegalArgumentException("« " + phrase + " » : des mots sont attendus avant l'objet");
        }
        boolean achat = Arrays.stream(avant).anyMatch(PhraseVendeur::deVente) || Arrays.stream(apres).anyMatch(PhraseVendeur::deVente);
        this.formes.computeIfAbsent(avant[0], k -> new ArrayList<>()).add(new Forme(avant, apres, unObjet, achat));
    }

    private static boolean deVente(String mot) {
        return mot.startsWith("vend") || mot.startsWith("vent") || mot.startsWith("achet") || mot.startsWith("jachet");
    }

    private static String[] mots(String texte) {
        String plie = RechercheFloue.plier(texte);
        return plie.isEmpty() ? new String[0] : plie.split(" ");
    }

    private static Map<String, List<String[]>> parPremierMot(Collection<String> expressions) {
        Map<String, List<String[]>> index = new HashMap<>();
        for (String expression : expressions) {
            String[] mots = mots(expression);
            if (mots.length > 0) {
                index.computeIfAbsent(mots[0], k -> new ArrayList<>()).add(mots);
            }
        }
        index.values().forEach(liste -> liste.sort(Comparator.<String[]>comparingInt(m -> m.length).reversed()));
        return index;
    }

    /** Les objets demandés par ce message, dans l'ordre ; vide si ce n'est pas une phrase qui cherche un vendeur. */
    public List<Demande> lire(String message) {
        // un objet montré dans le chat ([item]) ne se lit pas : la phrase parle de lui
        if (message == null || message.length() > LONGUEUR_MAX || message.indexOf('[') >= 0 || message.indexOf('<') >= 0) {
            return List.of();
        }
        for (String morceau : COUPURES.split(message.replace("/", " ou "))) {
            List<Demande> demandes = lirePhrase(mots(morceau));
            if (!demandes.isEmpty()) {
                return demandes;
            }
        }
        return List.of();
    }

    private List<Demande> lirePhrase(String[] mots) {
        int debut = 0;
        while (debut < mots.length) {
            for (Forme forme : this.formes.getOrDefault(mots[debut], List.of())) {
                int objet = debut + forme.avant().length;
                if (!suit(mots, debut, forme.avant()) || objet >= mots.length) {
                    continue;
                }
                int fin = forme.apres().length == 0 ? mots.length : trouver(mots, objet + 1, forme.apres());
                if (fin > objet) {
                    return objets(mots, objet, fin, forme);
                }
            }
            int neutres = longueur(this.ignores, mots, debut);
            if (neutres == 0) {
                return List.of();
            }
            debut += neutres;
        }
        return List.of();
    }

    private List<Demande> objets(String[] mots, int debut, int fin, Forme forme) {
        for (int i = debut; i < fin; i++) {
            // « pas cher » est sans importance, « pas » tout seul retourne la phrase
            int ignore = longueur(this.ignores, mots, i);
            if (ignore > 0) {
                i += ignore - 1;
            } else if (longueur(this.silences, mots, i) > 0) {
                return List.of();
            }
        }
        List<Demande> demandes = new ArrayList<>();
        int depart = debut;
        for (int i = debut; i <= fin; i++) {
            if (i < fin && !ET_OU.contains(mots[i])) {
                continue;
            }
            if (i > depart && !(forme.unObjet() && DEFINIS.contains(mots[depart]))) {
                String objet = nettoyer(mots, depart, i);
                if (!objet.isEmpty()) {
                    demandes.add(new Demande(objet, forme.achat()));
                }
            }
            depart = i + 1;
        }
        return demandes;
    }

    /** Le nom de l'objet entre ces deux places : sans combien, sans prix proposé, sans mot ignoré ; vide s'il ne reste rien. */
    private String nettoyer(String[] mots, int debut, int fin) {
        List<String> gardes = new ArrayList<>();
        boolean nomme = false;
        for (int i = debut; i < fin; i++) {
            if (nomme && annonceUnPrix(mots, i, fin)) {
                break;
            }
            int ignore = longueur(this.ignores, mots, i);
            if (ignore > 0) {
                i += ignore - 1;
                continue;
            }
            // combien : « 64 », « 10k », « x2 » ; après le nom, un nombre en fait partie (« fortune 3 »)
            if (FOIS.matcher(mots[i]).matches() || !nomme && NOMBRE.matcher(mots[i]).matches()) {
                continue;
            }
            gardes.add(mots[i]);
            nomme |= !ARTICLES.contains(mots[i]);
        }
        return nomme ? String.join(" ", gardes) : "";
    }

    /** « à 500 », « pour moins de 40k » ; « de 10 000 » seul n'est pas un prix : « bouteilles de 10 000 xp ». */
    private static boolean annonceUnPrix(String[] mots, int debut, int fin) {
        int i = debut;
        while (i < fin && PRIX.contains(mots[i])) {
            i++;
        }
        return i > debut && i < fin && !mots[debut].equals("de") && NOMBRE.matcher(mots[i]).matches();
    }

    private static boolean suit(String[] mots, int debut, String[] suite) {
        if (debut + suite.length > mots.length) {
            return false;
        }
        for (int i = 0; i < suite.length; i++) {
            if (!mots[debut + i].equals(suite[i])) {
                return false;
            }
        }
        return true;
    }

    private static int trouver(String[] mots, int depuis, String[] suite) {
        for (int i = depuis; i + suite.length <= mots.length; i++) {
            if (suit(mots, i, suite)) {
                return i;
            }
        }
        return -1;
    }

    /** Nombre de mots de l'expression la plus longue de cet index qui commence ici, 0 s'il n'y en a pas. */
    private static int longueur(Map<String, List<String[]>> index, String[] mots, int debut) {
        for (String[] expression : index.getOrDefault(mots[debut], List.of())) {
            if (suit(mots, debut, expression)) {
                return expression.length;
            }
        }
        return 0;
    }
}
