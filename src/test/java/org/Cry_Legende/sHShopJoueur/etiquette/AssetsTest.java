package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.objets.Icones;
import org.Cry_Legende.sHShopJoueur.objets.NomsFrancais;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Les fichiers générés depuis le client 26.3 (noms français, largeurs des lettres, icônes). */
class AssetsTest {

    static Reader fichier(String nom) {
        return new InputStreamReader(AssetsTest.class.getResourceAsStream("/assets/" + nom), StandardCharsets.UTF_8);
    }

    static final NomsFrancais NOMS = NomsFrancais.charger(fichier("noms.yml"));
    static final Largeurs LARGEURS = Largeurs.charger(fichier("largeurs.yml"));
    static final Icones ICONES = Icones.charger(fichier("icones.yml"));

    @Test
    void nomsFrancaisDuJeu() {
        assertEquals("Terre", NOMS.objet("dirt"));
        assertEquals("Diamant", NOMS.objet("diamond"));
        assertEquals("Raccommodage", NOMS.enchantement("mending"));
        assertEquals("Squelette", NOMS.creature("skeleton"));
        assertEquals("Rapidité", NOMS.effet("speed"));
        assertNull(NOMS.objet("pas_un_objet"));
    }

    @Test
    void largeursDesLettresDeLaPolice() {
        assertEquals(6, LARGEURS.avance('a', false));
        assertEquals(2, LARGEURS.avance('i', false));
        assertEquals(4, LARGEURS.avance(' ', false));
        assertEquals(7, LARGEURS.avance('a', true));
        assertEquals(LARGEURS.avance(' ', false), LARGEURS.avance(' ', false));
        assertEquals(9, LARGEURS.avance('￿', false));
        assertEquals(6 + 2 + 6, LARGEURS.largeur("aia", false));
    }

    @Test
    void iconesDesObjets() {
        assertEquals(new Icones.Icone("minecraft:blocks", "minecraft:block/dirt"), ICONES.de("dirt"));
        assertEquals(new Icones.Icone("minecraft:items", "minecraft:item/diamond"), ICONES.de("diamond"));
        assertNull(ICONES.de("pas_un_objet"));
    }
}
