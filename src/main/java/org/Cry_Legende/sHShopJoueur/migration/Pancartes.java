package org.Cry_Legende.sHShopJoueur.migration;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;

/** La pancarte d'un shop repris, gardée en texte pour la remettre telle quelle si la reprise échoue. */
final class Pancartes {

    private Pancartes() {
    }

    static String sauver(Sign pancarte) {
        JsonObject j = new JsonObject();
        j.addProperty("bloc", pancarte.getBlockData().getAsString());
        j.addProperty("cire", pancarte.isWaxed());
        for (Side cote : Side.values()) {
            SignSide s = pancarte.getSide(cote);
            JsonObject o = new JsonObject();
            JsonArray lignes = new JsonArray();
            for (Component ligne : s.lines()) {
                lignes.add(GsonComponentSerializer.gson().serializeToTree(ligne));
            }
            o.add("lignes", lignes);
            o.addProperty("lumineux", s.isGlowingText());
            DyeColor couleur = s.getColor();
            o.addProperty("couleur", couleur == null ? DyeColor.BLACK.name() : couleur.name());
            j.add(cote.name(), o);
        }
        return j.toString();
    }

    static void remettre(Block bloc, String sauvee) {
        JsonObject j = JsonParser.parseString(sauvee).getAsJsonObject();
        bloc.setBlockData(Bukkit.createBlockData(j.get("bloc").getAsString()), false);
        if (!(bloc.getState(false) instanceof Sign pancarte)) {
            return;
        }
        for (Side cote : Side.values()) {
            JsonObject o = j.getAsJsonObject(cote.name());
            if (o == null) {
                continue;
            }
            SignSide s = pancarte.getSide(cote);
            JsonArray lignes = o.getAsJsonArray("lignes");
            for (int i = 0; i < lignes.size() && i < 4; i++) {
                s.line(i, GsonComponentSerializer.gson().deserializeFromTree(lignes.get(i)));
            }
            s.setGlowingText(o.get("lumineux").getAsBoolean());
            s.setColor(DyeColor.valueOf(o.get("couleur").getAsString()));
        }
        pancarte.setWaxed(j.get("cire").getAsBoolean());
        pancarte.update(true, false);
    }
}
