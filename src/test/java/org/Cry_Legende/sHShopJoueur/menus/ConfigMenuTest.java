package org.Cry_Legende.sHShopJoueur.menus;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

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
        assertEquals(4, ConfigMenu.lire(livre(), MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET).caseDe("infos"));
        YamlConfiguration y = livre();
        y.set("boutons.prix.objet", null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ConfigMenu.lire(y, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET));
        assertTrue(e.getMessage().contains("boutons.prix"), e.getMessage());
    }

    @Test
    void leMenuMonShopLivreSeLit() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre(), BOUTONS, MenuMonShop.SANS_OBJET);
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
        ConfigMenu c = ConfigMenu.lire(fichier, MenuMesShops.BOUTONS);
        assertEquals(6, c.lignes());
        for (String bouton : MenuMesShops.BOUTONS) {
            assertTrue(c.caseDe(bouton) >= 45, bouton + " doit être dans la dernière ligne");
        }
        assertEquals(Material.ARROW, c.objet("precedent", "objet"));
        assertEquals(Material.ARROW, c.objet("suivant", "objet"));
        assertEquals(Material.PAPER, c.objet("retour", "objet"));
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, c.separateur());
        ConfigMenu messages = ConfigMenu.lire(fichier.getConfigurationSection("messages"), MenuMessages.BOUTONS);
        assertEquals(3, messages.lignes());
        for (String interrupteur : List.of("direct", "alertes", "resume", "visites")) {
            assertEquals(Material.LIME_DYE, messages.objet(interrupteur, "objet-active"));
            assertEquals(Material.RED_DYE, messages.objet(interrupteur, "objet-eteint"));
        }
    }

    /** « Shops joueurs » : plus de bouton « Achat et vente rapides », tous les boutons sous la ligne de vitre. */
    @Test
    void laListeAUneLigneDeVitreEtSesBoutonsEnBas() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS);
        assertTrue(!MenuAnnuaire.BOUTONS.contains("rapide"));
        for (String bouton : MenuAnnuaire.BOUTONS) {
            assertTrue(c.caseDe(bouton) >= 45, bouton + " doit être dans la dernière ligne");
        }
        assertEquals(Material.GRAY_STAINED_GLASS_PANE, c.separateur());
    }

    /** Les boutons de retour sont du papier, les flèches tournent les pages. */
    @Test
    void leRetourDeLaListeEstDuPapier() throws Exception {
        ConfigMenu c = ConfigMenu.lire(livre("/menus/annuaire.yml"), MenuAnnuaire.BOUTONS);
        assertEquals(Material.PAPER, c.objet("retour", "objet"));
        assertEquals(Material.ARROW, c.objet("precedent", "objet"));
    }

    @Test
    void unBoutonAbsentNommeLaCle() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.fermer", null);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS, MenuMonShop.SANS_OBJET));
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
        ConfigMenu c = ConfigMenu.lire(ancien, MenuMonShop.BOUTONS, MenuMonShop.SANS_OBJET);
        assertEquals(14, c.caseDe("limite-rachat"));
        assertEquals(Material.HOPPER, c.objet("limite-rachat", "objet"));
    }

    @Test
    void deuxBoutonsSurLaMemeCaseSontRefuses() throws Exception {
        YamlConfiguration y = livre();
        y.set("boutons.stock.case", y.getInt("boutons.fermer.case"));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigMenu.lire(y, BOUTONS, MenuMonShop.SANS_OBJET));
        assertTrue(e.getMessage().contains("même case"), e.getMessage());
    }
}
