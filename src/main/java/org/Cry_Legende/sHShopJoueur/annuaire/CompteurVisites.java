package org.Cry_Legende.sHShopJoueur.annuaire;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Les visites des shops par « Shops joueurs » (arrivée devant le shop après un clic) : le même joueur ne compte
 * qu'une fois par demi-heure pour un shop (allers-retours, clics répétés), les 7 derniers jours et le total. Les menus
 * le lisent sans attendre la base.
 */
public final class CompteurVisites {

    /** Visites des 7 derniers jours et depuis toujours. */
    public record Compte(int semaine, int total) {

        public static final Compte AUCUN = new Compte(0, 0);
    }

    static final long DEMI_HEURE_MS = 30 * 60_000L;
    static final long SEMAINE_MS = 7 * 24 * 3600_000L;

    private final Map<Long, Deque<Long>> recentes = new HashMap<>();
    private final Map<Long, Integer> totaux = new HashMap<>();
    private final Map<String, Long> dernieres = new HashMap<>();

    /** Reprend ce que la base contient (total par shop, dates des visites récentes). */
    public synchronized void charger(Map<Long, Integer> totauxEnBase, Map<Long, ? extends Collection<Long>> recentesEnBase, long maintenant) {
        totauxEnBase.forEach((shop, n) -> this.totaux.merge(shop, n, Integer::sum));
        recentesEnBase.forEach((shop, dates) -> {
            Deque<Long> file = this.recentes.computeIfAbsent(shop, k -> new ArrayDeque<>());
            dates.stream().filter(d -> d > maintenant - SEMAINE_MS).sorted().forEach(file::addLast);
        });
    }

    /** Ce joueur arrive devant ce shop ; true si la visite compte (pas déjà venu dans la demi-heure). */
    public synchronized boolean noter(long shop, UUID visiteur, long maintenant) {
        String cle = shop + ":" + visiteur;
        Long derniere = this.dernieres.get(cle);
        if (derniere != null && maintenant - derniere < DEMI_HEURE_MS) {
            return false;
        }
        this.dernieres.put(cle, maintenant);
        this.recentes.computeIfAbsent(shop, k -> new ArrayDeque<>()).addLast(maintenant);
        this.totaux.merge(shop, 1, Integer::sum);
        if (this.dernieres.size() > 10_000) {
            this.dernieres.values().removeIf(t -> maintenant - t >= DEMI_HEURE_MS);
        }
        return true;
    }

    public synchronized Compte compte(long shop, long maintenant) {
        Deque<Long> file = this.recentes.get(shop);
        if (file != null) {
            while (!file.isEmpty() && file.peekFirst() <= maintenant - SEMAINE_MS) {
                file.pollFirst();
            }
        }
        int semaine = file == null ? 0 : file.size();
        int total = this.totaux.getOrDefault(shop, 0);
        return semaine == 0 && total == 0 ? Compte.AUCUN : new Compte(semaine, total);
    }

    /** Un shop retiré ne garde rien en mémoire. */
    public synchronized void oublier(long shop) {
        this.recentes.remove(shop);
        this.totaux.remove(shop);
        this.dernieres.keySet().removeIf(cle -> cle.startsWith(shop + ":"));
    }
}
