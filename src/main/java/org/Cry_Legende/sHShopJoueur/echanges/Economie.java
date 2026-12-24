package org.Cry_Legende.sHShopJoueur.echanges;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Argent des échanges, par Vault (EssentialsX sur Opale), en centimes. Un solde se lit arrondi au centime inférieur :
 * on ne compte jamais plus d'argent qu'il n'y en a. Le fournisseur est demandé à Vault à chaque fois : il peut arriver
 * après ce plugin, ou être remplacé.
 */
public final class Economie {

    /**
     * Le plus grand solde compté. Un prix hors de portée vaut {@link Long#MAX_VALUE} (voir
     * {@link org.Cry_Legende.sHShopJoueur.prix.Lots}) : aucun solde ne le paie.
     */
    static final long SOLDE_MAX = Long.MAX_VALUE - 1;

    private final Supplier<Economy> fournisseur;
    private final Logger logger;

    Economie(Supplier<Economy> fournisseur, Logger logger) {
        this.fournisseur = fournisseur;
        this.logger = logger;
    }

    /** L'économie de Vault ; sans Vault ou sans fournisseur, elle est indisponible (tous les échanges refusés). */
    public static Economie depuis(Server serveur, Logger logger) {
        if (serveur.getPluginManager().getPlugin("Vault") == null) {
            return new Economie(() -> null, logger);
        }
        return new Economie(() -> {
            RegisteredServiceProvider<Economy> f = serveur.getServicesManager().getRegistration(Economy.class);
            return f == null ? null : f.getProvider();
        }, logger);
    }

    public boolean disponible() {
        return this.fournisseur.get() != null;
    }

    public long solde(OfflinePlayer joueur) {
        Economy vault = this.fournisseur.get();
        return vault == null ? 0 : versCentimes(vault.getBalance(joueur));
    }

    public boolean retirer(OfflinePlayer joueur, long centimes) {
        if (centimes == 0) {
            return true;
        }
        Economy vault = this.fournisseur.get();
        long avant = vault == null ? 0 : versCentimes(vault.getBalance(joueur));
        if (vault == null || avant < centimes) {
            return false;
        }
        try {
            EconomyResponse reponse = vault.withdrawPlayer(joueur, versMontant(centimes));
            return reponse != null && reponse.transactionSuccess();
        } catch (RuntimeException e) {
            // l'économie a levé : le solde dit si l'argent est parti
            boolean parti = versCentimes(vault.getBalance(joueur)) <= avant - centimes;
            this.logger.log(Level.SEVERE, "Retrait de " + centimes + " centimes à " + joueur.getName() + " en erreur ("
                    + (parti ? "pris quand même" : "rien n'est pris") + ")", e);
            return parti;
        }
    }

    public boolean deposer(OfflinePlayer joueur, long centimes) {
        if (centimes == 0) {
            return true;
        }
        Economy vault = this.fournisseur.get();
        if (vault == null) {
            return false;
        }
        long avant = versCentimes(vault.getBalance(joueur));
        try {
            EconomyResponse reponse = vault.depositPlayer(joueur, versMontant(centimes));
            return reponse != null && reponse.transactionSuccess();
        } catch (RuntimeException e) {
            // l'économie a levé : le solde dit si l'argent est arrivé
            boolean arrive = versCentimes(vault.getBalance(joueur)) >= avant + centimes;
            this.logger.log(Level.SEVERE, "Versement de " + centimes + " centimes à " + joueur.getName() + " en erreur ("
                    + (arrive ? "versé quand même" : "rien n'est versé") + ")", e);
            return arrive;
        }
    }

    static double versMontant(long centimes) {
        return BigDecimal.valueOf(centimes).movePointLeft(2).doubleValue();
    }

    /** Un solde en centimes, entre 0 et {@link #SOLDE_MAX} : un solde immense ou infini se borne, il ne lève rien. */
    static long versCentimes(double montant) {
        if (!(montant > 0)) {
            return 0;
        }
        return Double.isInfinite(montant) ? SOLDE_MAX : versCentimes(BigDecimal.valueOf(montant));
    }

    public static long versCentimes(BigDecimal montant) {
        if (montant.signum() <= 0) {
            return 0;
        }
        BigDecimal centimes = montant.movePointRight(2).setScale(0, RoundingMode.DOWN);
        return centimes.compareTo(BigDecimal.valueOf(SOLDE_MAX)) >= 0 ? SOLDE_MAX : centimes.longValueExact();
    }
}
