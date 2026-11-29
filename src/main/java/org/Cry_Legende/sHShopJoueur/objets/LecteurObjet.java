package org.Cry_Legende.sHShopJoueur.objets;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lit un objet du jeu sous forme d'arbre (JSON du serveur) et le confie au moteur d'identité. Les dernières lectures
 * sont gardées en mémoire : un même exemplaire revient souvent (stock, menus, entonnoirs).
 */
public final class LecteurObjet {

    private static final int TAILLE_MEMOIRE = 512;

    private volatile MoteurIdentite moteur;
    private final Map<ItemStack, Identite> memoire = new LinkedHashMap<>(TAILLE_MEMOIRE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ItemStack, Identite> plusAncienne) {
            return size() > TAILLE_MEMOIRE;
        }
    };

    private final Map<ItemStack, String> exactes = new LinkedHashMap<>(TAILLE_MEMOIRE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ItemStack, String> plusAncienne) {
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

    public FaitsObjet faits(ItemStack objet) {
        return FaitsObjet.depuis(Bukkit.getUnsafe().serializeItemAsJson(objet.asOne()));
    }

    /** Identité d'un objet (sa quantité ne compte pas). */
    public Identite identite(ItemStack objet) {
        ItemStack un = objet.asOne();
        synchronized (this.memoire) {
            Identite connue = this.memoire.get(un);
            if (connue != null) {
                return connue;
            }
        }
        Identite calculee = this.moteur.identifier(faits(un));
        synchronized (this.memoire) {
            this.memoire.put(un, calculee);
        }
        return calculee;
    }

    /** Clé des objets qui s'empilent ensemble (identiques, quantité mise à part). */
    public String exacte(ItemStack objet) {
        ItemStack un = objet.asOne();
        synchronized (this.exactes) {
            String connue = this.exactes.get(un);
            if (connue != null) {
                return connue;
            }
        }
        String calculee = faits(un).empreinte(java.util.Set.of());
        synchronized (this.exactes) {
            this.exactes.put(un, calculee);
        }
        return calculee;
    }
}
