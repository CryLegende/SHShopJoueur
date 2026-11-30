package org.Cry_Legende.sHShopJoueur.etiquette;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.Cry_Legende.sHShopJoueur.prix.Prix;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le texte d'une étiquette, toujours sur 6 lignes pour qu'un mur de shops reste aligné : la jauge du niveau coupée en
 * deux autour du loquet, une ligne vide, l'icône et le nom (deux lignes), puis la vente et le rachat, ou l'état qui
 * les remplace (rupture, plein, plus de SHCoins, rachat terminé, pause). Quand un joueur vise le shop, la même
 * étiquette grandit vers le haut : pour un client, le propriétaire, le stock d'un shop qui vend, ce qu'un shop qui
 * rachète rachète encore, le prix à l'unité et quoi cliquer ; pour qui gère le shop (propriétaire, membre de l'île),
 * le stock sur la capacité, ce qu'il rachète encore et sa limite, et quoi cliquer pour gérer.
 */
public final class Composition {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final char INSECABLE = ' ';
    private static final String LOQUET = "       ";

    /** Qui vise le shop : un client, son propriétaire, ou un membre de l'île qui le gère. */
    public enum Role { CLIENT, PROPRIETAIRE, MEMBRE }

    /** Les lignes d'une visée (client ou gérant), en codes &. */
    /**
     * Les lignes d'une visée. rachats : quand la place de la réserve ou les SHCoins du propriétaire arrêtent le rachat
     * ({cause} : le texte de « causes », place ou argent) ; rachatsLimite : quand c'est la limite fixée.
     */
    public record Visee(String titre, String stock, String rachats, String rachatsLimite, Map<String, String> causes, List<String> aide) {
    }

    /**
     * Les mots de l'étiquette (messages.yml, section etiquettes), en codes &. titreMembre : titre de la visée d'un membre
     * de l'île qui gère le shop ; attente : lignes d'un Coffre boutique posé pas encore réglé.
     */
    public record Textes(String vend, String rachete, String rupture, String plein, String sansArgent, String pause,
                         String limite, Visee client, Visee gerant, String titreMembre, String unitaire, List<String> attente) {
    }

    /** Un côté du shop : son état et le prix d'un lot en centimes (ABSENT : le shop ne fait pas ce côté). */
    public record Cote(EtatShop etat, long prix) {
    }

    /** Ce qu'affiche l'étiquette ; « icone » peut être null (pas d'icône connue). */
    public record Contenu(Settings.Niveau niveau, int niveauMaximum, Component icone, List<List<Segment>> nom, Cote vente,
                          Cote rachat) {
    }

    /**
     * Ce que la visée ajoute. stock : -1 pour un client face à un shop qui ne vend pas ; rachats : ce que le shop rachète
     * encore (-1 s'il ne rachète pas) ; limite : sa limite de rachat (-1 sans limite) ; un prix à l'unité de -1 n'est pas
     * montré.
     */
    public record Details(String proprietaire, int stock, int capacite, int rachats, int limite, long unitaireVente,
                          long unitaireRachat, Role role, String cause) {
    }

    private Composition() {
    }

    public static Component etiquette(Contenu c, Textes t) {
        return etiquette(c, t, true);
    }

    /**
     * « jauge » : les points du niveau, montrés aux seuls membres de l'île ; sans eux la première ligne reste vide, à la
     * même hauteur que les étiquettes voisines.
     */
    public static Component etiquette(Contenu c, Textes t, boolean jauge) {
        TextComponent.Builder texte = Component.text();
        texte.append(jauge ? jauge(c.niveau(), c.niveauMaximum()) : Component.text(" "));
        texte.append(Component.newline()).append(Component.text(" "));
        texte.append(Component.newline());
        if (c.icone() != null) {
            texte.append(c.icone()).append(Component.text(" "));
        }
        texte.append(ligne(c.nom().isEmpty() ? List.of() : c.nom().getFirst()));
        texte.append(Component.newline());
        texte.append(c.nom().size() > 1 ? ligne(c.nom().get(1)) : Component.text(" "));
        List<Component> cotes = cotes(c, t);
        for (int i = 0; i < 2; i++) {
            texte.append(Component.newline()).append(i < cotes.size() ? cotes.get(i) : Component.text(" "));
        }
        return texte.build();
    }

    public static Component visee(Contenu c, Details d, Textes t) {
        return visee(c, d, t, true);
    }

    /** La visée de ce joueur ; « jauge » comme pour l'étiquette (membres de l'île seulement). */
    public static Component visee(Contenu c, Details d, Textes t, boolean jauge) {
        TextComponent.Builder texte = Component.text();
        Visee visee = d.role() == Role.CLIENT ? t.client() : t.gerant();
        Map<String, String> v = Map.of("proprietaire", d.proprietaire(), "stock", insecable(Prix.ecrireEntier(Math.max(0, d.stock()))),
                "capacite", insecable(Prix.ecrireEntier(d.capacite())), "rachats", insecable(Prix.ecrireEntier(Math.max(0, d.rachats()))),
                "limite", insecable(Prix.ecrireEntier(Math.max(0, d.limite()))));
        List<String> lignes = new ArrayList<>();
        lignes.add(remplacer(d.role() == Role.MEMBRE ? t.titreMembre() : visee.titre(), v));
        // le stock d'un shop qui ne fait que racheter n'intéresse pas le client : ce qu'il rachète encore, si
        if (d.stock() >= 0) {
            lignes.add(remplacer(visee.stock(), v));
        }
        if (d.rachats() >= 0) {
            // ce qui arrête le rachat à ce nombre : la limite fixée, la place de la réserve ou les SHCoins du propriétaire
            boolean parLimite = "limite".equals(d.cause()) || (d.cause() == null && d.limite() >= 0);
            Map<String, String> avecCause = new java.util.HashMap<>(v);
            avecCause.put("cause", visee.causes().getOrDefault(d.cause() == null ? "" : d.cause(), ""));
            lignes.add(remplacer(parLimite ? visee.rachatsLimite() : visee.rachats(), avecCause));
        }
        if (d.unitaireVente() >= 0) {
            lignes.add(remplacer(t.unitaire(), Map.of("unitaire", Prix.ecrireInsecable(d.unitaireVente()))));
        } else if (d.unitaireRachat() >= 0) {
            lignes.add(remplacer(t.unitaire(), Map.of("unitaire", Prix.ecrireInsecable(d.unitaireRachat()))));
        }
        for (String aide : visee.aide()) {
            lignes.add(remplacer(aide, v));
        }
        for (String ligne : lignes) {
            texte.append(LEGACY.deserialize(ligne)).append(Component.newline());
        }
        // deux lignes vides au-dessus de la jauge : le loquet monte jusque-là, il ne cache aucune ligne de la visée
        texte.append(Component.text(" ")).append(Component.newline());
        texte.append(Component.text(" ")).append(Component.newline());
        return texte.append(etiquette(c, t, jauge)).build();
    }

    /** Le texte des lignes de vente et de rachat (ou de leur état), pour mesurer leur largeur. */
    public static List<String> textesCotes(Contenu c, Textes t) {
        return cotes(c, t).stream()
                .map(l -> net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(l)).toList();
    }

    private static List<Component> cotes(Contenu c, Textes t) {
        List<Component> lignes = new ArrayList<>();
        if (c.vente().etat() == EtatShop.PAUSE || c.rachat().etat() == EtatShop.PAUSE) {
            lignes.add(LEGACY.deserialize(t.pause()));
            return lignes;
        }
        if (c.vente().etat() != EtatShop.ABSENT) {
            lignes.add(c.vente().etat() == EtatShop.OUVERT ? prix(t.vend(), c.vente().prix())
                    : LEGACY.deserialize(t.rupture()));
        }
        if (c.rachat().etat() != EtatShop.ABSENT) {
            lignes.add(switch (c.rachat().etat()) {
                case OUVERT -> prix(t.rachete(), c.rachat().prix());
                case PLEIN -> LEGACY.deserialize(t.plein());
                case LIMITE -> LEGACY.deserialize(t.limite());
                default -> LEGACY.deserialize(t.sansArgent());
            });
        }
        return lignes;
    }

    /**
     * Un Coffre boutique posé mais pas encore réglé : sa jauge, une ligne vide puis ses lignes (nom, quoi faire), sur 6
     * lignes comme un shop.
     */
    public static Component attente(Settings.Niveau niveau, int niveauMaximum, Textes t) {
        return attente(niveau, niveauMaximum, t, true);
    }

    /** Un Coffre boutique pas encore réglé ; « jauge » comme pour l'étiquette d'un shop. */
    public static Component attente(Settings.Niveau niveau, int niveauMaximum, Textes t, boolean jauge) {
        TextComponent.Builder texte = Component.text();
        texte.append(jauge ? jauge(niveau, niveauMaximum) : Component.text(" "));
        texte.append(Component.newline()).append(Component.text(" "));
        for (int i = 0; i < 4; i++) {
            texte.append(Component.newline());
            texte.append(i < t.attente().size() ? LEGACY.deserialize(t.attente().get(i)) : Component.text(" "));
        }
        return texte.build();
    }

    /** « Vend 1 000 » : le mot, une espace insécable et le prix aux milliers insécables. */
    private static Component prix(String mot, long centimes) {
        return LEGACY.deserialize(mot + INSECABLE + Prix.ecrireInsecable(centimes));
    }

    /** Les points du niveau, la moitié de chaque côté du loquet. */
    private static Component jauge(Settings.Niveau niveau, int maximum) {
        TextColor couleur = couleur(niveau.couleur());
        TextComponent.Builder jauge = Component.text();
        int moitie = (maximum + 1) / 2;
        for (int i = 0; i < maximum; i++) {
            if (i == moitie) {
                jauge.append(Component.text(LOQUET));
            }
            boolean plein = i < niveau.numero();
            jauge.append(Component.text(plein ? "●" : "○", plein ? couleur : NamedTextColor.DARK_GRAY));
        }
        return jauge.build();
    }

    private static Component ligne(List<Segment> segments) {
        if (segments.isEmpty()) {
            return Component.text(" ");
        }
        TextComponent.Builder ligne = Component.text();
        for (Segment s : segments) {
            Component morceau = Component.text(s.texte(), couleur(s.couleur()));
            ligne.append(s.gras() ? morceau.decorate(TextDecoration.BOLD) : morceau);
        }
        return ligne.build();
    }

    /** Couleur d'un segment (nom du jeu ou #rrggbb), pour les menus. */
    public static TextColor couleurPublique(String nom) {
        return couleur(nom);
    }

    static TextColor couleur(String nom) {
        if (nom != null && nom.startsWith("#")) {
            TextColor hex = TextColor.fromHexString(nom);
            return hex != null ? hex : NamedTextColor.WHITE;
        }
        NamedTextColor nommee = nom == null ? null : NamedTextColor.NAMES.value(nom);
        return nommee != null ? nommee : NamedTextColor.WHITE;
    }

    private static String insecable(String texte) {
        return texte.replace(' ', INSECABLE);
    }

    private static String remplacer(String texte, Map<String, String> variables) {
        String sortie = texte;
        for (Map.Entry<String, String> e : variables.entrySet()) {
            sortie = sortie.replace("{" + e.getKey() + "}", e.getValue());
        }
        return sortie;
    }
}
