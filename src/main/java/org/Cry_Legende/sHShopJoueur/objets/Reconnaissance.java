package org.Cry_Legende.sHShopJoueur.objets;

import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;

import org.Cry_Legende.socle.noms.RechercheFloue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reconnaît l'objet qu'un joueur nomme dans une phrase, seulement quand un seul objet du jeu ou des shops répond. Là où la
 * recherche propose ce qui ressemble, celle-ci se tait. Un nom entier est sûr (« soul sand », « soulsand ») ; à défaut, elle
 * devine : des mots qu'un seul objet porte (« totem »), ou un nom entier à une faute près ou commencé (« hoper »,
 * « cobble »). À qui l'appelle de voir ce que vaut un objet deviné (un shop le vend-il ?). Les noms sont ceux de
 * {@link RechercheFloue}.
 */
public final class Reconnaissance<T> {

    /** Un objet connu, tel qu'on le cherche. */
    public static final class Connu<T> {

        private final T objet;
        private final RechercheFloue.Document document;
        private final boolean nomEntier;
        /** Même genre et même nom vu : le même objet pour un joueur. */
        private final String cle;
        /** Ses noms sans espaces : « soulsand » et « soul sand » sont le même. */
        private final Set<String> lettres = new HashSet<>();

        /**
         * @param genre     ce qu'est l'objet dans le jeu
         * @param nomEntier une partie de son nom ne le désigne jamais (un livre : ses mots servent à d'autres enchantements)
         */
        public Connu(T objet, String genre, RechercheFloue.Document document, boolean nomEntier) {
            this.objet = objet;
            this.document = document;
            this.nomEntier = nomEntier;
            this.cle = genre + "|" + (document.champs().length == 0 ? "" : String.join(" ", document.champs()[0].mots()));
            for (RechercheFloue.Champ champ : document.champs()) {
                this.lettres.add(String.join("", champ.mots()));
            }
        }

        public Connu(T objet, String genre, RechercheFloue.Document document) {
            this(objet, genre, document, false);
        }
    }

    /**
     * Les mots des joueurs. « abreviations » : un mot mis pour un autre (« sp » : spawner) ; « courants » : un nom qui va à
     * plusieurs objets, avec celui dont ils parlent (« fer » : lingot de fer) ; « vagues » : ce qui ne dit pas quel objet
     * (« spawner »), jamais reconnu seul.
     */
    public record Mots(Map<String, String> abreviations, Map<String, String> courants, Collection<String> vagues) {
    }

    /**
     * Ce qu'un texte nomme : les exemplaires d'un même objet (plusieurs s'il existe sous des formes que son nom ne distingue
     * pas), vide sans réponse. « sur » : par son nom entier ; faux : deviné.
     */
    public record Trouve<T>(List<T> objets, boolean sur) {

        public boolean rien() {
            return this.objets.isEmpty();
        }
    }

    /** Lettres d'un mot à partir desquelles il désigne à lui seul un objet dont il n'est pas tout le nom. */
    private static final int LETTRES_MIN = 4;
    /** Écart (voir RechercheFloue.Score) d'un nom où un seul mot est commencé, et de deux fautes en tout. */
    private static final int UN_DEBUT = 1;
    private static final int DEUX_FAUTES = 20;

    private final RechercheFloue moteur;
    private final List<Connu<T>> connus;
    private final Map<String, String> abreviations = new HashMap<>();
    private final Map<String, String> courants = new HashMap<>();
    private final Set<String> vagues = new HashSet<>();

    public Reconnaissance(RechercheFloue moteur, List<Connu<T>> connus, Mots mots) {
        this.moteur = moteur;
        this.connus = connus;
        mots.abreviations().forEach((mot, entier) -> this.abreviations.put(cle(mot), RechercheFloue.plier(entier)));
        mots.courants().forEach((mot, objet) -> this.courants.put(cle(mot), objet));
        mots.vagues().forEach(mot -> this.vagues.add(cle(mot)));
    }

    private String cle(String texte) {
        return String.join(" ", this.moteur.mots(texte));
    }

    /** L'objet nommé par le texte tapé ; « deviner » : faux, seul un nom entier compte. */
    public Trouve<T> reconnaitre(String tape, boolean deviner) {
        String texte = enEntier(tape);
        String cle = cle(texte);
        if (cle.isEmpty() || this.vagues.contains(cle)) {
            return new Trouve<>(List.of(), false);
        }
        // l'objet dont parlent les joueurs, puis ce qui est tapé, puis les niveaux en chiffres romains
        Set<String> essais = new LinkedHashSet<>();
        if (this.courants.containsKey(cle)) {
            essais.add(this.courants.get(cle));
        }
        essais.add(texte);
        essais.add(enRomain(texte));
        for (String essai : essais) {
            Trouve<T> trouve = chercher(essai, deviner);
            if (!trouve.rien()) {
                return trouve;
            }
        }
        return new Trouve<>(List.of(), false);
    }

    /** Les abréviations remplacées par leur mot : « sp a vache » devient « spawner a vache ». */
    private String enEntier(String texte) {
        String[] mots = RechercheFloue.plier(texte).split(" ");
        for (int i = 0; i < mots.length; i++) {
            mots[i] = this.abreviations.getOrDefault(cle(mots[i]), mots[i]);
        }
        return String.join(" ", mots);
    }

    /** « fortune 3 » : les niveaux s'écrivent en chiffres romains dans les noms. */
    private static String enRomain(String texte) {
        String[] mots = texte.split(" ");
        for (int i = 1; i < mots.length; i++) {
            if (mots[i].matches("[1-9]|10")) {
                mots[i] = Niveaux.romain(Integer.parseInt(mots[i]));
            }
        }
        return String.join(" ", mots);
    }

    private Trouve<T> chercher(String texte, boolean deviner) {
        RechercheFloue.Requete requete = this.moteur.preparer(texte);
        String[] mots = this.moteur.mots(texte);
        String lettres = String.join("", mots);
        boolean partieSuffit = mots.length > 1 || lettres.length() >= LETTRES_MIN;
        List<Connu<T>> entiers = new ArrayList<>();
        List<Connu<T>> partiels = new ArrayList<>();
        List<Connu<T>> proches = new ArrayList<>();
        int meilleur = Integer.MAX_VALUE;
        for (Connu<T> connu : this.connus) {
            if (connu.lettres.contains(lettres)) {
                entiers.add(connu);
                continue;
            }
            RechercheFloue.Score s = this.moteur.evaluer(requete, connu.document);
            // un nom qui a tous les mots, ou rien
            if (s == null || s.manquants() > 0 || s.enPlus() >= 99) {
                continue;
            }
            int ecart = s.ecartNom();
            if (s.exact()) {
                entiers.add(connu);
            } else if (!deviner || s.fautes() > ecart / 10) {
                // deux mots réunis à tort : la même suite de lettres aurait suffi
                continue;
            } else if (ecart == 0) {
                if (partieSuffit && !connu.nomEntier) {
                    partiels.add(connu);
                }
            } else if (s.enPlus() == 0 && (ecart == UN_DEBUT || ecart % 10 == 0 && ecart <= DEUX_FAUTES)) {
                // un mot commencé ou des fautes, jamais les deux : « grade » n'est pas le début mal écrit de « gravel »
                if (ecart < meilleur) {
                    meilleur = ecart;
                    proches.clear();
                }
                if (ecart == meilleur) {
                    proches.add(connu);
                }
            }
        }
        return unSeul(!entiers.isEmpty() ? entiers : !partiels.isEmpty() ? partiels : proches, !entiers.isEmpty());
    }

    /** Ces objets s'ils n'en font qu'un pour un joueur et que son nom n'est pas trop vague, sinon rien : il y a un doute. */
    private Trouve<T> unSeul(List<Connu<T>> trouves, boolean sur) {
        Set<String> cles = new HashSet<>();
        List<T> objets = new ArrayList<>(trouves.size());
        for (Connu<T> connu : trouves) {
            cles.add(connu.cle);
            objets.add(connu.objet);
        }
        if (cles.size() != 1 || trouves.stream().anyMatch(this::vague)) {
            return new Trouve<>(List.of(), false);
        }
        return new Trouve<>(List.copyOf(objets), sur);
    }

    /** L'objet du jeu dont le nom entier est un mot vague : « spawneur » mal écrit ne le nomme pas mieux que « spawner ». */
    private boolean vague(Connu<T> connu) {
        for (String vague : this.vagues) {
            RechercheFloue.Score s = this.moteur.evaluer(this.moteur.preparer(vague), connu.document);
            if (s != null && s.exact()) {
                return true;
            }
        }
        return false;
    }
}
