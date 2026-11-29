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
        // 1 objet coûte 33,33 arrondi à 33 centimes ; 2 objets 66,67 arrondi à 67
        CalculEchange.Decision d = CalculEchange.achat(s, 1, 3, 3, 66, true);
        assertEquals(1, d.objets());
        assertEquals(33, d.prix());
    }
}
