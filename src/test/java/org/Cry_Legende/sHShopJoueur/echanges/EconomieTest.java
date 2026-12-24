package org.Cry_Legende.sHShopJoueur.echanges;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EconomieTest {

    private static final Logger MUET = Logger.getAnonymousLogger();

    static {
        MUET.setUseParentHandlers(false);
    }

    /** Un porte-monnaie factice : plafond d'argent, et panne avant ou après avoir bougé l'argent. */
    private static final class Banque {
        double solde;
        double plafond = Double.MAX_VALUE;
        boolean panneAvant;
        boolean panneApres;

        Economy vault() {
            return (Economy) Proxy.newProxyInstance(EconomieTest.class.getClassLoader(), new Class<?>[]{Economy.class}, (p, m, a) -> switch (m.getName()) {
                case "getBalance" -> this.solde;
                case "withdrawPlayer" -> bouger(-(double) a[1]);
                case "depositPlayer" -> bouger((double) a[1]);
                default -> throw new UnsupportedOperationException(m.getName());
            });
        }

        private EconomyResponse bouger(double montant) {
            if (this.panneAvant) {
                throw new IllegalStateException("économie en panne");
            }
            if (this.solde + montant > this.plafond) {
                return new EconomyResponse(0, this.solde, EconomyResponse.ResponseType.FAILURE, "plafond d'argent");
            }
            this.solde += montant;
            if (this.panneApres) {
                throw new IllegalStateException("économie en panne");
            }
            return new EconomyResponse(montant, this.solde, EconomyResponse.ResponseType.SUCCESS, null);
        }
    }

    private static final OfflinePlayer JOUEUR = (OfflinePlayer) Proxy.newProxyInstance(EconomieTest.class.getClassLoader(),
            new Class<?>[]{OfflinePlayer.class}, (p, m, a) -> m.getName().equals("getName") ? "Testeur" : null);

    @Test
    void centimesVersMontant() {
        assertEquals(1500.25, Economie.versMontant(150_025));
        assertEquals(0.01, Economie.versMontant(1));
        assertEquals(0.0, Economie.versMontant(0));
    }

    @Test
    void montantVersCentimesArrondiVersLeBas() {
        assertEquals(150_025, Economie.versCentimes(1500.25));
        assertEquals(30, Economie.versCentimes(0.1 + 0.2));
        assertEquals(99, Economie.versCentimes(0.999));
        assertEquals(0, Economie.versCentimes(-5));
    }

    @Test
    void grandsSoldes() {
        assertEquals(88_300_000_000L, Economie.versCentimes(883_000_000.0));
        assertEquals(883_000_000.0, Economie.versMontant(88_300_000_000L));
    }

    /** Un solde immense ou infini (erreur d'une commande du staff) se borne au lieu de couper tous les shops de l'île. */
    @Test
    void unSoldeImmenseSeBorne() {
        assertEquals(Economie.SOLDE_MAX, Economie.versCentimes(1e30));
        assertEquals(Economie.SOLDE_MAX, Economie.versCentimes(Double.POSITIVE_INFINITY));
        assertEquals(Economie.SOLDE_MAX, Economie.versCentimes(new java.math.BigDecimal("1e40")));
        assertEquals(0, Economie.versCentimes(Double.NaN));
        assertTrue(Economie.SOLDE_MAX < Long.MAX_VALUE, "un prix hors de portée ne se paie jamais");
    }

    /** Le fournisseur d'argent peut démarrer après ce plugin. */
    @Test
    void leFournisseurPeutArriverApres() {
        Economy[] fournisseur = {null};
        Economie economie = new Economie(() -> fournisseur[0], MUET);
        assertFalse(economie.disponible());
        assertFalse(economie.deposer(JOUEUR, 100));
        Banque banque = new Banque();
        fournisseur[0] = banque.vault();
        assertTrue(economie.disponible());
        assertTrue(economie.deposer(JOUEUR, 100));
        assertEquals(100, economie.solde(JOUEUR));
    }

    @Test
    void unVersementRefuseEstDit() {
        Banque banque = new Banque();
        banque.solde = 1000;
        banque.plafond = 1000;
        Economie economie = new Economie(banque::vault, MUET);
        assertFalse(economie.deposer(JOUEUR, 1));
        assertEquals(100_000, economie.solde(JOUEUR));
    }

    @Test
    void uneEconomieEnPanneDitCeQuiABouge() {
        Banque banque = new Banque();
        banque.solde = 50;
        Economie economie = new Economie(banque::vault, MUET);
        banque.panneAvant = true;
        assertFalse(economie.deposer(JOUEUR, 1_000));
        assertFalse(economie.retirer(JOUEUR, 1_000));
        assertEquals(5_000, economie.solde(JOUEUR));
        banque.panneAvant = false;
        banque.panneApres = true;
        assertTrue(economie.deposer(JOUEUR, 1_000));
        assertTrue(economie.retirer(JOUEUR, 2_000));
        assertEquals(4_000, economie.solde(JOUEUR));
    }

    @Test
    void onNeRetireJamaisPlusQueLeSolde() {
        Banque banque = new Banque();
        banque.solde = 9.99;
        Economie economie = new Economie(banque::vault, MUET);
        assertFalse(economie.retirer(JOUEUR, 1_000));
        assertTrue(economie.retirer(JOUEUR, 999));
        assertEquals(0, economie.solde(JOUEUR));
    }
}
