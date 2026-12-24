package org.Cry_Legende.sHShopJoueur.etiquette;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.objets.FaitsObjet;
import org.Cry_Legende.sHShopJoueur.objets.NomsObjets;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Le nom qu'affiche l'étiquette. Un objet nommé par un plugin garde son nom et ses couleurs (les couleurs trop sombres
 * pour le bois du coffre sont éclaircies) ; sinon le nom utile en français : l'enchantement d'un livre, l'effet d'une
 * potion, la créature d'un spawner, ou le nom du jeu. Un objet renommé à l'enclume que le plugin ne reconnaît pas porte
 * un « ✎ » : une tige renommée « Clé Légendaire » ne trompe personne.
 */
public final class NomUtile {

    private static final String BLANC = "white";
    /** Fin du nom d'un objet renommé à l'enclume. */
    public static final String RENOMME = " ✎";
    /** Enchantements à un seul niveau : leur nom se lit sans chiffre romain. */
    /** Enchantements à un seul niveau ; remplacés au démarrage par ceux du jeu, tel qu'il est sur ce serveur. */
    private static volatile Set<String> niveauUnique = Set.of("mending", "infinity", "silk_touch", "aqua_affinity", "channeling",
            "flame", "multishot", "binding_curse", "vanishing_curse");
    private static final Map<String, String> ECLAIRCIES = Map.of("black", "gray", "dark_gray", "gray", "dark_blue", "blue");

    private NomUtile() {
    }

    /** « reconnu » : l'objet appartient à une famille d'objets.yml (objet SkyHand). */
    public static List<Segment> de(FaitsObjet faits, NomsObjets noms, boolean reconnu) {
        String id = identifiant(faits.materiau());
        JsonElement nomPerso = faits.element("components/minecraft:custom_name");
        JsonElement nomObjet = nomPerso != null ? nomPerso : faits.element("components/minecraft:item_name");
        if (nomObjet != null) {
            List<Segment> segments = new ArrayList<>();
            aplatir(nomObjet, BLANC, false, segments, noms);
            if (!segments.isEmpty()) {
                int niveau = niveauCoffre(faits);
                if (niveau > 0) {
                    // un Coffre boutique se vend par niveau : le nom le dit (« Coffre boutique III »)
                    Segment dernier = segments.getLast();
                    ajouter(segments, " " + Niveaux.romain(niveau), dernier.couleur(), dernier.gras());
                } else if (nomPerso != null && !reconnu && !italiqueRetire(nomPerso)) {
                    segments.add(new Segment(RENOMME, "gray", false));
                }
                return List.copyOf(segments);
            }
        }
        if (id.equals("enchanted_book")) {
            List<Segment> livre = livre(faits, noms);
            if (livre != null) {
                return livre;
            }
        }
        if (id.equals("potion") || id.equals("splash_potion") || id.equals("lingering_potion") || id.equals("tipped_arrow")) {
            String potion = potion(faits, noms, id);
            if (potion != null) {
                return List.of(new Segment(potion, BLANC, false));
            }
        }
        if (id.equals("spawner") || id.equals("trial_spawner")) {
            String creature = faits.valeur("components/minecraft:block_entity_data/SpawnData/entity/id");
            String nomCreature = creature == null ? null : noms.creature(identifiant(creature));
            if (nomCreature != null) {
                return List.of(new Segment("Spawner à ", BLANC, false), new Segment(nomCreature, "yellow", false));
            }
        }
        String francais = noms.objet(id);
        return List.of(new Segment(francais != null ? francais : id, BLANC, false));
    }

    private static List<Segment> livre(FaitsObjet faits, NomsObjets noms) {
        JsonElement enchantements = faits.element("components/minecraft:stored_enchantments");
        if (enchantements != null && enchantements.isJsonObject() && enchantements.getAsJsonObject().has("levels")) {
            enchantements = enchantements.getAsJsonObject().get("levels");
        }
        if (enchantements == null || !enchantements.isJsonObject() || enchantements.getAsJsonObject().isEmpty()) {
            return null;
        }
        Map.Entry<String, JsonElement> premier = enchantements.getAsJsonObject().entrySet().iterator().next();
        String id = identifiant(premier.getKey());
        String nom = noms.enchantement(id);
        if (nom == null) {
            return null;
        }
        int niveau = premier.getValue().isJsonPrimitive() ? premier.getValue().getAsInt() : 1;
        int autres = enchantements.getAsJsonObject().size() - 1;
        List<Segment> segments = new ArrayList<>(List.of(new Segment(nom + niveau(id, niveau), BLANC, false)));
        if (autres > 0) {
            segments.add(new Segment(" +" + autres, "gray", false));
        }
        return List.copyOf(segments);
    }

    /** Les identifiants (« mending ») des enchantements du jeu qui n'ont qu'un niveau. */
    public static void niveauxUniques(Set<String> enchantements) {
        niveauUnique = Set.copyOf(enchantements);
    }

    /** Le niveau d'un enchantement après son nom (« III »), vide quand il n'en a qu'un. */
    public static String niveau(String enchantement, int niveau) {
        return niveauUnique.contains(enchantement) && niveau <= 1 ? "" : " " + Niveaux.romain(niveau);
    }

    private static String potion(FaitsObjet faits, NomsObjets noms, String genre) {
        JsonElement contenu = faits.element("components/minecraft:potion_contents");
        String type = null;
        if (contenu != null && contenu.isJsonPrimitive()) {
            type = contenu.getAsString();
        } else if (contenu != null && contenu.isJsonObject() && contenu.getAsJsonObject().has("potion")) {
            type = contenu.getAsJsonObject().get("potion").getAsString();
        }
        if (type == null) {
            return null;
        }
        String base = identifiant(type);
        String suffixe = "";
        if (base.startsWith("strong_")) {
            base = base.substring("strong_".length());
            suffixe = " II";
        } else if (base.startsWith("long_")) {
            base = base.substring("long_".length());
            suffixe = " prolongée";
        }
        String nom = noms.potion(genre, base);
        return nom == null ? null : nom + suffixe;
    }

    /** Niveau d'un Coffre boutique (0 pour tout autre objet). */
    static int niveauCoffre(FaitsObjet faits) {
        if (!"minecraft:chest".equals(faits.materiau())) {
            return 0;
        }
        String valeur = faits.valeur(org.Cry_Legende.sHShopJoueur.objets.MoteurIdentite.CHEMIN_NIVEAU_COFFRE);
        if (valeur == null) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(valeur.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Texte d'un composant JSON du jeu, morceau par morceau, couleur et gras hérités. */
    private static void aplatir(JsonElement element, String couleur, boolean gras, List<Segment> sortie, NomsObjets noms) {
        if (element.isJsonPrimitive()) {
            ajouter(sortie, element.getAsString(), couleur, gras);
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement e : element.getAsJsonArray()) {
                aplatir(e, couleur, gras, sortie, noms);
            }
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject objet = element.getAsJsonObject();
        String c = objet.has("color") ? eclaircir(objet.get("color").getAsString()) : couleur;
        boolean g = objet.has("bold") ? objet.get("bold").getAsBoolean() : gras;
        if (objet.has("text")) {
            ajouter(sortie, objet.get("text").getAsString(), c, g);
        } else if (objet.has("translate")) {
            String cle = objet.get("translate").getAsString();
            String[] morceaux = cle.split("\\.");
            String traduit = morceaux.length == 3 ? noms.objet(morceaux[2]) : null;
            ajouter(sortie, traduit != null ? traduit : cle, c, g);
        }
        if (objet.has("extra") && objet.get("extra").isJsonArray()) {
            JsonArray extra = objet.getAsJsonArray("extra");
            for (JsonElement e : extra) {
                aplatir(e, c, g, sortie, noms);
            }
        }
    }

    private static void ajouter(List<Segment> sortie, String texte, String couleur, boolean gras) {
        if (texte.isEmpty()) {
            return;
        }
        if (!sortie.isEmpty()) {
            Segment dernier = sortie.getLast();
            if (dernier.couleur().equals(couleur) && dernier.gras() == gras) {
                sortie.set(sortie.size() - 1, new Segment(dernier.texte() + texte, couleur, gras));
                return;
            }
        }
        sortie.add(new Segment(texte, couleur, gras));
    }

    /** Un nom écrit par un plugin retire presque toujours l'italique ; un nom tapé à l'enclume le garde. */
    private static boolean italiqueRetire(JsonElement nom) {
        if (!nom.isJsonObject()) {
            return false;
        }
        JsonObject objet = nom.getAsJsonObject();
        if (objet.has("italic")) {
            return !objet.get("italic").getAsBoolean();
        }
        if (objet.has("extra") && objet.get("extra").isJsonArray() && !objet.getAsJsonArray("extra").isEmpty()) {
            JsonElement premier = objet.getAsJsonArray("extra").get(0);
            return premier.isJsonObject() && premier.getAsJsonObject().has("italic") && !premier.getAsJsonObject().get("italic").getAsBoolean();
        }
        return false;
    }

    static String eclaircir(String couleur) {
        String nommee = ECLAIRCIES.get(couleur);
        if (nommee != null) {
            return nommee;
        }
        if (couleur.length() == 7 && couleur.charAt(0) == '#') {
            try {
                int rgb = Integer.parseInt(couleur.substring(1), 16);
                int r = rgb >> 16 & 0xff;
                int v = rgb >> 8 & 0xff;
                int b = rgb & 0xff;
                if ((0.2126 * r + 0.7152 * v + 0.0722 * b) / 255 < 0.25) {
                    return String.format("#%02x%02x%02x", (r + 255) / 2, (v + 255) / 2, (b + 255) / 2);
                }
            } catch (NumberFormatException e) {
                return BLANC;
            }
        }
        return couleur;
    }

    private static String identifiant(String id) {
        int deuxPoints = id.indexOf(':');
        return deuxPoints >= 0 ? id.substring(deuxPoints + 1) : id;
    }
}
