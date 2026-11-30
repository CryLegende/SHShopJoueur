package org.Cry_Legende.sHShopJoueur.migration;

import com.Acrobot.Breeze.Utils.MaterialUtil;
import com.Acrobot.Breeze.Utils.PriceUtil;
import com.Acrobot.ChestShop.Database.Account;
import com.Acrobot.ChestShop.Signs.ChestShopSign;
import com.Acrobot.ChestShop.UUIDs.NameManager;
import com.Acrobot.ChestShop.Utils.uBlock;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Seule classe qui appelle ChestShop (chargée seulement quand il est là) : ce qu'une de ses pancartes dit, lu par lui
 * (propriétaire par son nom court, quantité, prix, objet y compris les codes « #… » de sa base d'objets).
 */
final class LienChestShop {

    /** Une pancarte lue ; raison non nulle quand elle ne peut pas être reprise (le reste peut alors manquer). */
    record Lecture(String raison, String court, UUID proprietaire, String nom, int quantite, String ligneObjet, ItemStack objet,
                   long vente, long rachat) {

        static Lecture refus(String raison, String court, String ligneObjet) {
            return new Lecture(raison, court, null, null, 0, ligneObjet, null, PanneauChestShop.FERME, PanneauChestShop.FERME);
        }
    }

    private LienChestShop() {
    }

    static boolean estPancarte(Sign pancarte) {
        try {
            return ChestShopSign.isValid(pancarte);
        } catch (RuntimeException e) {
            return false;
        }
    }

    static Lecture lire(Sign pancarte) {
        String court = ChestShopSign.getOwner(pancarte);
        String ligneObjet = ChestShopSign.getItem(pancarte);
        if (ChestShopSign.isAdminShop(pancarte)) {
            return Lecture.refus("admin", court, ligneObjet);
        }
        Account compte = NameManager.getAccountFromShortName(court);
        if (compte == null || compte.getUuid() == null) {
            return Lecture.refus("proprietaire-inconnu", court, ligneObjet);
        }
        int quantite;
        try {
            quantite = ChestShopSign.getQuantity(pancarte);
        } catch (IllegalArgumentException e) {
            return Lecture.refus("quantite", court, ligneObjet);
        }
        if (quantite <= 0) {
            return Lecture.refus("quantite", court, ligneObjet);
        }
        ItemStack objet = objet(ligneObjet);
        if (objet == null) {
            objet = objet(PanneauChestShop.renommer(ligneObjet));
        }
        if (objet == null) {
            return Lecture.refus("objet-illisible", court, ligneObjet);
        }
        String prix = ChestShopSign.getPrice(pancarte);
        long vente = PanneauChestShop.centimes(prix(PriceUtil.getExactBuyPrice(prix)));
        long rachat = PanneauChestShop.centimes(prix(PriceUtil.getExactSellPrice(prix)));
        if (vente == PanneauChestShop.FERME && rachat == PanneauChestShop.FERME) {
            return Lecture.refus("sans-prix", court, ligneObjet);
        }
        if (vente != PanneauChestShop.FERME && rachat > vente) {
            // ChestShop l'interdit sur Opale ; un ancien shop qui rachèterait plus cher qu'il ne vend garde seulement la vente
            rachat = PanneauChestShop.FERME;
        }
        return new Lecture(null, court, compte.getUuid(), compte.getName(), quantite, ligneObjet, objet.asOne(), vente, rachat);
    }

    static Container conteneur(Sign pancarte) {
        return uBlock.findConnectedContainer(pancarte);
    }

    /** Toutes les pancartes ChestShop de ce coffre (les deux moitiés d'un coffre double), celle donnée comprise. */
    static java.util.List<Sign> pancartesDe(Container conteneur, Sign pancarte) {
        java.util.List<Sign> toutes = new java.util.ArrayList<>();
        try {
            toutes.addAll(uBlock.findConnectedShopSigns(conteneur.getInventory().getHolder(false)));
        } catch (RuntimeException e) {
            // ChestShop n'a pas su les trouver : la pancarte donnée seule
        }
        if (toutes.stream().noneMatch(p -> p.getBlock().equals(pancarte.getBlock()))) {
            toutes.add(0, pancarte);
        }
        return toutes;
    }

    /** UUID d'un joueur par son nom, d'après les comptes de ChestShop (historique), ou null. */
    static UUID uuid(String nom) {
        Account compte = NameManager.getAccount(nom);
        return compte == null ? null : compte.getUuid();
    }

    private static ItemStack objet(String ligne) {
        try {
            ItemStack objet = MaterialUtil.getItem(ligne);
            return objet == null || objet.isEmpty() ? null : objet;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static BigDecimal prix(BigDecimal prix) {
        return prix == null || prix.compareTo(PriceUtil.NO_PRICE) == 0 ? null : prix;
    }
}
