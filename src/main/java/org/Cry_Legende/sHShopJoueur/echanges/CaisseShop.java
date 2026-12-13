package org.Cry_Legende.sHShopJoueur.echanges;

import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.ile.AccesIle;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * La caisse d'un shop : la banque de son île (dépôts et retraits d'administration de SuperiorSkyblock2, faits par ce
 * plugin). Un shop hors d'une île, ou dont l'île a disparu, garde le porte-monnaie de celui qui l'a posé. Une vente que la
 * banque refuse va dans ce porte-monnaie plutôt que de se perdre ; un rachat que la banque ne peut pas payer est refusé.
 */
public final class CaisseShop implements ServiceEchanges.Caisse {

    private final AccesIle acces;
    private final Economie economie;
    private final Server serveur;
    private final Logger logger;

    public CaisseShop(AccesIle acces, Economie economie, Server serveur, Logger logger) {
        this.acces = acces;
        this.economie = economie;
        this.serveur = serveur;
        this.logger = logger;
    }

    private UUID ileAvecBanque(Shop shop) {
        return this.acces != null && this.acces.aUneIle(shop) ? shop.ile() : null;
    }

    private OfflinePlayer poseur(Shop shop) {
        return this.serveur.getOfflinePlayer(shop.proprietaire());
    }

    @Override
    public boolean banque(Shop shop) {
        return ileAvecBanque(shop) != null;
    }

    @Override
    public long solde(Shop shop) {
        UUID ile = ileAvecBanque(shop);
        if (ile == null) {
            return this.economie.solde(poseur(shop));
        }
        try {
            return Math.max(0, this.acces.soldeBanque(ile));
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    @Override
    public ServiceEchanges.Encaisse encaisser(Shop shop, long centimes) {
        UUID ile = ileAvecBanque(shop);
        if (ile == null) {
            return this.economie.deposer(poseur(shop), centimes) ? ServiceEchanges.Encaisse.PORTE_MONNAIE : ServiceEchanges.Encaisse.AUCUN;
        }
        return ServiceEchanges.encaisser(c -> this.acces.deposerBanque(ile, c), c -> this.economie.deposer(poseur(shop), c), centimes,
                this.logger);
    }

    @Override
    public boolean payer(Shop shop, long centimes) {
        if (centimes == 0) {
            return true;
        }
        UUID ile = ileAvecBanque(shop);
        if (ile == null) {
            return this.economie.retirer(poseur(shop), centimes);
        }
        try {
            return this.acces.retirerBanque(ile, centimes);
        } catch (RuntimeException | LinkageError e) {
            this.logger.warning("Banque de l'île du shop " + shop.id() + " indisponible (" + e + ") : rachat refusé.");
            return false;
        }
    }
}
