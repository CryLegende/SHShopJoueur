package org.Cry_Legende.sHShopJoueur;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessagesTest {

    /** Un fichier livré illisible rendrait tous les messages vides sans autre signe. */
    @Test
    void lesFichiersLivresSontLisibles() throws Exception {
        for (String fichier : java.util.List.of("/messages.yml", "/config.yml", "/objets.yml", "/menus/boutique.yml", "/menus/mon-shop.yml",
                "/menus/annuaire.yml", "/categories.yml")) {
            String texte = new String(MessagesTest.class.getResourceAsStream(fichier).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            new org.bukkit.configuration.file.YamlConfiguration().loadFromString(texte);
        }
    }

    @Test
    void unBoutonImpossibleEstGrisEtDroit() {
        net.kyori.adventure.text.Component gris = Messages.gris(Messages.depuisTexte("&a&lAcheter &f64"));
        assertEquals("Acheter 64", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(gris));
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.GRAY, gris.color());
        assertEquals(net.kyori.adventure.text.format.TextDecoration.State.FALSE,
                gris.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC));
    }

    @Test
    void remplaceLesVariablesConnues() {
        assertEquals("Prix 1 500 SHCoins", Messages.remplacer("Prix {prix} SHCoins", Map.of("prix", "1 500")));
    }

    @Test
    void laisseLesAccoladesInconnues() {
        assertEquals("Texte {inconnu} reste", Messages.remplacer("Texte {inconnu} reste", Map.of("prix", "1")));
    }

    @Test
    void accoladeSansFin() {
        assertEquals("Ouvert {prix", Messages.remplacer("Ouvert {prix", Map.of("prix", "1")));
    }

    @Test
    void plusieursFoisLaMemeVariable() {
        assertEquals("a-a", Messages.remplacer("{x}-{x}", Map.of("x", "a")));
    }
}
