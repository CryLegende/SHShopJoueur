package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lignes de ChestShop.log : créations et retraits de shops (pour savoir quelles pancartes existent encore) et échanges
 * (pour reprendre l'historique). Le lieu est celui de la pancarte.
 */
public final class JournalChestShop {

    public sealed interface Evenement permits Creation, Retrait, Echange {
        LocalDateTime quand();

        CleBloc lieu();
    }

    public record Creation(LocalDateTime quand, String joueur, CleBloc lieu) implements Evenement {
    }

    public record Retrait(LocalDateTime quand, CleBloc lieu) implements Evenement {
    }

    /** Un échange : achat = le client a acheté au shop ; prix en centimes pour ces objets. */
    public record Echange(LocalDateTime quand, String client, boolean achat, int objets, String objet, long prix, String proprietaire,
                          CleBloc lieu) implements Evenement {
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");
    private static final String QUAND = "^(\\d{4}/\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d) ";
    private static final String LIEU = " at \\[([^\\]]+)\\] (-?\\d+), (-?\\d+), (-?\\d+)$";
    private static final Pattern CREATION = Pattern.compile(QUAND + "(\\S+) created .* -" + LIEU);
    private static final Pattern RETRAIT = Pattern.compile(QUAND + ".* was removed.* -" + LIEU);
    private static final Pattern ECHANGE = Pattern.compile(QUAND + "(\\S+) (bought|sold) (\\d+) (.+?) for ([\\d.]+) (?:from|to) (\\S+)" + LIEU);

    private JournalChestShop() {
    }

    /** L'évènement d'une ligne, ou null pour une ligne d'un autre genre. */
    public static Evenement lire(String ligne) {
        Matcher m = ECHANGE.matcher(ligne);
        if (m.matches()) {
            long prix = new BigDecimal(m.group(6)).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
            return new Echange(quand(m.group(1)), m.group(2), m.group(3).equals("bought"), Integer.parseInt(m.group(4)), m.group(5),
                    prix, m.group(7), lieu(m, 8));
        }
        m = CREATION.matcher(ligne);
        if (m.matches()) {
            return new Creation(quand(m.group(1)), m.group(2), lieu(m, 3));
        }
        m = RETRAIT.matcher(ligne);
        if (m.matches()) {
            return new Retrait(quand(m.group(1)), lieu(m, 2));
        }
        return null;
    }

    /** Lieux dont la dernière ligne de création ou de retrait est une création. */
    public static Set<CleBloc> enPlace(Stream<String> lignes) {
        Map<CleBloc, Boolean> etat = new LinkedHashMap<>();
        lignes.forEach(ligne -> {
            Evenement e = lire(ligne);
            if (e instanceof Creation c) {
                etat.put(c.lieu(), true);
            } else if (e instanceof Retrait r) {
                etat.put(r.lieu(), false);
            }
        });
        return etat.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    private static LocalDateTime quand(String texte) {
        return LocalDateTime.parse(texte, DATE);
    }

    private static CleBloc lieu(Matcher m, int premier) {
        return new CleBloc(m.group(premier), Integer.parseInt(m.group(premier + 1)), Integer.parseInt(m.group(premier + 2)),
                Integer.parseInt(m.group(premier + 3)));
    }
}
