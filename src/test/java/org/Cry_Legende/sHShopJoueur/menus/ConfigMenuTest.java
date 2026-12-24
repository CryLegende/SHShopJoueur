package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMenuTest {

    static YamlConfiguration livre() throws Exception {
        try (InputStreamReader r = new InputStreamReader(ConfigMenuTest.class.getResourceAsStream("/menus/mon-shop.yml"),
                StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    static final List<String> BOUTONS = List.of("infos", "prix", "echanges", "sortie-bas", "ameliorer", "fermer", "stock");

    /** La fiche du shop montre l'objet du shop ; un autre bouton sans objet reste une erreur. */
    @Test
    void seuleLaFicheDuShopSePasseDObjet() throws Exception {
        assertEquals(4, ConfigMenu.lire(livre(), MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET, "menu", null).caseDe("infos"));
        YamlConfiguration y = livre();
        y.set("boutons.prix.objet", null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ConfigMenu.lire(y, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET, "menu", null));
        assertTrue(e.getMessage().contains("boutons.prix"), e.getMessage());
    }

    @Test
    void leMenuMonShopLivreSeLit() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre(), BOUTONS, MenuMonShop.SANS_OBJET, "menu", null);
        assertEquals(3, c.lignes());
        assertEquals(Material.LIME_DYE, c.objet("echanges", "objet-active"));
        assertEquals(Material.RED_DYE, c.objet("echanges", "objet-eteint"));
        assertTrue(c.caseDe("fermer") >= 0 && c.caseDe("fermer") < 27);
    }

    static YamlConfiguration livre(String fichier) throws Exception {
        try (InputStreamReader r = new InputStreamReader(ConfigMenuTest.class.getResourceAsStream(fichier), StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    /**
     * « Mes shops » : ses boutons dans la dernière ligne, les shops au-dessus de la ligne de vitre ; pages ARROW, retour
     * PAPER ; les interrupteurs des messages dans leur sous-menu (section messages), vert ou rouge.
     */
    @Test
    void leMenuMesShopsLivreSeLit() throws Exception {
        YamlConfiguration fichier = livre("/menus/mes-shops.yml");
        ConfigMenu c = ConfigMenu.lire(fichier, MenuMesShops.BOUTONS, Set.of(), "menu", null);
        assertEquals(6, c.lignes());
        for (String bouton : MenuMesShops.BOUTONS) {
            if (!bouton.equals("aide")) {
                assertTrue(c.caseDe(bouton) >= 45, bouton + " doit être dans la dernière ligne");
            }
        }
        assertEquals(40, c.caseDe("aide"));
        assertEquals(Material.ARROW, c.objet("precedent", "objet"));
        assertEquals(Material.ARROW, c.objet("suivant", "objet"));
        assertEquals(Material.PAPER, c.objet("retour", "objet"));
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, c.separateur());
        ConfigMenu messages = ConfigMenu.lire(fichier.getConfigurationSection("messages"), MenuMessages.BOUTONS, Set.of(), "menu", null);
        assertEquals(3, messages.lignes());
        for (String interrupteur : List.of("direct", "alertes", "resume", "visites")) {
            assertEquals(Material.LIME_DYE, messages.objet(interrupteur, "objet-active"));
            assertEquals(Material.RED_DYE, messages.objet(interrupteur, "objet-eteint"));
        }
    }

    /**
     * « Shops joueurs » : plus de bouton « Achat et vente rapides », les boutons sous la ligne de vitre, et au milieu de
     * celle-ci la fiche de la page (l'aide, ou l'objet sur la page d'un objet).
     */
    @Test
    void laListeAUneLigneDeVitreEtSesBoutonsEnBas() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS, Set.of(), "menu", null);
        assertTrue(!MenuAnnuaire.BOUTONS.contains("rapide"));
        for (String bouton : MenuAnnuaire.BOUTONS) {
            if (!bouton.equals("aide")) {
                assertTrue(c.caseDe(bouton) >= 45, bouton + " doit être dans la dernière ligne");
            }
        }
        assertEquals(40, c.caseDe("aide"));
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, c.separateur());
    }

    /**
     * Comme le /shop du serveur : Retour au milieu de la ligne du bas, les pages juste à côté, sur toutes les pages de
     * « Shops joueurs » comme dans « Mes shops ». Le Coffre boutique garde la même case dans les deux.
     */
    @Test
    void leRetourEstAuMilieuEntreLesPages() throws Exception {
        for (ConfigMenu c : List.of(ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS, Set.of(), "menu", null),
                ConfigMenu.lire(livre("/menus/mes-shops.yml"), MenuMesShops.BOUTONS, Set.of(), "menu", null))) {
            assertEquals(49, c.caseDe("retour"));
            assertEquals(48, c.caseDe("precedent"));
            assertEquals(50, c.caseDe("suivant"));
            assertEquals(53, c.caseDe("coffre"));
        }
    }

    /** Sur la liste elle-même (rien avant elle), Retour ramène au /shop : une commande lancée par le joueur. */
    @Test
    void leRetourDeLaListeLanceUneCommande() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS, Set.of(), "menu", null);
        assertEquals("shop", c.option("retour", "commande-liste"));
        assertEquals("", c.option("retour", "rien-de-tel"));
        assertEquals("", c.option("chercher", "commande-liste"));
    }

    /**
     * « Mon shop » regroupé : ce que fait le shop (prix, objet, limite), puis ses interrupteurs et son niveau, la réserve
     * dessous, et « Retirer le shop » seul dans le coin.
     */
    @Test
    void retirerLeShopEstSeulDansSonCoin() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre(), MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET, "menu", null);
        assertEquals(List.of(10, 11, 12), List.of(c.caseDe("prix"), c.caseDe("changer-objet"), c.caseDe("limite-rachat")));
        assertEquals(List.of(14, 15, 16), List.of(c.caseDe("echanges"), c.caseDe("sortie-bas"), c.caseDe("ameliorer")));
        assertEquals(22, c.caseDe("stock"));
        assertEquals(26, c.caseDe("fermer"));
    }

    /** Les boutons de retour sont du papier, les flèches tournent les pages. */
    @Test
    void leRetourDeLaListeEstDuPapier() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS, Set.of(), "menu", null);
        assertEquals(Material.PAPER, c.objet("retour", "objet"));
        assertEquals(Material.ARROW, c.objet("precedent", "objet"));
    }

    @Test
    void unBoutonAbsentNommeLaCle() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.fermer", null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS, MenuMonShop.SANS_OBJET, "menu", null));
        assertTrue(e.getMessage().startsWith("boutons.fermer"), e.getMessage());
    }

    /**
     * Un fichier du serveur écrit avant l'ajout d'un bouton (« Limite de rachat ») : le bouton vient de la copie livrée
     * avec le plugin, le menu s'ouvre et le plugin ne s'arrête pas.
     */
    @Test
    void unBoutonAjouteDepuisVientDeLaCopieLivree() throws Exception {
        YamlConfiguration ancien = livre();
        ancien.set("boutons.limite-rachat", null);
        ancien.setDefaults(livre());
        ConfigMenu c = ConfigMenu.lire(ancien, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET, "menu", null);
        assertEquals(12, c.caseDe("limite-rachat"));
        assertEquals(Material.HOPPER, c.objet("limite-rachat", "objet"));
    }

    /** Un objet que le jeu ne connaît plus sous un bouton : l'objet livré le remplace, et la console nomme le fichier et la clé. */
    @Test
    void unObjetInconnuPrendCeluiLivre() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.prix.objet", "ETIQUETTE_DE_NOM");
        y.setDefaults(livre());
        java.util.logging.Logger journal = java.util.logging.Logger.getAnonymousLogger();
        journal.setUseParentHandlers(false);
        List<String> dits = new java.util.ArrayList<>();
        journal.addHandler(new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                dits.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        ConfigMenu c = ConfigMenu.lire(y, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET, "menus/mon-shop.yml", journal);
        assertEquals(Material.NAME_TAG, c.objet("prix", "objet"));
        assertEquals(1, dits.size());
        assertTrue(dits.getFirst().startsWith("menus/mon-shop.yml (boutons.prix.objet) : "), dits.getFirst());
    }

    @Test
    void deuxBoutonsSurLaMemeCaseSontRefuses() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.stock.case", y.getInt("boutons.fermer.case"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS, MenuMonShop.SANS_OBJET, "menu", null));
        assertTrue(e.getMessage().contains("même case"), e.getMessage());
    }
}
