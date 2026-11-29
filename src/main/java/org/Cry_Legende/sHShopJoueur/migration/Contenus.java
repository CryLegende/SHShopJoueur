package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.bukkit.block.Block;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Contenu des blocs d'un shop repris : lu case par case (les moitiés l'une après l'autre), empreinte, vidage. */
final class Contenus {

    private Contenus() {
    }

    /** Les cases des blocs dans l'ordre (null pour une case vide). */
    static List<ItemStack> cases(List<Block> blocs) {
        List<ItemStack> cases = new ArrayList<>();
        for (Block bloc : blocs) {
            Inventory inventaire = Blocs.inventaire(bloc);
            if (inventaire == null) {
                continue;
            }
            for (ItemStack objet : inventaire.getContents()) {
                cases.add(objet == null || objet.isEmpty() ? null : objet.clone());
            }
        }
        return cases;
    }

    /** Empreinte du contenu : la même tant que pas un objet n'a bougé. */
    static String empreinte(List<ItemStack> cases) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-1");
            for (ItemStack objet : cases) {
                if (objet == null) {
                    sha.update((byte) 0);
                } else {
                    sha.update((byte) 1);
                    sha.update(objet.serializeAsBytes());
                }
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static int objets(List<ItemStack> cases) {
        return cases.stream().filter(o -> o != null).mapToInt(ItemStack::getAmount).sum();
    }

    static boolean vides(List<ItemStack> cases) {
        return cases.stream().allMatch(o -> o == null);
    }

    static void vider(List<Block> blocs) {
        for (Block bloc : blocs) {
            Inventory inventaire = Blocs.inventaire(bloc);
            if (inventaire != null) {
                inventaire.clear();
            }
        }
    }

    /** Liste → tableau pour la sérialisation du serveur (cases vides comprises). */
    static byte[] octets(List<ItemStack> objets) {
        return ItemStack.serializeItemsAsBytes(objets.stream().map(o -> o == null ? ItemStack.empty() : o).toArray(ItemStack[]::new));
    }
}
