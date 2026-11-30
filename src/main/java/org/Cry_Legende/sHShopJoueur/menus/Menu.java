package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Un menu du plugin : un inventaire dont chaque case peut porter une action. Tous les clics sont annulés (rien ne se
 * prend ni ne se pose) ; un clic dans l'inventaire du joueur, en bas, est passé à {@link #clicEnBas}.
 */
public abstract class Menu implements InventoryHolder {

    private final Inventory inventaire;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

    protected Menu(int lignes, Component titre) {
        this.inventaire = Bukkit.createInventory(this, lignes * 9, titre);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return this.inventaire;
    }

    protected void poser(int caseMenu, ItemStack objet, Consumer<InventoryClickEvent> action) {
        if (caseMenu < 0 || caseMenu >= this.inventaire.getSize()) {
            return;
        }
        this.inventaire.setItem(caseMenu, objet);
        if (action == null) {
            this.actions.remove(caseMenu);
        } else {
            this.actions.put(caseMenu, action);
        }
    }

    /**
     * Les objets montrés gardent leur vrai nombre au-delà de 64 (le jeu affiche le nombre envoyé) : seulement pour des
     * vitrines, aucun clic ne prend ni ne pose rien dans un menu.
     */
    protected void nombresReels() {
        this.inventaire.setMaxStackSize(Integer.MAX_VALUE);
    }

    protected void vider() {
        this.inventaire.clear();
        this.actions.clear();
    }

    public void ouvrir(Player joueur) {
        joueur.openInventory(this.inventaire);
    }

    /** Clic dans le menu (en haut). */
    void clicEnHaut(InventoryClickEvent evenement) {
        Consumer<InventoryClickEvent> action = this.actions.get(evenement.getRawSlot());
        if (action != null) {
            action.accept(evenement);
        }
    }

    /** Clic dans l'inventaire du joueur, sous le menu ; rien par défaut. */
    protected void clicEnBas(InventoryClickEvent evenement) {
    }
}
