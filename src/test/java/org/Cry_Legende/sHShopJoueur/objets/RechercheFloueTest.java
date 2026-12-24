package org.Cry_Legende.sHShopJoueur.objets;

import org.Cry_Legende.socle.noms.NomsObjets;
import org.Cry_Legende.socle.noms.RechercheFloue;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La recherche sur tous les objets du jeu, avec les noms livrés (français, anglais) et le recherche.yml livré. */
class RechercheFloueTest {

    static final RechercheFloue MOTEUR = RechercheFloue.lire(YamlConfiguration.loadConfiguration(
            new InputStreamReader(RechercheFloueTest.class.getResourceAsStream("/recherche.yml"), StandardCharsets.UTF_8)));
    static final Recherche<String> OBJETS = objets();

    static NomsObjets noms(String fichier) {
        return NomsObjets.charger(new InputStreamReader(RechercheFloueTest.class.getResourceAsStream("/assets/" + fichier),
                StandardCharsets.UTF_8));
    }

    /** Comme IndexObjets : nom français affiché, identifiant et nom anglais, le nom le plus court d'abord. */
    static Recherche<String> objets() {
        NomsObjets francais = noms("noms.yml");
        NomsObjets anglais = noms("noms-anglais.yml");
        List<Map.Entry<String, String>> lignes = new ArrayList<>(francais.table("objets").entrySet());
        lignes.sort(Comparator.<Map.Entry<String, String>>comparingInt(e -> RechercheFloue.plier(e.getValue()).length())
                .thenComparing(e -> RechercheFloue.plier(e.getValue())));
        List<Recherche.Entree<String>> entrees = new ArrayList<>();
        for (Map.Entry<String, String> e : lignes) {
            String en = anglais.objet(e.getKey());
            entrees.add(Recherche.entree(MOTEUR, e.getKey(), e.getValue(), en == null ? List.of(e.getKey()) : List.of(e.getKey(), en)));
        }
        return new Recherche<>(MOTEUR, entrees);
    }

    static String premier(String texte) {
        Recherche.Resultat<String> r = OBJETS.chercher(texte, 45);
        return r.exact() != null ? r.exact() : r.candidats().isEmpty() ? null : r.candidats().getFirst();
    }

    @Test
    void motsMalEcrits() {
        assertEquals("dirt", premier("tere"));
        assertEquals("dirt", premier("dert"));
        assertEquals("diamond", premier("diamnd"));
        assertEquals("diamond", premier("dimaant"));
        assertEquals("obsidian", premier("obsidiene"));
        assertEquals("netherite_sword", premier("epe netherit"));
    }

    @Test
    void petitsMotsEtPlurielsIgnores() {
        assertEquals("dirt", OBJETS.chercher("de la terre", 45).exact());
        assertEquals("dirt", OBJETS.chercher("Terre", 45).exact());
        assertEquals("diamond", OBJETS.chercher("diamants", 45).exact());
        assertEquals("diamond_block", OBJETS.chercher("bloc de diamant", 45).exact());
        assertEquals("golden_apple", OBJETS.chercher("pomme dorée", 45).exact());
    }

    @Test
    void anglaisEtIdentifiant() {
        assertEquals("dirt", OBJETS.chercher("dirt", 45).exact());
        assertEquals("diamond_pickaxe", OBJETS.chercher("diamond pickaxe", 45).exact());
        assertEquals("experience_bottle", OBJETS.chercher("bottle o' enchanting", 45).exact());
        assertEquals("cobblestone", OBJETS.chercher("minecraft:cobblestone", 45).exact());
        assertEquals("diamond_pickaxe", premier("pioche diamant"));
    }

    @Test
    void debutsMorceauxEtMotsColles() {
        assertEquals("diamond", premier("diam"));
        assertEquals("cobblestone", premier("cobble"));
        assertEquals("cobblestone", premier("cobble stone"));
        assertEquals("sandstone", premier("sandston"));
        assertTrue(OBJETS.chercher("stone", 45).candidats().contains("cobblestone") || "stone".equals(OBJETS.chercher("stone", 45).exact()));
    }

    @Test
    void synonymes() {
        assertEquals("enchanted_golden_apple", premier("notch"));
        assertEquals("enchanted_golden_apple", premier("pomme de notch"));
        assertEquals("experience_bottle", premier("xp"));
        assertEquals("golden_apple", premier("pommedoree"));
    }

    /** « terre » : Terre d'abord, puis les noms qui ont d'autres mots. */
    @Test
    void lePlusProcheDabord() {
        Recherche.Resultat<String> r = OBJETS.chercher("terr", 45);
        assertNull(r.exact());
        assertEquals("dirt", r.candidats().getFirst());
    }

    @Test
    void rapide() {
        String[] textes = {"tere", "dert", "de la terre", "diamnd", "pioche diamant", "cobble stone", "notch", "epe netherit", "zzzz"};
        for (int i = 0; i < 50; i++) {
            OBJETS.chercher(textes[i % textes.length], 45);
        }
        long debut = System.nanoTime();
        int n = 900;
        for (int i = 0; i < n; i++) {
            OBJETS.chercher(textes[i % textes.length], 45);
        }
        double ms = (System.nanoTime() - debut) / 1e6 / n;
        System.out.printf("recherche sur %d objets : %.3f ms en moyenne%n", noms("noms.yml").table("objets").size(), ms);
        assertTrue(ms < 20, "trop lent : " + ms + " ms");
    }
}
