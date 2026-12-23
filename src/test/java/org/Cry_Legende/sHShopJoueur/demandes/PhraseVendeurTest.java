package org.Cry_Legende.sHShopJoueur.demandes;

import org.Cry_Legende.sHShopJoueur.objets.ConnusDeTest;
import org.Cry_Legende.sHShopJoueur.objets.Reconnaissance;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * « Qui vend ? » de bout en bout, sans serveur : le qui-vend.yml livré, tous les objets du jeu et quelques objets SkyHand. La
 * plupart des phrases ont été écrites telles quelles dans le chat public.
 */
class PhraseVendeurTest {

    static final ConfigQuiVend CONFIG = ConfigQuiVend.lire(livre());
    static final Reconnaissance<String> CONNUS = CONFIG.reconnaissance(ConnusDeTest.moteur(), ConnusDeTest.tous());

    static YamlConfiguration livre() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(PhraseVendeurTest.class.getResourceAsStream("/qui-vend.yml"),
                StandardCharsets.UTF_8));
    }

    static Reconnaissance.Trouve<String> trouver(String message) {
        for (PhraseVendeur.Demande demande : CONFIG.phrases().lire(message)) {
            Reconnaissance.Trouve<String> trouve = CONNUS.reconnaitre(demande.objet(), demande.achat());
            if (!trouve.rien()) {
                return trouve;
            }
        }
        return new Reconnaissance.Trouve<>(List.of(), false);
    }

    /** L'objet dont parlerait la réponse à ce message, null pour le silence. */
    static String objet(String message) {
        Reconnaissance.Trouve<String> trouve = trouver(message);
        return trouve.rien() ? null : trouve.objets().getFirst();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            qui vend du miel ?                                               | honey_bottle
            qlq vend un mending ?                                            | livre mending 1
            quelqu'un a 2 hopper à vendre ?                                  | hopper
            j'achète des poches d'encre                                      | ink_sac
            je cherche de la terre                                           | dirt
            personne vend de la soulsand ?                                   | soul_sand
            """)
    void lesPhrasesDeReference(String message, String attendu) {
        assertEquals(attendu, objet(message));
        assertTrue(trouver(message).sur(), "réponse même si personne n'en vend");
    }

    /** Deviné (un mot de son nom, une faute, un début) : la réponse n'a de sens que si un shop le vend. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            qui vend un totem ?                                              | totem_of_undying
            qui vend un hoper ?                                              | hopper
            qui vend du glowst ?                                             | glowstone
            qui vend une farm ?                                              | farmland
            """)
    void unObjetDevineNEstPasSur(String message, String attendu) {
        assertEquals(attendu, objet(message));
        assertTrue(!trouver(message).sur());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            Qui peut me vendre des entonoirs ?                               | hopper
            ya des personnes qui vendent des entonnoires ?                   | hopper
            qui vend des graine de bettrave ?                                | beetroot_seeds
            qui vend du cuire ?                                              | leather
            j'achète becon si jamais                                         | beacon
            qui vend 4 obsidien?                                             | obsidian
            J'achete druses améthyste, me mp                                 | budding_amethyst
            QUI vend du lapis-lazuli?                                        | lapis_lazuli
            qui vend livre racomodage?                                       | livre mending 1
            """)
    void unMotMalEcrit(String message, String attendu) {
        assertEquals(attendu, objet(message));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            Quelqu'un vend de la cobble ?                                    | cobblestone
            qql vend des diams ?                                             | diamond
            Qlq vend du lapis ?                                              | lapis_lazuli
            qlq a du racco en stock ?                                        | livre mending 1
            Quelqu'un a du effi 5 ?                                          | livre efficiency 5
            Qql a un sp a blaze?                                             | spawner-blaze-a
            qui vend du fer                                                  | iron_ingot
            qui vend de grass ou de la terre ?                               | grass_block
            """)
    void uneAbreviation(String message, String attendu) {
        assertEquals(attendu, objet(message));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            salut, qui vend 1 stack de dirt ?                                | dirt
            quelqu'un vend de la redstone par tout hasard ? ^^               | redstone
            a la recherche de 32 ou 64 redstone ^^                           | redstone
            qui vend du sable à un prix abordable ? :)                       | sand
            Est-ce que quelqu'un vend du sable pour moins de 40k unité?      | sand
            personne a deux stack de terre a vendre svp ?                    | dirt
            Quelqu'un vend de la soul sand, svp ?                            | soul_sand
            hello quelqu'un vend du sable ou pas ???                         | sand
            bonjour, es ce quelqu'un à du sable à vendre ?                   | sand
            j'achète 10 000 terre à 5 l'unité                                | dirt
            je cherche a acheter terre et sable                              | dirt
            """)
    void quantitePrixEtPolitesseNeComptentPas(String message, String attendu) {
        assertEquals(attendu, objet(message));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', textBlock = """
            Quelqu'un vend des rayon de miel ?                               | honeycomb
            qui me vend des os??                                             | bone
            qui vend une canne a peche ?                                     | fishing_rod
            y'a quelqu'un qui vend spawner a blaze ?                         | spawner-blaze-a
            qui vend un spawner à ours blanc ?                               | spawner-autre
            j'achete tete de wither, me mp                                   | wither_skeleton_skull
            Quelqu'un vends des verrues du Nether svp ?                      | nether_wart
            vous vendez un livre silk touch ?                                | livre silk_touch 1
            qui vend un totem                                                | totem_of_undying
            qui vend protection 4 ?                                          | livre protection 4
            qui vend une clé légendaire ?                                    | cle-legendaire
            qui vend un lucky block jaune ?                                  | lucky-jaune
            personne n'a de redstone à vendre ? :(                           | redstone
            quel shop vend du quartz ?                                       | quartz
            """)
    void unNomBienEcrit(String message, String attendu) {
        assertEquals(attendu, objet(message));
    }

    /** Ni une vente, ni une conversation, ni une moquerie : le joueur ne cherche pas de vendeur. */
    @ParameterizedTest
    @ValueSource(strings = {"je vends de la terre", "je vend du miel 10 l'unité", "j'ai 2 hoppers à vendre", "Cherche pas", "aller, achète",
            "j'achète !", "J'achète zelphar !", "J'achète + cher Zelphar !", "qui vend ?", "mais personne vend :/", "qui achète de la terre ?",
            "quelqu'un veut acheter mes hoppers ?", "Zelphar qui vend de la terre", "je cherche pas de terre", "Cherche plus jamais de sable",
            "je cherche le coffre", "je cherche la table de craft", "J'achète le sp a vache :o", "Tu le vends?", "tu vends combien la terre ?",
            "J'achète vos hoppers aux meilleurs prix a mon warp !", "J'achete tout vos types de lucky blocks", "je cherche encore Zelphar donc bon",
            "pas de chance cherche tu le trouvera", "qui a fait drop ?", "Comment met on un objet en vente sur le hdv ?", "je vais vendre mes slime block",
            "Je viens d'acheter 64 sable pour 2.5m ;s", "Besoin d'argent ? je rachète tout", "", "   ", "?!"})
    void silenceSiCeNEstPasUneRecherche(String message) {
        assertNull(objet(message));
    }

    /** Le nom ne dit pas sans doute possible de quel objet il s'agit : une réponse à côté est pire que rien. */
    @ParameterizedTest
    @ValueSource(strings = {"Qql vend des spawners?", "qui vend des livres enchantés ?", "qui vend des bouteilles de 10 000 xp", "qui vend du bois ?",
            "qui vend des champignons ?", "qui vend une clé ?", "qui vend une pioche fortune III", "j'achète implants I ou II",
            "J'achete cactus 2 et absorption 2, me mp", "qui a un planteur de patates III a vendre ?", "qui vend xp en masse ?",
            "qui vend un boucher ?", "qui vend des boots ?", "qui vend une cape ?", "qui vend des grades ?", "je cherche de la tere",
            "je cherche un trésor", "qlq vend armures, pioche ou épée parfaite ?", "ki achète ça [item]", "qui vend <chat=932c5f93:[i]:>",
            "qui vend des coffres améliorés ?", "qql vend disparition?", "qui vend un sharpness ?", "qui vend des spawneurs ?",
            "quelqu'un vend des potions ?", "qui vend des vies ?"})
    void silenceSiLObjetNEstPasCertain(String message) {
        assertNull(objet(message));
    }

    /**
     * Objets spéciaux qu'aucun shop n'a (ancre de téléportation, livre d'enchantement maison, clé, œuf, tête) : un joueur peut en
     * vendre sans shop, le plugin ne dit rien.
     */
    @ParameterizedTest
    @ValueSource(strings = {"qui vend une ancre de téléportation ?", "qui vend une ancre de tp ?", "je cherche une ancre",
            "qui vend un livre fluid ?", "qui vend livre Fluid 3 ?", "qui vend un livre boucher 2 ?", "qui vend un livre mystère ?",
            "qui vend une clé ?", "qui vend une clé de vote ?", "qui vend une clé noel ?", "j'achète des clés rares",
            "qui vend des oeufs de spawn ?", "qui vend un œuf de paques ?", "qui vend un oeuf de compagnon ?",
            "qui vend une tête ?", "qui vend des têtes de mob ?", "qui vend une tete de cry ?"})
    void silencePourUnObjetSpecialQuAucunShopNA(String message) {
        assertNull(objet(message));
    }

    /** « une ancre » fait penser à celle du jeu, sans certitude : rien ne part si aucun shop ne la vend. */
    @Test
    void uneAncreResteUneSupposition() {
        assertEquals("respawn_anchor", objet("qui vend une ancre ?"));
        assertTrue(!trouver("qui vend une ancre ?").sur());
    }

    /** « tere » se comprend quand la phrase parle d'acheter ; « je cherche… » peut parler de tout : le nom doit être juste. */
    @Test
    void chercherDemandeUnNomExact() {
        assertEquals("hopper", objet("qui vend un hoper ?"));
        assertNull(objet("je cherche un hoper"));
        assertEquals("hopper", objet("je cherche un hopper"));
    }

    /** Une clé absente du fichier du serveur reprend celle du jar, une valeur fausse nomme sa clé. */
    @Test
    void laConfigurationSeCompleteEtSeVerifie() throws Exception {
        YamlConfiguration serveur = new YamlConfiguration();
        serveur.loadFromString("attente-secondes: 5\nabreviations:\n  sp: \"spawner\"\n");
        serveur.setDefaults(livre());
        ConfigQuiVend config = ConfigQuiVend.lire(serveur);
        assertTrue(config.actif());
        assertEquals(5_000, config.attenteMs());
        assertEquals(3, config.shopsMontres());
        assertEquals(Map.of("sp", "spawner"), config.mots().abreviations());
        assertTrue(config.mots().courants().containsKey("miel"));
        assertEquals(1, config.phrases().lire("qui vend du miel ?").size());

        serveur.set("shops-montres", 12);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> ConfigQuiVend.lire(serveur)).getMessage().startsWith("shops-montres"));
        serveur.set("shops-montres", 3);
        serveur.set("phrases", List.of("qui vend"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> ConfigQuiVend.lire(serveur)).getMessage().contains("{objet}"));
    }
}
