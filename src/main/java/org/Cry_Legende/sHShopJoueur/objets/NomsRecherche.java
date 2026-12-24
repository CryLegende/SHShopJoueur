package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.Cry_Legende.sHShopJoueur.etiquette.NomUtile;

import org.Cry_Legende.socle.noms.NomsObjets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tous les noms sous lesquels un joueur peut chercher un objet, en plus du nom qu'on lui voit : identifiant, nom
 * français et anglais du jeu, nom donné par un plugin, enchantements (« silk touch », « toucher de soie »), potion,
 * créature d'un spawner.
 */
public final class NomsRecherche {

    private static final List<String> POTIONS = List.of("potion", "splash_potion", "lingering_potion", "tipped_arrow");

    private NomsRecherche() {
    }

    public static List<String> de(FaitsObjet faits, NomsObjets francais, NomsObjets anglais) {
        Set<String> noms = new LinkedHashSet<>();
        String id = identifiant(faits.materiau());
        if (!id.isEmpty()) {
            noms.add(id);
            ajouter(noms, francais.objet(id));
            ajouter(noms, anglais.objet(id));
        }
        texte(faits.element("components/minecraft:custom_name"), noms, francais, anglais);
        texte(faits.element("components/minecraft:item_name"), noms, francais, anglais);
        enchantements(faits.element("components/minecraft:stored_enchantments"), noms, francais, anglais);
        enchantements(faits.element("components/minecraft:enchantments"), noms, francais, anglais);
        if (POTIONS.contains(id)) {
            String type = potion(faits.element("components/minecraft:potion_contents"));
            if (type != null) {
                String base = type.replaceFirst("^(strong|long)_", "");
                noms.add(base);
                ajouter(noms, francais.potion(id, base));
                ajouter(noms, anglais.potion(id, base));
            }
        }
        String creature = faits.valeur("components/minecraft:block_entity_data/SpawnData/entity/id");
        if (creature != null) {
            String c = identifiant(creature);
            noms.add(c);
            ajouter(noms, francais.creature(c));
            ajouter(noms, anglais.creature(c));
        }
        return List.copyOf(noms);
    }

    /**
     * Les noms sous lesquels on demande cet objet dans une phrase : ceux qui ne vont qu'à lui, en plus de celui qu'on lui
     * voit. Un outil enchanté ne répond pas au nom de ses enchantements (« un mending » est un livre), ni un objet nommé par
     * un plugin à celui de l'objet du jeu qui le porte (une clé n'est pas un crochet).
     */
    public static List<String> pourPhrase(FaitsObjet faits, NomsObjets francais, NomsObjets anglais) {
        Set<String> noms = new LinkedHashSet<>();
        String id = identifiant(faits.materiau());
        JsonElement nomPerso = faits.element("components/minecraft:custom_name");
        JsonElement nomObjet = faits.element("components/minecraft:item_name");
        String creature = faits.valeur("components/minecraft:block_entity_data/SpawnData/entity/id");
        if (creature != null) {
            for (NomsObjets langue : List.of(francais, anglais)) {
                String nom = langue.creature(identifiant(creature));
                ajouter(noms, nom == null ? null : "spawner " + nom);
            }
        }
        if (nomPerso != null || nomObjet != null) {
            texte(nomPerso, noms, francais, anglais);
            texte(nomObjet, noms, francais, anglais);
        } else if (id.equals("enchanted_book")) {
            JsonElement niveaux = niveaux(faits.element("components/minecraft:stored_enchantments"));
            if (niveaux != null && niveaux.getAsJsonObject().size() == 1) {
                Map.Entry<String, JsonElement> e = niveaux.getAsJsonObject().entrySet().iterator().next();
                noms.addAll(livre(identifiant(e.getKey()), e.getValue().getAsInt(), francais, anglais));
            }
        } else if (POTIONS.contains(id)) {
            String type = potion(faits.element("components/minecraft:potion_contents"));
            if (type != null) {
                ajouter(noms, anglais.potion(id, type));
            }
        } else if (creature == null) {
            noms.add(id);
            ajouter(noms, francais.objet(id));
            ajouter(noms, anglais.objet(id));
        }
        return List.copyOf(noms);
    }

    /**
     * Les noms d'un livre qui ne porte que cet enchantement : « Raccommodage », « livre Mending », « Fortune III ». Sans le
     * chiffre quand l'enchantement n'a qu'un niveau.
     */
    public static List<String> livre(String enchantement, int niveau, NomsObjets francais, NomsObjets anglais) {
        Set<String> noms = new LinkedHashSet<>();
        String suffixe = NomUtile.niveau(enchantement, niveau);
        for (String base : new String[]{francais.enchantement(enchantement), anglais.enchantement(enchantement), enchantement}) {
            if (base != null) {
                noms.add(base + suffixe);
                noms.add("livre " + base + suffixe);
                noms.add("book " + base + suffixe);
            }
        }
        return List.copyOf(noms);
    }

    private static void ajouter(Set<String> noms, String nom) {
        if (nom != null && !nom.isBlank()) {
            noms.add(nom);
        }
    }

    /** Les enchantements et leur niveau, ou null. */
    private static JsonElement niveaux(JsonElement element) {
        if (element != null && element.isJsonObject() && element.getAsJsonObject().has("levels")) {
            element = element.getAsJsonObject().get("levels");
        }
        return element == null || !element.isJsonObject() ? null : element;
    }

    private static void enchantements(JsonElement element, Set<String> noms, NomsObjets francais, NomsObjets anglais) {
        element = niveaux(element);
        if (element == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
            String id = identifiant(e.getKey());
            noms.add(id);
            ajouter(noms, francais.enchantement(id));
            ajouter(noms, anglais.enchantement(id));
        }
    }

    private static String potion(JsonElement contenu) {
        if (contenu != null && contenu.isJsonPrimitive()) {
            return identifiant(contenu.getAsString());
        }
        if (contenu != null && contenu.isJsonObject() && contenu.getAsJsonObject().has("potion")) {
            return identifiant(contenu.getAsJsonObject().get("potion").getAsString());
        }
        return null;
    }

    /** Texte simple d'un nom du jeu (composant JSON) ; une traduction donne ses noms français et anglais. */
    private static void texte(JsonElement nom, Set<String> noms, NomsObjets francais, NomsObjets anglais) {
        if (nom == null) {
            return;
        }
        StringBuilder texte = new StringBuilder();
        List<String> traductions = new ArrayList<>();
        aplatir(nom, texte, traductions);
        ajouter(noms, texte.toString());
        for (String cle : traductions) {
            String[] morceaux = cle.split("\\.");
            if (morceaux.length == 3) {
                ajouter(noms, francais.objet(morceaux[2]));
                ajouter(noms, anglais.objet(morceaux[2]));
            }
        }
    }

    private static void aplatir(JsonElement element, StringBuilder texte, List<String> traductions) {
        if (element.isJsonPrimitive()) {
            texte.append(element.getAsString());
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement e : element.getAsJsonArray()) {
                aplatir(e, texte, traductions);
            }
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject objet = element.getAsJsonObject();
        if (objet.has("text")) {
            texte.append(objet.get("text").getAsString());
        } else if (objet.has("translate")) {
            traductions.add(objet.get("translate").getAsString());
        }
        if (objet.has("extra") && objet.get("extra").isJsonArray()) {
            JsonArray extra = objet.getAsJsonArray("extra");
            for (JsonElement e : extra) {
                aplatir(e, texte, traductions);
            }
        }
    }

    private static String identifiant(String id) {
        int deuxPoints = id.indexOf(':');
        return deuxPoints >= 0 ? id.substring(deuxPoints + 1) : id;
    }
}
