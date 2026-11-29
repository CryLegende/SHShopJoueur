package org.Cry_Legende.sHShopJoueur.boutique;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tous les shops du serveur en mémoire, retrouvés par numéro, par bloc (les deux moitiés d'un coffre double), par
 * chunk, par propriétaire et par identité d'objet. Sûr depuis plusieurs fils à la fois.
 */
public final class Registre {

    private final ConcurrentHashMap<Long, Shop> parId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CleBloc, Shop> parBloc = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CleChunk, Set<Shop>> parChunk = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Set<Shop>> parProprietaire = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<Shop>> parIdentite = new ConcurrentHashMap<>();

    public void ajouter(Shop shop) {
        this.parId.put(shop.id(), shop);
        for (CleBloc bloc : blocs(shop)) {
            this.parBloc.put(bloc, shop);
            ensemble(this.parChunk, bloc.chunk()).add(shop);
        }
        ensemble(this.parProprietaire, shop.proprietaire()).add(shop);
        ensemble(this.parIdentite, shop.identite()).add(shop);
    }

    public void retirer(Shop shop) {
        this.parId.remove(shop.id());
        for (CleBloc bloc : blocs(shop)) {
            this.parBloc.remove(bloc, shop);
            enlever(this.parChunk, bloc.chunk(), shop);
        }
        enlever(this.parProprietaire, shop.proprietaire(), shop);
        enlever(this.parIdentite, shop.identite(), shop);
    }

    public void changerProprietaire(Shop shop, UUID nouveau) {
        synchronized (shop) {
            enlever(this.parProprietaire, shop.proprietaire(), shop);
            shop.proprietaire(nouveau);
            ensemble(this.parProprietaire, nouveau).add(shop);
        }
    }

    public void changerIdentite(Shop shop, String nouvelle) {
        synchronized (shop) {
            enlever(this.parIdentite, shop.identite(), shop);
            shop.identite(nouvelle);
            ensemble(this.parIdentite, nouvelle).add(shop);
        }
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

    public List<Shop> deProprietaire(UUID proprietaire) {
        Set<Shop> shops = this.parProprietaire.get(proprietaire);
        return shops == null ? List.of() : List.copyOf(shops);
    }

    public List<Shop> parIdentite(String identite) {
        Set<Shop> shops = this.parIdentite.get(identite);
        return shops == null ? List.of() : List.copyOf(shops);
    }

    public Collection<Shop> tous() {
        return List.copyOf(this.parId.values());
    }

    private static List<CleBloc> blocs(Shop shop) {
        return shop.bloc2() == null ? List.of(shop.bloc()) : List.of(shop.bloc(), shop.bloc2());
    }

    private static <K> Set<Shop> ensemble(ConcurrentHashMap<K, Set<Shop>> index, K cle) {
        return index.computeIfAbsent(cle, k -> ConcurrentHashMap.newKeySet());
    }

    private static <K> void enlever(ConcurrentHashMap<K, Set<Shop>> index, K cle, Shop shop) {
        index.computeIfPresent(cle, (k, shops) -> {
            shops.remove(shop);
            return shops.isEmpty() ? null : shops;
        });
    }
}
