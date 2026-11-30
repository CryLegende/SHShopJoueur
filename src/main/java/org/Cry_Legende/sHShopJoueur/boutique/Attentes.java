package org.Cry_Legende.sHShopJoueur.boutique;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les Coffres boutique posés pas encore réglés, par place et par chunk : leur étiquette part avec le chunk, comme celle
 * d'un shop. Lu et changé depuis plusieurs fils (régions), d'où les tables concurrentes.
 */
public final class Attentes {

    private final Map<CleBloc, Attente> parBloc = new ConcurrentHashMap<>();
    private final Map<CleChunk, Set<CleBloc>> parChunk = new ConcurrentHashMap<>();

    public void ajouter(Attente attente) {
        this.parBloc.put(attente.bloc(), attente);
        this.parChunk.computeIfAbsent(chunk(attente.bloc()), c -> ConcurrentHashMap.newKeySet()).add(attente.bloc());
    }

    public Optional<Attente> retirer(CleBloc bloc) {
        Attente attente = this.parBloc.remove(bloc);
        if (attente != null) {
            this.parChunk.computeIfPresent(chunk(bloc), (c, blocs) -> {
                blocs.remove(bloc);
                return blocs.isEmpty() ? null : blocs;
            });
        }
        return Optional.ofNullable(attente);
    }

    public Optional<Attente> a(CleBloc bloc) {
        return Optional.ofNullable(this.parBloc.get(bloc));
    }

    public List<Attente> dansChunk(CleChunk chunk) {
        Set<CleBloc> blocs = this.parChunk.get(chunk);
        return blocs == null ? List.of() : blocs.stream().map(this.parBloc::get).filter(a -> a != null).toList();
    }

    public Collection<Attente> toutes() {
        return List.copyOf(this.parBloc.values());
    }

    private static CleChunk chunk(CleBloc bloc) {
        return new CleChunk(bloc.monde(), bloc.x() >> 4, bloc.z() >> 4);
    }
}
