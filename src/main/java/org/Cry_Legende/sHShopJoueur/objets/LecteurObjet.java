package org.Cry_Legende.sHShopJoueur.objets;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lit un objet du jeu sous forme d'arbre (JSON du serveur) et le confie au moteur d'identité. Les dernières lectures
 * sont gardées en mémoire : un même exemplaire revient souvent (stock, menus, entonnoirs). Une lecture donne en une
 * fois l'identité et la clé exacte (un seul passage par le JSON du serveur).
 */
public final class LecteurObjet {

    private static final int TAILLE_MEMOIRE = 512;

    /** Identité et clé exacte d'un exemplaire, avec le moteur qui a calculé l'identité. */
    private record Lu(Identite identite, String exacte, MoteurIdentite moteur) {
    }

    private volatile MoteurIdentite moteur;
    private final Map<ItemStack, Lu> memoire = new LinkedHashMap<>(TAILLE_MEMOIRE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ItemStack, Lu> plusAncienne) {
            return size() > TAILLE_MEMOIRE;
        }
    };

    public LecteurObjet(MoteurIdentite moteur) {
        this.moteur = moteur;
    }

    /** Nouvelles règles (rechargement d'objets.yml) : les identités déjà calculées sont oubliées. */
    public void changerMoteur(MoteurIdentite moteur) {
        synchronized (this.memoire) {
            this.moteur = moteur;
            this.memoire.clear();
        }
    }

    public MoteurIdentite moteur() {
        return this.moteur;
    }

    private volatile java.util.function.UnaryOperator<ItemStack> pourReserve = java.util.function.UnaryOperator.identity();

    /** Ce que devient un objet qui entre dans la réserve d'un shop (donné par le plugin au démarrage). */
    public void pourReserve(java.util.function.UnaryOperator<ItemStack> transformation) {
        this.pourReserve = transformation;
    }

    /**
     * L'objet tel qu'il entre dans la réserve d'un shop, à la même quantité : un Coffre boutique y redevient un coffre
     * neuf de son niveau, sans les réglages de son ancien shop (l'acheteur reçoit un coffre vierge).
     */
    public ItemStack pourReserve(ItemStack objet) {
        if (objet == null || objet.isEmpty()) {
            return objet;
        }
        ItemStack transforme = this.pourReserve.apply(objet);
        if (transforme == null || transforme == objet) {
            return objet;
        }
        transforme.setAmount(objet.getAmount());
        return transforme;
    }

    public FaitsObjet faits(ItemStack objet) {
        return FaitsObjet.depuis(Bukkit.getUnsafe().serializeItemAsJson(objet.asOne()));
    }

    /** Identité d'un objet (sa quantité ne compte pas). */
    public Identite identite(ItemStack objet) {
        return lire(objet).identite();
    }

    /** Clé des objets qui s'empilent ensemble (identiques, quantité mise à part). */
    public String exacte(ItemStack objet) {
        return lire(objet).exacte();
    }

    private Lu lire(ItemStack objet) {
        ItemStack un = objet.asOne();
        MoteurIdentite actuel = this.moteur;
        synchronized (this.memoire) {
            Lu connu = this.memoire.get(un);
            if (connu != null && connu.moteur() == actuel) {
                return connu;
            }
        }
        FaitsObjet faits = faits(un);
        // Un objet qui ne s'use jamais n'a pas d'usure qui compte : un reste des anciennes versions du jeu (fève de cacao
        // venue d'un colorant, « dommage 3 ») est le même objet que les autres pour les shops
        FaitsObjet pourIdentite = un.getType().getMaxDurability() == 0 ? faits.sansComposant("minecraft:damage") : faits;
        Lu calcule = new Lu(actuel.identifier(pourIdentite), faits.empreinte(java.util.Set.of()), actuel);
        synchronized (this.memoire) {
            // un rechargement pendant le calcul : l'identité de l'ancien moteur n'est pas gardée
            if (this.moteur == actuel) {
                this.memoire.put(un, calcule);
            }
        }
        return calcule;
    }
}
