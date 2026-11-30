package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.Cry_Legende.sHShopJoueur.stock.Pile;
import org.Cry_Legende.sHShopJoueur.stock.Reserve;
import org.Cry_Legende.sHShopJoueur.stock.Stock;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * La réserve d'un shop vue par qui la gère : son contenu sur sa capacité, ses variantes (une pile retirée d'un clic),
 * « Tout déposer », « Retirer une pile », « Retirer ce qui rentre » et « Retirer un nombre précis ». Un clic sur un
 * objet de l'inventaire du joueur le dépose. Le menu se redessine quand le stock change (échange, entonnoir, autre
 * gérant). Chaque dépôt ou retrait est noté pour le staff.
 */
public final class MenuReserve extends Menu {

    private static final int TOUT = Integer.MAX_VALUE;
    /** Distance au coffre au-delà de laquelle la réserve ne se manie plus (blocs). */
    private static final double PORTEE = 8.0;

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final Shop shop;
    private final Block bloc;
    private int page;

    public MenuReserve(SHShopJoueur plugin, Player joueur, Shop shop, Block bloc) {
        super(plugin.configReserve().menu().lignes(), plugin.messages().texte("menus.reserve.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.shop = shop;
        this.bloc = bloc;
        nombresReels();
        construire();
    }

    public Shop shop() {
        return this.shop;
    }

    public Player joueur() {
        return this.joueur;
    }

    /** Redessine le menu avec le stock tel qu'il est (sur le fil du serveur). */
    public void construire() {
        vider();
        ConfigReserve reglages = this.plugin.configReserve();
        ConfigMenu config = reglages.menu();
        Messages m = this.plugin.messages();
        ItemStack fond = bouton(config.fond(), Component.text(" "), List.of());
        for (int i = 0; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        Stock stock = this.plugin.stocks().stock(this.shop);
        int total;
        int capacite;
        List<Reserve.Ligne<ItemStack>> lignes;
        synchronized (this.shop) {
            total = stock.total();
            capacite = stock.capacite();
            lignes = stock.lignes();
        }
        Map<String, String> v = Map.of("romain", Niveaux.romain(this.shop.niveau()), "stock", Prix.ecrireEntier(total),
                "capacite", Prix.ecrireEntier(capacite), "place", Prix.ecrireEntier(Math.max(0, capacite - total)));
        poser(config.caseDe("infos"), bouton(config.objet("infos", "objet"), m.texte("menus.reserve.infos-nom", v),
                m.lignes("menus.reserve.infos-description", v)), null);

        List<Integer> cases = reglages.variantes();
        int pages = Math.max(1, (lignes.size() + cases.size() - 1) / cases.size());
        this.page = Math.max(0, Math.min(this.page, pages - 1));
        if (lignes.isEmpty()) {
            poser(config.caseDe("vide"), bouton(config.objet("vide", "objet"), m.texte("menus.reserve.vide-nom", Map.of()),
                    m.lignes("menus.reserve.vide-description", Map.of())), null);
        } else {
            List<Reserve.Ligne<ItemStack>> visibles = lignes.subList(this.page * cases.size(),
                    Math.min(lignes.size(), (this.page + 1) * cases.size()));
            // peu de variantes : au milieu de leurs cases
            int debut = (cases.size() - visibles.size()) / 2;
            for (int i = 0; i < visibles.size(); i++) {
                Reserve.Ligne<ItemStack> ligne = visibles.get(i);
                poser(cases.get(debut + i), vitrine(ligne, m), clic -> retirer(ligne.max(), ligne.exacte()));
            }
        }
        if (pages > 1) {
            Map<String, String> vp = Map.of("page", String.valueOf(this.page + 1), "pages", String.valueOf(pages));
            List<Component> numero = List.of(Component.empty(), m.texte("menus.reserve.pages", vp));
            if (this.page > 0) {
                poser(config.caseDe("precedent"), bouton(config.objet("precedent", "objet"), m.texte("menus.reserve.precedent-nom", vp),
                        numero), clic -> changerDePage(-1));
            }
            if (this.page < pages - 1) {
                poser(config.caseDe("suivant"), bouton(config.objet("suivant", "objet"), m.texte("menus.reserve.suivant-nom", vp),
                        numero), clic -> changerDePage(1));
            }
        }
        poser(config.caseDe("deposer"), bouton(config.objet("deposer", "objet"), m.texte("menus.reserve.deposer-nom", Map.of()),
                m.lignes("menus.reserve.deposer-description", Map.of())), clic -> deposer(IntStream.range(0, 36).boxed().toList(), true));
        poser(config.caseDe("retirer-pile"), bouton(config.objet("retirer-pile", "objet"),
                m.texte("menus.reserve.retirer-pile-nom", Map.of()), m.lignes("menus.reserve.retirer-pile-description", Map.of())),
                clic -> retirerUnePile());
        poser(config.caseDe("retirer-tout"), bouton(config.objet("retirer-tout", "objet"),
                m.texte("menus.reserve.retirer-tout-nom", Map.of()), m.lignes("menus.reserve.retirer-tout-description", Map.of())),
                clic -> retirer(TOUT, null));
        poser(config.caseDe("retirer-nombre"), bouton(config.objet("retirer-nombre", "objet"),
                m.texte("menus.reserve.retirer-nombre-nom", Map.of()), m.lignes("menus.reserve.retirer-nombre-description", Map.of())),
                clic -> demanderNombre());
    }

    /**
     * L'objet d'une variante tel qu'il est (nom, description, enchantements), avec son vrai nombre (au-delà de 64 aussi)
     * et ce qu'il en reste sous sa description.
     */
    private static ItemStack vitrine(Reserve.Ligne<ItemStack> ligne, Messages m) {
        ItemStack vitrine = ligne.exemplaire().asQuantity(Math.max(1, ligne.quantite()));
        ItemMeta meta = vitrine.getItemMeta();
        List<Component> description = new ArrayList<>();
        if (meta.hasLore() && meta.lore() != null) {
            description.addAll(meta.lore());
        }
        description.addAll(m.lignes("menus.reserve.variante-description", Map.of("quantite", Prix.ecrireEntier(ligne.quantite()))));
        meta.lore(description);
        vitrine.setItemMeta(meta);
        return vitrine;
    }

    private void changerDePage(int sens) {
        this.page += sens;
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        construire();
    }

    /** Un clic sur un objet de son inventaire le dépose. */
    @Override
    protected void clicEnBas(InventoryClickEvent evenement) {
        ItemStack objet = evenement.getCurrentItem();
        if (objet == null || objet.isEmpty()) {
            return;
        }
        deposer(List.of(evenement.getSlot()), false);
    }

    private boolean ouvert() {
        if (this.shop.retire() || this.shop.enFermeture()) {
            this.plugin.settings().sonRefus().jouer(this.joueur);
            this.joueur.closeInventory();
            this.plugin.messages().envoyer(this.joueur, "erreur.coffre-disparu");
            return false;
        }
        // un membre retiré de l'île, ou parti loin du coffre, ne manie plus la réserve
        if (!peutManier(this.plugin, this.joueur, this.shop, this.bloc)) {
            this.plugin.settings().sonRefus().jouer(this.joueur);
            this.joueur.closeInventory();
            this.plugin.messages().envoyer(this.joueur, "erreur.reserve-acces");
            return false;
        }
        return true;
    }

    /** Le joueur gère ce shop (propriétaire, membre de l'île avec les coffres, staff) et se tient près du coffre. */
    public static boolean peutManier(SHShopJoueur plugin, Player joueur, Shop shop, Block bloc) {
        org.bukkit.Location centre = bloc.getLocation().add(0.5, 0.5, 0.5);
        if (!joueur.getWorld().equals(centre.getWorld()) || joueur.getLocation().distanceSquared(centre) > PORTEE * PORTEE) {
            return false;
        }
        return plugin.acces() != null && plugin.acces().peutOuvrirLeStock(joueur, shop, bloc.getLocation());
    }

    /** Dépose les objets du shop de ces cases de l'inventaire du joueur, tant que la réserve a de la place. */
    private void deposer(List<Integer> casesJoueur, boolean tout) {
        if (!ouvert()) {
            return;
        }
        PlayerInventory inventaire = this.joueur.getInventory();
        int deposes = 0;
        boolean pleine = false;
        boolean autreObjet = false;
        synchronized (this.shop) {
            Stock stock = this.plugin.stocks().stock(this.shop);
            for (int caseJoueur : casesJoueur) {
                ItemStack objet = inventaire.getItem(caseJoueur);
                if (objet == null || objet.isEmpty()) {
                    continue;
                }
                if (!this.plugin.lecteur().identite(objet).cle().equals(this.shop.identite())) {
                    autreObjet = true;
                    continue;
                }
                int reste = stock.ajouter(objet.clone());
                int ranges = objet.getAmount() - reste;
                if (ranges > 0) {
                    inventaire.setItem(caseJoueur, reste == 0 ? null : objet.asQuantity(reste));
                    deposes += ranges;
                }
                if (reste > 0) {
                    pleine = true;
                    break;
                }
            }
        }
        String nomObjet = this.plugin.nomObjet(this.shop);
        if (deposes > 0) {
            this.plugin.stocks().marquer(this.shop);
            this.plugin.journal().mouvement(this.shop.id(), this.joueur.getUniqueId(), "depot", this.shop.identite(), deposes);
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.plugin.messages().envoyer(this.joueur, "succes.reserve-depot", Map.of("n", Prix.ecrireEntier(deposes), "objet", nomObjet));
        } else {
            this.plugin.settings().sonRefus().jouer(this.joueur);
        }
        if (pleine) {
            this.plugin.messages().envoyer(this.joueur, "erreur.reserve-pleine");
        } else if (deposes == 0 && autreObjet && !tout) {
            this.plugin.messages().envoyer(this.joueur, "erreur.stock-autre-objet", Map.of("objet", nomObjet));
        } else if (deposes == 0) {
            this.plugin.messages().envoyer(this.joueur, "erreur.rien-a-deposer", Map.of("objet", nomObjet));
        }
        construire();
    }

    /** Une pile pleine de la dernière variante arrivée, ou ce qu'il en reste. */
    private void retirerUnePile() {
        List<Pile> ordre;
        synchronized (this.shop) {
            ordre = this.plugin.stocks().stock(this.shop).ordreDeRetrait(null);
        }
        retirer(ordre.isEmpty() ? 1 : ordre.getFirst().max(), ordre.isEmpty() ? null : ordre.getFirst().exacte());
    }

    /**
     * Retire jusqu'à « demande » objets (d'une variante précise, ou de toutes en commençant par la dernière arrivée), dans
     * la limite de la place de l'inventaire du joueur.
     */
    private void retirer(int demande, String exacte) {
        if (!ouvert()) {
            return;
        }
        PlayerInventory inventaire = this.joueur.getInventory();
        int retires = 0;
        int rentrent;
        boolean vide;
        synchronized (this.shop) {
            Stock stock = this.plugin.stocks().stock(this.shop);
            // toutes les variantes, même celles qu'une relecture des règles d'objets a changées d'identité
            List<Pile> ordre = stock.ordreDeRetrait(null).stream()
                    .filter(p -> exacte == null || p.exacte().equals(exacte)).toList();
            vide = ordre.isEmpty();
            rentrent = this.plugin.echanges().placeChez(this.joueur, ordre);
            int n = Math.min(demande, rentrent);
            if (n > 0) {
                List<ItemStack> pris = exacte == null ? stock.retirer(null, n) : stock.retirerExacte(exacte, n);
                List<ItemStack> refuses = new ArrayList<>();
                for (ItemStack objet : pris) {
                    retires += objet.getAmount();
                    for (ItemStack reste : inventaire.addItem(objet.clone()).values()) {
                        refuses.add(reste);
                        retires -= reste.getAmount();
                    }
                }
                // le calcul de place a dit oui, l'inventaire non : rien ne se perd, le reste revient dans la réserve
                stock.remettre(refuses);
            }
        }
        String nomObjet = this.plugin.nomObjet(this.shop);
        if (retires > 0) {
            this.plugin.stocks().marquer(this.shop);
            this.plugin.journal().mouvement(this.shop.id(), this.joueur.getUniqueId(), "retrait", this.shop.identite(), retires);
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.plugin.messages().envoyer(this.joueur, "succes.reserve-retrait", Map.of("n", Prix.ecrireEntier(retires), "objet", nomObjet));
        } else {
            this.plugin.settings().sonRefus().jouer(this.joueur);
            this.plugin.messages().envoyer(this.joueur, vide ? "erreur.reserve-vide" : "erreur.inventaire-plein");
        }
        construire();
    }

    /** « Retirer un nombre précis » : une fenêtre demande le nombre, puis la réserve se rouvre. */
    private void demanderNombre() {
        if (!ouvert()) {
            return;
        }
        Messages m = this.plugin.messages();
        int stock;
        int place;
        synchronized (this.shop) {
            Stock s = this.plugin.stocks().stock(this.shop);
            stock = s.total();
            place = this.plugin.echanges().placeChez(this.joueur, s.ordreDeRetrait(null));
        }
        Map<String, String> v = Map.of("stock", Prix.ecrireEntier(stock), "place", Prix.ecrireEntier(place));
        this.joueur.closeInventory();
        this.plugin.dialogueTexte().ouvrir(this.joueur, m.lignes("dialogues.reserve-nombre.lignes", v),
                m.texte("dialogues.reserve-nombre.champ", Map.of()), m.texte("dialogues.reserve-nombre.bouton", Map.of()),
                m.texte("dialogues.reserve-nombre.annuler", Map.of()), (qui, texte) -> this.plugin.surLeFilDuServeur(() -> {
                    Integer n = LimiteRachat.lire(texte);
                    if (n == null || n <= 0) {
                        this.plugin.settings().sonRefus().jouer(qui);
                        this.plugin.messages().envoyer(qui, "erreur.reserve-nombre-invalide", Map.of("texte", texte));
                    }
                    if (this.shop.retire() || this.shop.enFermeture()) {
                        return;
                    }
                    MenuReserve menu = this.plugin.vueStock().ouvrir(qui, this.shop, this.bloc);
                    if (menu != null && n != null && n > 0) {
                        menu.retirer(n, null);
                    }
                }));
    }

    private static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
