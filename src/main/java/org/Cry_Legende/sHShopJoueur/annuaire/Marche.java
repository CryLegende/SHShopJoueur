package org.Cry_Legende.sHShopJoueur.annuaire;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * L'index du marché : une ligne par objet (tous les shops de la même identité regroupés), avec le meilleur prix à
 * l'unité de chaque côté parmi les shops ouverts, le nombre de shops, et l'activité des 30 derniers jours. Classé par
 * nombre de joueurs différents qui ont acheté ou vendu cet objet aux shops (un même joueur ne compte qu'une fois, ses
 * propres shops exclus), puis par nombre d'échanges, puis par nombre de shops ouverts, puis par nom.
 */
public final class Marche {

    /** Ce qu'un shop propose ; « ouverte » : le côté peut échanger maintenant (stock, place, argent, pas en pause). */
    public record Offre(long shopId, String identite, int lot, long prixVente, long prixRachat, boolean venteOuverte,
                        boolean rachatOuvert) {
    }

    /** Activité d'une identité sur 30 jours : joueurs différents qui ont échangé avec un shop, et nombre d'échanges. */
    public record Stat(int joueurs, int echanges) {

        public static final Stat AUCUNE = new Stat(0, 0);
    }

    /** Une ligne de la liste ; meilleureVente / meilleurRachat : numéro du shop, ou null si aucun shop ouvert. */
    public record Ligne(String identite, Long meilleureVente, Long meilleurRachat, int shopsVente, int shopsRachat, int joueurs,
                        int echanges, List<Long> shops) {

        /** Au moins un shop peut vendre ou racheter cet objet maintenant. */
        public boolean ouverte() {
            return this.meilleureVente != null || this.meilleurRachat != null;
        }
    }

    private Marche() {
    }

    /** « nom » : le nom de l'objet tel que le joueur le lit (départage les objets à égalité). */
    public static List<Ligne> classer(Collection<Offre> offres, Map<String, Stat> stats, Function<String, String> nom) {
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
            Stat stat = stats.getOrDefault(groupe.getKey(), Stat.AUCUNE);
            lignes.add(new Ligne(groupe.getKey(), vente == null ? null : vente.shopId(), rachat == null ? null : rachat.shopId(),
                    shopsVente, shopsRachat, stat.joueurs(), stat.echanges(), List.copyOf(shops)));
        }
        Collator collateur = Collator.getInstance(Locale.FRENCH);
        collateur.setStrength(Collator.PRIMARY);
        Map<String, String> noms = new HashMap<>();
        lignes.sort(Comparator.comparingInt(Ligne::joueurs).reversed()
                .thenComparing(Comparator.comparingInt(Ligne::echanges).reversed())
                .thenComparing(Comparator.comparingInt((Ligne l) -> l.shopsVente() + l.shopsRachat()).reversed())
                .thenComparing((Ligne l) -> noms.computeIfAbsent(l.identite(), nom), collateur)
                .thenComparing(Ligne::identite));
        return lignes;
    }
}
