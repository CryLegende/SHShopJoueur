package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class FaitsObjetTest {

    static String empreinte(String json) {
        return FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject()).empreinte(Set.of());
    }

    /** Un nom tapé à l'enclume qui ressemble à du SNBT reste un texte : il ne copie pas un nom d'objet du serveur. */
    @Test
    void unNomTapeALEnclumeNeCopiePasUnVraiNom() {
        String tape = "{\"id\":\"minecraft:nether_star\",\"count\":1,\"components\":{\"minecraft:custom_name\":\"{color:gold,text:Trophee}\"}}";
        String vrai = "{\"id\":\"minecraft:nether_star\",\"count\":1,\"components\":{\"minecraft:custom_name\":{\"color\":\"gold\",\"text\":\"Trophee\"}}}";
        assertNotEquals(empreinte(tape), empreinte(vrai));
    }

    @Test
    void unNombreNestPasLeTexteDuMemeNombre() {
        String nombre = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_data\":\"{a:1}\"}}";
        String texte = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_data\":\"{a:\\\"1\\\"}\"}}";
        assertNotEquals(empreinte(nombre), empreinte(texte));
    }

    @Test
    void lesDonneesDesPluginsSontComparéesSansLOrdreDesCles() {
        String ab = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_data\":\"{a:1,b:\\\"x\\\"}\"}}";
        String ba = "{\"id\":\"minecraft:paper\",\"count\":3,\"components\":{\"minecraft:custom_data\":\"{b:\\\"x\\\",a:1}\"}}";
        assertEquals(empreinte(ab), empreinte(ba));
    }

    @Test
    void unCheminEntreDansLesDonneesDUnBlocPose() {
        String json = "{\"id\":\"minecraft:spawner\",\"count\":1,\"components\":{\"minecraft:block_entity_data\":"
                + "\"{id:\\\"minecraft:mob_spawner\\\",SpawnData:{entity:{id:\\\"minecraft:blaze\\\"}}}\"}}";
        FaitsObjet faits = FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
        assertEquals("minecraft:blaze", faits.valeur("components/minecraft:block_entity_data/SpawnData/entity/id"));
    }

    @Test
    void unCheminNEntrePasDansUnNom() {
        String json = "{\"id\":\"minecraft:paper\",\"count\":1,\"components\":{\"minecraft:custom_name\":\"{text:Trophee}\"}}";
        FaitsObjet faits = FaitsObjet.depuis(JsonParser.parseString(json).getAsJsonObject());
        assertEquals(null, faits.valeur("components/minecraft:custom_name/text"));
        assertEquals("{text:Trophee}", faits.valeur("components/minecraft:custom_name"));
    }
}
