package org.Cry_Legende.sHShopJoueur.demandes;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Les alertes « Prévenez-moi » en mémoire : quels objets chaque joueur attend, dans l'ordre où il les a demandés. Une alerte
 * posée avant « limite » est trop vieille : elle ne compte plus nulle part. Sûr depuis plusieurs fils.
 */
public final class ListeAlertes {

    /**
     * Un joueur attend un objet. « cle » : l'identité écrite en base ; « identite » : celle d'aujourd'hui (une mise à jour du
     * jeu ou des règles d'objets.yml peut la changer).
     */
    public record Alerte(UUID joueur, String cle, String identite, ItemStack modele, long poseeLe) {
    }

    /** Un objet attendu et par combien de joueurs. */
    public record Demande(String identite, ItemStack modele, int joueurs) {
    }

    public enum Pose { POSEE, DEJA, MAXIMUM }

    private final Map<UUID, Map<String, Alerte>> parJoueur = new HashMap<>();

    /** Ajoute une alerte, sauf si le joueur attend déjà cet objet ou en attend « maximum ». */
    public synchronized Pose poser(Alerte alerte, int maximum, long limite) {
        Map<String, Alerte> siennes = this.parJoueur.computeIfAbsent(alerte.joueur(), k -> new LinkedHashMap<>());
        siennes.values().removeIf(a -> a.poseeLe() < limite);
        if (siennes.containsKey(alerte.identite())) {
            return Pose.DEJA;
        }
        if (siennes.size() >= maximum) {
            return Pose.MAXIMUM;
        }
        siennes.put(alerte.identite(), alerte);
        return Pose.POSEE;
    }

    /** Enlève et rend l'alerte de ce joueur sur cet objet, ou null : une alerte ne se prend qu'une fois. */
    public synchronized Alerte retirer(UUID joueur, String identite) {
        Map<String, Alerte> siennes = this.parJoueur.get(joueur);
        Alerte retiree = siennes == null ? null : siennes.remove(identite);
        if (siennes != null && siennes.isEmpty()) {
            this.parJoueur.remove(joueur);
        }
        return retiree;
    }

    /** Les alertes de ce joueur, de la plus ancienne à la plus récente. */
    public synchronized List<Alerte> duJoueur(UUID joueur, long limite) {
        Map<String, Alerte> siennes = this.parJoueur.get(joueur);
        return siennes == null ? List.of() : siennes.values().stream().filter(a -> a.poseeLe() >= limite).toList();
    }

    public synchronized boolean attend(UUID joueur, String identite, long limite) {
        Map<String, Alerte> siennes = this.parJoueur.get(joueur);
        Alerte alerte = siennes == null ? null : siennes.get(identite);
        return alerte != null && alerte.poseeLe() >= limite;
    }

    /** Les objets attendus, des plus demandés aux moins demandés (à égalité, celui qui attend depuis le plus longtemps). */
    public synchronized List<Demande> demandes(long limite) {
        Map<String, List<Alerte>> parObjet = new HashMap<>();
        for (Map<String, Alerte> siennes : this.parJoueur.values()) {
            for (Alerte a : siennes.values()) {
                if (a.poseeLe() >= limite) {
                    parObjet.computeIfAbsent(a.identite(), k -> new ArrayList<>()).add(a);
                }
            }
        }
        return parObjet.values().stream()
                .sorted(Comparator.<List<Alerte>>comparingInt(List::size).reversed()
                        .thenComparingLong(l -> l.stream().mapToLong(Alerte::poseeLe).min().orElse(0))
                        .thenComparing(l -> l.getFirst().identite()))
                .map(l -> new Demande(l.getFirst().identite(), l.getFirst().modele(), l.size())).toList();
    }

    /** Les alertes lues en base, de la plus ancienne à la plus récente ; celles posées depuis le démarrage restent. */
    public synchronized void charger(Collection<Alerte> lues) {
        for (Alerte a : lues) {
            this.parJoueur.computeIfAbsent(a.joueur(), k -> new LinkedHashMap<>()).putIfAbsent(a.identite(), a);
        }
    }

    /** Règles d'objets relues : chaque alerte reprend l'identité de son objet. */
    public synchronized void reidentifier(Function<Alerte, String> identite) {
        List<Alerte> toutes = this.parJoueur.values().stream().flatMap(m -> m.values().stream()).toList();
        this.parJoueur.clear();
        charger(toutes.stream().map(a -> new Alerte(a.joueur(), a.cle(), identite.apply(a), a.modele(), a.poseeLe())).toList());
    }
}
