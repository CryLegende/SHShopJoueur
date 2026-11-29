package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Un objet vu sous forme d'arbre : le JSON que donne le serveur (id, count, components), où les données des plugins et
 * des blocs (custom_data, block_entity_data, entity_data, bucket_entity_data, écrites en SNBT) sont dépliées pour
 * qu'un chemin puisse y entrer, par exemple components/minecraft:custom_data/PublicBukkitValues/shcrates:shcrates_keyid.
 * Aucun autre texte n'est déplié : un nom tapé à l'enclume qui ressemble à du SNBT reste un texte.
 */
public final class FaitsObjet {

    /** Les seuls composants écrits en SNBT dans le JSON du serveur. */
    private static final Set<String> DONNEES_SNBT = Set.of(
            "components/minecraft:custom_data",
            "components/minecraft:block_entity_data",
            "components/minecraft:entity_data",
            "components/minecraft:bucket_entity_data");

    private final JsonObject racine;

    private FaitsObjet(JsonObject racine) {
        this.racine = racine;
    }

    public static FaitsObjet depuis(JsonObject json) {
        return new FaitsObjet(json);
    }

    /** Identifiant de l'objet, par exemple minecraft:dirt. */
    public String materiau() {
        JsonElement id = this.racine.get("id");
        return id == null ? "" : id.getAsString();
    }

    /**
     * Valeur au bout d'un chemin (segments séparés par /), ou null si le chemin n'existe pas. Un texte ou un nombre
     * est rendu tel quel (sans guillemets, nombre sans zéros inutiles), un objet ou une liste sous forme canonique.
     */
    public String valeur(String chemin) {
        JsonElement courant = this.racine;
        String parcouru = "";
        for (String segment : chemin.split("/")) {
            if (courant == null || !courant.isJsonObject()) {
                return null;
            }
            courant = courant.getAsJsonObject().get(segment);
            parcouru = parcouru.isEmpty() ? segment : parcouru + "/" + segment;
            courant = deplier(courant, parcouru);
        }
        if (courant == null || courant.isJsonNull()) {
            return null;
        }
        if (courant.isJsonPrimitive()) {
            return texte(courant.getAsJsonPrimitive());
        }
        return canonique(courant, parcouru, Set.of()).toString();
    }

    /** L'élément au bout d'un chemin (données SNBT dépliées), ou null : noms, enchantements, contenu de potion. */
    public JsonElement element(String chemin) {
        JsonElement courant = this.racine;
        String parcouru = "";
        for (String segment : chemin.split("/")) {
            if (courant == null || !courant.isJsonObject()) {
                return null;
            }
            courant = courant.getAsJsonObject().get(segment);
            parcouru = parcouru.isEmpty() ? segment : parcouru + "/" + segment;
            courant = deplier(courant, parcouru);
        }
        return courant == null || courant.isJsonNull() ? null : courant;
    }

    /** Empreinte de l'objet entier, sans la quantité ni la version des données, ni les chemins ignorés. */
    public String empreinte(Set<String> cheminsIgnores) {
        JsonElement canon = canonique(this.racine, "", cheminsIgnores);
        try {
            byte[] hache = MessageDigest.getInstance("SHA-1").digest(canon.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hache);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Déplie le texte SNBT ({…} ou […]) d'un composant de données ; laisse tout le reste tel quel. */
    private static JsonElement deplier(JsonElement element, String chemin) {
        if (DONNEES_SNBT.contains(chemin) && element != null && element.isJsonPrimitive()
                && element.getAsJsonPrimitive().isString()) {
            String texte = element.getAsString();
            if (texte.length() >= 2 && (texte.charAt(0) == '{' && texte.endsWith("}") || texte.charAt(0) == '[' && texte.endsWith("]"))) {
                try {
                    return Snbt.lire(texte);
                } catch (IllegalArgumentException e) {
                    return element;
                }
            }
        }
        return element;
    }

    /**
     * Forme canonique : clés triées, données SNBT dépliées, nombres normalisés (1.0 et 1 se valent, mais un nombre
     * n'est jamais le texte du même nombre), sans count / DataVersion à la racine ni chemins ignorés.
     */
    private static JsonElement canonique(JsonElement element, String chemin, Set<String> cheminsIgnores) {
        element = deplier(element, chemin);
        if (element == null || element.isJsonNull()) {
            return element;
        }
        if (element.isJsonObject()) {
            TreeMap<String, JsonElement> tries = new TreeMap<>();
            for (Map.Entry<String, JsonElement> entree : element.getAsJsonObject().entrySet()) {
                String sousChemin = chemin.isEmpty() ? entree.getKey() : chemin + "/" + entree.getKey();
                if (chemin.isEmpty() && (entree.getKey().equals("count") || entree.getKey().equals("DataVersion"))) {
                    continue;
                }
                if (cheminsIgnores.contains(sousChemin)) {
                    continue;
                }
                tries.put(entree.getKey(), canonique(entree.getValue(), sousChemin, cheminsIgnores));
            }
            JsonObject sortie = new JsonObject();
            tries.forEach(sortie::add);
            return sortie;
        }
        if (element.isJsonArray()) {
            JsonArray sortie = new JsonArray();
            for (JsonElement e : element.getAsJsonArray()) {
                sortie.add(canonique(e, chemin, cheminsIgnores));
            }
            return sortie;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isNumber() ? new JsonPrimitive(new BigDecimal(texte(primitive))) : primitive;
    }

    private static String texte(JsonPrimitive primitive) {
        if (primitive.isNumber()) {
            BigDecimal nombre = primitive.getAsBigDecimal();
            return nombre.signum() == 0 ? "0" : nombre.stripTrailingZeros().toPlainString();
        }
        return primitive.getAsString();
    }
}
