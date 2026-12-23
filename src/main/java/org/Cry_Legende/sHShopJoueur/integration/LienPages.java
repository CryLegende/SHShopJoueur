package org.Cry_Legende.sHShopJoueur.integration;

import org.Cry_Legende.sHInventoryPages.api.ISHInventoryPagesAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Pont vers les pages d'inventaire (service ISHInventoryPagesAPI de SHInventoryPages), chargé seulement s'il est installé.
 * Le service est relu à chaque appel : le plugin remplace son instance quand il est rechargé.
 */
public final class LienPages implements Pages {

    /** Lu seulement quand SHInventoryPages est là : la classe n'est résolue qu'à ce moment. */
    public static final Pages LIEN = new LienPages();

    private LienPages() {
    }

    /** Le service, ou null si les pages de ce joueur ne sont pas utilisables. */
    private static ISHInventoryPagesAPI api(Player joueur) {
        ISHInventoryPagesAPI api = Bukkit.getServicesManager().load(ISHInventoryPagesAPI.class);
        return api != null && api.isLoaded(joueur) && api.arePagesOpen(joueur) ? api : null;
    }

    @Override
    public boolean ouvertes(Player joueur) {
        ISHInventoryPagesAPI api = api(joueur);
        return api != null && api.getMaxPages(joueur) > 1;
    }

    @Override
    public List<ItemStack> objets(Player joueur) {
        List<ItemStack> objets = new ArrayList<>();
        ISHInventoryPagesAPI api = api(joueur);
        if (api != null) {
            api.applyToStoredPages(joueur, "shop-lecture", page -> {
                for (ItemStack objet : joueur.getInventory().getStorageContents()) {
                    if (objet != null && !objet.isEmpty()) {
                        objets.add(objet.clone());
                    }
                }
            });
        }
        return objets;
    }

    @Override
    public ItemStack prendre(Player joueur, ItemStack objet, int nombre) {
        ISHInventoryPagesAPI api = api(joueur);
        return api == null ? ItemStack.empty() : api.takeFromStoredPages(joueur, objet, nombre).item();
    }

    @Override
    public int compter(Player joueur, ItemStack objet) {
        ISHInventoryPagesAPI api = api(joueur);
        return api == null ? 0 : api.countItems(joueur, objet);
    }
}
