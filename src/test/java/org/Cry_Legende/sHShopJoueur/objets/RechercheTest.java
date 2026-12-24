package org.Cry_Legende.sHShopJoueur.objets;

import org.Cry_Legende.socle.noms.RechercheFloue;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Chercher l'objet d'un shop : son nom en français ou en anglais, son identifiant, ou le nom d'un objet SkyHand. Un nom
 * exact choisit tout de suite ; sinon les objets qui ressemblent sont proposés.
 */
class RechercheTest {

    static final RechercheFloue MOTEUR = new RechercheFloue(4, 8, 2, 3, List.of("de", "la", "le", "d", "en", "minecraft"), Map.of());

    static Recherche<String> recherche() {
        return new Recherche<>(MOTEUR, List.of(
                Recherche.entree(MOTEUR, "diamond", "Diamant", List.of("diamond", "Diamond")),
                Recherche.entree(MOTEUR, "oak_log", "Bûche de chêne", List.of("oak_log", "Oak Log")),
                Recherche.entree(MOTEUR, "oak_planks", "Planches de chêne", List.of("oak_planks", "Oak Planks")),
                Recherche.entree(MOTEUR, "collecteur", "Coffre collecteur", List.of()),
                Recherche.entree(MOTEUR, "cle-epique", "Clé épique", List.of("Clé")),
                Recherche.entree(MOTEUR, "cle-legendaire", "Clé légendaire", List.of("Clé"))));
    }

    @Test
    void parSonNomFrancaisAnglaisOuSonIdentifiant() {
        assertEquals("diamond", recherche().chercher("diamant", 45).exact());
        assertEquals("diamond", recherche().chercher("DIAMOND", 45).exact());
        assertEquals("diamond", recherche().chercher("minecraft:diamond", 45).exact());
        assertEquals("oak_log", recherche().chercher("oak log", 45).exact());
        assertEquals("oak_log", recherche().chercher("oak_log", 45).exact());
    }

    @Test
    void sansAccentNiMajuscule() {
        assertEquals("oak_log", recherche().chercher("buche de chene", 45).exact());
        assertEquals("collecteur", recherche().chercher("coffre COLLECTEUR", 45).exact());
    }

    @Test
    void pasExactLesObjetsQuiRessemblent() {
        Recherche.Resultat<String> r = recherche().chercher("chêne", 45);
        assertNull(r.exact());
        assertEquals(List.of("oak_log", "oak_planks"), r.candidats());
        // tous les mots, dans n'importe quel ordre, au début d'un mot ou dedans
        assertEquals("oak_planks", recherche().chercher("planche chene", 45).exact());
        assertEquals(List.of("collecteur"), recherche().chercher("collect", 45).candidats());
    }

    /** Deux objets ont le même nom : rien n'est choisi pour le joueur, les deux lui sont proposés. */
    @Test
    void deuxObjetsDeMemeNomSontProposes() {
        Recherche.Resultat<String> r = recherche().chercher("clé", 45);
        assertNull(r.exact());
        assertEquals(2, r.candidats().size());
    }

    @Test
    void rienQuiRessemble() {
        Recherche.Resultat<String> r = recherche().chercher("zzz", 45);
        assertNull(r.exact());
        assertTrue(r.candidats().isEmpty());
        assertTrue(recherche().chercher("  ", 45).candidats().isEmpty());
    }

    @Test
    void auPlusLeNombreDemande() {
        assertEquals(1, recherche().chercher("chene", 1).candidats().size());
    }
}
