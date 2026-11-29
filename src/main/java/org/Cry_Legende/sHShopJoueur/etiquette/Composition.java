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
 * les remplace (rupture, plein, plus de SHCoins, pause). Quand un joueur vise le shop, la même étiquette grandit vers
 * le haut avec le propriétaire, le stock, le prix à l'unité et ce qu'il faut cliquer.
 */
public final class Composition {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final char INSECABLE = ' ';
    private static final String LOQUET = "       ";

    /** Les mots de l'étiquette (messages.yml, section etiquettes), en codes &. */
    public record Textes(String vend, String rachete, String rupture, String plein, String sansArgent, String pause,
                         List<String> visee, String unitaire) {
    }

    /** Un côté du shop : son état et le prix d'un lot en centimes (ABSENT : le shop ne fait pas ce côté). */
    public record Cote(EtatShop etat, long prix) {
    }

    /** Ce qu'affiche l'étiquette ; « icone » peut être null (pas d'icône connue). */
    public record Contenu(Settings.Niveau niveau, int niveauMaximum, Component icone, List<List<Segment>> nom, Cote vente,
                          Cote rachat) {
    }

    /** Ce que la visée ajoute ; un prix à l'unité de -1 n'est pas montré. */
    public record Details(String proprietaire, int stock, long unitaireVente, long unitaireRachat) {
    }

    private Composition() {
    }

    public static Component etiquette(Contenu c, Textes t) {
        TextComponent.Builder texte = Component.text();
        texte.append(jauge(c.niveau(), c.niveauMaximum()));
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
        TextComponent.Builder texte = Component.text();
        List<String> lignes = new ArrayList<>();
        Map<String, String> v = Map.of("proprietaire", d.proprietaire(), "stock", insecable(Prix.ecrireEntier(d.stock())));
        for (int i = 0; i < t.visee().size(); i++) {
            lignes.add(remplacer(t.visee().get(i), v));
            if (i == 1) {
                if (d.unitaireVente() >= 0) {
                    lignes.add(remplacer(t.unitaire(), Map.of("unitaire", Prix.ecrireInsecable(d.unitaireVente()))));
                } else if (d.unitaireRachat() >= 0) {
                    lignes.add(remplacer(t.unitaire(), Map.of("unitaire", Prix.ecrireInsecable(d.unitaireRachat()))));
                }
            }
        }
        for (String ligne : lignes) {
            texte.append(LEGACY.deserialize(ligne)).append(Component.newline());
        }
        // deux lignes vides au-dessus de la jauge : le loquet monte jusque-là, il ne cache aucune ligne de la visée
        texte.append(Component.text(" ")).append(Component.newline());
        texte.append(Component.text(" ")).append(Component.newline());
        return texte.append(etiquette(c, t)).build();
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
                default -> LEGACY.deserialize(t.sansArgent());
            });
        }
        return lignes;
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
