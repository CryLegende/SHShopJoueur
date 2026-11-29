package org.Cry_Legende.sHShopJoueur.annuaire;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * L'index du marché : une ligne par objet (tous les shops de la même identité regroupés), avec le meilleur prix à
 * l'unité de chaque côté parmi les shops ouverts, le nombre de shops, et les achats des 7 derniers jours. Classé du plus
 * acheté au moins acheté, puis par nombre de shops ouverts.
 */
public final class Marche {

    /** Ce qu'un shop propose ; « ouverte » : le côté peut échanger maintenant (stock, place, argent, pas en pause). */
    public record Offre(long shopId, String identite, int lot, long prixVente, long prixRachat, boolean venteOuverte,
                        boolean rachatOuvert) {
    }

    /** Achats (échanges) et objets achetés aux shops sur 7 jours, pour une identité. */
    public record Stat(int achats, long objets) {
    }

    /** Une ligne de la liste ; meilleureVente / meilleurRachat : numéro du shop, ou null si aucun shop ouvert. */
    public record Ligne(String identite, Long meilleureVente, Long meilleurRachat, int shopsVente, int shopsRachat, int achats,
                        long objets, List<Long> shops) {
    }

    private Marche() {
    }

    public static List<Ligne> classer(Collection<Offre> offres, Map<String, Stat> stats) {
        Map<String, List<Offre>> parIdentite = new LinkedHashMap<>();
        for (Offre o : offres) {
            parIdentite.computeIfAbsent(o.identite(), k -> new ArrayList<>()).add(o);
        }
        List<Ligne> lignes = new ArrayList<>();
        for (Map.Entry<String, List<Offre>> groupe : parIdentite.entrySet()) {
            Offre vente = null;
            Offre rachat = null;
            int shopsVente = 0;
            int shopsRachat = 0;
            List<Long> shops = new ArrayList<>();
            for (Offre o : groupe.getValue()) {
                shops.add(o.shopId());
                if (o.prixVente() >= 0 && o.venteOuverte()) {
                    shopsVente++;
                    // a/la < b/lb sans division : a × lb < b × la
                    if (vente == null || o.prixVente() * vente.lot() < vente.prixVente() * o.lot()) {
                        vente = o;
                    }
                }
                if (o.prixRachat() >= 0 && o.rachatOuvert()) {
                    shopsRachat++;
                    if (rachat == null || o.prixRachat() * rachat.lot() > rachat.prixRachat() * o.lot()) {
                        rachat = o;
                    }
                }
            }
            Stat stat = stats.getOrDefault(groupe.getKey(), new Stat(0, 0));
            lignes.add(new Ligne(groupe.getKey(), vente == null ? null : vente.shopId(), rachat == null ? null : rachat.shopId(),
                    shopsVente, shopsRachat, stat.achats(), stat.objets(), List.copyOf(shops)));
        }
        lignes.sort(Comparator.comparingInt(Ligne::achats).reversed()
                .thenComparing(Comparator.comparingInt((Ligne l) -> l.shopsVente() + l.shopsRachat()).reversed())
                .thenComparing(Ligne::identite));
        return lignes;
    }
}
