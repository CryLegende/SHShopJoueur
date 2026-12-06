package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.sHShopJoueur.boutique.EtatShop;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntreesTest {

    final byte[] objet = {1, 2, 3};
    final Object reglages = new Object();
    final Object textes = new Object();
    final Object noms = new Object();
    final Object largeurs = new Object();
    final Object icones = new Object();
    final Object regles = new Object();

    Etiquettes.Entrees entrees(byte[] o, int niveau, EtatShop vente, long prixVente, EtatShop rachat, Object reglagesEnService) {
        return new Etiquettes.Entrees(o, niveau, new Composition.Cote(vente, prixVente), new Composition.Cote(rachat, 50),
                reglagesEnService, this.textes, this.noms, this.largeurs, this.icones, this.regles);
    }

    @Test
    void rienNAChangeQuandToutEstPareil() {
        Etiquettes.Entrees avant = entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages);
        Etiquettes.Entrees apres = entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages);
        assertTrue(apres.memes(avant));
    }

    @Test
    void unEtatUnPrixOuUnNiveauQuiChangeRefaitLEtiquette() {
        Etiquettes.Entrees avant = entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages);
        assertFalse(entrees(this.objet, 4, EtatShop.RUPTURE, 100, EtatShop.OUVERT, this.reglages).memes(avant));
        assertFalse(entrees(this.objet, 4, EtatShop.OUVERT, 101, EtatShop.OUVERT, this.reglages).memes(avant));
        assertFalse(entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.SANS_ARGENT, this.reglages).memes(avant));
        assertFalse(entrees(this.objet, 5, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages).memes(avant));
    }

    @Test
    void unNouvelObjetOuDesFichiersRelusRefontLEtiquette() {
        Etiquettes.Entrees avant = entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages);
        // même contenu, mais un autre objet posé sur le shop : refaite par prudence
        assertFalse(entrees(new byte[]{1, 2, 3}, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages).memes(avant));
        // réglages relus (/shsj reload) : un autre objet de réglages
        assertFalse(entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, new Object()).memes(avant));
    }

    @Test
    void uneEtiquetteJamaisDessineeSeFait() {
        assertFalse(entrees(this.objet, 4, EtatShop.OUVERT, 100, EtatShop.OUVERT, this.reglages).memes(null));
    }
}
