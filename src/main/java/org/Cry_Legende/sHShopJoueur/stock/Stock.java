package org.Cry_Legende.sHShopJoueur.stock;

import org.Cry_Legende.sHShopJoueur.objets.LecteurObjet;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Le stock d'un shop : sa réserve, comptée à l'unité sous la capacité de son niveau (le coffre posé dans le monde reste
 * vide). Les échanges, le menu de la réserve et les entonnoirs passent par compter, place, retirer et ajouter.
 * <p>
 * Les entonnoirs ne voient que deux petits guichets. L'entrée reçoit ce que poussent ceux qui remplissent le shop : chaque
 * opération la vide d'abord dans la réserve. La sortie est garnie d'une pile au plus quand un entonnoir posé dessous
 * cherche quoi tirer ; elle n'est jamais vidée d'office (le jeu réécrit la case tirée juste après l'évènement du
 * déplacement : la vider pendant ce temps doublerait des objets), elle compte dans le stock et les retraits la prennent
 * après la réserve. Toutes les opérations se font sous le verrou du stock.
 */
public final class Stock {

    private static final int TAILLE_GUICHET = 9;

    /**
     * Un guichet des entonnoirs, avec son propre titulaire : le serveur retrouve l'inventaire d'un évènement par son
     * titulaire, l'entrée et la sortie ne doivent pas se confondre.
     */
    public static final class Guichet implements InventoryHolder {

        /** Classe des inventaires de guichet (celle que rend le serveur), connue dès le premier guichet créé. */
        private static volatile Class<?> classeInventaire;

        private final Stock stock;
        private final boolean entree;
        private final Inventory inventaire;

        private Guichet(Stock stock, boolean entree) {
            this.stock = stock;
            this.entree = entree;
            this.inventaire = Bukkit.createInventory(this, TAILLE_GUICHET);
            classeInventaire = this.inventaire.getClass();
        }

        /**
         * Le guichet derrière cet inventaire, ou null. Chaque entonnoir du serveur passe par ici : un inventaire d'une
         * autre classe (coffre, entonnoir, four du monde) est écarté sans lire son titulaire, qui coûte un état de bloc.
         */
        public static Guichet de(Inventory inventaire) {
            Class<?> classe = classeInventaire;
            if (classe == null || inventaire == null || inventaire.getClass() != classe) {
                return null;
            }
            return inventaire.getHolder(false) instanceof Guichet guichet ? guichet : null;
        }

        public Stock stock() {
            return this.stock;
        }

        /** Vrai pour l'entrée (les entonnoirs y poussent), faux pour la sortie (un entonnoir dessous y tire). */
        public boolean estEntree() {
            return this.entree;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return this.inventaire;
        }
    }

    private final long shopId;
    private final boolean illisible;
    private final LecteurObjet lecteur;
    private final Reserve<ItemStack> reserve;
    private final Inventory entree;
    private final Inventory sortie;

    private Stock(long shopId, int capacite, LecteurObjet lecteur, boolean illisible) {
        this.shopId = shopId;
        this.illisible = illisible;
        this.lecteur = lecteur;
        this.reserve = new Reserve<>(capacite);
        this.entree = new Guichet(this, true).getInventory();
        this.sortie = new Guichet(this, false).getInventory();
    }

    public static Stock vide(long shopId, int capacite, LecteurObjet lecteur) {
        return new Stock(shopId, capacite, lecteur, false);
    }

    /** À la place d'une réserve illisible : rien n'y entre, rien n'en sort. */
    static Stock bloque(long shopId, LecteurObjet lecteur) {
        return new Stock(shopId, 0, lecteur, true);
    }

    /**
     * Stock relu depuis la base : une réserve, ou un ancien stock en cases (coffre repris, stock d'avant la réserve) dont
     * les objets identiques se regroupent. Ce qui dépasse la capacité est gardé. Lève une exception si une seule partie ne se
     * lit pas.
     */
    public static Stock depuis(long shopId, byte[] donnees, int capacite, LecteurObjet lecteur) {
        Stock stock = vide(shopId, capacite, lecteur);
        if (donnees == null || donnees.length == 0) {
            return stock;
        }
        if (FormatReserve.estReserve(donnees)) {
            FormatReserve.Lu lu = FormatReserve.lire(donnees);
            ItemStack[] exemplaires = lu.exemplaires().length == 0 ? new ItemStack[0] : objets(lu.exemplaires());
            if (exemplaires.length != lu.quantites().length) {
                throw new IllegalArgumentException(exemplaires.length + " objets pour " + lu.quantites().length + " quantités");
            }
            for (int i = 0; i < exemplaires.length; i++) {
                if (exemplaires[i] == null || exemplaires[i].isEmpty()) {
                    throw new IllegalArgumentException("objet " + (i + 1) + " sur " + exemplaires.length + " inconnu du jeu");
                }
                charger(stock.reserve, stock.lecteur, exemplaires[i], lu.quantites()[i]);
            }
        } else {
            for (ItemStack objet : objets(donnees)) {
                if (objet != null && !objet.isEmpty()) {
                    charger(stock.reserve, stock.lecteur, objet, objet.getAmount());
                }
            }
        }
        return stock;
    }

    private static ItemStack[] objets(byte[] octets) {
        FormatReserve.verifierObjets(octets);
        return ItemStack.deserializeItemsFromBytes(octets);
    }

    private static void charger(Reserve<ItemStack> reserve, LecteurObjet lecteur, ItemStack objet, int quantite) {
        if (objet == null || objet.isEmpty()) {
            return;
        }
        reserve.charger(objet.asOne(), lecteur.exacte(objet), lecteur.identite(objet).cle(), objet.getMaxStackSize(), quantite);
    }

    public long shopId() {
        return this.shopId;
    }

    /** La réserve de ce shop est abîmée en base : le shop est bloqué, et ce stock (vide) n'est jamais enregistré. */
    public boolean illisible() {
        return this.illisible;
    }

    public Inventory entree() {
        return this.entree;
    }

    public Inventory sortie() {
        return this.sortie;
    }

    public synchronized int capacite() {
        return this.reserve.capacite();
    }

    /** Nouvelle capacité (amélioration) : rien de ce qui est déjà là ne bouge. */
    public synchronized void capacite(int capacite) {
        this.reserve.capacite(this.illisible ? 0 : capacite);
    }

    public synchronized int total() {
        rentrer();
        return this.reserve.total() + quantite(this.sortie, null);
    }

    public synchronized boolean vide() {
        return total() == 0;
    }

    public synchronized int compter(String identite) {
        rentrer();
        return this.reserve.compter(identite) + quantite(this.sortie, identite);
    }

    /** Objets que le stock peut encore recevoir, de n'importe quelle variante (comptés à l'unité). */
    public synchronized int place() {
        return Math.max(0, capacite() - total());
    }

    /**
     * Place pour un entonnoir qui pousse, sans rien déplacer (appelé pendant l'évènement du déplacement) : ce qui attend
     * déjà dans l'entrée compte comme rangé.
     */
    public synchronized int placePourEntonnoir() {
        int total = this.reserve.total() + quantite(this.entree, null) + quantite(this.sortie, null);
        return Math.max(0, this.reserve.capacite() - total);
    }

    /**
     * Les variantes de cette identité (null : toutes, menu de la réserve) dans l'ordre où « retirer » les prend : la
     * réserve, puis la sortie.
     */
    public synchronized List<Pile> ordreDeRetrait(String identite) {
        rentrer();
        List<Pile> ordre = new ArrayList<>(this.reserve.ordreDeRetrait(identite));
        for (ItemStack objet : this.sortie.getContents()) {
            if (objet == null || objet.isEmpty()) {
                continue;
            }
            String sienne = this.lecteur.identite(objet).cle();
            if (identite == null || sienne.equals(identite)) {
                ordre.add(new Pile(this.lecteur.exacte(objet), sienne, objet.getAmount(), objet.getMaxStackSize()));
            }
        }
        return ordre;
    }

    /** Les variantes du stock dans l'ordre d'arrivée, sortie comprise (menu de la réserve). */
    public synchronized List<Reserve.Ligne<ItemStack>> lignes() {
        rentrer();
        return vue().lignes();
    }

    /**
     * Retire jusqu'à « quantite » objets de cette identité (null : toutes, menu de la réserve), en piles pleines au plus,
     * dernières variantes d'abord.
     */
    public synchronized List<ItemStack> retirer(String identite, int quantite) {
        rentrer();
        List<ItemStack> pris = enPiles(this.reserve.retirer(identite, quantite));
        int reste = quantite - quantite(pris);
        if (reste > 0) {
            pris.addAll(prendreEnSortie(reste, objet -> identite == null || this.lecteur.identite(objet).cle().equals(identite)));
        }
        return pris;
    }

    /** Retire jusqu'à « quantite » objets d'une variante précise, en piles pleines au plus. */
    public synchronized List<ItemStack> retirerExacte(String exacte, int quantite) {
        rentrer();
        List<ItemStack> pris = enPiles(this.reserve.retirerExacte(exacte, quantite));
        int reste = quantite - quantite(pris);
        if (reste > 0) {
            pris.addAll(prendreEnSortie(reste, objet -> this.lecteur.exacte(objet).equals(exacte)));
        }
        return pris;
    }

    /** Range ces objets (identiques entre eux) dans la place qui reste ; rend le nombre d'objets restés dehors. */
    public synchronized int ajouter(ItemStack objets) {
        if (objets == null || objets.isEmpty()) {
            return 0;
        }
        int ranges = Math.min(objets.getAmount(), place());
        if (ranges > 0) {
            ItemStack entre = this.lecteur.pourReserve(objets);
            this.reserve.charger(entre.asOne(), this.lecteur.exacte(entre), this.lecteur.identite(entre).cle(),
                    entre.getMaxStackSize(), ranges);
        }
        return objets.getAmount() - ranges;
    }

    /** Remet des objets sortis sans regarder la capacité (fermeture refusée par la base : tout revient). */
    public synchronized void remettre(List<ItemStack> objets) {
        for (ItemStack objet : objets) {
            if (objet != null) {
                charger(this.reserve, this.lecteur, objet, objet.getAmount());
            }
        }
    }

    /** Sort tout le stock en piles pleines au plus (fermeture du shop), guichets compris. */
    public synchronized List<ItemStack> vider() {
        rentrer();
        List<ItemStack> tout = enPiles(this.reserve.vider());
        for (ItemStack objet : this.sortie.getContents()) {
            if (objet != null && !objet.isEmpty()) {
                tout.add(objet.clone());
            }
        }
        this.sortie.clear();
        return tout;
    }

    /** Contenu complet en octets (réserve au format « SHR », sortie comprise, exemplaires au format du serveur). */
    public synchronized byte[] serialiser() {
        rentrer();
        List<Reserve.Ligne<ItemStack>> lignes = vue().lignes();
        int[] quantites = new int[lignes.size()];
        ItemStack[] exemplaires = new ItemStack[lignes.size()];
        for (int i = 0; i < lignes.size(); i++) {
            quantites[i] = lignes.get(i).quantite();
            exemplaires[i] = lignes.get(i).exemplaire();
        }
        return FormatReserve.ecrire(quantites, exemplaires.length == 0 ? new byte[0] : ItemStack.serializeItemsAsBytes(exemplaires));
    }

    /**
     * Un entonnoir posé dessous cherche quoi tirer : la sortie vide reçoit une pile au plus de cette identité (dernière
     * variante arrivée).
     */
    public synchronized void garnirSortie(String identite) {
        if (!this.sortie.isEmpty()) {
            return;
        }
        rentrer();
        List<Pile> ordre = this.reserve.ordreDeRetrait(identite);
        if (ordre.isEmpty()) {
            return;
        }
        for (ItemStack pile : enPiles(this.reserve.retirerExacte(ordre.getFirst().exacte(), ordre.getFirst().max()))) {
            this.sortie.addItem(pile);
        }
    }

    /** Règles d'objets relues : les variantes reprennent leur identité (un shop ne doit pas paraître vide). */
    public synchronized void reidentifier() {
        rentrer();
        this.reserve.reidentifier(this.lecteur::exacte, objet -> this.lecteur.identite(objet).cle());
    }

    /** Ce qu'ont poussé les entonnoirs entre dans la réserve (déjà compté comme du stock : sans regarder la capacité). */
    public synchronized void rentrer() {
        if (this.entree.isEmpty()) {
            return;
        }
        ItemStack[] contenu = this.entree.getContents();
        for (int i = 0; i < contenu.length; i++) {
            ItemStack objet = contenu[i];
            if (objet != null && !objet.isEmpty()) {
                charger(this.reserve, this.lecteur, this.lecteur.pourReserve(objet), objet.getAmount());
                // vidée case par case : un objet illisible plus loin ne fait jamais recompter ce qui est déjà rangé
                this.entree.setItem(i, null);
            }
        }
    }

    /** La réserve et la sortie ensemble, sans rien déplacer. */
    private Reserve<ItemStack> vue() {
        Reserve<ItemStack> vue = new Reserve<>(this.reserve.capacite());
        for (Reserve.Ligne<ItemStack> ligne : this.reserve.lignes()) {
            vue.charger(ligne.exemplaire(), ligne.exacte(), ligne.identite(), ligne.max(), ligne.quantite());
        }
        for (ItemStack objet : this.sortie.getContents()) {
            if (objet != null && !objet.isEmpty()) {
                charger(vue, this.lecteur, objet, objet.getAmount());
            }
        }
        return vue;
    }

    private List<ItemStack> prendreEnSortie(int quantite, java.util.function.Predicate<ItemStack> lequel) {
        List<ItemStack> pris = new ArrayList<>();
        int reste = quantite;
        for (int i = 0; i < this.sortie.getSize() && reste > 0; i++) {
            ItemStack objet = this.sortie.getItem(i);
            if (objet == null || objet.isEmpty() || !lequel.test(objet)) {
                continue;
            }
            int n = Math.min(reste, objet.getAmount());
            pris.add(objet.asQuantity(n));
            this.sortie.setItem(i, n == objet.getAmount() ? null : objet.asQuantity(objet.getAmount() - n));
            reste -= n;
        }
        return pris;
    }

    private int quantite(Inventory guichet, String identite) {
        int n = 0;
        for (ItemStack objet : guichet.getContents()) {
            if (objet != null && !objet.isEmpty() && (identite == null || this.lecteur.identite(objet).cle().equals(identite))) {
                n += objet.getAmount();
            }
        }
        return n;
    }

    private static int quantite(List<ItemStack> objets) {
        return objets.stream().mapToInt(ItemStack::getAmount).sum();
    }

    private static List<ItemStack> enPiles(List<Reserve.Ligne<ItemStack>> lignes) {
        List<ItemStack> piles = new ArrayList<>();
        for (Reserve.Ligne<ItemStack> ligne : lignes) {
            int reste = ligne.quantite();
            while (reste > 0) {
                int n = Math.min(reste, ligne.max());
                piles.add(ligne.exemplaire().asQuantity(n));
                reste -= n;
            }
        }
        return piles;
    }
}
