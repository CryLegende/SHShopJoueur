package org.Cry_Legende.sHShopJoueur;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Shops des joueurs : Coffre boutique, stock par niveau, étiquette sur le coffre, liste « Shops joueurs ». */
public final class SHShopJoueur extends JavaPlugin {

    /** Fichiers de contenu livrés dans le jar et copiés au premier démarrage. */
    private static final List<String> FICHIERS = List.of("messages.yml");

    private static SHShopJoueur instance;

    private volatile Settings settings;
    private volatile Messages messages;

    public static SHShopJoueur instance() {
        return instance;
    }

    public Settings settings() {
        return this.settings;
    }

    public Messages messages() {
        return this.messages;
    }

    @Override
    public void onEnable() {
        instance = this;
        Permissions.enregistrerManquantes(this);
        saveDefaultConfig();
        for (String fichier : FICHIERS) {
            if (!new File(getDataFolder(), fichier).exists()) {
                saveResource(fichier, false);
            }
        }
        try {
            recharger();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Configuration illisible, le plugin s'arrête : " + e.getMessage(), e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info(this.messages.brut("textes.console-pret", Map.of("base", "non", "shops", "0")));
    }

    @Override
    public void onDisable() {
        instance = null;
    }

    /**
     * Relit config.yml et messages.yml. Un fichier illisible lève une exception qui nomme le fichier ; la
     * configuration en place reste alors active.
     */
    public void recharger() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        File fichierConfig = new File(getDataFolder(), "config.yml");
        try {
            config.load(fichierConfig);
        } catch (Exception e) {
            throw new Exception("config.yml : " + e.getMessage(), e);
        }
        Settings nouveauxReglages;
        try {
            nouveauxReglages = Settings.lire(config);
        } catch (IllegalArgumentException e) {
            throw new Exception("config.yml : " + e.getMessage(), e);
        }
        Messages nouveauxMessages;
        try (InputStream copie = getResource("messages.yml")) {
            nouveauxMessages = Messages.charger(new File(getDataFolder(), "messages.yml"), copie);
        } catch (Exception e) {
            throw new Exception("messages.yml : " + e.getMessage(), e);
        }
        this.settings = nouveauxReglages;
        this.messages = nouveauxMessages;
    }
}
