package org.Cry_Legende.sHShopJoueur.boutique;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.UUID;

/**
 * Un shop. Les champs qui changent se lisent et s'écrivent sous le verrou du shop (synchronized) : sur Opale, les
 * évènements arrivent de plusieurs fils à la fois. Chaque changement marque le shop « sale » pour l'enregistrement
 * suivant. L'identité de l'objet se change par le Registre, qui tient ses index à jour. « proprietaire » : le joueur qui
 * a posé le shop ; le shop appartient à son île (« ile »), qui en a les droits et l'argent.
 */
public final class Shop {

    /** Shop d'un joueur, ou shop du serveur (stand du spawn). */
    public enum Type { JOUEUR, SERVEUR }

    private final long id;
    private final CleBloc bloc;
    private final CleBloc bloc2;
    private final BlockFace face;
    private final Material conteneur;
    private final Type type;
    private final long creeLe;

    private final UUID proprietaire;
    private byte[] objet;
    private String identite;
    private int lot;
    private long prixVente;
    private long prixRachat;
    private int niveau;
    private boolean pause;
    private boolean filtreEntree;
    private boolean sortieBas;
    /** Objets que le shop rachète encore (-1 : sans limite), réglé par le propriétaire ; chaque rachat le fait baisser. */
    private int limiteRachat = -1;
    private long modifieLe;
    private int stockConnu;
    private int placeConnue;
    private boolean sale;
    private boolean retire;
    private boolean fermeture;
    /** Où se noter quand le shop devient « sale » (les shops à enregistrer du registre), null hors du registre. */
    private java.util.Set<Long> aEnregistrer;
    /** Numéro de l'île où le shop est posé (gardé en base), null hors d'une île ou tant qu'il est inconnu. */
    private volatile UUID ile;

    public Shop(long id, UUID proprietaire, CleBloc bloc, CleBloc bloc2, BlockFace face, byte[] objet, String identite,
                int lot, long prixVente, long prixRachat, int niveau, boolean pause, boolean filtreEntree,
                boolean sortieBas, Type type, long creeLe, long modifieLe) {
        this(id, proprietaire, bloc, bloc2, face, Material.CHEST, objet, identite, lot, prixVente, prixRachat, niveau, pause,
                filtreEntree, sortieBas, type, creeLe, modifieLe);
    }

    /** Avec le bloc qui porte le shop : coffre, ou coffre piégé et tonneau d'un ancien shop à pancarte. */
    public Shop(long id, UUID proprietaire, CleBloc bloc, CleBloc bloc2, BlockFace face, Material conteneur, byte[] objet,
                String identite, int lot, long prixVente, long prixRachat, int niveau, boolean pause, boolean filtreEntree,
                boolean sortieBas, Type type, long creeLe, long modifieLe) {
        verifierLot(lot);
        this.conteneur = conteneur == null ? Material.CHEST : conteneur;
        this.id = id;
        this.proprietaire = proprietaire;
        this.bloc = bloc;
        this.bloc2 = bloc2;
        this.face = face;
        this.objet = objet;
        this.identite = identite;
        this.lot = lot;
        this.prixVente = prixVente;
        this.prixRachat = prixRachat;
        this.niveau = niveau;
        this.pause = pause;
        this.filtreEntree = filtreEntree;
        this.sortieBas = sortieBas;
        this.type = type;
        this.creeLe = creeLe;
        this.modifieLe = modifieLe;
    }

    public long id() { return this.id; }
    public CleBloc bloc() { return this.bloc; }
    /** Seconde moitié d'un coffre double (ancien shop à pancarte), sinon null. */
    public CleBloc bloc2() { return this.bloc2; }
    public BlockFace face() { return this.face; }
    /** Coffre, coffre piégé ou tonneau. */
    public Material conteneur() { return this.conteneur; }
    public Type type() { return this.type; }
    public long creeLe() { return this.creeLe; }
    /** Numéro de l'île (SuperiorSkyblock2) où le shop est posé, null hors d'une île ou pas encore connu : un shop ne change pas d'île. */
    public UUID ile() { return this.ile; }
    public void ile(UUID numero) { this.ile = numero; }

    public synchronized UUID proprietaire() { return this.proprietaire; }
    public synchronized byte[] objet() { return this.objet; }
    public synchronized String identite() { return this.identite; }
    public synchronized int lot() { return this.lot; }
    /** Prix d'un lot vendu aux joueurs, en centimes, ou -1 si le shop ne vend pas. */
    public synchronized long prixVente() { return this.prixVente; }
    /** Prix d'un lot racheté aux joueurs, en centimes, ou -1 si le shop ne rachète pas. */
    public synchronized long prixRachat() { return this.prixRachat; }
    public synchronized boolean vend() { return this.prixVente >= 0; }
    public synchronized boolean rachete() { return this.prixRachat >= 0; }
    public synchronized int niveau() { return this.niveau; }
    public synchronized boolean enPause() { return this.pause; }
    public synchronized boolean filtreEntree() { return this.filtreEntree; }
    public synchronized boolean sortieBas() { return this.sortieBas; }
    public synchronized long modifieLe() { return this.modifieLe; }
    public synchronized int stockConnu() { return this.stockConnu; }
    public synchronized int placeConnue() { return this.placeConnue; }
    public synchronized boolean estSale() { return this.sale; }

    synchronized void identite(String nouvelle) { this.identite = nouvelle; marquer(); }

    public synchronized void objet(byte[] nouvelObjet) { this.objet = nouvelObjet; marquer(); }

    public synchronized void prix(int nouveauLot, long nouveauPrixVente, long nouveauPrixRachat) {
        verifierLot(nouveauLot);
        this.lot = nouveauLot;
        this.prixVente = nouveauPrixVente;
        this.prixRachat = nouveauPrixRachat;
        marquer();
    }

    public synchronized void niveau(int nouveauNiveau) { this.niveau = nouveauNiveau; marquer(); }
    public synchronized void mettreEnPause(boolean enPause) { this.pause = enPause; marquer(); }
    public synchronized void filtreEntree(boolean actif) { this.filtreEntree = actif; marquer(); }
    public synchronized void sortieBas(boolean active) { this.sortieBas = active; marquer(); }

    /** Objets que le shop rachète encore, ou -1 sans limite. */
    public synchronized int limiteRachat() { return this.limiteRachat; }

    /** Nouvelle limite de rachat (-1 : sans limite). */
    public synchronized void limiteRachat(int objets) {
        int nouvelle = objets < 0 ? -1 : objets;
        if (nouvelle != this.limiteRachat) {
            this.limiteRachat = nouvelle;
            marquer();
        }
    }

    /** Un rachat de « objets » vient de passer : la limite baisse d'autant (rien sans limite). */
    public synchronized void consommerRachat(int objets) {
        if (this.limiteRachat >= 0 && objets > 0) {
            this.limiteRachat = Math.max(0, this.limiteRachat - objets);
            marquer();
        }
    }

    /** Limite lue en base au chargement (sans marquer le shop à réécrire). */
    public synchronized void limiteRachatChargee(int objets) { this.limiteRachat = objets < 0 ? -1 : objets; }

    /** Stock et place vus au dernier passage (liste des shops quand l'île n'est pas chargée). */
    public synchronized void connus(int stock, int place) {
        if (stock != this.stockConnu || place != this.placeConnue) {
            this.stockConnu = stock;
            this.placeConnue = place;
            marquer();
        }
    }

    /** Remis à zéro par l'écriture en base après avoir copié le shop. */
    public synchronized void nettoyer() { this.sale = false; }

    /** Vrai une fois le shop retiré du registre : plus aucun échange ni changement ne doit le toucher. */
    public synchronized boolean retire() { return this.retire; }

    /** Vrai pendant la fermeture du shop (enregistrement en cours) : plus aucun échange. Jamais enregistré. */
    public synchronized boolean enFermeture() { return this.fermeture; }

    /** Commence la fermeture ; false si elle a déjà commencé (double clic, casse en même temps). */
    public synchronized boolean commencerFermeture() {
        if (this.fermeture || this.retire) {
            return false;
        }
        this.fermeture = true;
        return true;
    }

    /** Le shop doit être enregistré de nouveau en entier (après une fermeture refusée par la base). */
    public synchronized void aEnregistrer() { marquer(); }

    /** La fermeture a échoué (base injoignable) : le shop rouvre. */
    public synchronized void annulerFermeture() { this.fermeture = false; }

    synchronized void marquerRetire() { this.retire = true; }

    /** Le registre qui tient ce shop : chaque changement s'y note ; déjà « sale », il y est noté tout de suite. */
    synchronized void noterDans(java.util.Set<Long> ensemble) {
        this.aEnregistrer = ensemble;
        if (this.sale && ensemble != null) {
            ensemble.add(this.id);
        }
    }

    private static void verifierLot(int lot) {
        if (lot <= 0) {
            throw new IllegalArgumentException("un lot compte au moins un objet (reçu " + lot + ")");
        }
    }

    private void marquer() {
        this.modifieLe = System.currentTimeMillis();
        this.sale = true;
        if (this.aEnregistrer != null) {
            this.aEnregistrer.add(this.id);
        }
    }
}
