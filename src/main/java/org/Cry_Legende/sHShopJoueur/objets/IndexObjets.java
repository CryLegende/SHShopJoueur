package org.Cry_Legende.sHShopJoueur.objets;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ce que la recherche d'objet connaît : chaque objet du jeu (identifiant, nom français, nom anglais) et chaque objet
 * SkyHand déjà vendu ou racheté dans un shop (son nom donné : « Coffre collecteur », une clé, un spawner…).
 */
public final class IndexObjets {

    /** Objets du jeu, prêts à chercher : les mêmes tant que les noms et recherche.yml ne sont pas rechargés. */
    private record Materiaux(RechercheFloue moteur, NomsObjets francais, NomsObjets anglais, List<Recherche.Entree<ItemStack>> entrees) {
    }

    private static volatile Materiaux materiaux;

    private IndexObjets() {
    }

    /** Sur le fil du serveur (registre des shops, objets). */
    public static Recherche<ItemStack> construire(SHShopJoueur plugin) {
        RechercheFloue moteur = plugin.rechercheFloue();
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
            String libelle = plugin.nomObjet(modele);
            List<String> noms = NomsRecherche.de(plugin.lecteur().faits(modele), plugin.nomsFrancais(), plugin.nomsAnglais());
            entrees.add(Recherche.entree(moteur, modele.asOne(), libelle, noms));
        }
        // le Coffre boutique de chaque niveau, même si aucun shop ne le vend encore
        for (int niveau = 1; niveau <= plugin.settings().niveauMaximum(); niveau++) {
            ItemStack coffre = org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.creer(plugin.messages(), plugin.settings(), niveau,
                    null, null);
            if (vues.add(plugin.lecteur().identite(coffre).cle())) {
                entrees.add(Recherche.entree(moteur, coffre, plugin.nomObjet(coffre), List.of()));
            }
        }
        return new Recherche<>(moteur, entrees);
    }

    private static List<Recherche.Entree<ItemStack>> materiaux(SHShopJoueur plugin) {
        Materiaux deja = materiaux;
        RechercheFloue moteur = plugin.rechercheFloue();
        if (deja != null && deja.moteur() == moteur && deja.francais() == plugin.nomsFrancais() && deja.anglais() == plugin.nomsAnglais()) {
            return deja.entrees();
        }
        record Ligne(Material materiau, String libelle, List<String> noms) {
        }
        List<Ligne> lignes = new ArrayList<>();
        for (Material materiau : Material.values()) {
            if (materiau.isLegacy() || !materiau.isItem() || materiau.isAir()) {
                continue;
            }
            String id = materiau.getKey().getKey();
            String francais = plugin.nomsFrancais().objet(id);
            String anglais = plugin.nomsAnglais().objet(id);
            List<String> noms = new ArrayList<>();
            noms.add(id);
            if (anglais != null) {
                noms.add(anglais);
            }
            lignes.add(new Ligne(materiau, francais != null ? francais : id, noms));
        }
        // à proximité égale, le nom le plus court d'abord
        lignes.sort(Comparator.<Ligne>comparingInt(l -> RechercheFloue.plier(l.libelle()).length())
                .thenComparing(l -> RechercheFloue.plier(l.libelle())));
        List<Recherche.Entree<ItemStack>> entrees = new ArrayList<>(lignes.size());
        for (Ligne l : lignes) {
            entrees.add(Recherche.entree(moteur, ItemStack.of(l.materiau()), l.libelle(), l.noms()));
        }
        materiaux = new Materiaux(moteur, plugin.nomsFrancais(), plugin.nomsAnglais(), List.copyOf(entrees));
        return materiaux.entrees();
    }
}
