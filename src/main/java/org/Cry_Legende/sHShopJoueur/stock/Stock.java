package org.Cry_Legende.sHShopJoueur.stock;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Le stock d'un shop : un inventaire de 1 à 6 lignes rangé par le plugin (le coffre posé dans le monde reste vide).
 * Le propriétaire l'ouvre comme un coffre ; les échanges et les entonnoirs passent par compter, place, retirer et
 * ajouter. À appeler sous le verrou du shop.
 */
public final class Stock implements InventoryHolder {

    private final long shopId;
    private final LecteurObjet lecteur;
    private Inventory inventaire;

    private Stock(long shopId, LecteurObjet lecteur) {
        this.shopId = shopId;
        this.lecteur = lecteur;
    }

    public static Stock vide(long shopId, int lignes, Component titre, LecteurObjet lecteur) {
        Stock stock = new Stock(shopId, lecteur);
        stock.inventaire = Bukkit.createInventory(stock, lignes * 9, titre);
        return stock;
    }

    /** Stock relu depuis la base ; les objets en trop pour la taille donnée sont gardés à la fin (taille agrandie). */
    public static Stock depuis(long shopId, byte[] donnees, int lignes, Component titre, LecteurObjet lecteur) {
        ItemStack[] contenu = donnees == null || donnees.length == 0 ? new ItemStack[0] : ItemStack.deserializeItemsFromBytes(donnees);
        int lignesUtiles = Math.max(lignes, Math.min(6, (contenu.length + 8) / 9));
        Stock stock = vide(shopId, lignesUtiles, titre, lecteur);
        for (int i = 0; i < contenu.length && i < stock.inventaire.getSize(); i++) {
            ItemStack objet = contenu[i];
            stock.inventaire.setItem(i, objet == null || objet.isEmpty() ? null : objet);
        }
        return stock;
    }

    public long shopId() {
        return this.shopId;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return this.inventaire;
    }

    public int lignes() {
        return this.inventaire.getSize() / 9;
    }

    /** Vue des cases pour les calculs. */
    public Pile[] cases() {
        ItemStack[] contenu = this.inventaire.getContents();
        Pile[] cases = new Pile[contenu.length];
        for (int i = 0; i < contenu.length; i++) {
            ItemStack objet = contenu[i];
            if (objet != null && !objet.isEmpty()) {
                cases[i] = new Pile(this.lecteur.exacte(objet), this.lecteur.identite(objet).cle(), objet.getAmount(),
                        objet.getMaxStackSize());
            }
        }
        return cases;
    }

    public int compter(String identite) {
        return Piles.compter(cases(), identite);
    }

    /** Les piles de cette identité dans l'ordre où « retirer » les prend (dernières cases d'abord). */
    public List<Pile> ordreDeRetrait(String identite) {
        Pile[] cases = cases();
        List<Pile> ordre = new ArrayList<>();
        for (int i = cases.length - 1; i >= 0; i--) {
            if (cases[i] != null && cases[i].identite().equals(identite)) {
                ordre.add(cases[i]);
            }
        }
        return ordre;
    }

    /** Combien d'objets identiques à cet exemplaire le stock peut encore recevoir. */
    public int place(ItemStack exemplaire) {
        return Piles.place(cases(), this.lecteur.exacte(exemplaire), exemplaire.getMaxStackSize());
    }

    /** Retire jusqu'à « quantite » objets de cette identité et les rend (exemplaires exacts, dans l'ordre de retrait). */
    public List<ItemStack> retirer(String identite, int quantite) {
        List<ItemStack> retires = new ArrayList<>();
        for (int[] retrait : Piles.retraits(cases(), identite, quantite)) {
            ItemStack objet = this.inventaire.getItem(retrait[0]);
            if (objet == null) {
                continue;
            }
            ItemStack pris = objet.clone();
            pris.setAmount(retrait[1]);
            retires.add(pris);
            int reste = objet.getAmount() - retrait[1];
            this.inventaire.setItem(retrait[0], reste <= 0 ? null : objet.asQuantity(reste));
        }
        return retires;
    }

    /** Range ces objets (identiques entre eux) ; rend le nombre d'objets qui n'ont pas trouvé de place. */
    public int ajouter(ItemStack objets) {
        int total = objets.getAmount();
        int poses = 0;
        for (int[] ajout : Piles.ajouts(cases(), this.lecteur.exacte(objets), objets.getMaxStackSize(), total)) {
            ItemStack present = this.inventaire.getItem(ajout[0]);
            if (present == null || present.isEmpty()) {
                this.inventaire.setItem(ajout[0], objets.asQuantity(ajout[1]));
            } else {
                this.inventaire.setItem(ajout[0], present.asQuantity(present.getAmount() + ajout[1]));
            }
            poses += ajout[1];
        }
        return total - poses;
    }

    /** Contenu complet en octets (format du serveur, relisible après une mise à jour du jeu). */
    public byte[] serialiser() {
        ItemStack[] contenu = this.inventaire.getContents();
        ItemStack[] copie = Arrays.stream(contenu).map(o -> o == null ? ItemStack.empty() : o).toArray(ItemStack[]::new);
        return ItemStack.serializeItemsAsBytes(copie);
    }

    /** Passe à plus de lignes ; les joueurs qui avaient le stock ouvert le voient rouvert à la nouvelle taille. */
    public void agrandir(int lignes, Component titre) {
        if (lignes * 9 <= this.inventaire.getSize()) {
            return;
        }
        Inventory ancien = this.inventaire;
        List<HumanEntity> spectateurs = new ArrayList<>(ancien.getViewers());
        Inventory nouveau = Bukkit.createInventory(this, lignes * 9, titre);
        ItemStack[] contenu = ancien.getContents();
        for (int i = 0; i < contenu.length; i++) {
            nouveau.setItem(i, contenu[i]);
        }
        this.inventaire = nouveau;
        // l'ancien inventaire est vidé : une vue restée ouverte dessus ne peut plus en sortir des objets en double
        ancien.clear();
        for (HumanEntity spectateur : spectateurs) {
            spectateur.openInventory(nouveau);
        }
    }
}
