package org.Cry_Legende.sHShopJoueur.coffre;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * L'objet Coffre boutique et les marques posées sur son bloc. L'objet porte son niveau, et s'il vient d'un shop
 * ramassé, les réglages de ce shop. Le bloc posé porte le niveau, le joueur qui l'a posé et, une fois le shop créé,
 * son numéro.
 */
public final class CoffreBoutique {

    public static final NamespacedKey NIVEAU = new NamespacedKey("shshopjoueur", "niveau");
    public static final NamespacedKey REGLAGES = new NamespacedKey("shshopjoueur", "reglages");
    public static final NamespacedKey PROPRIETAIRE = new NamespacedKey("shshopjoueur", "proprietaire");
    public static final NamespacedKey SHOP = new NamespacedKey("shshopjoueur", "shop");
    /** Sur l'objet d'un shop ramassé : le numéro de l'île où il était posé (le reposer sur cette île est un déplacement). */
    public static final NamespacedKey ILE = new NamespacedKey("shshopjoueur", "ile");
    /** Sur l'objet d'un shop ramassé : combien de shops portait cette île juste avant le ramassage. */
    public static final NamespacedKey ILE_COMPTE = new NamespacedKey("shshopjoueur", "ile-compte");

    /** D'où vient un Coffre boutique ramassé : l'île, et le nombre de shops qu'elle portait avant le ramassage. */
    public record Marque(UUID ile, int compte) {
    }

    private CoffreBoutique() {
    }

    public static ItemStack creer(Messages messages, Settings settings, int niveau, ReglagesSauves reglages, String nomObjet) {
        return creer(messages, settings, niveau, reglages, nomObjet, null, 0);
    }

    /**
     * « ile » : numéro de l'île d'où vient le coffre (shop ramassé), null pour un coffre neuf ; « compteAvant » : les shops
     * que portait cette île juste avant le ramassage.
     */
    public static ItemStack creer(Messages messages, Settings settings, int niveau, ReglagesSauves reglages, String nomObjet,
                                  UUID ile, int compteAvant) {
        Settings.Niveau n = settings.niveau(niveau);
        ItemStack objet = ItemStack.of(Material.CHEST);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(messages.texte("textes.coffre-nom", Map.of()));
        Map<String, String> variables = Map.of("niveau", Niveaux.romain(n.numero()),
                "capacite", org.Cry_Legende.sHShopJoueur.prix.Prix.ecrireEntier(n.capacite()),
                "jauge", Niveaux.jauge(n, settings.niveauMaximum()));
        List<Component> lore = new ArrayList<>(messages.lignes("textes.coffre-description", variables));
        if (reglages != null) {
            lore.addAll(messages.lignes("textes.coffre-description-reglages", Map.of("objet", nomObjet == null ? "" : nomObjet)));
        }
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        PersistentDataContainer donnees = meta.getPersistentDataContainer();
        donnees.set(NIVEAU, PersistentDataType.INTEGER, n.numero());
        if (reglages != null) {
            donnees.set(REGLAGES, PersistentDataType.BYTE_ARRAY, reglages.ecrire());
        }
        if (ile != null) {
            donnees.set(ILE, PersistentDataType.STRING, ile.toString());
            donnees.set(ILE_COMPTE, PersistentDataType.INTEGER, Math.max(0, compteAvant));
        }
        objet.setItemMeta(meta);
        return objet;
    }

    /** Niveau d'un Coffre boutique, ou 0 si l'objet n'en est pas un. */
    public static int niveau(ItemStack objet) {
        if (objet == null || objet.getType() != Material.CHEST || !objet.hasItemMeta()) {
            return 0;
        }
        // un niveau écrit sous un autre type (objet forgé à la main) n'en est pas un : get() lèverait une exception
        PersistentDataContainer donnees = objet.getItemMeta().getPersistentDataContainer();
        if (!donnees.has(NIVEAU, PersistentDataType.INTEGER)) {
            return 0;
        }
        Integer niveau = donnees.get(NIVEAU, PersistentDataType.INTEGER);
        return niveau == null ? 0 : niveau;
    }

    /** D'où vient ce Coffre boutique ramassé, ou null (coffre neuf, marque absente ou illisible). */
    public static Marque marque(ItemStack objet) {
        if (niveau(objet) == 0) {
            return null;
        }
        PersistentDataContainer donnees = objet.getItemMeta().getPersistentDataContainer();
        if (!donnees.has(ILE, PersistentDataType.STRING) || !donnees.has(ILE_COMPTE, PersistentDataType.INTEGER)) {
            return null;
        }
        return lireMarque(donnees.get(ILE, PersistentDataType.STRING), donnees.get(ILE_COMPTE, PersistentDataType.INTEGER));
    }

    /** La marque d'un objet depuis ses deux valeurs, null si l'une manque ou est illisible. */
    static Marque lireMarque(String ile, Integer compte) {
        if (ile == null || compte == null || compte < 0) {
            return null;
        }
        try {
            return new Marque(UUID.fromString(ile.trim()), compte);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static ReglagesSauves reglages(ItemStack objet) {
        if (niveau(objet) == 0) {
            return null;
        }
        PersistentDataContainer donnees = objet.getItemMeta().getPersistentDataContainer();
        if (!donnees.has(REGLAGES, PersistentDataType.BYTE_ARRAY)) {
            return null;
        }
        return ReglagesSauves.lire(donnees.get(REGLAGES, PersistentDataType.BYTE_ARRAY));
    }

    /** Marque le bloc d'un Coffre boutique tout juste posé. */
    public static void marquerBloc(Block bloc, int niveau, UUID proprietaire) {
        if (bloc.getState() instanceof TileState etat) {
            PersistentDataContainer donnees = etat.getPersistentDataContainer();
            donnees.set(NIVEAU, PersistentDataType.INTEGER, niveau);
            donnees.set(PROPRIETAIRE, PersistentDataType.STRING, proprietaire.toString());
            // une copie écrite par update() : le bloc est marqué modifié et sa marque survit au déchargement du chunk
            etat.update(true, false);
        }
    }

    /** Écrit le numéro du shop sur son bloc. */
    public static void lierShop(Block bloc, long shopId) {
        if (bloc.getState() instanceof TileState etat) {
            etat.getPersistentDataContainer().set(SHOP, PersistentDataType.LONG, shopId);
            etat.update(true, false);
        }
    }

    /** Numéro du shop écrit sur le bloc, ou -1. */
    public static long shopDuBloc(Block bloc) {
        if (bloc.getState(false) instanceof TileState etat) {
            Long id = etat.getPersistentDataContainer().get(SHOP, PersistentDataType.LONG);
            return id == null ? -1 : id;
        }
        return -1;
    }

    /** Niveau d'un Coffre boutique posé sur ce bloc (0 si ce n'en est pas un). */
    public static int niveauDuBloc(Block bloc) {
        if (bloc.getState(false) instanceof TileState etat) {
            Integer niveau = etat.getPersistentDataContainer().get(NIVEAU, PersistentDataType.INTEGER);
            return niveau == null ? 0 : niveau;
        }
        return 0;
    }

    /** Joueur qui a posé ce Coffre boutique, ou null. */
    public static UUID poseurDuBloc(Block bloc) {
        if (bloc.getState(false) instanceof TileState etat) {
            String texte = etat.getPersistentDataContainer().get(PROPRIETAIRE, PersistentDataType.STRING);
            return texte == null ? null : UUID.fromString(texte);
        }
        return null;
    }
}
