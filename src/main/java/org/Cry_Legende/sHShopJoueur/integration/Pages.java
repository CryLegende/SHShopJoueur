package org.Cry_Legende.sHShopJoueur.integration;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Les autres pages d'inventaire d'un joueur (un autre plugin), vues sans charger ce plugin : {@link #SANS} quand il n'est pas là. */
public interface Pages {

    Pages SANS = new Pages() {
        @Override
        public boolean ouvertes(Player joueur) {
            return false;
        }

        @Override
        public List<ItemStack> objets(Player joueur) {
            return List.of();
        }

        @Override
        public ItemStack prendre(Player joueur, ItemStack objet, int nombre) {
            return ItemStack.empty();
        }

        @Override
        public int compter(Player joueur, ItemStack objet) {
            return 0;
        }
    };

    /** Vrai si le joueur a d'autres pages, chargées et utilisables en ce moment. */
    boolean ouvertes(Player joueur);

    /** Copie des objets de ses autres pages, une par case occupée. */
    List<ItemStack> objets(Player joueur);

    /**
     * Retire au plus « nombre » exemplaires de cet objet de ses autres pages, une pile au plus, jamais de celles qu'il s'est
     * réservées. Vide si rien n'a été retiré ; ce qui est rendu n'est plus chez lui.
     */
    ItemStack prendre(Player joueur, ItemStack objet, int nombre);

    /** Exemplaires de cet objet qu'il a encore, sur lui et dans ses autres pages. */
    int compter(Player joueur, ItemStack objet);
}
