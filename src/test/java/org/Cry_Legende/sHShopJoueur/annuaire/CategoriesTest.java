package org.Cry_Legende.sHShopJoueur.annuaire;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Chaque objet va dans la première catégorie qui le reconnaît. */
class CategoriesTest {

    static Categories livrees() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(
                CategoriesTest.class.getResourceAsStream("/categories.yml"), StandardCharsets.UTF_8));
        return Categories.lire(y, nom -> nom.endsWith("_BRICKS") || nom.equals("DIRT") || nom.equals("STONE"), null);
    }

    @Test
    void lesObjetsSkyHandParLeurFamille() {
        assertEquals("skyhand", livrees().de("cles|minecraft:tripwire_hook|legendaire"));
        assertEquals("magie", livrees().de("livres-enchantements|minecraft:enchanted_book|godrain|1|87|13"));
    }

    @Test
    void lesObjetsDuJeuParLeurNom() {
        assertEquals("minerais", livrees().de("exact|minecraft:iron_ore|abc"));
        assertEquals("minerais", livrees().de("exact|minecraft:diamond|abc"));
        assertEquals("agriculture", livrees().de("exact|minecraft:oak_log|abc"));
        assertEquals("mobs", livrees().de("exact|minecraft:blaze_rod|abc"));
        assertEquals("equipement", livrees().de("exact|minecraft:netherite_sword|abc"));
        assertEquals("equipement", livrees().de("exact|minecraft:copper_spear|abc"));
    }

    @Test
    void lesBlocsPuisLeReste() {
        assertEquals("blocs", livrees().de("exact|minecraft:dirt|abc"));
        assertEquals("divers", livrees().de("exact|minecraft:clock|abc"));
    }

    @Test
    void lOrdreDuFichierEstGarde() {
        assertEquals("skyhand", livrees().ordre().getFirst().id());
        assertEquals("divers", livrees().ordre().getLast().id());
    }
}
