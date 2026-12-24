package org.Cry_Legende.sHShopJoueur.objets;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.demandes.ConfigQuiVend;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.etiquette.NomUtile;
import org.Cry_Legende.socle.noms.NomsObjets;
import org.Cry_Legende.socle.noms.RechercheFloue;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ce que la recherche d'objet connaît : chaque objet du jeu (identifiant, nom français, nom anglais) et chaque objet
 * SkyHand déjà vendu ou racheté dans un shop (son nom donné : « Coffre collecteur », une clé, un spawner…). Chaque objet
 * n'est lu qu'une fois (jusqu'au prochain rechargement) : une recherche ne fait que comparer. Sûr depuis tous les fils.
 */
public final class IndexObjets {

    /**
     * Objets du jeu, objets particuliers par identité (vide : objet ordinaire, déjà là par son identifiant) et Coffres
     * boutique, prêts à chercher avec ce moteur et ces noms.
     */
    private record Index(RechercheFloue moteur, NomsObjets francais, NomsObjets anglais, List<Recherche.Entree<ItemStack>> materiaux,
                         Map<String, Optional<Recherche.Entree<ItemStack>>> particuliers, List<Coffre> coffres,
                         List<Reconnaissance.Connu<ItemStack>> connus,
                         Map<String, Optional<Reconnaissance.Connu<ItemStack>>> connusParticuliers) {
    }

    private record Coffre(String identite, Recherche.Entree<ItemStack> entree) {
    }

    private static volatile Index index;

    private IndexObjets() {
    }

    /** Tout est relu à la prochaine recherche (rechargement de la config, des noms ou d'objets.yml). */
    public static void oublier() {
        index = null;
    }

    public static Recherche<ItemStack> construire(SHShopJoueur plugin) {
        Index ix = index(plugin);
        List<Recherche.Entree<ItemStack>> entrees = new ArrayList<>(ix.materiaux());
        Set<String> vues = new HashSet<>();
        for (Shop shop : plugin.registre().tous()) {
            String identite = shop.identite();
            if (vues.add(identite)) {
                ix.particuliers().computeIfAbsent(identite, k -> particulier(plugin, ix.moteur(), shop, k)).ifPresent(entrees::add);
            }
        }
        // le Coffre boutique de chaque niveau, même si aucun shop ne le vend encore
        for (Coffre c : ix.coffres()) {
            if (vues.add(c.identite())) {
                entrees.add(c.entree());
            }
        }
        return new Recherche<>(ix.moteur(), entrees);
    }

    /**
     * De quoi reconnaître sans doute possible l'objet nommé dans une phrase : les objets du jeu, un livre par enchantement et
     * par niveau, les Coffres boutique et les objets des shops.
     */
    public static Reconnaissance<ItemStack> reconnaissance(SHShopJoueur plugin, ConfigQuiVend config) {
        Index ix = index(plugin);
        List<Reconnaissance.Connu<ItemStack>> connus = new ArrayList<>(ix.connus());
        Set<String> vues = new HashSet<>();
        plugin.registre().pourChaque(shop -> {
            String identite = shop.identite();
            if (vues.add(identite)) {
                ix.connusParticuliers().computeIfAbsent(identite, k -> connuParticulier(plugin, ix.moteur(), shop, k)).ifPresent(connus::add);
            }
        });
        return config.reconnaissance(ix.moteur(), connus);
    }

    private static Optional<Reconnaissance.Connu<ItemStack>> connuParticulier(SHShopJoueur plugin, RechercheFloue moteur, Shop shop,
                                                                              String identite) {
        ItemStack modele;
        try {
            modele = ServiceEchanges.modele(shop);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        String nom = plugin.nomObjet(modele);
        // un objet ordinaire est déjà là par son identifiant ; un nom tapé à l'enclume ne dit pas ce qu'est l'objet
        if (nom.endsWith(NomUtile.RENOMME) || identite.equals(plugin.lecteur().identite(ItemStack.of(modele.getType())).cle())) {
            return Optional.empty();
        }
        List<String> noms = NomsRecherche.pourPhrase(plugin.lecteur().faits(modele), plugin.nomsFrancais(), plugin.nomsAnglais());
        return Optional.of(new Reconnaissance.Connu<>(modele.asOne(), modele.getType().name(), moteur.document(nom, noms, List.of()),
                modele.getType() == Material.ENCHANTED_BOOK));
    }

    /** Un livre par enchantement du jeu et par niveau (« Raccommodage », « Fortune III »), qu'un shop en vende ou non. */
    private static List<Reconnaissance.Connu<ItemStack>> livres(SHShopJoueur plugin, RechercheFloue moteur) {
        List<Reconnaissance.Connu<ItemStack>> livres = new ArrayList<>();
        Registry<Enchantment> enchantements = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        for (Enchantment enchantement : enchantements) {
            NamespacedKey cle = enchantements.getKey(enchantement);
            String nom = cle == null ? null : plugin.nomsFrancais().enchantement(cle.getKey());
            if (nom == null || !cle.getNamespace().equals(NamespacedKey.MINECRAFT)) {
                continue;
            }
            for (int niveau = 1; niveau <= enchantement.getMaxLevel(); niveau++) {
                int n = niveau;
                ItemStack livre = ItemStack.of(Material.ENCHANTED_BOOK);
                livre.editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchantement, n, true));
                livres.add(new Reconnaissance.Connu<>(livre, Material.ENCHANTED_BOOK.name(), moteur.document(nom + NomUtile.niveau(cle.getKey(), n),
                        NomsRecherche.livre(cle.getKey(), n, plugin.nomsFrancais(), plugin.nomsAnglais()), List.of()), true));
            }
        }
        return livres;
    }

    /** L'objet d'un shop s'il est particulier (nom donné, famille d'objets.yml…), lu une fois. */
    private static Optional<Recherche.Entree<ItemStack>> particulier(SHShopJoueur plugin, RechercheFloue moteur, Shop shop, String identite) {
        ItemStack modele;
        try {
            modele = ServiceEchanges.modele(shop);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        if (identite.equals(plugin.lecteur().identite(ItemStack.of(modele.getType())).cle())) {
            return Optional.empty();
        }
        List<String> noms = NomsRecherche.de(plugin.lecteur().faits(modele), plugin.nomsFrancais(), plugin.nomsAnglais());
        return Optional.of(Recherche.entree(moteur, modele.asOne(), plugin.nomObjet(modele), noms));
    }

    private static Index index(SHShopJoueur plugin) {
        Index deja = index;
        RechercheFloue moteur = plugin.rechercheFloue();
        if (deja != null && deja.moteur() == moteur && deja.francais() == plugin.nomsFrancais() && deja.anglais() == plugin.nomsAnglais()) {
            return deja;
        }
        record Ligne(Material materiau, String libelle, List<String> noms, String pli) {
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
            String libelle = francais != null ? francais : id;
            lignes.add(new Ligne(materiau, libelle, noms, RechercheFloue.plier(libelle)));
        }
        // à proximité égale, le nom le plus court d'abord (nom plié une fois par objet, pas à chaque comparaison)
        lignes.sort(Comparator.<Ligne>comparingInt(l -> l.pli().length()).thenComparing(Ligne::pli));
        List<Recherche.Entree<ItemStack>> materiaux = new ArrayList<>(lignes.size());
        List<Reconnaissance.Connu<ItemStack>> connus = new ArrayList<>(lignes.size() + 200);
        for (Ligne l : lignes) {
            Recherche.Entree<ItemStack> entree = Recherche.entree(moteur, ItemStack.of(l.materiau()), l.libelle(), l.noms());
            materiaux.add(entree);
            connus.add(new Reconnaissance.Connu<>(entree.objet(), l.materiau().name(), entree.document()));
        }
        connus.addAll(livres(plugin, moteur));
        List<Coffre> coffres = new ArrayList<>();
        for (int niveau = 1; niveau <= plugin.settings().niveauMaximum(); niveau++) {
            ItemStack coffre = org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique.creer(plugin.messages(), plugin.settings(), niveau, null, null);
            Recherche.Entree<ItemStack> entree = Recherche.entree(moteur, coffre, plugin.nomObjet(coffre), List.of());
            coffres.add(new Coffre(plugin.lecteur().identite(coffre).cle(), entree));
            connus.add(new Reconnaissance.Connu<>(coffre, Material.CHEST.name(), entree.document()));
        }
        Index nouvel = new Index(moteur, plugin.nomsFrancais(), plugin.nomsAnglais(), List.copyOf(materiaux), new ConcurrentHashMap<>(),
                List.copyOf(coffres), List.copyOf(connus), new ConcurrentHashMap<>());
        index = nouvel;
        return nouvel;
    }
}
