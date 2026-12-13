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

    /**
     * Les lignes d'une visée (client ou gérant), en codes &. rachats : quand la place de la réserve ou les SHCoins du
     * propriétaire arrêtent le rachat ({cause} : le texte de « causes », place ou argent) ; rachatsLimite : quand c'est la
     * limite fixée. aide : les lignes du joueur debout ({direct} : le texte de « direct », achat, vente ou les-deux,
     * selon ce que fait le shop) ; accroupi : ce que fait chaque clic quand il est accroupi (achat et vente pour un
     * client, avec {lot} ; reglages pour qui gère le shop).
     */
    public record Visee(String titre, String stock, String rachats, String rachatsLimite, Map<String, String> causes, List<String> aide,
                        Map<String, String> direct, Map<String, String> accroupi) {

        public Visee(String titre, String stock, String rachats, String rachatsLimite, Map<String, String> causes, List<String> aide) {
            this(titre, stock, rachats, rachatsLimite, causes, aide, Map.of(), Map.of());
        }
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
                          long unitaireRachat, Role role, String cause, int lot, boolean vend, boolean rachete, boolean accroupi) {

        /** Sans l'aide accroupie : lot de 1, le shop vend s'il a un stock montré, rachète s'il a un rachat montré. */
        public Details(String proprietaire, int stock, int capacite, int rachats, int limite, long unitaireVente,
                       long unitaireRachat, Role role, String cause) {
            this(proprietaire, stock, capacite, rachats, limite, unitaireVente, unitaireRachat, role, cause, 1, stock >= 0, rachats >= 0, false);
        }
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
        Map<String, String> v = Map.of("ile", d.proprietaire(), "proprietaire", d.proprietaire(), "stock", insecable(Prix.ecrireEntier(Math.max(0, d.stock()))),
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
        lignes.addAll(aide(visee, d, v));
        for (String ligne : lignes) {
            texte.append(LEGACY.deserialize(ligne)).append(Component.newline());
        }
        // deux lignes vides au-dessus de la jauge : le loquet monte jusque-là, il ne cache aucune ligne de la visée
        texte.append(Component.text(" ")).append(Component.newline());
        texte.append(Component.text(" ")).append(Component.newline());
        return texte.append(etiquette(c, t, jauge)).build();
    }

    /**
     * Les lignes d'aide en bas de la visée. Debout : celles du fichier, {direct} disant ce que permet l'accroupi (achat,
     * vente ou les deux). Accroupi : ce que fait chaque clic, achat (clic droit) et vente (clic gauche) d'un lot pour un
     * client, les réglages pour qui gère le shop. Sans texte pour l'accroupi, les lignes debout restent.
     */
    private static List<String> aide(Visee visee, Details d, Map<String, String> v) {
        List<String> lignes = new ArrayList<>();
        if (d.accroupi() && !visee.accroupi().isEmpty()) {
            Map<String, String> avecLot = new java.util.HashMap<>(v);
            avecLot.put("lot", insecable(Prix.ecrireEntier(d.lot())));
            if (d.role() == Role.CLIENT) {
                if (d.vend() && visee.accroupi().containsKey("achat")) {
                    lignes.add(remplacer(visee.accroupi().get("achat"), avecLot));
                }
                if (d.rachete() && visee.accroupi().containsKey("vente")) {
                    lignes.add(remplacer(visee.accroupi().get("vente"), avecLot));
                }
            } else if (visee.accroupi().containsKey("reglages")) {
                lignes.add(remplacer(visee.accroupi().get("reglages"), avecLot));
            }
            if (!lignes.isEmpty()) {
                return lignes;
            }
        }
        String cle = d.vend() && d.rachete() ? "les-deux" : d.vend() ? "achat" : "vente";
        Map<String, String> avecDirect = new java.util.HashMap<>(v);
        avecDirect.put("direct", visee.direct().getOrDefault(cle, ""));
        for (String aide : visee.aide()) {
            // un shop qui ne vend ni ne rachète n'a pas d'achat direct à annoncer
            if (!d.vend() && !d.rachete() && aide.contains("{direct}")) {
                continue;
            }
            lignes.add(remplacer(aide, avecDirect));
        }
        return lignes;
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

    /**
     * « Vend 1 000 SHC » : le texte de messages.yml, {prix} remplacé par le prix aux milliers insécables, toutes ses espaces
     * insécables (une ligne de prix ne se coupe jamais). Un texte sans {prix} (« Vend ») reçoit le prix à la fin.
     */
    private static Component prix(String mot, long centimes) {
        String modele = mot.contains("{prix}") ? mot : mot + " {prix}";
        return LEGACY.deserialize(modele.replace(' ', INSECABLE).replace("{prix}", Prix.ecrireInsecable(centimes)));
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
