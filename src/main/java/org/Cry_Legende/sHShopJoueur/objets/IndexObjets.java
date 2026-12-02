package org.Cry_Legende.sHShopJoueur.objets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ce que la recherche d'objet connaît : chaque objet du jeu (identifiant, nom français, nom anglais du jeu) et chaque
 * objet SkyHand déjà vendu ou racheté dans un shop (son nom donné : « Coffre collecteur », une clé, un spawner…).
 */
public final class IndexObjets {

    /** Objets du jeu : les mêmes tant que le serveur tourne (les noms français suivent un rechargement des assets). */
    private static volatile List<Recherche.Entree<ItemStack>> materiaux;
    private static volatile Object nomsDeLaListe;

    private IndexObjets() {
    }

    /** Sur le fil du serveur (registre des shops, objets). */
    public static Recherche<ItemStack> construire(SHShopJoueur plugin) {
        List<Recherche.Entree<ItemStack>> entrees = new ArrayList<>(materiaux(plugin));
        Set<String> vues = new HashSet<>();
        for (Shop shop : plugin.registre().tous()) {
            String identite = shop.identite();
            if (!vues.add(identite)) {
                continue;
            }
            ItemStack modele = ServiceEchanges.modele(shop);
            // un objet ordinaire est déjà là par son identifiant ; seuls les objets particuliers s'ajoutent
            if (identite.equals(plugin.lecteur().identite(ItemStack.of(modele.getType())).cle())) {
                continue;
            }
            List<String> noms = new ArrayList<>();
            String libelle = plugin.nomObjet(modele);
            noms.add(libelle);
            ItemMeta meta = modele.getItemMeta();
            if (meta != null && meta.hasCustomName()) {
                noms.add(PlainTextComponentSerializer.plainText().serialize(meta.customName()));
            }
            if (meta != null && meta.hasItemName()) {
                noms.add(PlainTextComponentSerializer.plainText().serialize(meta.itemName()));
            }
            entrees.add(new Recherche.Entree<>(modele.asOne(), libelle, noms));
        }
        // le Coffre boutique de chaque niveau, même si aucun shop ne le vend encore
        for (int niveau = 1; niveau <= plugin.settings().niveauMaximum(); niveau++) {
            ItemStack coffre = org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.creer(plugin.messages(), plugin.settings(), niveau,
                    null, null);
            if (vues.add(plugin.lecteur().identite(coffre).cle())) {
                String libelle = plugin.nomObjet(coffre);
                entrees.add(new Recherche.Entree<>(coffre, libelle, List.of(libelle)));
            }
        }
        return new Recherche<>(entrees);
    }

    private static List<Recherche.Entree<ItemStack>> materiaux(SHShopJoueur plugin) {
        List<Recherche.Entree<ItemStack>> deja = materiaux;
        if (deja != null && nomsDeLaListe == plugin.nomsFrancais()) {
            return deja;
        }
        Map<String, String> anglais = anglais();
        List<Recherche.Entree<ItemStack>> liste = new ArrayList<>();
        for (Material materiau : Material.values()) {
            if (materiau.isLegacy() || !materiau.isItem() || materiau.isAir()) {
                continue;
            }
            String id = materiau.getKey().getKey();
            String francais = plugin.nomsFrancais().objet(id);
            String nomAnglais = anglais.get(materiau.translationKey());
            List<String> noms = new ArrayList<>();
            noms.add(id);
            if (francais != null) {
                noms.add(francais);
            }
            if (nomAnglais != null) {
                noms.add(nomAnglais);
            }
            liste.add(new Recherche.Entree<>(ItemStack.of(materiau), francais != null ? francais : id, noms));
        }
        materiaux = List.copyOf(liste);
        nomsDeLaListe = plugin.nomsFrancais();
        return materiaux;
    }

    /** Noms anglais du jeu, lus dans le fichier de langue livré avec le serveur (vide s'il manque). */
    private static Map<String, String> anglais() {
        Map<String, String> noms = new HashMap<>();
        try (InputStream entree = org.bukkit.Bukkit.getServer().getClass().getClassLoader()
                .getResourceAsStream("assets/minecraft/lang/en_us.json")) {
            if (entree == null) {
                return noms;
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(entree, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                if ((e.getKey().startsWith("item.minecraft.") || e.getKey().startsWith("block.minecraft.")) && e.getValue().isJsonPrimitive()) {
                    noms.put(e.getKey(), e.getValue().getAsString());
                }
            }
        } catch (Exception e) {
            // sans fichier de langue : identifiant et nom français suffisent
        }
        return noms;
    }
}
