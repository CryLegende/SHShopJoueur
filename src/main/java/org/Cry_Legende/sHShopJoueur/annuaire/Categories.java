package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Les catégories de « Shops joueurs » (categories.yml) : un objet va dans la première catégorie qui le reconnaît, par
 * sa famille d'objets.yml ou par le nom de l'objet du jeu (avec *), puis « tous les blocs », puis « tout le reste ».
 */
public final class Categories {

    /** Une catégorie : nom en codes &, icône, et ce qu'elle reconnaît. */
    public record Categorie(String id, String nom, Material icone, Set<String> familles, List<Pattern> objets, boolean blocs,
                            boolean reste) {
    }

    private final List<Categorie> ordre;
    private final Predicate<String> estUnBloc;
    private final Map<String, String> memoire = new ConcurrentHashMap<>();

    private Categories(List<Categorie> ordre, Predicate<String> estUnBloc) {
        this.ordre = ordre;
        this.estUnBloc = estUnBloc;
    }

    /** « estUnBloc » : le nom d'objet du jeu (« DIRT ») est-il un bloc. Une icône que le jeu ne connaît pas devient un coffre. */
    public static Categories lire(ConfigurationSection c, Predicate<String> estUnBloc, Logger logger) {
        ConfigurationSection section = c.getConfigurationSection("categories");
        if (section == null) {
            throw new IllegalArgumentException("categories : section absente");
        }
        List<Categorie> ordre = new ArrayList<>();
        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Material icone = NomsJeu.materiau(s.getString("icone", "CHEST"), logger, "categories.yml (categories." + id + ".icone)");
            List<Pattern> objets = new ArrayList<>();
            for (String motif : s.getStringList("objets")) {
                objets.add(Pattern.compile(motif.toUpperCase(Locale.ROOT).replace("*", ".*")));
            }
            ordre.add(new Categorie(id, s.getString("nom", id), icone == null ? Material.CHEST : icone, Set.copyOf(s.getStringList("familles")), List.copyOf(objets),
                    s.getBoolean("tous-les-blocs"), s.getBoolean("tout-le-reste")));
        }
        return new Categories(List.copyOf(ordre), estUnBloc);
    }

    public List<Categorie> ordre() {
        return this.ordre;
    }

    /** Catégorie d'une identité d'objet (« cles|minecraft:tripwire_hook|… » ou « exact|minecraft:dirt|… »), ou null. */
    public String de(String identite) {
        return this.memoire.computeIfAbsent(identite, this::calculer);
    }

    private String calculer(String identite) {
        String[] morceaux = identite.split("\\|", 3);
        String famille = morceaux[0];
        String materiau = morceaux.length > 1 ? morceaux[1] : "";
        int deuxPoints = materiau.indexOf(':');
        String nom = (deuxPoints >= 0 ? materiau.substring(deuxPoints + 1) : materiau).toUpperCase(Locale.ROOT);
        for (Categorie c : this.ordre) {
            if (c.familles().contains(famille)) {
                return c.id();
            }
            for (Pattern p : c.objets()) {
                if (p.matcher(nom).matches()) {
                    return c.id();
                }
            }
            if (c.blocs() && this.estUnBloc.test(nom)) {
                return c.id();
            }
            if (c.reste()) {
                return c.id();
            }
        }
        return null;
    }
}
