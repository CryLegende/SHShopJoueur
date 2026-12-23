package org.Cry_Legende.sHShopJoueur;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Textes de messages.yml. Le fichier livré dans le jar sert de valeurs par défaut : une clé absente du fichier du
 * serveur reprend le texte livré, une chaîne vide rend le message muet. Les messages de chat sont rangés par type
 * (succes, info, alerte, erreur) et le préfixe prend la couleur du type.
 */
public final class Messages {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final YamlConfiguration fichier;

    private Messages(YamlConfiguration fichier) {
        this.fichier = fichier;
    }

    /** Lit le fichier du serveur avec la copie du jar en valeurs par défaut ; lève une exception si le YAML est illisible. */
    public static Messages charger(File fichierServeur, InputStream copieJar) throws Exception {
        YamlConfiguration serveur = new YamlConfiguration();
        serveur.load(fichierServeur);
        if (copieJar != null) {
            try (InputStreamReader lecteur = new InputStreamReader(copieJar, StandardCharsets.UTF_8)) {
                serveur.setDefaults(YamlConfiguration.loadConfiguration(lecteur));
            }
        }
        return new Messages(serveur);
    }

    /** Clé à employer pour un nombre : « clé-un » quand il vaut 1 et que cette clé existe (singulier), sinon la clé. */
    public String accord(String cle, long n) {
        return n == 1 && this.fichier.contains(cle + "-un") ? cle + "-un" : cle;
    }

    /** Texte d'une clé, variables remplacées, codes & laissés tels quels ("" si la clé n'existe nulle part). */
    public String brut(String cle, Map<String, String> variables) {
        String texte = this.fichier.getString(cle);
        return texte == null ? "" : remplacer(texte, variables);
    }

    /**
     * Message de chat : préfixe dans la couleur du type (premier segment de la clé), puis le texte. Vide = muet. Une
     * [/commande] écrite dans le texte de messages.yml devient cliquable (le clic la lance, le survol le dit) ; ce
     * qu'apportent les variables (noms de joueurs, d'objets) ne l'est jamais.
     */
    public Component chat(String cle, Map<String, String> variables) {
        String texte = brut(cle, variables);
        if (texte.isEmpty()) {
            return Component.empty();
        }
        String type = cle.contains(".") ? cle.substring(0, cle.indexOf('.')) : "info";
        String couleur = this.fichier.getString("couleurs." + type);
        String prefixe = remplacer(this.fichier.getString("prefixe", ""), Map.of("couleur", couleur == null ? "e" : couleur));
        Component message = LEGACY.deserialize(prefixe + texte);
        // getString(cle) : le texte du serveur, ou celui du jar quand la clé manque (getString(cle, "") ignorerait le jar)
        for (String commande : commandes(this.fichier.getString(cle))) {
            message = cliquable(message, commande);
        }
        return message;
    }

    private static final java.util.regex.Pattern COMMANDE = java.util.regex.Pattern.compile("\\[(/[^\\[\\]{}]+)]");

    /** Les [/commandes] écrites telles quelles dans un texte (sans variable dedans). */
    static List<String> commandes(String modele) {
        List<String> trouvees = new ArrayList<>();
        if (modele == null || modele.indexOf("[/") < 0) {
            return trouvees;
        }
        java.util.regex.Matcher m = COMMANDE.matcher(modele);
        while (m.find()) {
            String commande = m.group(1).trim();
            if (!commande.isEmpty() && !trouvees.contains(commande)) {
                trouvees.add(commande);
            }
        }
        return trouvees;
    }

    private Component cliquable(Component message, String commande) {
        String survol = brut("clic-commande", Map.of("commande", commande));
        return message.replaceText(net.kyori.adventure.text.TextReplacementConfig.builder()
                .match(java.util.regex.Pattern.compile(java.util.regex.Pattern.quote("[" + commande + "]")))
                .replacement((trouve, morceau) -> {
                    morceau.clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(commande));
                    if (!survol.isEmpty()) {
                        morceau.hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(LEGACY.deserialize(survol)));
                    }
                    return morceau;
                })
                .build());
    }

    /**
     * Un bouton à mettre dans un message de chat : le texte de « cle », celui de « cle-survol » quand la souris est dessus, et
     * la commande que lance le clic.
     */
    public Component bouton(String cle, String commande) {
        Component bouton = LEGACY.deserialize(brut(cle, Map.of())).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand(commande));
        String survol = brut(cle + "-survol", Map.of());
        return survol.isEmpty() ? bouton : bouton.hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(LEGACY.deserialize(survol)));
    }

    /** Le message de chat de cette clé, où {bouton} devient ce bouton. */
    public Component chatAvec(String cle, Map<String, String> variables, Component bouton) {
        return avec(chat(cle, variables), "bouton", bouton);
    }

    /** Texte sans préfixe (menus, étiquettes, fenêtres), jamais en italique par défaut (noms et descriptions d'objets). */
    public Component texte(String cle, Map<String, String> variables) {
        return droit(LEGACY.deserialize(brut(cle, variables)));
    }

    /**
     * Texte sans préfixe où {nom} devient un texte déjà coloré (le nom d'un objet avec ses couleurs) ; le texte autour
     * garde ses propres codes &.
     */
    public Component texteAvec(String cle, Map<String, String> variables, String nom, Component valeur) {
        return droit(avec(LEGACY.deserialize(brut(cle, variables)), nom, valeur));
    }

    private static Component avec(Component texte, String nom, Component valeur) {
        return texte.replaceText(net.kyori.adventure.text.TextReplacementConfig.builder()
                .matchLiteral("{" + nom + "}").replacement(valeur).build());
    }

    private static Component droit(Component texte) {
        return texte.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Texte déjà rempli avec ses codes &, jamais en italique. */
    public static Component depuisTexte(String texte) {
        return droit(LEGACY.deserialize(texte));
    }

    /** Le même texte en gris, sans gras ni couleurs (bouton impossible pour l'instant). */
    public static Component gris(Component texte) {
        return Component.text(PlainTextComponentSerializer.plainText().serialize(texte), NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    /** Lignes sans préfixe (description d'un objet de menu). */
    public List<Component> lignes(String cle, Map<String, String> variables) {
        List<Component> lignes = new ArrayList<>();
        for (String ligne : this.fichier.getStringList(cle)) {
            lignes.add(droit(LEGACY.deserialize(remplacer(ligne, variables))));
        }
        return lignes;
    }

    /** Lignes brutes d'une liste (codes & laissés tels quels). */
    public List<String> liste(String cle) {
        return List.copyOf(this.fichier.getStringList(cle));
    }

    /** Envoie un message de chat, sauf s'il est vide. */
    public void envoyer(CommandSender destinataire, String cle, Map<String, String> variables) {
        if (!brut(cle, variables).isEmpty()) {
            destinataire.sendMessage(chat(cle, variables));
        }
    }

    public void envoyer(CommandSender destinataire, String cle) {
        envoyer(destinataire, cle, Map.of());
    }

    /** Remplace chaque {nom} connu par sa valeur ; une accolade inconnue ou sans fin reste telle quelle. */
    static String remplacer(String texte, Map<String, String> variables) {
        if (variables.isEmpty() || texte.indexOf('{') < 0) {
            return texte;
        }
        StringBuilder sortie = new StringBuilder(texte.length() + 16);
        int i = 0;
        while (i < texte.length()) {
            char c = texte.charAt(i);
            if (c == '{') {
                int fin = texte.indexOf('}', i + 1);
                if (fin > i) {
                    String valeur = variables.get(texte.substring(i + 1, fin));
                    if (valeur != null) {
                        sortie.append(valeur);
                        i = fin + 1;
                        continue;
                    }
                }
            }
            sortie.append(c);
            i++;
        }
        return sortie.toString();
    }
}
