package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Tous les shops du serveur en mémoire, retrouvés par numéro, par bloc (les deux moitiés d'un coffre double), par
 * chunk, par propriétaire et par identité d'objet. Sûr depuis plusieurs fils à la fois : chaque index se modifie par
 * une opération atomique sur sa clé, et un shop retiré ne peut plus revenir dans un index. Les shops modifiés depuis
 * le dernier enregistrement sont notés à part : l'écriture régulière ne parcourt qu'eux.
 */
public final class Registre {

    private final ConcurrentHashMap<Long, Shop> parId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CleBloc, Shop> parBloc = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CleChunk, Set<Shop>> parChunk = new ConcurrentHashMap<>();
    /** Les mêmes chunks, monde par monde (un par nom, gardé même vide), et les mondes déjà demandés par leur UID. */
    private final ConcurrentHashMap<String, ChunksDuMonde> chunksParMonde = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ChunksDuMonde> chunksParUid = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Set<Shop>> parProprietaire = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<Shop>> parIdentite = new ConcurrentHashMap<>();
    /** Numéros des shops marqués « à enregistrer » depuis le dernier passage de l'écriture. */
    private final Set<Long> aEnregistrer = ConcurrentHashMap.newKeySet();

    /**
     * Ajoute un shop. Refuse (rend false, rien n'est ajouté) si l'un de ses blocs appartient déjà à un autre shop, par
     * exemple deux anciens shops à pancarte posés sur les deux moitiés d'un même coffre double.
     */
    public boolean ajouter(Shop shop) {
        synchronized (shop) {
            if (shop.retire()) {
                return false;
            }
            List<CleBloc> pris = new ArrayList<>();
            for (CleBloc bloc : blocs(shop)) {
                Shop present = this.parBloc.putIfAbsent(bloc, shop);
                if (present != null && present != shop) {
                    for (CleBloc annule : pris) {
                        this.parBloc.remove(annule, shop);
                    }
                    return false;
                }
                pris.add(bloc);
            }
            this.parId.put(shop.id(), shop);
            for (CleBloc bloc : blocs(shop)) {
                CleChunk chunk = bloc.chunk();
                inserer(this.parChunk, chunk, shop);
                suivre(chunk);
            }
            inserer(this.parProprietaire, shop.proprietaire(), shop);
            inserer(this.parIdentite, shop.identite(), shop);
            // un shop déjà modifié avant d'entrer (création, reprise) part au prochain enregistrement
            shop.noterDans(this.aEnregistrer);
            return true;
        }
    }

    /** Retire un shop de tous les index ; il est marqué retiré et ne peut plus y revenir. */
    public void retirer(Shop shop) {
        synchronized (shop) {
            shop.marquerRetire();
            this.parId.remove(shop.id(), shop);
            for (CleBloc bloc : blocs(shop)) {
                this.parBloc.remove(bloc, shop);
                CleChunk chunk = bloc.chunk();
                enlever(this.parChunk, chunk, shop);
                suivre(chunk);
            }
            enlever(this.parProprietaire, shop.proprietaire(), shop);
            enlever(this.parIdentite, shop.identite(), shop);
        }
    }

    public void changerIdentite(Shop shop, String nouvelle) {
        synchronized (shop) {
            if (shop.retire()) {
                return;
            }
            enlever(this.parIdentite, shop.identite(), shop);
            shop.identite(nouvelle);
            inserer(this.parIdentite, nouvelle, shop);
        }
    }

    /**
     * Recalcule l'identité de chaque shop depuis son objet (nouvelles règles d'objets.yml, mise à jour du jeu) ;
     * « calcul » rend null quand l'objet est illisible, l'identité enregistrée reste alors. Rend le nombre de changements.
     */
    public int recalculerIdentites(Function<Shop, String> calcul) {
        int changes = 0;
        for (Shop shop : tous()) {
            String nouvelle = calcul.apply(shop);
            if (nouvelle != null && !nouvelle.equals(shop.identite())) {
                changerIdentite(shop, nouvelle);
                changes++;
            }
        }
        return changes;
    }

    public Optional<Shop> parId(long id) {
        return Optional.ofNullable(this.parId.get(id));
    }

    public Optional<Shop> parBloc(CleBloc bloc) {
        return Optional.ofNullable(this.parBloc.get(bloc));
    }

    public Collection<Shop> dansChunk(CleChunk chunk) {
        Set<Shop> shops = this.parChunk.get(chunk);
        return shops == null ? List.of() : List.copyOf(shops);
    }

    /**
     * Les chunks à shops de ce monde (évènements fréquents : entonnoirs, visée). Le monde se retrouve par son UID : son nom
     * n'est lu que la première fois.
     */
    public ChunksDuMonde chunksDe(World monde) {
        ChunksDuMonde chunks = this.chunksParUid.get(monde.getUID());
        return chunks != null ? chunks : this.chunksParUid.computeIfAbsent(monde.getUID(), uid -> chunksDe(monde.getName()));
    }

    private ChunksDuMonde chunksDe(String monde) {
        return this.chunksParMonde.computeIfAbsent(monde, nom -> new ChunksDuMonde());
    }

    /** Un shop vient d'entrer dans ce chunk ou d'en sortir : ChunksDuMonde suit parChunk, relu sous son verrou. */
    private void suivre(CleChunk chunk) {
        ChunksDuMonde chunks = chunksDe(chunk.monde());
        synchronized (chunks) {
            chunks.noter(chunk.x(), chunk.z(), this.parChunk.containsKey(chunk));
        }
    }

    /** Les chunks qui portent au moins un shop. */
    public List<CleChunk> chunks() {
        return List.copyOf(this.parChunk.keySet());
    }

    /**
     * Les shops modifiés depuis le dernier appel (ceux du registre seulement), pour l'écriture régulière : un shop modifié
     * de nouveau pendant ce temps revient au passage suivant.
     */
    public List<Shop> aEnregistrer() {
        if (this.aEnregistrer.isEmpty()) {
            return List.of();
        }
        List<Shop> shops = new ArrayList<>();
        for (java.util.Iterator<Long> it = this.aEnregistrer.iterator(); it.hasNext(); ) {
            Long id = it.next();
            it.remove();
            Shop shop = this.parId.get(id);
            if (shop != null) {
                shops.add(shop);
            }
        }
        return shops;
    }

    public List<Shop> deProprietaire(UUID proprietaire) {
        Set<Shop> shops = this.parProprietaire.get(proprietaire);
        return shops == null ? List.of() : List.copyOf(shops);
    }

    /** Les shops de cette île (shops des joueurs posés dessus). */
    public List<Shop> deIle(UUID ile) {
        List<Shop> shops = new java.util.ArrayList<>();
        pourChaque(shop -> {
            if (ile.equals(shop.ile())) {
                shops.add(shop);
            }
        });
        return shops;
    }

    public List<Shop> parIdentite(String identite) {
        Set<Shop> shops = this.parIdentite.get(identite);
        return shops == null ? List.of() : List.copyOf(shops);
    }

    /** Nombre de shops, sans copie. */
    public int taille() {
        return this.parId.size();
    }

    public Collection<Shop> tous() {
        return List.copyOf(this.parId.values());
    }

    /** Parcourt les shops sans les copier : lecture seule, sûr depuis plusieurs fils (un shop ajouté pendant le parcours peut manquer). */
    public void pourChaque(Consumer<Shop> action) {
        this.parId.values().forEach(action);
    }

    private static List<CleBloc> blocs(Shop shop) {
        return shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
    }

    /** Ajout atomique : l'ensemble ne peut pas être enlevé de l'index entre sa lecture et l'ajout. */
    private static <K> void inserer(ConcurrentHashMap<K, Set<Shop>> index, K cle, Shop shop) {
        index.compute(cle, (k, shops) -> {
            Set<Shop> ensemble = shops == null ? ConcurrentHashMap.newKeySet() : shops;
            ensemble.add(shop);
            return ensemble;
        });
    }

    private static <K> void enlever(ConcurrentHashMap<K, Set<Shop>> index, K cle, Shop shop) {
        index.computeIfPresent(cle, (k, shops) -> {
            shops.remove(shop);
            return shops.isEmpty() ? null : shops;
        });
    }
}
