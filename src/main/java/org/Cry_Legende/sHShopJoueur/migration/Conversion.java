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
import org.bukkit.command.CommandSender;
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
 * pancarte : lue par ChestShop, coffre verrouillé (les fenêtres déjà ouvertes dessus se ferment), contenu copié, partage
 * entre stock et objets à récupérer, pancartes retirées (ChestShop ne peut plus échanger), première étape en base ; puis,
 * si le coffre n'a pas bougé, coffre vidé et shop fini, sinon reprise défaite (le coffre fait foi, pancartes remises) et
 * réessayée à la fin. Une erreur de base remet les pancartes : le shop ChestShop reste tel quel. N'est chargée que si
 * ChestShop est là, et ne démarre qu'après la reprise des shops du dernier arrêt ({@link Reprise}).
 */
public final class Conversion {

    /** Pancartes dont le coffre se convertit : au plus autant dans la file avant de prendre un nouveau chunk. */
    private static final int FILE_MAX = 32;
    /** Coffres entre les deux étapes en même temps, au plus (leur contenu copié attend l'écriture en base). */
    private static final int EN_VOL_MAX = 8;
    /** Délai avant de réessayer les reprises défaites (coffre qui a bougé pendant la sienne). */
    private static final long DELAI_SECONDE_PASSE_TICKS = 200;

    private final SHShopJoueur plugin;
    private final DepotMigration depot;
    private final Deque<Positions.Chunk> aCharger = new ArrayDeque<>();
    private final Queue<Chunk> charges = new ConcurrentLinkedQueue<>();
    private final Deque<Block> aConvertir = new ArrayDeque<>();
    /** Pancartes dont un chunk voisin (coffre, autre moitié) se chargeait : elles repassent ensuite. */
    private final Queue<Block> apresVoisin = new ConcurrentLinkedQueue<>();
    /** Attentes de chunks voisins par pancarte (deux au plus). */
    private final Map<CleBloc, Integer> attentes = new HashMap<>();
    private final Set<Chunk> retenus = new HashSet<>();
    private final AtomicInteger enChargement = new AtomicInteger();
    private final AtomicInteger enVol = new AtomicInteger();
    /** Blocs de cette reprise qui retiennent leur chunk (coffres entre les deux étapes, pancartes qui attendent). */
    private final Set<CleBloc> occupes = ConcurrentHashMap.newKeySet();
    /**
     * Chunks autour des coffres entre les deux étapes (cadre sur la face d'une moitié au bord d'un chunk) : retenus jusqu'à la
     * mise en forme, comptés (deux shops voisins peuvent en partager un).
     */
    private final Map<Positions.Chunk, Integer> chunksTenus = new ConcurrentHashMap<>();
    /** Traces de ce qui a déjà été rendu pour une pancarte (reprise défaite puis refaite) : jamais rendu deux fois. */
    private final Map<CleBloc, Set<String>> dejaRendus = new ConcurrentHashMap<>();
    private final Set<CleBloc> vues = ConcurrentHashMap.newKeySet();
    /** Pancartes reprises pour de bon (et celles réunies à elles), marquées sûres une fois le monde enregistré. */
    private final Queue<CleBloc> finies = new ConcurrentLinkedQueue<>();
    private final AtomicInteger defaites = new AtomicInteger();
    /** Shops finis dont un entonnoir touchait l'autre moitié retirée (dit à leur propriétaire). */
    private final AtomicInteger entonnoirsDetaches = new AtomicInteger();
    private final Map<DepotMigration.Etat, AtomicInteger> comptes = new EnumMap<>(DepotMigration.Etat.class);
    private final Method estCoffreAmeliore;
    private final Method advancedChests;
    private BukkitTask tache;
    private volatile boolean enCours;
    private boolean secondePasse;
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
                "doutes", String.valueOf(this.comptes.get(DepotMigration.Etat.DOUTE).get()),
                "entonnoirs-detaches", String.valueOf(this.entonnoirsDetaches.get()));
    }

    /** Lit le journal de ChestShop et le fichier de positions, puis lance la reprise. */
    public void demarrer(CommandSender qui) {
        this.secondePasse = false;
        lancer(qui);
    }

    private void lancer(CommandSender qui) {
        if (this.enCours) {
            this.plugin.messages().envoyer(qui, "erreur.migration-en-cours");
            return;
        }
        if (this.plugin.reprise().enCours()) {
            // les shops repris pendant le dernier arrêt passent d'abord
            this.plugin.messages().envoyer(qui, "erreur.migration-reprise-demarrage");
            return;
        }
        this.enCours = true;
        // une pancarte remise depuis (reprise défaite, erreur de base) se revoit
        this.vues.clear();
        this.attentes.clear();
        this.defaites.set(0);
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
                this.dejaRendus.clear();
                for (DepotMigration.Ligne l : this.depot.toutes()) {
                    if (l.etat() != DepotMigration.Etat.ECHEC) {
                        deja.add(l.panneau());
                    } else if (!l.accrochesTraces().isEmpty()) {
                        this.dejaRendus.put(l.panneau(), l.accrochesTraces());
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
        // l'autre moitié de leur coffre est chargée (et retenue ci-dessus) : ces pancartes passent en premier
        Block attendue;
        while ((attendue = this.apresVoisin.poll()) != null) {
            this.occupes.remove(CleBloc.de(attendue));
            this.aConvertir.addFirst(attendue);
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
        // un chunk se libère dès que plus rien n'y attend (pancarte en file ou qui attend, coffre entre les deux étapes)
        this.retenus.removeIf(c -> {
            String monde = c.getWorld().getName();
            boolean occupe = this.aConvertir.stream().anyMatch(b -> b.getWorld().getName().equals(monde) && b.getX() >> 4 == c.getX()
                    && b.getZ() >> 4 == c.getZ())
                    || this.occupes.stream().anyMatch(v -> v.monde().equals(monde) && v.x() >> 4 == c.getX() && v.z() >> 4 == c.getZ())
                    || this.chunksTenus.containsKey(new Positions.Chunk(monde, c.getX(), c.getZ()));
            if (!occupe) {
                c.removePluginChunkTicket(this.plugin);
            }
            return !occupe;
        });
        if (this.aConvertir.isEmpty() && this.enVol.get() == 0 && this.aCharger.isEmpty() && this.charges.isEmpty()
                && this.enChargement.get() == 0 && this.apresVoisin.isEmpty()) {
            terminer();
        }
    }

    /**
     * Ce que la pancarte touche doit être chargé avant d'être lu : un chunk pas chargé se lit vide (coffre pas trouvé,
     * coffre double repris comme un simple, pancartes de l'autre moitié oubliées). Les chunks manquants se chargent et la
     * pancarte repasse ; après deux attentes, elle est laissée pour la prochaine reprise. Vrai si elle attend.
     */
    private boolean attendre(Sign pancarte, Set<Positions.Chunk> chunks, String raison) {
        World monde = pancarte.getWorld();
        List<Positions.Chunk> manquants = chunks.stream().filter(c -> !monde.isChunkLoaded(c.cx(), c.cz())).toList();
        if (manquants.isEmpty()) {
            return false;
        }
        Block bloc = pancarte.getBlock();
        CleBloc cle = CleBloc.de(bloc);
        if (this.occupes.contains(cle)) {
            // déjà en attente (pancarte trouvée deux fois) : elle repassera une fois les chunks chargés
            return true;
        }
        if (this.attentes.merge(cle, 1, Integer::sum) > 2) {
            this.vues.add(cle);
            LienChestShop.Lecture lu = LienChestShop.lire(pancarte);
            noter(cle, DepotMigration.Etat.ECHEC, raison, lu.proprietaire(), lu.ligneObjet(), Pancartes.sauver(pancarte));
            return true;
        }
        this.occupes.add(cle);
        this.enChargement.incrementAndGet();
        java.util.concurrent.CompletableFuture.allOf(manquants.stream()
                .map(c -> monde.getChunkAtAsync(c.cx(), c.cz()).thenAccept(this.charges::add))
                .toArray(java.util.concurrent.CompletableFuture[]::new)).whenComplete((rien, erreur) -> {
                    this.apresVoisin.add(bloc);
                    this.enChargement.decrementAndGet();
                });
        return true;
    }

    /** Le coffre, l'autre moitié d'un coffre double, et leurs voisins de côté (pancartes) : leurs chunks. */
    private static Set<Positions.Chunk> chunksDuCoffre(Block coffre) {
        String monde = coffre.getWorld().getName();
        Set<Positions.Chunk> chunks = new LinkedHashSet<>(Positions.chunksAutour(monde, coffre.getX(), coffre.getZ()));
        if (coffre.getBlockData() instanceof org.bukkit.block.data.type.Chest donnees) {
            BlockFace vers = Blocs.autreMoitie(donnees.getFacing(), donnees.getType());
            if (vers != null) {
                chunks.addAll(Positions.chunksAutour(monde, coffre.getX() + vers.getModX(), coffre.getZ() + vers.getModZ()));
            }
        }
        return chunks;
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
        // au bord d'un chunk, la pancarte peut être contre un coffre du chunk voisin
        if (attendre(pancarte, Positions.chunksAutour(lieu.monde(), lieu.x(), lieu.z()), "chunk")) {
            return;
        }
        Container conteneur = LienChestShop.conteneur(pancarte);
        // coffre double à cheval sur deux chunks : l'autre moitié et ses pancartes aussi
        if (conteneur != null && attendre(pancarte, chunksDuCoffre(conteneur.getBlock()), "coffre-double")) {
            return;
        }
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
            } else if (moities.stream().anyMatch(b -> this.plugin.verrous().contient(b)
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
        List<Sign> fondues = memeObjet.stream().filter(p -> p != retenue).toList();
        // une pancarte qui vend et une autre qui rachète : le shop fait les deux (côté manquant ramené à son lot)
        List<FusionPancartes.Offre> offres = new ArrayList<>();
        offres.add(new FusionPancartes.Offre(lu.quantite(), lu.vente(), lu.rachat()));
        fondues.forEach(p -> offres.add(new FusionPancartes.Offre(lus.get(p).quantite(), lus.get(p).vente(), lus.get(p).rachat())));
        FusionPancartes.Offre offre = FusionPancartes.fusionner(offres);
        // le pseudo du propriétaire tout de suite (étiquette visée, menus, messages), sans attendre sa prochaine venue
        if (lu.nom() != null && !this.plugin.noms().connu(lu.proprietaire())) {
            this.plugin.noms().vu(lu.proprietaire(), lu.nom());
        }
        // la ligne du shop se range sous sa pancarte à lui (pas forcément celle qui a lancé la reprise de ce coffre)
        CleBloc lieuRetenu = CleBloc.de(retenue.getBlock());
        for (Map.Entry<Sign, LienChestShop.Lecture> e : lus.entrySet()) {
            if (!memeObjet.contains(e.getKey())) {
                noter(CleBloc.de(e.getKey().getBlock()), DepotMigration.Etat.INERTE, "autre-objet", e.getValue().proprietaire(),
                        e.getValue().ligneObjet(), sauvees.get(e.getKey()));
            }
        }
        // le shop devient un coffre simple dont l'avant est là où était la pancarte : la moitié qu'elle touche est gardée,
        // l'autre moitié d'un coffre double disparaît à la seconde étape (son contenu va au stock comme le reste)
        Block principal = Forme.principal(retenue.getBlock(), moities);
        Block autre = moities.stream().filter(b -> !b.equals(principal)).findFirst().orElse(null);
        List<Block> blocs = autre == null ? List.of(principal) : List.of(principal, autre);
        BlockFace face = Forme.devant(retenue.getBlock(), principal);
        int niveau = PanneauChestShop.niveau(autre != null);
        int capacite = this.plugin.settings().niveau(niveau).capacite();
        boolean sortieBas = principal.getRelative(BlockFace.DOWN).getType() == Material.HOPPER;
        ItemStack objet = lu.objet();
        String sauvee = sauvees.get(retenue);
        // plus d'échange ChestShop, plus d'entonnoir ni d'ouverture sur ce coffre jusqu'à la fin ; qui le regardait déjà
        // le ferme, et le contenu se copie ensuite
        List<CleBloc> cles = blocs.stream().map(CleBloc::de).toList();
        this.plugin.verrous().poser(cles);
        this.occupes.addAll(cles);
        tenirChunks(cles);
        Set<String> rendus = this.dejaRendus.getOrDefault(lieuRetenu, Set.of());
        Verrous.fermerLesVues(blocs);
        // chaque moitié à part : deux chunks peuvent être enregistrés à des moments différents (reprise au démarrage)
        List<ItemStack> casesGarde = Contenus.cases(List.of(principal));
        List<ItemStack> casesAutre = autre == null ? List.of() : Contenus.cases(List.of(autre));
        List<ItemStack> cases = new ArrayList<>(casesGarde);
        cases.addAll(casesAutre);
        Map<Block, String> retirees = new LinkedHashMap<>();
        retirees.put(retenue.getBlock(), sauvee);
        fondues.forEach(p -> retirees.put(p.getBlock(), sauvees.get(p)));
        List<DepotMigration.Fondue> lignesFondues = fondues.stream()
                .map(p -> new DepotMigration.Fondue(CleBloc.de(p.getBlock()), lus.get(p).ligneObjet(), sauvees.get(p))).toList();
        for (Block p : retirees.keySet()) {
            p.setType(Material.AIR, false);
        }
        this.enVol.incrementAndGet();
        this.plugin.arrierePlan().execute(() -> {
            DepotMigration.Ecriture ecriture;
            DepotMigration.Ecrite ecrite;
            try {
                String identite = this.plugin.lecteur().identite(objet).cle();
                Repartition.Resultat<ItemStack> partage = Repartition.repartir(cases,
                        o -> this.plugin.lecteur().identite(o).cle().equals(identite), capacite, ItemStack::getAmount,
                        ItemStack::asQuantity);
                ecriture = new DepotMigration.Ecriture(lieuRetenu, lu.proprietaire(), CleBloc.de(principal),
                        autre == null ? null : CleBloc.de(autre), face, Material.CHEST, objet.serializeAsBytes(), identite, offre.lot(),
                        offre.vente(), offre.rachat(), niveau, sortieBas, Contenus.octets(partage.stock()),
                        partage.retours().isEmpty() ? null : Contenus.octets(partage.retours()), lu.ligneObjet(),
                        Contenus.empreinte(casesGarde), autre == null ? null : Contenus.empreinte(casesAutre), Contenus.objets(cases),
                        Contenus.objets(partage.stock()), Contenus.objets(partage.retours()), sauvee, lignesFondues);
                ecrite = this.depot.ecrire(ecriture);
            } catch (Exception e) {
                // rien n'est écrit (une transaction) : tout redevient comme avant
                this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : " + lieuRetenu + " pas écrite, pancartes remises", e);
                this.plugin.surLeFilDuServeur(() -> {
                    remettre(retirees);
                    deverrouiller(cles);
                    this.enVol.decrementAndGet();
                    noter(lieuRetenu, DepotMigration.Etat.ECHEC, "base", lu.proprietaire(), lu.ligneObjet(), sauvee);
                });
                return;
            }
            this.plugin.surLeFilDuServeur(() -> finir(ecrite, ecriture, blocs, cles, cases, retirees, rendus));
        });
    }

    private static void remettre(Map<Block, String> pancartes) {
        pancartes.forEach((p, etat) -> {
            if (etat != null && p.getType().isAir()) {
                Pancartes.remettre(p, etat);
            }
        });
    }

    /**
     * Seconde étape, sur le fil du serveur. Le coffre a bougé malgré le verrou (commande, autre plugin) : la reprise est
     * défaite, le coffre et ses pancartes font foi, et elle est réessayée à la fin. Il n'a pas bougé (case par case) : le
     * shop est noté fini, puis seulement, d'un coup, le coffre se vide, devient un coffre simple marqué du shop et l'autre
     * moitié disparaît (un shop resté ECRIT n'a donc jamais été vidé, ce que la reprise au démarrage suppose). Une erreur
     * de base garde le coffre verrouillé : le démarrage suivant décide.
     */
    private void finir(DepotMigration.Ecrite ecrite, DepotMigration.Ecriture e, List<Block> blocs, List<CleBloc> cles,
                       List<ItemStack> avant, Map<Block, String> pancartes, Set<String> rendus) {
        if (!avant.equals(Contenus.cases(blocs))) {
            defaire(ecrite, e, cles, pancartes);
            return;
        }
        long maintenant = System.currentTimeMillis();
        Shop shop = new Shop(ecrite.shopId(), e.proprietaire(), e.bloc(), null, e.face(), e.conteneur(), e.objet(), e.identite(),
                e.lot(), e.vente(), e.rachat(), e.niveau(), false, false, e.sortieBas(), Shop.Type.JOUEUR, maintenant, maintenant);
        shop.nettoyer();
        this.plugin.arrierePlan().execute(() -> {
            try {
                this.depot.finir(ecrite.shopId(), e.panneau(), ecrite.retourId());
            } catch (Exception ex) {
                // coffre plein, shop et stock en base (ECRIT) : le démarrage suivant le finit (coffre pareil, vidé)
                resteVerrouille(ecrite, cles, "écrit mais pas fini", ex);
                return;
            }
            this.plugin.surLeFilDuServeur(() -> {
                if (!avant.equals(Contenus.cases(blocs))) {
                    // changé pendant l'écriture malgré le verrou : rien n'est vidé, le coffre fait foi et la reprise se refait
                    defaire(ecrite, e, cles, pancartes);
                    return;
                }
                Contenus.vider(blocs);
                Forme.Resultat forme = Forme.appliquer(blocs.getFirst(), blocs.size() > 1 ? blocs.get(1) : null, e.face(), shop,
                        rendus);
                if (forme.entonnoirDetache()) {
                    this.entonnoirsDetaches.incrementAndGet();
                }
                Reprise.enregistrer(this.plugin, shop, e.stock());
                Reprise.apresForme(this.plugin, this.depot, shop, e.panneau(), forme);
                this.finies.add(e.panneau());
                e.fondues().forEach(f -> this.finies.add(f.panneau()));
                this.comptes.get(DepotMigration.Etat.FINI).incrementAndGet();
                this.comptes.get(DepotMigration.Etat.INERTE).addAndGet(e.fondues().size());
                deverrouiller(cles);
                this.enVol.decrementAndGet();
                if (ecrite.retourId() != null) {
                    // ses objets à récupérer partent tout de suite s'il est là
                    org.bukkit.entity.Player proprietaire = this.plugin.getServer().getPlayer(e.proprietaire());
                    if (proprietaire != null) {
                        this.plugin.restitution().rendre(proprietaire, false);
                    }
                }
            });
        });
    }

    /**
     * La reprise est défaite (le coffre a bougé malgré le verrou) : shop, stock et objets à récupérer retirés en une
     * transaction, pancartes remises, le coffre fait foi ; un second passage la refait à la fin.
     */
    private void defaire(DepotMigration.Ecrite ecrite, DepotMigration.Ecriture e, List<CleBloc> cles, Map<Block, String> pancartes) {
        this.plugin.arrierePlan().execute(() -> {
            boolean retoursLa;
            try {
                retoursLa = this.depot.annuler(ecrite.shopId(), ecrite.retourId(), e.panneau(), "coffre-change");
            } catch (Exception ex) {
                resteVerrouille(ecrite, cles, "pas défait", ex);
                return;
            }
            if (!retoursLa) {
                this.plugin.getLogger().warning("Reprise ChestShop : les objets à récupérer du shop " + ecrite.shopId()
                        + " avaient déjà été rendus, coffre à vérifier en " + e.bloc());
            }
            this.plugin.surLeFilDuServeur(() -> {
                remettre(pancartes);
                deverrouiller(cles);
                this.comptes.get(DepotMigration.Etat.ECHEC).incrementAndGet();
                this.defaites.incrementAndGet();
                this.enVol.decrementAndGet();
                this.plugin.getLogger().warning("Reprise ChestShop : le coffre en " + e.bloc() + " a bougé pendant sa reprise, "
                        + "elle est défaite (réessayée à la fin)");
            });
        });
    }

    /** Erreur de base entre les deux étapes : rien n'est ouvert, le coffre reste verrouillé, le démarrage suivant décide. */
    private void resteVerrouille(DepotMigration.Ecrite ecrite, List<CleBloc> cles, String quoi, Exception ex) {
        this.plugin.getLogger().log(Level.SEVERE, "Reprise ChestShop : shop " + ecrite.shopId() + " " + quoi
                + ", coffre verrouillé jusqu'au prochain démarrage", ex);
        this.plugin.surLeFilDuServeur(() -> {
            this.occupes.removeAll(cles);
            lacherChunks(cles);
            this.comptes.get(DepotMigration.Etat.ECRIT).incrementAndGet();
            this.enVol.decrementAndGet();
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
        List<CleBloc> lieux = new ArrayList<>();
        CleBloc lieu;
        while ((lieu = this.finies.poll()) != null) {
            lieux.add(lieu);
        }
        Reprise.enregistrerLeMonde(this.plugin, this.depot, lieux);
        if (this.defaites.get() > 0 && !this.secondePasse) {
            // coffres qui ont bougé pendant leur reprise : leurs pancartes sont remises, un second passage les reprend
            this.secondePasse = true;
            this.plugin.getLogger().info("Reprise ChestShop : " + this.defaites.get() + " reprises défaites, second passage dans "
                    + DELAI_SECONDE_PASSE_TICKS / 20 + " s");
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> lancer(this.plugin.getServer().getConsoleSender()),
                    DELAI_SECONDE_PASSE_TICKS);
            return;
        }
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

    private void deverrouiller(List<CleBloc> cles) {
        this.plugin.verrous().lever(cles);
        this.occupes.removeAll(cles);
        lacherChunks(cles);
    }

    /** Les chunks autour de ces blocs restent chargés jusqu'à lacherChunks (ce qui tient contre eux y est peut-être). */
    private void tenirChunks(List<CleBloc> cles) {
        for (CleBloc cle : cles) {
            for (Positions.Chunk chunk : Positions.chunksAutour(cle.monde(), cle.x(), cle.z())) {
                this.chunksTenus.merge(chunk, 1, Integer::sum);
            }
        }
    }

    private void lacherChunks(List<CleBloc> cles) {
        for (CleBloc cle : cles) {
            for (Positions.Chunk chunk : Positions.chunksAutour(cle.monde(), cle.x(), cle.z())) {
                this.chunksTenus.computeIfPresent(chunk, (c, n) -> n > 1 ? n - 1 : null);
            }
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
