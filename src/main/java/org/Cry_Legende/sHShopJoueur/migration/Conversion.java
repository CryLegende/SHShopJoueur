package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.Cry_Legende.sHShopJoueur.donnees.DepotMigration;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Rotatable;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Reprise des shops ChestShop d'un serveur, chunk par chunk, dans un temps de serveur borné à chaque tick. Pour chaque
 * pancarte : lue par ChestShop, partage du coffre entre stock et objets à récupérer, pancarte retirée (ChestShop ne peut
 * plus échanger) et coffre verrouillé, première étape en base, puis, si le coffre n'a pas bougé, coffre vidé et shop fini.
 * Une erreur de base remet la pancarte : le shop ChestShop reste tel quel. N'est chargée que si ChestShop est là.
 */
public final class Conversion implements Listener {

    /** Pancartes dont le coffre se convertit : au plus autant dans la file avant de prendre un nouveau chunk. */
    private static final int FILE_MAX = 32;
    /** Coffres entre les deux étapes en même temps, au plus (leur contenu copié attend l'écriture en base). */
    private static final int EN_VOL_MAX = 8;

    private final SHShopJoueur plugin;
    private final DepotMigration depot;
    private final Deque<Positions.Chunk> aCharger = new ArrayDeque<>();
    private final Queue<Chunk> charges = new ConcurrentLinkedQueue<>();
    private final Deque<Block> aConvertir = new ArrayDeque<>();
    private final Set<Chunk> retenus = new HashSet<>();
    private final AtomicInteger enChargement = new AtomicInteger();
    private final AtomicInteger enVol = new AtomicInteger();
    private final Set<CleBloc> verrous = ConcurrentHashMap.newKeySet();
    private final Set<CleBloc> vues = ConcurrentHashMap.newKeySet();
    private final Map<DepotMigration.Etat, AtomicInteger> comptes = new EnumMap<>(DepotMigration.Etat.class);
    private final Method estCoffreAmeliore;
    private final Method advancedChests;
    private BukkitTask tache;
    private volatile boolean enCours;
    private long debut;
    private int pancartesPrevues;

    public Conversion(SHShopJoueur plugin, DepotMigration depot) {
        this.plugin = plugin;
        this.depot = depot;
        for (DepotMigration.Etat etat : DepotMigration.Etat.values()) {
            this.comptes.put(etat, new AtomicInteger());
        }
        Method methode = null;
        try {
            methode = Class.forName("org.Cry_Legende.sHCoffres.SHCoffresAPI").getMethod("estCoffre", Block.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            plugin.getLogger().info("Reprise ChestShop : SHCoffres absent, aucun coffre amélioré reconnu");
        }
        this.estCoffreAmeliore = methode;
        Method ac = null;
        if (plugin.getServer().getPluginManager().isPluginEnabled("AdvancedChests")) {
            try {
                ac = Class.forName("us.lynuxcraft.deadsilenceiv.advancedchests.AdvancedChestsAPI").getMethod("getChestManager");
            } catch (ReflectiveOperationException | LinkageError e) {
                plugin.getLogger().warning("Reprise ChestShop : AdvancedChests sans l'API attendue, ses coffres ne sont pas reconnus");
            }
        }
        this.advancedChests = ac;
    }

    public boolean enCours() {
        return this.enCours;
    }

    /** Ligne d'état pour /shshopjoueur migration status. */
    public Map<String, String> etat() {
        return Map.of("en-cours", this.enCours ? "oui" : "non", "chunks", String.valueOf(this.aCharger.size() + this.enChargement.get()),
                "pancartes", String.valueOf(this.pancartesPrevues), "finis", String.valueOf(this.comptes.get(DepotMigration.Etat.FINI).get()),
                "laisses", String.valueOf(this.comptes.get(DepotMigration.Etat.INERTE).get()),
                "echecs", String.valueOf(this.comptes.get(DepotMigration.Etat.ECHEC).get()),
                "doutes", String.valueOf(this.comptes.get(DepotMigration.Etat.DOUTE).get()));
    }

    /** Lit le journal de ChestShop et le fichier de positions, puis lance la reprise. */
    public void demarrer(CommandSender qui) {
        if (this.enCours) {
            this.plugin.messages().envoyer(qui, "erreur.migration-en-cours");
            return;
        }
        this.enCours = true;
        ReglagesMigration r = this.plugin.reglagesMigration();
        this.plugin.arrierePlan().execute(() -> {
            Set<CleBloc> positions = new LinkedHashSet<>();
            Path journal = Path.of(r.journal());
            if (Files.isRegularFile(journal)) {
                try (Stream<String> lignes = Files.lines(journal, StandardCharsets.UTF_8)) {
                    positions.addAll(JournalChestShop.enPlace(lignes));
                } catch (IOException | java.io.UncheckedIOException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : journal illisible " + journal, e);
                }
            }
            Path fichier = Path.of(r.positions());
            if (Files.isRegularFile(fichier)) {
                try (Stream<String> lignes = Files.lines(fichier, StandardCharsets.UTF_8)) {
                    positions.addAll(Positions.lire(lignes));
                } catch (IOException | java.io.UncheckedIOException e) {
                    this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : positions illisibles " + fichier, e);
                }
            }
            Set<CleBloc> deja = new HashSet<>();
            try {
                for (DepotMigration.Ligne l : this.depot.toutes()) {
                    if (l.etat() != DepotMigration.Etat.ECHEC) {
                        deja.add(l.panneau());
                    }
                }
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : base illisible, rien lancé", e);
                this.enCours = false;
                this.plugin.surLeFilDuServeur(() -> this.plugin.messages().envoyer(qui, "erreur.migration-base"));
                return;
            }
            positions.removeAll(deja);
            Map<Positions.Chunk, List<CleBloc>> parChunk = Positions.parChunk(positions);
            this.plugin.surLeFilDuServeur(() -> {
                this.vues.addAll(deja);
                this.aCharger.addAll(parChunk.keySet());
                this.pancartesPrevues = positions.size();
                this.debut = System.currentTimeMillis();
                this.plugin.getLogger().info("Reprise ChestShop : " + positions.size() + " pancartes dans " + parChunk.size() + " chunks");
                this.plugin.messages().envoyer(qui, "succes.migration-lancee", Map.of("pancartes", String.valueOf(positions.size()),
                        "chunks", String.valueOf(parChunk.size())));
                this.tache = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::tick, 1L, 1L);
            });
        });
    }

    private void tick() {
        long fin = System.nanoTime() + this.plugin.reglagesMigration().msParTick() * 1_000_000L;
        int max = this.plugin.reglagesMigration().chunksEnMemeTemps();
        while (this.enChargement.get() < max && !this.aCharger.isEmpty() && this.aConvertir.size() < FILE_MAX) {
            Positions.Chunk c = this.aCharger.poll();
            World monde = this.plugin.getServer().getWorld(c.monde());
            if (monde == null) {
                continue;
            }
            this.enChargement.incrementAndGet();
            monde.getChunkAtAsync(c.cx(), c.cz()).whenComplete((chunk, erreur) -> {
                if (chunk != null) {
                    this.charges.add(chunk);
                }
                this.enChargement.decrementAndGet();
            });
        }
        Chunk chunk;
        while (this.aConvertir.size() < FILE_MAX && (chunk = this.charges.poll()) != null) {
            chunk.addPluginChunkTicket(this.plugin);
            this.retenus.add(chunk);
            for (BlockState etat : chunk.getTileEntities(b -> Tag.ALL_SIGNS.isTagged(b.getType()), false)) {
                if (etat instanceof Sign pancarte && !this.vues.contains(CleBloc.de(etat.getBlock())) && LienChestShop.estPancarte(pancarte)) {
                    this.aConvertir.add(etat.getBlock());
                }
            }
        }
        // au plus EN_VOL_MAX coffres entre les deux étapes : leurs copies restent en mémoire jusqu'à l'écriture en base
        while (System.nanoTime() < fin && !this.aConvertir.isEmpty() && this.enVol.get() < EN_VOL_MAX) {
            Block bloc = this.aConvertir.poll();
            try {
                convertir(bloc);
            } catch (RuntimeException e) {
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : pancarte " + CleBloc.de(bloc) + " laissée après une erreur", e);
            }
        }
        // un chunk se libère dès que plus rien n'y attend (pancarte en file, coffre entre les deux étapes)
        this.retenus.removeIf(c -> {
            String monde = c.getWorld().getName();
            boolean occupe = this.aConvertir.stream().anyMatch(b -> b.getWorld().getName().equals(monde) && b.getX() >> 4 == c.getX()
                    && b.getZ() >> 4 == c.getZ())
                    || this.verrous.stream().anyMatch(v -> v.monde().equals(monde) && v.x() >> 4 == c.getX() && v.z() >> 4 == c.getZ());
            if (!occupe) {
                c.removePluginChunkTicket(this.plugin);
            }
            return !occupe;
        });
        if (this.aConvertir.isEmpty() && this.enVol.get() == 0 && this.aCharger.isEmpty() && this.charges.isEmpty()
                && this.enChargement.get() == 0) {
            terminer();
        }
    }

    /**
     * Sur le fil du serveur, seulement ce qui touche au monde : pancartes du coffre lues par ChestShop, coffre, contenu
     * copié, pancartes retirées et coffre verrouillé. Les calculs lourds (identités, partage, octets) se font en
     * arrière-plan : un coffre plein d'objets très chargés ne doit pas retenir le serveur.
     */
    private void convertir(Block blocPancarte) {
        CleBloc lieu = CleBloc.de(blocPancarte);
        if (this.vues.contains(lieu) || !(blocPancarte.getState(false) instanceof Sign pancarte) || !LienChestShop.estPancarte(pancarte)) {
            this.vues.add(lieu);
            return;
        }
        Container conteneur = LienChestShop.conteneur(pancarte);
        // toutes les pancartes de ce coffre (une par moitié d'un coffre double) se reprennent ensemble
        List<Sign> pancartes = conteneur == null ? List.of(pancarte) : LienChestShop.pancartesDe(conteneur, pancarte);
        Map<Sign, LienChestShop.Lecture> lus = new LinkedHashMap<>();
        Map<Sign, String> sauvees = new HashMap<>();
        for (Sign p : pancartes) {
            if (!this.vues.add(CleBloc.de(p.getBlock()))) {
                continue;
            }
            sauvees.put(p, Pancartes.sauver(p));
            LienChestShop.Lecture lu = LienChestShop.lire(p);
            if (lu.raison() != null) {
                noter(CleBloc.de(p.getBlock()), lu.raison().equals("admin") ? DepotMigration.Etat.INERTE : DepotMigration.Etat.ECHEC,
                        lu.raison(), null, lu.ligneObjet(), sauvees.get(p));
            } else {
                lus.put(p, lu);
            }
        }
        if (lus.isEmpty()) {
            return;
        }
        String refus = null;
        DepotMigration.Etat etatRefus = DepotMigration.Etat.INERTE;
        List<Block> moities = List.of();
        if (conteneur == null) {
            refus = "sans-coffre";
            etatRefus = DepotMigration.Etat.ECHEC;
        } else if (!Blocs.porteShop(conteneur.getBlock().getType())) {
            refus = "conteneur";
        } else {
            moities = moities(conteneur);
            if (moities.stream().anyMatch(this::coffreAmeliore)) {
                refus = "coffre-ameliore";
            } else if (moities.stream().anyMatch(b -> this.verrous.contains(CleBloc.de(b))
                    || this.plugin.registre().parBloc(CleBloc.de(b)).isPresent())) {
                refus = "deja-un-shop";
            }
        }
        if (refus != null) {
            for (Map.Entry<Sign, LienChestShop.Lecture> e : lus.entrySet()) {
                noter(CleBloc.de(e.getKey().getBlock()), etatRefus, refus, e.getValue().proprietaire(), e.getValue().ligneObjet(),
                        sauvees.get(e.getKey()));
            }
            return;
        }
        // l'objet du shop : celui du plus grand nombre de pancartes ; parmi elles, le plus petit lot (les gros lots
        // s'achètent en plusieurs fois) ; une pancarte d'un autre objet reste telle quelle, ses objets vont aux retours
        Map<String, List<Sign>> parObjet = new LinkedHashMap<>();
        lus.forEach((p, lu) -> parObjet.computeIfAbsent(lu.ligneObjet(), k -> new ArrayList<>()).add(p));
        List<Sign> memeObjet = parObjet.values().stream().max(java.util.Comparator.comparingInt(List::size)).orElseThrow();
        Sign retenue = memeObjet.stream().min(java.util.Comparator.comparingInt(p -> lus.get(p).quantite())).orElseThrow();
        LienChestShop.Lecture lu = lus.get(retenue);
        // le pseudo du propriétaire tout de suite (étiquette visée, menus, messages), sans attendre sa prochaine venue
        if (lu.nom() != null && !this.plugin.noms().connu(lu.proprietaire())) {
            this.plugin.noms().vu(lu.proprietaire(), lu.nom());
        }
        // la ligne du shop se range sous sa pancarte à lui (pas forcément celle qui a lancé la reprise de ce coffre)
        CleBloc lieuRetenu = CleBloc.de(retenue.getBlock());
        List<Sign> fondues = memeObjet.stream().filter(p -> p != retenue).toList();
        for (Map.Entry<Sign, LienChestShop.Lecture> e : lus.entrySet()) {
            if (!memeObjet.contains(e.getKey())) {
                noter(CleBloc.de(e.getKey().getBlock()), DepotMigration.Etat.INERTE, "autre-objet", e.getValue().proprietaire(),
                        e.getValue().ligneObjet(), sauvees.get(e.getKey()));
            }
        }
        Block principal = principal(retenue.getBlock(), moities);
        Block autre = moities.stream().filter(b -> !b.equals(principal)).findFirst().orElse(null);
        List<Block> blocs = autre == null ? List.of(principal) : List.of(principal, autre);
        BlockFace face = face(retenue.getBlock(), principal);
        Material type = principal.getType();
        int niveau = PanneauChestShop.niveau(autre != null);
        int taille = this.plugin.settings().niveau(niveau).lignes() * 9;
        boolean sortieBas = blocs.stream().anyMatch(b -> b.getRelative(BlockFace.DOWN).getType() == Material.HOPPER);
        List<ItemStack> cases = Contenus.cases(blocs);
        ItemStack objet = lu.objet();
        String sauvee = sauvees.get(retenue);
        // plus d'échange ChestShop, plus d'entonnoir ni d'ouverture sur ce coffre jusqu'à la fin
        for (Block b : blocs) {
            this.verrous.add(CleBloc.de(b));
        }
        List<Block> pancartesRetirees = new ArrayList<>();
        pancartesRetirees.add(retenue.getBlock());
        fondues.forEach(p -> pancartesRetirees.add(p.getBlock()));
        Map<Block, String> etatsPancartes = new HashMap<>();
        etatsPancartes.put(retenue.getBlock(), sauvee);
        fondues.forEach(p -> etatsPancartes.put(p.getBlock(), sauvees.get(p)));
        for (Block p : pancartesRetirees) {
            p.setType(Material.AIR, false);
        }
        this.enVol.incrementAndGet();
        this.plugin.arrierePlan().execute(() -> {
            long id;
            DepotMigration.Ecriture ecriture;
            try {
                String identite = this.plugin.lecteur().identite(objet).cle();
                Repartition.Resultat<ItemStack> partage = Repartition.repartir(cases,
                        o -> this.plugin.lecteur().identite(o).cle().equals(identite), taille);
                ecriture = new DepotMigration.Ecriture(lieuRetenu, lu.proprietaire(), CleBloc.de(principal),
                        autre == null ? null : CleBloc.de(autre), face, type, objet.serializeAsBytes(), identite, lu.quantite(), lu.vente(),
                        lu.rachat(), niveau, sortieBas, Contenus.octets(partage.stock()),
                        partage.retours().isEmpty() ? null : Contenus.octets(partage.retours()), lu.ligneObjet(), Contenus.empreinte(cases),
                        Contenus.objets(cases), Contenus.objets(partage.stock()), Contenus.objets(partage.retours()), sauvee);
                id = this.depot.ecrire(ecriture);
                for (Sign p : fondues) {
                    this.depot.noter(CleBloc.de(p.getBlock()), DepotMigration.Etat.INERTE, "fusionne", lu.proprietaire(),
                            lus.get(p).ligneObjet(), etatsPancartes.get(p.getBlock()));
                }
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : " + lieuRetenu + " pas écrite, pancartes remises", e);
                this.plugin.surLeFilDuServeur(() -> {
                    etatsPancartes.forEach((p, etat) -> {
                        if (etat != null) {
                            Pancartes.remettre(p, etat);
                        }
                    });
                    deverrouiller(blocs);
                    this.enVol.decrementAndGet();
                    noter(lieuRetenu, DepotMigration.Etat.ECHEC, "base", lu.proprietaire(), lu.ligneObjet(), sauvee);
                });
                return;
            }
            this.comptes.get(DepotMigration.Etat.INERTE).addAndGet(fondues.size());
            this.plugin.surLeFilDuServeur(() -> finir(id, ecriture, blocs, cases));
        });
    }

    /** Seconde étape, sur le fil du serveur : le coffre n'a pas bougé (case par case), il se vide et le shop est fini. */
    private void finir(long id, DepotMigration.Ecriture e, List<Block> blocs, List<ItemStack> avant) {
        boolean pareil = avant.equals(Contenus.cases(blocs));
        if (pareil) {
            Contenus.vider(blocs);
        }
        long maintenant = System.currentTimeMillis();
        Shop shop = new Shop(id, e.proprietaire(), e.bloc(), e.bloc2(), e.face(), e.conteneur(), e.objet(), e.identite(), e.lot(), e.vente(),
                e.rachat(), e.niveau(), !pareil, false, e.sortieBas(), Shop.Type.JOUEUR, maintenant, maintenant);
        shop.nettoyer();
        this.plugin.arrierePlan().execute(() -> {
            try {
                if (pareil) {
                    this.depot.finir(id, e.panneau());
                } else {
                    this.depot.douter(id, e.panneau(), "coffre-change");
                }
                this.plugin.surLeFilDuServeur(() -> {
                    Reprise.enregistrer(this.plugin, shop, e.stock(), !pareil);
                    this.comptes.get(pareil ? DepotMigration.Etat.FINI : DepotMigration.Etat.DOUTE).incrementAndGet();
                    deverrouiller(blocs);
                    this.enVol.decrementAndGet();
                });
            } catch (Exception ex) {
                // coffre déjà vidé : le shop et son stock sont en base (ECRIT), le prochain démarrage le finit
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : shop " + id + " écrit mais pas fini (repris au démarrage)", ex);
                this.plugin.surLeFilDuServeur(() -> {
                    this.comptes.get(DepotMigration.Etat.ECRIT).incrementAndGet();
                    deverrouiller(blocs);
                    this.enVol.decrementAndGet();
                });
            }
        });
    }

    private void terminer() {
        if (this.tache != null) {
            this.tache.cancel();
            this.tache = null;
        }
        this.enCours = false;
        long duree = (System.currentTimeMillis() - this.debut) / 1000;
        this.plugin.getLogger().info("Reprise ChestShop finie en " + duree + " s : " + etat());
        // le monde jusqu'au disque : un arrêt brutal ne peut plus remettre les coffres pleins sous les shops repris
        Reprise.enregistrerLeMonde(this.plugin, this.depot);
        this.plugin.annoncesMigration().rapport(null);
        this.plugin.annoncesMigration().annoncerAuxPresents();
        new Historique(this.plugin, this.depot).importer();
    }

    private void noter(CleBloc lieu, DepotMigration.Etat etat, String raison, java.util.UUID proprietaire, String objet, String pancarte) {
        this.comptes.get(etat).incrementAndGet();
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.noter(lieu, etat, raison, proprietaire, objet, pancarte);
            } catch (Exception e) {
                this.plugin.getLogger().log(Level.WARNING, "Reprise ChestShop : " + lieu + " " + etat + " " + raison + " non noté", e);
            }
        });
    }

    private void deverrouiller(List<Block> blocs) {
        for (Block b : blocs) {
            this.verrous.remove(CleBloc.de(b));
        }
    }

    /** Coffre amélioré ou collecteur : de SHCoffres, ou d'AdvancedChests sur un serveur qui ne l'a pas encore remplacé. */
    private boolean coffreAmeliore(Block bloc) {
        if (this.estCoffreAmeliore != null) {
            try {
                if (Boolean.TRUE.equals(this.estCoffreAmeliore.invoke(null, bloc))) {
                    return true;
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                // SHCoffres pas prêt : AdvancedChests ensuite
            }
        }
        if (this.advancedChests != null) {
            try {
                Object gestion = this.advancedChests.invoke(null);
                return gestion != null && gestion.getClass().getMethod("getAdvancedChest", Block.class).invoke(gestion, bloc) != null;
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }
        return false;
    }

    private static List<Block> moities(Container conteneur) {
        InventoryHolder titulaire = conteneur.getInventory().getHolder(false);
        List<Block> blocs = Blocs.blocsDe(titulaire);
        return blocs.isEmpty() ? List.of(conteneur.getBlock()) : blocs;
    }

    /** La moitié contre laquelle la pancarte est posée, sinon la première. */
    private static Block principal(Block pancarte, List<Block> moities) {
        if (pancarte.getBlockData() instanceof Directional murale) {
            Block contre = pancarte.getRelative(murale.getFacing().getOppositeFace());
            if (moities.contains(contre)) {
                return contre;
            }
        }
        return moities.getFirst();
    }

    private static BlockFace face(Block pancarte, Block coffre) {
        BlockFace avant = coffre.getBlockData() instanceof Directional d ? d.getFacing() : null;
        if (pancarte.getBlockData() instanceof Directional murale) {
            return Faces.etiquette(murale.getFacing(), avant);
        }
        BlockFace rotation = pancarte.getBlockData() instanceof Rotatable r ? r.getRotation() : null;
        return Faces.etiquette(Faces.cardinale(avant) ? null : rotation, avant);
    }

    // ---- verrous : pendant sa reprise, un coffre ne s'ouvre pas, ne se casse pas, et les entonnoirs l'ignorent ----

    private boolean verrouille(Block bloc) {
        return !this.verrous.isEmpty() && this.verrous.contains(CleBloc.de(bloc));
    }

    private boolean verrouille(InventoryHolder titulaire) {
        if (this.verrous.isEmpty()) {
            return false;
        }
        for (Block b : Blocs.blocsDe(titulaire)) {
            if (verrouille(b)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void ouverture(InventoryOpenEvent evenement) {
        if (verrouille(evenement.getInventory().getHolder(false))) {
            evenement.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void deplacement(InventoryMoveItemEvent evenement) {
        if (verrouille(evenement.getSource().getHolder(false)) || verrouille(evenement.getDestination().getHolder(false))) {
            evenement.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void casse(BlockBreakEvent evenement) {
        if (verrouille(evenement.getBlock())) {
            evenement.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void explosion(EntityExplodeEvent evenement) {
        if (!this.verrous.isEmpty()) {
            evenement.blockList().removeIf(this::verrouille);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void explosionBloc(BlockExplodeEvent evenement) {
        if (!this.verrous.isEmpty()) {
            evenement.blockList().removeIf(this::verrouille);
        }
    }

    /** Arrêt du serveur pendant une reprise : les pancartes en cours sont remises par l'erreur ou finies au démarrage suivant. */
    public void arreter() {
        if (this.tache != null) {
            this.tache.cancel();
        }
        for (Chunk retenu : this.retenus) {
            retenu.removePluginChunkTicket(this.plugin);
        }
        this.retenus.clear();
        this.enCours = false;
    }

    /** Liste des positions restantes, pour le rapport. */
    List<CleBloc> restantes() {
        return new ArrayList<>(this.vues);
    }
}
