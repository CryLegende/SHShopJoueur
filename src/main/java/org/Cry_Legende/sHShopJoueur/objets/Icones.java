package org.Cry_Legende.sHShopJoueur.objets;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** Icône de chaque objet sur les étiquettes (assets/icones.yml) : un sprite d'un atlas du jeu, dessiné par le client. */
public final class Icones {

    /** « minecraft:blocks » + « minecraft:block/dirt », ou « minecraft:items » + « minecraft:item/diamond ». */
    public record Icone(String atlas, String sprite) {
    }

    private final Map<String, Icone> icones;

    private Icones(Map<String, Icone> icones) {
        this.icones = icones;
    }

    public static Icones charger(Reader lecteur) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('|');
        try {
            yaml.load(lecteur);
        } catch (Exception e) {
            throw new IllegalArgumentException("icones.yml illisible : " + e.getMessage(), e);
        }
        Map<String, Icone> icones = new HashMap<>();
        for (String objet : yaml.getKeys(false)) {
            String valeur = yaml.getString(objet, "").trim();
            int espace = valeur.indexOf(' ');
            if (espace > 0) {
                icones.put(objet, new Icone(valeur.substring(0, espace), valeur.substring(espace + 1).trim()));
            }
        }
        return new Icones(Map.copyOf(icones));
    }

    /** Icône d'un objet par son identifiant (« dirt »), ou null s'il n'en a pas. */
    public Icone de(String id) {
        return this.icones.get(id);
    }
}
