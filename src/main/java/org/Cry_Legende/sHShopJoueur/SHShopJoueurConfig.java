package org.Cry_Legende.sHShopJoueur;

import org.bukkit.configuration.file.YamlConfiguration;

/** Fichiers YAML du serveur lus avec la copie du jar en valeurs par défaut : une clé absente reprend la valeur livrée. */
final class SHShopJoueurConfig {

    private SHShopJoueurConfig() {
    }

    static YamlConfiguration avecDefauts(YamlConfiguration serveur, YamlConfiguration livre) {
        serveur.setDefaults(livre);
        return serveur;
    }
}
