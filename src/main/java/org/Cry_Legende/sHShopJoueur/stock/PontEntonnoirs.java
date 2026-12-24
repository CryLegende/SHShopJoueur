package org.Cry_Legende.sHShopJoueur.stock;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicIntegerArray;

/**
 * Entonnoirs et tout ce qui remplit un coffre. Un entonnoir qui cherche l'inventaire d'un shop trouve un guichet de son
 * stock : l'entrée, qu'il remplit au rythme du jeu (seulement avec l'objet du shop, tant que la réserve a de la place),
 * ou la sortie, garnie d'une pile, qu'un entonnoir posé dessous vide quand la sortie par le bas est activée. Aucune copie d'objet n'est jamais posée dans le coffre du monde. Ce que d'autres
 * plugins déposent quand même dans le coffre du monde (générateurs, golems…) rejoint le stock au balayage suivant. Le
 * coffre du monde ne s'ouvre jamais.
 */
public final class PontEntonnoirs implements Listener {

    /** Un entonnoir remplit le shop (il pousse dedans) ou le vide (il est dessous et tire). */
    public enum Sens { REMPLIR, VIDER }

    /** Ce que l'entonnoir trouve : le stock du shop, ou rien. */
    public enum Cible { STOCK, RIEN }

    /** Au moins quelques shops par tick ; tous sont vus en « entonnoirs.balayage-ticks » ticks. */
    private static final int SHOPS_PAR_TICK_MIN = 4;

    private final SHShopJoueur plugin;
    private final AccesIle acces;
    /** Objets entrés et sortis par entonnoir, par shop, notés une fois par minute. */
    private final Map<Long, AtomicIntegerArray> mouvements = new ConcurrentHashMap<>();
    private Iterator<Long> balayage = List.<Long>of().iterator();
    /** Mondes déjà trouvés pendant ce tour de balayage, par leur nom. */
    private final Map<String, World> mondesDuTour = new java.util.HashMap<>();
    private int parTick = SHOPS_PAR_TICK_MIN;
    /** Shops dont le stock a bougé par entonnoir ce tick-ci, à marquer au tick suivant. */
    private final java.util.Set<Long> aMarquer = ConcurrentHashMap.newKeySet();
    /** Shops dont le chunk est chargé : les seuls dont le coffre du monde peut recevoir quelque chose. */
    private final java.util.Set<Long> charges = ConcurrentHashMap.newKeySet();

    public PontEntonnoirs(SHShopJoueur plugin, AccesIle acces) {
        this.plugin = plugin;
        this.acces = acces;
    }

    /** Numéros des shops dont le chunk est chargé (vue directe, sûre depuis tous les fils) : les seuls qu'un joueur peut voir. */
    public java.util.Set<Long> charges() {
        return java.util.Collections.unmodifiableSet(this.charges);
    }

    public static Cible decider(Sens sens, boolean sortieBas, boolean ferme) {
        if (ferme) {
            return Cible.RIEN;
        }
        return sens == Sens.REMPLIR || sortieBas ? Cible.STOCK : Cible.RIEN;
    }

    public void demarrer() {
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::resynchroniser, 20L, 600L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::balayer, 21L, 1L);
        this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::noterMouvements, 1200L, 1200L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void recherche(HopperInventorySearchEvent evenement) {
        Block cherche = evenement.getSearchBlock();
        // chaque entonnoir du serveur cherche à chaque essai : hors des chunks qui portent un shop, rien d'autre n'est lu
        if (!this.plugin.registre().chunksDe(cherche.getWorld()).contient(cherche.getX() >> 4, cherche.getZ() >> 4)) {
            return;
        }
        if (!org.Cry_Legende.sHShopJoueur.coffre.Blocs.porteShop(cherche.getType())) {
            return;
        }
        Optional<Shop> trouve = this.plugin.registre().parBloc(CleBloc.de(cherche));
        if (trouve.isEmpty()) {
            return;
        }
        Shop shop = trouve.get();
        Sens sens = evenement.getContainerType() == HopperInventorySearchEvent.ContainerType.SOURCE ? Sens.VIDER : Sens.REMPLIR;
        boolean ferme = shop.retire() || shop.enFermeture();
        if (decider(sens, shop.sortieBas(), ferme) != Cible.STOCK) {
            evenement.setInventory(null);
            return;
        }
        Stock stock = this.plugin.stocks().stock(shop);
        if (stock.illisible()) {
            evenement.setInventory(null);
            return;
        }
        if (sens == Sens.VIDER) {
            stock.garnirSortie(shop.identite());
            evenement.setInventory(stock.sortie());
        } else {
            evenement.setInventory(stock.entree());
        }
    }

    /**
     * Le stock ne prend que l'objet du shop, tant que sa réserve a de la place ; plus rien ne bouge pendant une fermeture.
     * Rien ici ne déplace d'objet : le jeu réécrit la case tirée juste après cet évènement.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void deplacement(InventoryMoveItemEvent evenement) {
        Stock.Guichet versGuichet = Stock.Guichet.de(evenement.getDestination());
        if (versGuichet != null) {
            Stock stock = versGuichet.stock();
            Optional<Shop> shop = this.plugin.registre().parId(stock.shopId());
            ItemStack objet = evenement.getItem();
            if (!versGuichet.estEntree() || shop.isEmpty() || shop.get().retire() || shop.get().enFermeture()
                    || !this.plugin.lecteur().identite(objet).cle().equals(shop.get().identite())
                    || stock.placePourEntonnoir() < objet.getAmount()) {
                evenement.setCancelled(true);
            }
            return;
        }
        Stock.Guichet depuisGuichet = Stock.Guichet.de(evenement.getSource());
        if (depuisGuichet != null) {
            Optional<Shop> shop = this.plugin.registre().parId(depuisGuichet.stock().shopId());
            if (depuisGuichet.estEntree() || shop.isEmpty() || shop.get().retire() || shop.get().enFermeture() || !shop.get().sortieBas()) {
                evenement.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void apresDeplacement(InventoryMoveItemEvent evenement) {
        Stock.Guichet versGuichet = Stock.Guichet.de(evenement.getDestination());
        boolean entree = versGuichet != null;
        Stock.Guichet guichet = entree ? versGuichet : Stock.Guichet.de(evenement.getSource());
        if (guichet == null) {
            return;
        }
        long id = guichet.stock().shopId();
        // à enregistrer tout de suite : un arrêt du serveur avant le tick suivant ne perd ni ne double ce qui bouge
        this.plugin.stocks().marquerAEnregistrer(id);
        // l'objet n'a pas encore bougé : étiquette et menus se redessinent au tick suivant, une fois par shop
        if (this.aMarquer.add(id)) {
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                this.aMarquer.remove(id);
                this.plugin.registre().parId(id).ifPresent(this.plugin.stocks()::marquer);
            });
        }
        this.mouvements.computeIfAbsent(id, cle -> new AtomicIntegerArray(2))
                .addAndGet(entree ? 0 : 1, evenement.getItem().getAmount());
    }

    /** Un entonnoir posé sous un shop par quelqu'un qui peut ouvrir son stock active la sortie par le bas. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void entonnoirPose(BlockPlaceEvent evenement) {
        if (evenement.getBlockPlaced().getType() != Material.HOPPER) {
            return;
        }
        Block dessus = evenement.getBlockPlaced().getRelative(BlockFace.UP);
        this.plugin.registre().parBloc(CleBloc.de(dessus)).ifPresent(shop -> {
            if (this.acces.gere(evenement.getPlayer(), shop)) {
                shop.sortieBas(true);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void entonnoirCasse(BlockBreakEvent evenement) {
        if (evenement.getBlock().getType() != Material.HOPPER) {
            return;
        }
        this.plugin.registre().parBloc(CleBloc.de(evenement.getBlock().getRelative(BlockFace.UP)))
                .ifPresent(shop -> shop.sortieBas(false));
    }

    /** Le coffre du monde d'un shop ne s'ouvre jamais (le stock se montre seulement par le plugin). */
    @EventHandler(priority = EventPriority.LOWEST)
    public void ouverture(InventoryOpenEvent evenement) {
        InventoryHolder titulaire = evenement.getInventory().getHolder(false);
        for (Block bloc : org.Cry_Legende.sHShopJoueur.coffre.Blocs.blocsDe(titulaire)) {
            if (org.Cry_Legende.sHShopJoueur.coffre.Blocs.porteShop(bloc.getType()) && estShop(bloc)) {
                evenement.setCancelled(true);
                return;
            }
        }
    }

    private boolean estShop(Block bloc) {
        return this.plugin.registre().parBloc(CleBloc.de(bloc)).isPresent();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void chunkCharge(org.bukkit.event.world.ChunkLoadEvent evenement) {
        for (Shop shop : this.plugin.registre().dansChunk(new org.Cry_Legende.sHShopJoueur.boutique.CleChunk(evenement.getWorld().getName(),
                evenement.getChunk().getX(), evenement.getChunk().getZ()))) {
            this.charges.add(shop.id());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void chunkDecharge(org.bukkit.event.world.ChunkUnloadEvent evenement) {
        for (Shop shop : this.plugin.registre().dansChunk(new org.Cry_Legende.sHShopJoueur.boutique.CleChunk(evenement.getWorld().getName(),
                evenement.getChunk().getX(), evenement.getChunk().getZ()))) {
            this.charges.remove(shop.id());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void mondeDecharge(org.bukkit.event.world.WorldUnloadEvent evenement) {
        this.mondesDuTour.remove(evenement.getWorld().getName());
    }

    /**
     * Toutes les 30 s : les shops créés ou repris depuis, et les chunks chargés avant le plugin. Un shop compte quand le
     * chunk de son bloc est chargé ; la question se pose une fois par chunk, pas une fois par shop.
     */
    private void resynchroniser() {
        java.util.Set<Long> vus = new java.util.HashSet<>();
        Map<String, Optional<World>> mondes = new java.util.HashMap<>();
        for (org.Cry_Legende.sHShopJoueur.boutique.CleChunk chunk : this.plugin.registre().chunks()) {
            World monde = mondes.computeIfAbsent(chunk.monde(), nom -> Optional.ofNullable(this.plugin.getServer().getWorld(nom)))
                    .orElse(null);
            if (monde == null || !monde.isChunkLoaded(chunk.x(), chunk.z())) {
                continue;
            }
            for (Shop shop : this.plugin.registre().dansChunk(chunk)) {
                if (shop.bloc().x() >> 4 == chunk.x() && shop.bloc().z() >> 4 == chunk.z()) {
                    vus.add(shop.id());
                }
            }
        }
        this.charges.retainAll(vus);
        this.charges.addAll(vus);
    }

    /**
     * Quelques shops par tick, seulement ceux dont le chunk est chargé : ce qu'un autre plugin a mis dans le coffre du
     * monde rejoint le stock s'il y a la place ; chacun est vu toutes les « entonnoirs.balayage-ticks ».
     */
    private void balayer() {
        if (!this.balayage.hasNext()) {
            if (this.charges.isEmpty()) {
                return;
            }
            List<Long> tour = new ArrayList<>(this.charges);
            this.balayage = tour.iterator();
            this.mondesDuTour.clear();
            this.parTick = Math.max(SHOPS_PAR_TICK_MIN, (tour.size() + this.plugin.settings().balayageTicks() - 1)
                    / this.plugin.settings().balayageTicks());
        }
        for (int i = 0; i < this.parTick && this.balayage.hasNext(); i++) {
            Shop shop = this.plugin.registre().parId(this.balayage.next()).orElse(null);
            if (shop == null || shop.retire() || shop.enFermeture()) {
                continue;
            }
            World monde = this.mondesDuTour.get(shop.bloc().monde());
            if (monde == null) {
                monde = this.plugin.getServer().getWorld(shop.bloc().monde());
                this.mondesDuTour.put(shop.bloc().monde(), monde);
            }
            if (monde == null || !monde.isChunkLoaded(shop.bloc().x() >> 4, shop.bloc().z() >> 4)) {
                continue;
            }
            Block bloc = monde.getBlockAt(shop.bloc().x(), shop.bloc().y(), shop.bloc().z());
            if (!org.Cry_Legende.sHShopJoueur.coffre.Blocs.porteShop(bloc.getType())) {
                // coffre retiré sans évènement (console, WorldEdit, autre plugin) : le shop se ferme pour son propriétaire
                this.plugin.fermeture().fermer(null, shop, "coffre-disparu");
                continue;
            }
            regarder(shop, bloc);
            CleBloc autre = shop.bloc2();
            if (autre != null && monde.isChunkLoaded(autre.x() >> 4, autre.z() >> 4)) {
                Block moitie = monde.getBlockAt(autre.x(), autre.y(), autre.z());
                if (org.Cry_Legende.sHShopJoueur.coffre.Blocs.porteShop(moitie.getType())) {
                    regarder(shop, moitie);
                }
            }
        }
    }

    private void regarder(Shop shop, Block bloc) {
        Inventory duMonde = org.Cry_Legende.sHShopJoueur.coffre.Blocs.inventaire(bloc);
        if (duMonde != null && !duMonde.isEmpty() && !this.plugin.stocks().stock(shop).illisible()) {
            ranger(shop, duMonde);
        }
    }

    private void ranger(Shop shop, Inventory duMonde) {
        Stock stock = this.plugin.stocks().stock(shop);
        boolean change = false;
        ItemStack[] contenu = duMonde.getContents();
        List<ItemStack> etrangers = new ArrayList<>();
        for (int i = 0; i < contenu.length; i++) {
            ItemStack objet = contenu[i];
            if (objet == null || objet.isEmpty()) {
                continue;
            }
            if (!this.plugin.lecteur().identite(objet).cle().equals(shop.identite())) {
                // pas l'objet du shop (générateur, autre plugin) : personne n'ouvre ce coffre, il va au propriétaire
                etrangers.add(objet.clone());
                duMonde.setItem(i, null);
                continue;
            }
            int place = Math.min(objet.getAmount(), stock.place());
            if (place <= 0) {
                continue;
            }
            int reste = stock.ajouter(objet.asQuantity(place));
            int ranges = place - reste;
            if (ranges > 0) {
                duMonde.setItem(i, objet.getAmount() == ranges ? null : objet.asQuantity(objet.getAmount() - ranges));
                this.mouvements.computeIfAbsent(shop.id(), id -> new AtomicIntegerArray(2)).addAndGet(0, ranges);
                change = true;
            }
        }
        if (change) {
            this.plugin.stocks().marquer(shop);
        }
        if (!etrangers.isEmpty()) {
            mettreDeCote(shop, duMonde, etrangers);
        }
    }

    /** Objets étrangers au shop : aux objets à récupérer du chef de son île ; refus de la base : remis dans le coffre. */
    private void mettreDeCote(Shop shop, Inventory duMonde, List<ItemStack> objets) {
        java.util.UUID proprietaire = this.plugin.acces().destinataire(null, shop);
        byte[] octets = ItemStack.serializeItemsAsBytes(objets.toArray(ItemStack[]::new));
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.plugin.retours().ajouter(proprietaire, octets, "coffre-du-monde");
                this.plugin.surLeFilDuServeur(() -> {
                    org.bukkit.entity.Player joueur = this.plugin.getServer().getPlayer(proprietaire);
                    if (joueur != null) {
                        this.plugin.restitution().rendre(joueur, true);
                    }
                });
            } catch (Exception e) {
                this.plugin.getLogger().warning("Shop " + shop.id() + " : objets étrangers du coffre non mis de côté, remis dans le coffre ("
                        + e.getMessage() + ")");
                this.plugin.surLeFilDuServeur(() -> {
                    for (ItemStack reste : duMonde.addItem(objets.toArray(ItemStack[]::new)).values()) {
                        if (duMonde.getLocation() != null) {
                            duMonde.getLocation().getWorld().dropItemNaturally(duMonde.getLocation().add(0.5, 1.0, 0.5), reste);
                        }
                    }
                });
            }
        });
    }

    private void noterMouvements() {
        for (Long id : List.copyOf(this.mouvements.keySet())) {
            AtomicIntegerArray compte = this.mouvements.remove(id);
            Optional<Shop> shop = this.plugin.registre().parId(id);
            if (compte == null || shop.isEmpty()) {
                continue;
            }
            if (compte.get(0) > 0) {
                this.plugin.journal().mouvement(id, null, "entonnoir", shop.get().identite(), compte.get(0));
            }
            if (compte.get(1) > 0) {
                this.plugin.journal().mouvement(id, null, "sortie", shop.get().identite(), compte.get(1));
            }
        }
    }
}
