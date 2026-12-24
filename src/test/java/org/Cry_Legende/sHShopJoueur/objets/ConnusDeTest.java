package org.Cry_Legende.sHShopJoueur.objets;

import org.Cry_Legende.sHShopJoueur.etiquette.NomUtile;
import org.Cry_Legende.sHShopJoueur.etiquette.Segment;

import org.Cry_Legende.socle.noms.NomsObjets;
import org.Cry_Legende.socle.noms.RechercheFloue;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ce que connaît la réponse aux phrases du chat, comme IndexObjets le construit : tous les objets du jeu, un livre par
 * enchantement et par niveau, et des objets SkyHand tels que les shops les ont (exemplaires de resources/objets).
 */
public final class ConnusDeTest {

    private static final NomsObjets FRANCAIS = RechercheFloueTest.noms("noms.yml");
    private static final NomsObjets ANGLAIS = RechercheFloueTest.noms("noms-anglais.yml");

    private ConnusDeTest() {
    }

    public static RechercheFloue moteur() {
        return RechercheFloueTest.MOTEUR;
    }

    public static List<Reconnaissance.Connu<String>> tous() {
        RechercheFloue moteur = moteur();
        // seuls les objets ont une icône (la table des noms a aussi des blocs qui ne se tiennent pas en main)
        Icones icones = Icones.charger(new InputStreamReader(ConnusDeTest.class.getResourceAsStream("/assets/icones.yml"), StandardCharsets.UTF_8));
        List<Reconnaissance.Connu<String>> connus = new ArrayList<>();
        FRANCAIS.table("objets").forEach((id, nom) -> {
            if (icones.de(id) != null) {
                String anglais = ANGLAIS.objet(id);
                connus.add(new Reconnaissance.Connu<>(id, id, moteur.document(nom, anglais == null ? List.of(id) : List.of(id, anglais), List.of())));
            }
        });
        FRANCAIS.table("enchantements").forEach((id, nom) -> {
            int niveaux = NomUtile.niveau(id, 1).isEmpty() ? 1 : 5;
            for (int n = 1; n <= niveaux; n++) {
                connus.add(new Reconnaissance.Connu<>("livre " + id + " " + n, "enchanted_book",
                        moteur.document(nom + NomUtile.niveau(id, n), NomsRecherche.livre(id, n, FRANCAIS, ANGLAIS), List.of()), true));
            }
        });
        for (String fixture : List.of("spawner-blaze-a", "spawner-autre", "cle-legendaire", "lucky-jaune", "lucky-violet", "sellstick-box2-20",
                "coffre-ameliore-petit", "coffre-ameliore-grand", "fiole-1000-a", "livre-ae-a", "cheque-969", "terre-renommee")) {
            FaitsObjet faits = MoteurIdentiteTest.f(fixture);
            boolean reconnu = MoteurIdentiteTest.moteurLivre().identifier(faits).famille() != null;
            String nom = NomUtile.de(faits, FRANCAIS, reconnu).stream().map(Segment::texte).collect(Collectors.joining());
            if (!nom.endsWith(NomUtile.RENOMME)) {
                connus.add(new Reconnaissance.Connu<>(fixture, faits.materiau(),
                        moteur.document(nom, NomsRecherche.pourPhrase(faits, FRANCAIS, ANGLAIS), List.of())));
            }
        }
        return connus;
    }
}
