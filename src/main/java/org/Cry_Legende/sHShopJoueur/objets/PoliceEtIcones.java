package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.Cry_Legende.socle.noms.JeuMojang;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Ce que le client du jeu sait et que le serveur ne sait pas : l'avance en pixels de chaque lettre de la police (pour
 * couper les lignes des étiquettes) et le sprite qui dessine chaque objet (son icône sur l'étiquette). Lus dans le
 * client du jeu, écrits au format de assets/largeurs.yml et assets/icones.yml.
 */
final class PoliceEtIcones {

    /** Textures essayées dans cet ordre pour l'icône d'un objet. */
    private static final List<String> PRIORITE = List.of("layer0", "all", "side", "front", "top", "end", "texture", "cross", "plant",
            "pattern", "particle");

    private final ZipFile client;
    private final Map<String, Map<String, JsonElement>> textures = new HashMap<>();

    private PoliceEtIcones(ZipFile client) {
        this.client = client;
    }

    // ------------------------------------------------------------------ largeurs des lettres

    /** assets/largeurs.yml, après cet en-tête. */
    static String largeursYaml(ZipFile client, String entete) throws IOException {
        Map<Integer, Integer> largeurs = new LinkedHashMap<>();
        new PoliceEtIcones(client).parcourir("minecraft:default", largeurs);
        Map<Integer, List<Integer>> parLargeur = new TreeMap<>();
        for (Map.Entry<Integer, Integer> e : largeurs.entrySet()) {
            parLargeur.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }
        StringBuilder sortie = new StringBuilder(entete).append("autre: 9\n").append("largeurs:\n");
        for (Map.Entry<Integer, List<Integer>> e : parLargeur.entrySet()) {
            StringBuilder lettres = new StringBuilder();
            e.getValue().stream().sorted().forEach(lettres::appendCodePoint);
            sortie.append("  ").append(JeuMojang.chaine(String.valueOf(e.getKey()))).append(": ")
                    .append(JeuMojang.chaine(lettres.toString())).append('\n');
        }
        return sortie.toString();
    }

    private void parcourir(String police, Map<Integer, Integer> largeurs) throws IOException {
        for (JsonElement f : json(chemin(police, "font", ".json")).getAsJsonArray("providers")) {
            JsonObject p = f.getAsJsonObject();
            switch (p.get("type").getAsString()) {
                case "reference" -> parcourir(p.get("id").getAsString(), largeurs);
                case "space" -> {
                    for (Map.Entry<String, JsonElement> e : p.getAsJsonObject("advances").entrySet()) {
                        largeurs.putIfAbsent(e.getKey().codePointAt(0), (int) e.getValue().getAsDouble());
                    }
                }
                case "bitmap" -> bitmap(p, largeurs);
                default -> {
                }
            }
        }
    }

    private void bitmap(JsonObject p, Map<Integer, Integer> largeurs) throws IOException {
        BufferedImage image;
        try (InputStream in = lire(chemin(p.get("file").getAsString(), "textures", ""))) {
            image = ImageIO.read(in);
        }
        List<int[]> lignes = new ArrayList<>();
        int colonnes = 0;
        for (JsonElement l : p.getAsJsonArray("chars")) {
            int[] lettres = l.getAsString().codePoints().toArray();
            lignes.add(lettres);
            colonnes = Math.max(colonnes, lettres.length);
        }
        int hauteurCase = image.getHeight() / lignes.size();
        int largeurCase = image.getWidth() / colonnes;
        double echelle = (p.has("height") ? p.get("height").getAsDouble() : 8) / hauteurCase;
        for (int r = 0; r < lignes.size(); r++) {
            int[] ligne = lignes.get(r);
            for (int c = 0; c < ligne.length; c++) {
                int lettre = ligne[c];
                if (largeurs.containsKey(lettre) || lettre == 0) {
                    continue;
                }
                int x0 = c * largeurCase;
                int y0 = r * hauteurCase;
                int droite = -1;
                for (int x = largeurCase - 1; x >= 0 && droite < 0; x--) {
                    for (int y = 0; y < hauteurCase; y++) {
                        if ((image.getRGB(x0 + x, y0 + y) >>> 24) != 0) {
                            droite = x;
                            break;
                        }
                    }
                }
                largeurs.put(lettre, (int) (0.5 + (droite + 1) * echelle) + 1);
            }
        }
    }

    // ------------------------------------------------------------------ icônes

    /** assets/icones.yml, après cet en-tête. */
    static String iconesYaml(ZipFile client, String entete) throws IOException {
        PoliceEtIcones p = new PoliceEtIcones(client);
        Map<String, String> icones = new TreeMap<>();
        Enumeration<? extends ZipEntry> entrees = client.entries();
        while (entrees.hasMoreElements()) {
            String nom = entrees.nextElement().getName();
            if (!nom.startsWith("assets/minecraft/items/") || !nom.endsWith(".json")) {
                continue;
            }
            String objet = nom.substring("assets/minecraft/items/".length(), nom.length() - ".json".length());
            String modele = premierModele(p.json(nom).get("model"));
            if (modele == null) {
                continue;
            }
            Map<String, JsonElement> t = p.textures(modele);
            String sprite = null;
            for (String cle : PRIORITE) {
                if (t.containsKey(cle)) {
                    sprite = resoudre(t, t.get(cle));
                    if (sprite != null) {
                        break;
                    }
                }
            }
            if (sprite == null && !t.isEmpty()) {
                sprite = resoudre(t, t.values().iterator().next());
            }
            if (sprite == null) {
                continue;
            }
            String chemin = sprite.substring(sprite.indexOf(':') + 1);
            if (chemin.startsWith("item/")) {
                icones.put(objet, "minecraft:items " + sprite);
            } else if (chemin.startsWith("block/")) {
                icones.put(objet, "minecraft:blocks " + sprite);
            }
        }
        StringBuilder sortie = new StringBuilder(entete);
        icones.forEach((objet, icone) -> sortie.append(objet).append(": ").append(JeuMojang.chaine(icone)).append('\n'));
        return sortie.toString();
    }

    /** Textures d'un modèle, celles de ses parents d'abord. */
    private Map<String, JsonElement> textures(String modele) {
        Map<String, JsonElement> deja = this.textures.get(modele);
        if (deja != null) {
            return deja;
        }
        JsonObject m;
        try {
            m = json(chemin(modele, "models", ".json"));
        } catch (IOException e) {
            m = new JsonObject();
        }
        Map<String, JsonElement> t = new LinkedHashMap<>();
        if (m.has("parent")) {
            t.putAll(textures(m.get("parent").getAsString()));
        }
        if (m.has("textures") && m.get("textures").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : m.getAsJsonObject("textures").entrySet()) {
                t.put(e.getKey(), e.getValue());
            }
        }
        this.textures.put(modele, t);
        return t;
    }

    private static String resoudre(Map<String, JsonElement> textures, JsonElement valeur) {
        for (int profondeur = 0; valeur != null && valeur.isJsonPrimitive() && valeur.getAsString().startsWith("#") && profondeur < 10;
             profondeur++) {
            valeur = textures.get(valeur.getAsString().substring(1));
        }
        if (valeur != null && valeur.isJsonObject()) {
            valeur = valeur.getAsJsonObject().get("sprite");
        }
        if (valeur == null || !valeur.isJsonPrimitive()) {
            return null;
        }
        String s = valeur.getAsString();
        return s.contains(":") ? s : "minecraft:" + s;
    }

    /** Le premier modèle d'une définition d'objet (assets/minecraft/items), en suivant ses branches. */
    private static String premierModele(JsonElement definition) {
        if (definition != null && definition.isJsonObject()) {
            JsonObject d = definition.getAsJsonObject();
            JsonElement type = d.get("type");
            JsonElement modele = d.get("model");
            if (type != null && type.isJsonPrimitive() && (type.getAsString().equals("minecraft:model") || type.getAsString().equals("model"))
                    && modele != null && modele.isJsonPrimitive() && modele.getAsJsonPrimitive().isString()) {
                return modele.getAsString();
            }
            JsonElement base = d.get("base");
            if (base != null && base.isJsonPrimitive() && base.getAsJsonPrimitive().isString()) {
                return base.getAsString();
            }
            for (String cle : List.of("model", "fallback", "on_false", "on_true", "cases", "entries")) {
                if (d.has(cle)) {
                    String trouve = premierModele(d.get(cle));
                    if (trouve != null && !trouve.isEmpty()) {
                        return trouve;
                    }
                }
            }
            for (Map.Entry<String, JsonElement> e : d.entrySet()) {
                String trouve = premierModele(e.getValue());
                if (trouve != null && !trouve.isEmpty()) {
                    return trouve;
                }
            }
        } else if (definition != null && definition.isJsonArray()) {
            for (JsonElement e : definition.getAsJsonArray()) {
                String trouve = premierModele(e);
                if (trouve != null && !trouve.isEmpty()) {
                    return trouve;
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ fichiers du client

    /** « minecraft:block/dirt » → assets/minecraft/<dossier>/block/dirt<suffixe>. */
    private static String chemin(String id, String dossier, String suffixe) {
        int deuxPoints = id.indexOf(':');
        String espace = deuxPoints >= 0 ? id.substring(0, deuxPoints) : "minecraft";
        String reste = deuxPoints >= 0 ? id.substring(deuxPoints + 1) : id;
        return "assets/" + espace + "/" + dossier + "/" + reste + suffixe;
    }

    private InputStream lire(String chemin) throws IOException {
        ZipEntry e = this.client.getEntry(chemin);
        if (e == null) {
            throw new IOException(chemin + " absent du client du jeu");
        }
        return this.client.getInputStream(e);
    }

    private JsonObject json(String chemin) throws IOException {
        try (InputStream in = lire(chemin)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
