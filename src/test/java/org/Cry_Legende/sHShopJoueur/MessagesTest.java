package org.Cry_Legende.sHShopJoueur;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MessagesTest {

    /** Un fichier livré illisible rendrait tous les messages vides sans autre signe. */
    @Test
    void lesFichiersLivresSontLisibles() throws Exception {
        for (String fichier : java.util.List.of("/messages.yml", "/config.yml", "/objets.yml", "/menus/boutique.yml", "/menus/mon-shop.yml",
                "/menus/annuaire.yml", "/menus/mes-shops.yml", "/menus/historique.yml", "/categories.yml", "/recherche.yml", "/qui-vend.yml")) {
            String texte = new String(MessagesTest.class.getResourceAsStream(fichier).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            new org.bukkit.configuration.file.YamlConfiguration().loadFromString(texte);
        }
    }

    private static Messages lu(java.io.File fichier) {
        return new Messages(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(fichier));
    }

    private static Messages lu(java.nio.file.Path fichier) {
        return lu(fichier.toFile());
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
    void seulesLesCommandesEcritesDansLeTexteSontCliquables() {
        assertEquals(java.util.List.of("/ventes"), Messages.commandes("&7Le détail de vos ventes : &e[/ventes]"));
        assertEquals(java.util.List.of("/is warp", "/shopsjoueurs"), Messages.commandes("[/is warp] puis [/shopsjoueurs], [/is warp]"));
        // une variable n'est jamais une commande à cliquer (un nom d'objet ou de joueur viendrait s'y glisser)
        assertEquals(java.util.List.of(), Messages.commandes("&7Vente de {objet} [/{commande}]"));
        assertEquals(java.util.List.of(), Messages.commandes("&7Pas de commande ici"));
    }

    /** Message de la limite de shops : le compte et la limite sont dits, et [/is upgrade] se lance au clic. */
    @Test
    void laLimiteDeShopsDitLeCompteEtProposeLAmelioration() throws Exception {
        java.io.File fichier = java.io.File.createTempFile("messages", ".yml");
        fichier.deleteOnExit();
        java.nio.file.Files.write(fichier.toPath(), MessagesTest.class.getResourceAsStream("/messages.yml").readAllBytes());
        Messages m = lu(fichier);
        net.kyori.adventure.text.Component ligne = m.chat("erreur.limite-shops-ile", Map.of("nombre", "3", "limite", "5"));
        String brut = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(ligne);
        assertEquals("« SH » Votre île a déjà 3 shops sur 5. Augmentez la limite avec [/is upgrade].", brut);
        java.util.List<String> commandes = new java.util.ArrayList<>();
        java.util.function.Consumer<net.kyori.adventure.text.Component>[] parcourir = new java.util.function.Consumer[1];
        parcourir[0] = c -> {
            if (c.clickEvent() != null) {
                commandes.add(((net.kyori.adventure.text.event.ClickEvent.Payload.Text) c.clickEvent().payload()).value());
            }
            c.children().forEach(parcourir[0]);
        };
        parcourir[0].accept(ligne);
        assertEquals(java.util.List.of("/is upgrade"), commandes);
    }

    @Test
    void laCommandeDuResumeSeLanceAuClic() throws Exception {
        java.io.File fichier = java.io.File.createTempFile("messages", ".yml");
        fichier.deleteOnExit();
        java.nio.file.Files.write(fichier.toPath(), MessagesTest.class.getResourceAsStream("/messages.yml").readAllBytes());
        Messages m = lu(fichier);
        net.kyori.adventure.text.Component ligne = m.chat("info.absence.detail", Map.of());
        java.util.List<net.kyori.adventure.text.event.ClickEvent> clics = new java.util.ArrayList<>();
        java.util.function.Consumer<net.kyori.adventure.text.Component>[] parcourir = new java.util.function.Consumer[1];
        parcourir[0] = c -> {
            if (c.clickEvent() != null) {
                clics.add(c.clickEvent());
            }
            c.children().forEach(parcourir[0]);
        };
        parcourir[0].accept(ligne);
        assertEquals(1, clics.size());
        assertEquals(net.kyori.adventure.text.event.ClickEvent.Action.RUN_COMMAND, clics.getFirst().action());
        assertEquals("/ventes", ((net.kyori.adventure.text.event.ClickEvent.Payload.Text) clics.getFirst().payload()).value());
    }

    /** « Y aller » dans une ligne de la réponse à « qui vend ? » : le bouton est à sa place et lance sa commande. */
    @Test
    void unBoutonSeGlisseDansSaLigne() throws Exception {
        java.io.File fichier = java.io.File.createTempFile("messages", ".yml");
        fichier.deleteOnExit();
        java.nio.file.Files.write(fichier.toPath(), MessagesTest.class.getResourceAsStream("/messages.yml").readAllBytes());
        Messages m = lu(fichier);
        net.kyori.adventure.text.Component ligne = m.texteAvec("info.vendeurs.ligne", Map.of("ile", "Île de Test", "prix", "12", "stock", "340"),
                "bouton", m.bouton("info.vendeurs.bouton-aller", "/shopsjoueurs aller 7"));
        assertEquals(" • Île de Test, 12 SHC l'unité (340) [Y aller]",
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(ligne));
        java.util.List<String> clics = new java.util.ArrayList<>();
        ligne.iterable(net.kyori.adventure.text.ComponentIteratorType.DEPTH_FIRST).forEach(c -> {
            if (c.clickEvent() != null) {
                clics.add(((net.kyori.adventure.text.TextComponent) c).content() + " > "
                        + ((net.kyori.adventure.text.event.ClickEvent.Payload.Text) c.clickEvent().payload()).value());
            }
        });
        assertEquals(java.util.List.of("[Y aller] > /shopsjoueurs aller 7"), clics);
        net.kyori.adventure.text.Component aucun = m.chatAvec("info.vendeurs.aucun", Map.of("objet", "Terre"),
                m.bouton("info.vendeurs.bouton-prevenir", "/shopsjoueurs alerte 1"));
        assertEquals("« SH » Aucun shop joueur ne vend Terre.\n • [Prévenez-moi]",
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(aucun));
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
        Messages m = lu(fichier);
        assertEquals("ventes-un", m.accord("ventes", 1));
        assertEquals("ventes", m.accord("ventes", 2));
        assertEquals("ventes", m.accord("ventes", 0));
        assertEquals("fois", m.accord("fois", 1));
    }

    /** « Vous allez proposer Clé rare » : le nom garde ses couleurs, le texte autour garde les siennes. */
    @Test
    void unNomColoreGardeSesCouleurs(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dossier) throws Exception {
        java.nio.file.Path fichier = dossier.resolve("messages.yml");
        java.nio.file.Files.writeString(fichier, "objet: \"&7Vous allez proposer &f{objet}&7, {n} fois.\"\n");
        Messages m = lu(fichier);
        net.kyori.adventure.text.Component nom = net.kyori.adventure.text.Component.text("Clé ",
                net.kyori.adventure.text.format.TextColor.fromHexString("#ff55ff")).append(
                net.kyori.adventure.text.Component.text("rare", net.kyori.adventure.text.format.NamedTextColor.AQUA));
        net.kyori.adventure.text.Component texte = m.texteAvec("objet", Map.of("n", "2"), "objet", nom);
        assertEquals("Vous allez proposer Clé rare, 2 fois.",
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(texte));
        java.util.Map<String, net.kyori.adventure.text.format.TextColor> couleurs = new java.util.LinkedHashMap<>();
        texte.iterable(net.kyori.adventure.text.ComponentIteratorType.DEPTH_FIRST).forEach(c -> {
            if (c instanceof net.kyori.adventure.text.TextComponent t && !t.content().isEmpty()) {
                couleurs.put(t.content(), c.color());
            }
        });
        assertEquals(net.kyori.adventure.text.format.TextColor.fromHexString("#ff55ff"), couleurs.get("Clé "));
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.AQUA, couleurs.get("rare"));
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.GRAY, couleurs.get("Vous allez proposer "));
        assertEquals(net.kyori.adventure.text.format.TextDecoration.State.FALSE,
                texte.decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC));
    }

    /** Les textes livrés où un nombre peut valoir 1 ont leur version au singulier. */
    @Test
    void lesTextesLivresOntLeurSingulier() throws Exception {
        String texte = new String(MessagesTest.class.getResourceAsStream("/messages.yml").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        org.bukkit.configuration.file.YamlConfiguration yml = new org.bukkit.configuration.file.YamlConfiguration();
        yml.loadFromString(texte);
        for (String cle : java.util.List.of("info.absence.ventes", "alerte.shops-a-voir", "menus.annuaire.shops", "menus.categories.description",
                "succes.objets-rendus", "info.objets-en-attente", "info.vendeurs.titre", "menus.demandes.attendu", "menus.alertes.reste",
                "textes.absence.ventes", "textes.absence.ventes-banque", "textes.absence.rachats", "textes.absence.rachats-banque")) {
            org.junit.jupiter.api.Assertions.assertTrue(yml.contains(cle + "-un"), cle + "-un manque");
        }
    }
}
