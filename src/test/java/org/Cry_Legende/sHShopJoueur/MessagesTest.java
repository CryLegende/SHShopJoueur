package org.Cry_Legende.sHShopJoueur;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessagesTest {

    /** Un fichier livré illisible rendrait tous les messages vides sans autre signe. */
    @Test
    void lesFichiersLivresSontLisibles() throws Exception {
        for (String fichier : java.util.List.of("/messages.yml", "/config.yml", "/objets.yml", "/menus/boutique.yml", "/menus/mon-shop.yml",
                "/menus/annuaire.yml", "/menus/mes-shops.yml", "/categories.yml")) {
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

    /** « 1 shops », « 1 ventes » : un nombre qui peut valoir 1 prend la clé au singulier quand elle existe. */
    @Test
    void auSingulierQuandLaCleExiste(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dossier) throws Exception {
        java.nio.file.Path fichier = dossier.resolve("messages.yml");
        java.nio.file.Files.writeString(fichier, "ventes: \"{n} ventes\"\nventes-un: \"Une vente\"\nfois: \"{n} fois\"\n");
        Messages m = Messages.charger(fichier.toFile(), null);
        assertEquals("ventes-un", m.accord("ventes", 1));
        assertEquals("ventes", m.accord("ventes", 2));
        assertEquals("ventes", m.accord("ventes", 0));
        assertEquals("fois", m.accord("fois", 1));
    }

    /** Les textes livrés où un nombre peut valoir 1 ont leur version au singulier. */
    @Test
    void lesTextesLivresOntLeurSingulier() throws Exception {
        String texte = new String(MessagesTest.class.getResourceAsStream("/messages.yml").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        org.bukkit.configuration.file.YamlConfiguration yml = new org.bukkit.configuration.file.YamlConfiguration();
        yml.loadFromString(texte);
        for (String cle : java.util.List.of("info.absence.ventes", "alerte.shops-a-voir", "menus.annuaire.shops", "menus.categories.description",
                "succes.objets-rendus", "info.objets-en-attente")) {
            org.junit.jupiter.api.Assertions.assertTrue(yml.contains(cle + "-un"), cle + "-un manque");
        }
    }
}
