package org.Cry_Legende.sHShopJoueur.echanges;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.Cry_Legende.sHShopJoueur.echanges.CalculEchange.Raison;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalculEchangeTest {

    static final long ILLIMITE = Long.MAX_VALUE;

    /** 64 terre vendues 1 000 SHCoins le lot, rachetées 500. */
    static Shop terre() {
        return new Shop(1, UUID.randomUUID(), new CleBloc("w", 0, 64, 0), null, BlockFace.NORTH, new byte[]{1}, "terre",
                64, 100_000, 50_000, 3, false, false, false, Shop.Type.JOUEUR, 0, 0);
    }

    /**
     * Tout s'échange à l'unité : le client demande un nombre d'objets, le prix suit le prix du shop au prorata (un shop
     * repris d'une pancarte « 64 pour 1 000 » garde son prix exact : 64 objets coûtent 1 000, 1 objet 15,63).
     */
    @Test
    void achatALUnite() {
        CalculEchange.Decision un = CalculEchange.achatObjets(terre(), 1, 1000, 1000, ILLIMITE);
        assertTrue(un.ok());
        assertEquals(1, un.objets());
        assertEquals(1_563, un.prix());
        CalculEchange.Decision pile = CalculEchange.achatObjets(terre(), 64, 1000, 1000, ILLIMITE);
        assertEquals(64, pile.objets());
        assertEquals(100_000, pile.prix());
        CalculEchange.Decision sept = CalculEchange.achatObjets(terre(), 7, 1000, 1000, ILLIMITE);
        assertEquals(7, sept.objets());
        assertEquals(10_938, sept.prix());
    }

    @Test
    void achatALUniteLimiteParLeStockLaPlaceEtLArgent() {
        assertEquals(10, CalculEchange.achatObjets(terre(), 64, 10, 1000, ILLIMITE).objets());
        assertEquals(32, CalculEchange.achatObjets(terre(), 64, 1000, 32, ILLIMITE).objets());
        assertEquals(6, CalculEchange.achatObjets(terre(), 64, 1000, 1000, 10_000).objets());
        assertEquals(Raison.RUPTURE, CalculEchange.achatObjets(terre(), 1, 0, 1000, ILLIMITE).raison());
        assertEquals(Raison.ARGENT_CLIENT, CalculEchange.achatObjets(terre(), 1, 1000, 1000, 1_000).raison());
        assertEquals(Raison.QUANTITE_INVALIDE, CalculEchange.achatObjets(terre(), 0, 1000, 1000, ILLIMITE).raison());
    }

    @Test
    void venteALUnite() {
        CalculEchange.Decision un = CalculEchange.venteObjets(terre(), 1, 200, 1000, ILLIMITE);
        assertTrue(un.ok());
        assertEquals(1, un.objets());
        assertEquals(781, un.prix());
        CalculEchange.Decision pile = CalculEchange.venteObjets(terre(), 64, 200, 1000, ILLIMITE);
        assertEquals(64, pile.objets());
        assertEquals(50_000, pile.prix());
        assertEquals(20, CalculEchange.venteObjets(terre(), 64, 200, 20, ILLIMITE).objets());
        assertEquals(Raison.OBJETS_MANQUANTS, CalculEchange.venteObjets(terre(), 1, 0, 1000, ILLIMITE).raison());
    }

    /** Ce que le shop rachète encore se compte à l'unité, quel que soit le lot repris de la pancarte. */
    @Test
    void rachatsPossiblesALUnite() {
        assertEquals(20, CalculEchange.rachatsPossibles(terre(), 20, ILLIMITE));
        assertEquals(12, CalculEchange.rachatsPossibles(terre(), 1000, 10_000));
    }

    /** Un shop qui rachète très cher : l'étiquette se calcule encore, et la banque de l'île reste la limite. */
    @Test
    void unRachatTresCherSeCompteEncore() {
        Shop shop = terre();
        shop.prix(1, -1, 100_000_000_000_000L);
        CalculEchange.Rachats rachats = CalculEchange.rachats(shop, 17_280, 250_000_000_000_000L);
        assertEquals(2, rachats.objets());
        assertEquals(Raison.ARGENT_PROPRIETAIRE, rachats.cause());
        assertEquals(0, CalculEchange.rachats(shop, 17_280, 0).objets());
    }

    @Test
    void achatDUnLotComplet() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 1, 1000, 1000, ILLIMITE, true);
        assertTrue(d.ok());
        assertEquals(64, d.objets());
        assertEquals(100_000, d.prix());
    }

    @Test
    void achatDePlusieursLots() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 5, 1000, 1000, ILLIMITE, true);
        assertEquals(320, d.objets());
        assertEquals(500_000, d.prix());
    }

    @Test
    void achatPartielLimiteParLeStock() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 1, 10, 1000, ILLIMITE, true);
        assertTrue(d.ok());
        assertEquals(10, d.objets());
        assertEquals(15_625, d.prix());
    }

    @Test
    void achatPartielLimiteParLaPlaceDuClient() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 1, 1000, 32, ILLIMITE, true);
        assertEquals(32, d.objets());
        assertEquals(50_000, d.prix());
    }

    @Test
    void achatPartielLimiteParLArgentDuClient() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 1, 1000, 1000, 50_000, true);
        assertEquals(32, d.objets());
        assertEquals(50_000, d.prix());
    }

    @Test
    void achatSansPartielRefuseUnLotIncomplet() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 1, 10, 1000, ILLIMITE, false);
        assertFalse(d.ok());
        assertEquals(Raison.RUPTURE, d.raison());
    }

    @Test
    void achatSansPartielGardeLesLotsComplets() {
        CalculEchange.Decision d = CalculEchange.achat(terre(), 3, 150, 1000, ILLIMITE, false);
        assertEquals(128, d.objets());
        assertEquals(200_000, d.prix());
    }

    @Test
    void achatRefusSelonLaRaison() {
        assertEquals(Raison.RUPTURE, CalculEchange.achat(terre(), 1, 0, 1000, ILLIMITE, true).raison());
        assertEquals(Raison.INVENTAIRE_PLEIN, CalculEchange.achat(terre(), 1, 1000, 0, ILLIMITE, true).raison());
        assertEquals(Raison.ARGENT_CLIENT, CalculEchange.achat(terre(), 1, 1000, 1000, 0, true).raison());
        Shop rachatSeul = terre();
        rachatSeul.prix(64, -1, 50_000);
        assertEquals(Raison.NE_VEND_PAS, CalculEchange.achat(rachatSeul, 1, 1000, 1000, ILLIMITE, true).raison());
        Shop enPause = terre();
        enPause.mettreEnPause(true);
        assertEquals(Raison.EN_PAUSE, CalculEchange.achat(enPause, 1, 1000, 1000, ILLIMITE, true).raison());
    }

    @Test
    void venteDUnLotComplet() {
        CalculEchange.Decision d = CalculEchange.vente(terre(), 1, 200, 1000, ILLIMITE, true);
        assertTrue(d.ok());
        assertEquals(64, d.objets());
        assertEquals(50_000, d.prix());
    }

    @Test
    void ventePartielleLimiteeParLArgentDuProprietaire() {
        CalculEchange.Decision d = CalculEchange.vente(terre(), 1, 200, 1000, 25_000, true);
        assertEquals(32, d.objets());
        assertEquals(25_000, d.prix());
    }

    @Test
    void ventePartielleLimiteeParLaPlaceDuShop() {
        CalculEchange.Decision d = CalculEchange.vente(terre(), 1, 200, 20, ILLIMITE, true);
        assertEquals(20, d.objets());
        assertEquals(15_625, d.prix());
    }

    @Test
    void venteRefusSelonLaRaison() {
        assertEquals(Raison.OBJETS_MANQUANTS, CalculEchange.vente(terre(), 1, 0, 1000, ILLIMITE, true).raison());
        assertEquals(Raison.PLEIN, CalculEchange.vente(terre(), 1, 200, 0, ILLIMITE, true).raison());
        assertEquals(Raison.ARGENT_PROPRIETAIRE, CalculEchange.vente(terre(), 1, 200, 1000, 0, true).raison());
        Shop venteSeule = terre();
        venteSeule.prix(64, 100_000, -1);
        assertEquals(Raison.NE_RACHETE_PAS, CalculEchange.vente(venteSeule, 1, 200, 1000, ILLIMITE, true).raison());
    }

    @Test
    void ventePartielleRefuseeSansPartiel() {
        CalculEchange.Decision d = CalculEchange.vente(terre(), 1, 63, 1000, ILLIMITE, false);
        assertFalse(d.ok());
        assertEquals(Raison.OBJETS_MANQUANTS, d.raison());
    }

    @Test
    void prixGratuit() {
        Shop gratuit = terre();
        gratuit.prix(1, 0, -1);
        CalculEchange.Decision d = CalculEchange.achat(gratuit, 3, 10, 10, 0, true);
        assertTrue(d.ok());
        assertEquals(3, d.objets());
        assertEquals(0, d.prix());
    }

    @Test
    void lArrondiNeFaitJamaisPayerPlusQueLArgentDisponible() {
        Shop s = terre();
        s.prix(3, 100, -1);
        // 1 objet coûte 33,33 payé 34 centimes ; 2 objets 66,67 payés 67
        CalculEchange.Decision d = CalculEchange.achat(s, 1, 3, 3, 66, true);
        assertEquals(1, d.objets());
        assertEquals(34, d.prix());
    }

    /** Lot de 3 456 objets vendu 10 SHCoins : un objet seul ne doit jamais partir gratuitement. */
    @Test
    void unAchatPartielNEstJamaisGratuit() {
        Shop s = terre();
        s.prix(3_456, 1_000, -1);
        CalculEchange.Decision sansArgent = CalculEchange.achat(s, 1, 3_456, 10_000, 0, true);
        assertFalse(sansArgent.ok());
        assertEquals(Raison.ARGENT_CLIENT, sansArgent.raison());
        // avec 1 centime : 3 objets (0,87 centime, payés 1), pas 4 (1,16 centime, payés 2)
        CalculEchange.Decision unCentime = CalculEchange.achat(s, 1, 3_456, 10_000, 1, true);
        assertTrue(unCentime.ok());
        assertEquals(3, unCentime.objets());
        assertEquals(1, unCentime.prix());
    }

    /** Lot de 64 racheté 0,32 SHCoin : un objet seul ne rapporte rien, il en faut 2 pour toucher 1 centime. */
    @Test
    void uneVentePartielleRapporteAuMoinsUnCentime() {
        Shop s = terre();
        s.prix(64, -1, 32);
        CalculEchange.Decision un = CalculEchange.vente(s, 1, 1, 1000, ILLIMITE, true);
        assertFalse(un.ok());
        assertEquals(Raison.OBJETS_MANQUANTS, un.raison());
        CalculEchange.Decision trois = CalculEchange.vente(s, 1, 3, 1000, ILLIMITE, true);
        assertTrue(trois.ok());
        assertEquals(3, trois.objets());
        assertEquals(1, trois.prix());
        assertEquals(Raison.PLEIN, CalculEchange.vente(s, 1, 3, 1, ILLIMITE, true).raison());
    }

    @Test
    void uneVenteObjetParObjetNeRapportePasPlusQueLeLot() {
        Shop s = terre();
        s.prix(64, -1, 32);
        long total = 0;
        for (int i = 0; i < 32; i++) {
            total += CalculEchange.vente(s, 1, 2, 1000, ILLIMITE, true).prix();
        }
        assertEquals(32, total);
    }

    @Test
    void zeroLotOuMoinsEstRefuse() {
        assertEquals(Raison.QUANTITE_INVALIDE, CalculEchange.achat(terre(), 0, 1000, 1000, ILLIMITE, true).raison());
        assertEquals(Raison.QUANTITE_INVALIDE, CalculEchange.vente(terre(), -1, 1000, 1000, ILLIMITE, true).raison());
    }

    /** Le propriétaire limite ce qu'il rachète : au-delà, le rachat s'arrête (le reste du lot ne passe pas). */
    @Test
    void laLimiteDeRachatArreteLeRachat() {
        Shop shop = terre();
        shop.limiteRachat(100);
        CalculEchange.Decision d = CalculEchange.vente(shop, 5, 1000, 1000, ILLIMITE, true);
        assertTrue(d.ok());
        assertEquals(100, d.objets());
        // sans vente partielle : seulement des lots complets sous la limite
        assertEquals(64, CalculEchange.vente(shop, 5, 1000, 1000, ILLIMITE, false).objets());
        shop.limiteRachat(0);
        assertEquals(Raison.LIMITE, CalculEchange.vente(shop, 1, 1000, 1000, ILLIMITE, true).raison());
        // sans limite
        shop.limiteRachat(-1);
        assertEquals(320, CalculEchange.vente(shop, 5, 1000, 1000, ILLIMITE, true).objets());
    }

    /** Un rachat fait baisser ce qui reste à racheter ; sans limite rien ne change. */
    @Test
    void unRachatConsommeLaLimite() {
        Shop shop = terre();
        shop.limiteRachat(100);
        shop.consommerRachat(64);
        assertEquals(36, shop.limiteRachat());
        shop.consommerRachat(64);
        assertEquals(0, shop.limiteRachat());
        shop.limiteRachat(-1);
        shop.consommerRachat(64);
        assertEquals(-1, shop.limiteRachat());
    }

    /**
     * Ce que le shop peut encore racheter, montré au survol : le plus petit de la limite, de la place du stock et de ce que
     * l'argent du propriétaire paie.
     */
    @Test
    void cequiResteARacheter() {
        Shop shop = terre();
        assertEquals(1000, CalculEchange.rachatsPossibles(shop, 1000, ILLIMITE));
        shop.limiteRachat(100);
        assertEquals(100, CalculEchange.rachatsPossibles(shop, 1000, ILLIMITE));
        assertEquals(40, CalculEchange.rachatsPossibles(shop, 40, ILLIMITE));
        // 500 SHCoins le lot de 64 : 2 000 SHCoins paient 256 objets
        shop.limiteRachat(-1);
        assertEquals(256, CalculEchange.rachatsPossibles(shop, 1000, 200_000));
        assertEquals(0, CalculEchange.rachatsPossibles(shop, 0, ILLIMITE));
        Shop vendSeulement = new Shop(2, UUID.randomUUID(), new CleBloc("w", 1, 64, 0), null, BlockFace.NORTH, new byte[]{1},
                "terre", 64, 100_000, -1, 3, false, false, false, Shop.Type.JOUEUR, 0, 0);
        assertEquals(-1, CalculEchange.rachatsPossibles(vendSeulement, 1000, ILLIMITE));
    }

    /**
     * « Rachète encore 34 » d'un shop sans limite au niveau IV : le survol dit pourquoi (les SHCoins du propriétaire, la
     * place de la réserve ou la limite fixée).
     */
    @Test
    void laRaisonDeCeQuIlRacheteEncore() {
        Shop shop = terre();
        // 500 SHCoins le lot de 64 : 265,63 SHCoins paient 34 objets
        assertEquals(new CalculEchange.Rachats(34, Raison.ARGENT_PROPRIETAIRE), CalculEchange.rachats(shop, 3456, 26_563));
        assertEquals(new CalculEchange.Rachats(34, Raison.PLEIN), CalculEchange.rachats(shop, 34, ILLIMITE));
        shop.limiteRachat(34);
        assertEquals(new CalculEchange.Rachats(34, Raison.LIMITE), CalculEchange.rachats(shop, 3456, ILLIMITE));
        shop.limiteRachat(-1);
        assertEquals(new CalculEchange.Rachats(0, Raison.ARGENT_PROPRIETAIRE), CalculEchange.rachats(shop, 3456, 0));
    }
}
