package org.Cry_Legende.sHShopJoueur;

import org.Cry_Legende.sHShopJoueur.boutique.Registre;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.BaseDeDonnees;
import org.Cry_Legende.sHShopJoueur.donnees.DepotShops;
import org.Cry_Legende.sHShopJoueur.donnees.Ecrivain;
import org.Cry_Legende.sHShopJoueur.donnees.Journal;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;
import org.Cry_Legende.sHShopJoueur.objets.MoteurIdentite;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Shops des joueurs : Coffre boutique, stock par niveau, étiquette sur le coffre, liste « Shops joueurs ». */
public final class SHShopJoueur extends JavaPlugin {

    /** Fichiers de contenu livrés dans le jar et copiés au premier démarrage. */
    private static final List<String> FICHIERS = List.of("messages.yml", "objets.yml");

    private static SHShopJoueur instance;

    private volatile Settings settings;
    private volatile Messages messages;
    private final Registre registre = new Registre();
    private LecteurObjet lecteur;
    private BaseDeDonnees base;
    private DepotShops depot;
    private Ecrivain ecrivain;
    private Journal journal;

    public static SHShopJoueur instance() {
        return instance;
    }

    public Settings settings() {
        return this.settings;
    }

    public Messages messages() {
        return this.messages;
    }

    public Registre registre() {
        return this.registre;
    }

    public LecteurObjet lecteur() {
        return this.lecteur;
    }

    public DepotShops depot() {
        return this.depot;
    }

    public Ecrivain ecrivain() {
        return this.ecrivain;
    }

    public Journal journal() {
        return this.journal;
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
        try {
            this.base = BaseDeDonnees.ouvrir(this.settings.base());
            this.base.creerTables();
            this.depot = new DepotShops(this.base, this.settings.serveur());
            for (Shop shop : this.depot.chargerTous()) {
                this.registre.ajouter(shop);
            }
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Base de données injoignable, le plugin s'arrête : " + e.getMessage(), e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.journal = new Journal(new File(getDataFolder(), "ventes.log"), this.base, getLogger());
        this.ecrivain = new Ecrivain(this, this.registre, this.depot, id -> null);
        this.ecrivain.demarrer(this.settings.ecritureSecondes());
        getLogger().info(this.messages.brut("textes.console-pret",
                Map.of("base", "oui", "shops", String.valueOf(this.registre.tous().size()))));
    }

    @Override
    public void onDisable() {
        if (this.ecrivain != null) {
            this.ecrivain.vider();
        }
        if (this.journal != null) {
            this.journal.close();
        }
        if (this.base != null) {
            this.base.close();
        }
        instance = null;
    }

    /**
     * Relit config.yml, messages.yml et objets.yml. Un fichier illisible lève une exception qui nomme le fichier ; la
     * configuration en place reste alors active.
     */
    public void recharger() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        try (InputStream copie = getResource("config.yml")) {
            config.load(new File(getDataFolder(), "config.yml"));
            if (copie != null) {
                SHShopJoueurConfig.avecDefauts(config,
                        YamlConfiguration.loadConfiguration(new InputStreamReader(copie, StandardCharsets.UTF_8)));
            }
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
        MoteurIdentite moteur;
        try (InputStreamReader lecteurFichier = new InputStreamReader(
                Files.newInputStream(new File(getDataFolder(), "objets.yml").toPath()), StandardCharsets.UTF_8)) {
            moteur = MoteurIdentite.charger(lecteurFichier);
        } catch (Exception e) {
            throw new Exception("objets.yml : " + e.getMessage(), e);
        }
        this.settings = nouveauxReglages;
        this.messages = nouveauxMessages;
        if (this.lecteur == null) {
            this.lecteur = new LecteurObjet(moteur);
        } else {
            this.lecteur.changerMoteur(moteur);
        }
    }
}
