package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnbtTest {

    @Test
    void chaineEtCleSansGuillemets() {
        JsonObject o = Snbt.lire("{luckyblock_type:\"yellow\"}").getAsJsonObject();
        assertEquals("yellow", o.get("luckyblock_type").getAsString());
    }

    @Test
    void clesAvecTiretEtPoint() {
        JsonObject o = Snbt.lire("{tool-type:\"sellstick_box3\",tool-uses:75,Bukkit.MaxEntities:3}").getAsJsonObject();
        assertEquals("sellstick_box3", o.get("tool-type").getAsString());
        assertEquals("75", o.get("tool-uses").getAsString());
        assertEquals("3", o.get("Bukkit.MaxEntities").getAsString());
    }

    @Test
    void nombresSansSuffixe() {
        JsonObject o = Snbt.lire("{bCraft:1b,bWithdrawXp:1000.0d,Delay:20s,x:5L,y:1.5f}").getAsJsonObject();
        assertEquals("1", o.get("bCraft").getAsString());
        assertEquals("1000.0", o.get("bWithdrawXp").getAsString());
        assertEquals("20", o.get("Delay").getAsString());
        assertEquals("5", o.get("x").getAsString());
        assertEquals("1.5", o.get("y").getAsString());
    }

    @Test
    void imbrication() {
        JsonObject o = Snbt.lire("{SpawnData:{entity:{id:\"minecraft:blaze\"}},SpawnPotentials:[],id:\"minecraft:mob_spawner\"}").getAsJsonObject();
        assertEquals("minecraft:blaze", o.getAsJsonObject("SpawnData").getAsJsonObject("entity").get("id").getAsString());
        assertTrue(o.getAsJsonArray("SpawnPotentials").isEmpty());
    }

    @Test
    void clesEntreGuillemets() {
        JsonObject o = Snbt.lire("{PublicBukkitValues:{\"shcrates:shcrates_keyid\":\"94b5\",\"a:b\":13}}").getAsJsonObject();
        assertEquals("94b5", o.getAsJsonObject("PublicBukkitValues").get("shcrates:shcrates_keyid").getAsString());
        assertEquals("13", o.getAsJsonObject("PublicBukkitValues").get("a:b").getAsString());
    }

    @Test
    void tableauxTypesEtEchappements() {
        JsonObject o = Snbt.lire("{id:[I;1,-2,3],t:'il dit \\'oui\\'',u:\"a\\\"b\"}").getAsJsonObject();
        assertEquals(3, o.getAsJsonArray("id").size());
        assertEquals("-2", o.getAsJsonArray("id").get(1).getAsString());
        assertEquals("il dit 'oui'", o.get("t").getAsString());
        assertEquals("a\"b", o.get("u").getAsString());
    }

    @Test
    void texteIllisible() {
        assertThrows(IllegalArgumentException.class, () -> Snbt.lire("{a:"));
    }
}
