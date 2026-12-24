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
    void achatRefusSelonLaRaison() {
        assertEquals(Raison.RUPTURE, CalculEchange.achatObjets(terre(), 64, 0, 1000, ILLIMITE).raison());
        assertEquals(Raison.INVENTAIRE_PLEIN, CalculEchange.achatObjets(terre(), 64, 1000, 0, ILLIMITE).raison());
        assertEquals(Raison.ARGENT_CLIENT, CalculEchange.achatObjets(terre(), 64, 1000, 1000, 0).raison());
        Shop rachatSeul = terre();
        rachatSeul.prix(64, -1, 50_000);
        assertEquals(Raison.NE_VEND_PAS, CalculEchange.achatObjets(rachatSeul, 1, 1000, 1000, ILLIMITE).raison());
        Shop enPause = terre();
        enPause.mettreEnPause(true);
        assertEquals(Raison.EN_PAUSE, CalculEchange.achatObjets(enPause, 1, 1000, 1000, ILLIMITE).raison());
    }

    @Test
    void venteLimiteeParLArgentDuProprietaireEtLaPlaceDuShop() {
        CalculEchange.Decision argent = CalculEchange.venteObjets(terre(), 200, 200, 1000, 25_000);
        assertEquals(32, argent.objets());
        assertEquals(25_000, argent.prix());
        CalculEchange.Decision place = CalculEchange.venteObjets(terre(), 200, 200, 20, ILLIMITE);
        assertEquals(20, place.objets());
        assertEquals(15_625, place.prix());
    }

    @Test
    void venteRefusSelonLaRaison() {
        assertEquals(Raison.OBJETS_MANQUANTS, CalculEchange.venteObjets(terre(), 64, 0, 1000, ILLIMITE).raison());
        assertEquals(Raison.PLEIN, CalculEchange.venteObjets(terre(), 64, 200, 0, ILLIMITE).raison());
        assertEquals(Raison.ARGENT_PROPRIETAIRE, CalculEchange.venteObjets(terre(), 64, 200, 1000, 0).raison());
        Shop venteSeule = terre();
        venteSeule.prix(64, 100_000, -1);
        assertEquals(Raison.NE_RACHETE_PAS, CalculEchange.venteObjets(venteSeule, 64, 200, 1000, ILLIMITE).raison());
    }

    @Test
    void prixGratuit() {
        Shop gratuit = terre();
        gratuit.prix(1, 0, -1);
        CalculEchange.Decision d = CalculEchange.achatObjets(gratuit, 3, 10, 10, 0);
        assertTrue(d.ok());
        assertEquals(3, d.objets());
        assertEquals(0, d.prix());
    }

    @Test
    void lArrondiNeFaitJamaisPayerPlusQueLArgentDisponible() {
        Shop s = terre();
        s.prix(3, 100, -1);
        // 1 objet coûte 33,33 payé 34 centimes ; 2 objets 66,67 payés 67
        CalculEchange.Decision d = CalculEchange.achatObjets(s, 3, 3, 3, 66);
        assertEquals(1, d.objets());
        assertEquals(34, d.prix());
    }

    /** Lot de 3 456 objets vendu 10 SHCoins : un objet seul ne doit jamais partir gratuitement. */
    @Test
    void unAchatNEstJamaisGratuit() {
        Shop s = terre();
        s.prix(3_456, 1_000, -1);
        CalculEchange.Decision sansArgent = CalculEchange.achatObjets(s, 3_456, 3_456, 10_000, 0);
        assertFalse(sansArgent.ok());
        assertEquals(Raison.ARGENT_CLIENT, sansArgent.raison());
        // avec 1 centime : 3 objets (0,87 centime, payés 1), pas 4 (1,16 centime, payés 2)
        CalculEchange.Decision unCentime = CalculEchange.achatObjets(s, 3_456, 3_456, 10_000, 1);
        assertTrue(unCentime.ok());
        assertEquals(3, unCentime.objets());
        assertEquals(1, unCentime.prix());
    }

    /** Lot de 64 racheté 0,32 SHCoin : un objet seul ne rapporte rien, il en faut 2 pour toucher 1 centime. */
    @Test
    void uneVenteRapporteAuMoinsUnCentime() {
        Shop s = terre();
        s.prix(64, -1, 32);
        CalculEchange.Decision un = CalculEchange.venteObjets(s, 64, 1, 1000, ILLIMITE);
        assertFalse(un.ok());
        assertEquals(Raison.OBJETS_MANQUANTS, un.raison());
        CalculEchange.Decision trois = CalculEchange.venteObjets(s, 64, 3, 1000, ILLIMITE);
        assertTrue(trois.ok());
        assertEquals(3, trois.objets());
        assertEquals(1, trois.prix());
        assertEquals(Raison.PLEIN, CalculEchange.venteObjets(s, 64, 3, 1, ILLIMITE).raison());
    }

    @Test
    void uneVenteObjetParObjetNeRapportePasPlusQueLeLot() {
        Shop s = terre();
        s.prix(64, -1, 32);
        long total = 0;
        for (int i = 0; i < 32; i++) {
            total += CalculEchange.venteObjets(s, 64, 2, 1000, ILLIMITE).prix();
        }
        assertEquals(32, total);
    }

    @Test
    void zeroObjetOuMoinsEstRefuse() {
        assertEquals(Raison.QUANTITE_INVALIDE, CalculEchange.achatObjets(terre(), 0, 1000, 1000, ILLIMITE).raison());
        assertEquals(Raison.QUANTITE_INVALIDE, CalculEchange.venteObjets(terre(), -1, 1000, 1000, ILLIMITE).raison());
    }

    /** Le propriétaire limite ce qu'il rachète : au-delà, le rachat s'arrête. */
    @Test
    void laLimiteDeRachatArreteLeRachat() {
        Shop shop = terre();
        shop.limiteRachat(100);
        CalculEchange.Decision d = CalculEchange.venteObjets(shop, 320, 1000, 1000, ILLIMITE);
        assertTrue(d.ok());
        assertEquals(100, d.objets());
        shop.limiteRachat(0);
        assertEquals(Raison.LIMITE, CalculEchange.venteObjets(shop, 1, 1000, 1000, ILLIMITE).raison());
        // sans limite
        shop.limiteRachat(-1);
        assertEquals(320, CalculEchange.venteObjets(shop, 320, 1000, 1000, ILLIMITE).objets());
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
