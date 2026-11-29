package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Creation;
import org.Cry_Legende.sHShopJoueur.echanges.CalculEchange;
import org.Cry_Legende.sHShopJoueur.echanges.Retours;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu d'un shop vu par un visiteur : la fiche du shop, l'objet avec toute sa description, des boutons pour acheter
 * (1, 5, 10 lots, tout le stock) et pour vendre (1, 5, 10 lots, tout ce qu'on a). Chaque bouton dit exactement ce qui
 * passera (quantité, prix) ou pourquoi c'est impossible. Après un échange, le menu se met à jour sans se fermer.
 */
public final class MenuBoutique extends Menu {

    private final SHShopJoueur plugin;
    private final Player client;
    private final Shop shop;

    public MenuBoutique(SHShopJoueur plugin, Player client, Shop shop) {
        super(plugin.configBoutique().lignes(), plugin.messages().texte("menus.boutique.titre",
                Map.of("proprietaire", plugin.noms().nom(shop.proprietaire()))));
        this.plugin = plugin;
        this.client = client;
        this.shop = shop;
        construire();
    }

    private void construire() {
        vider();
        ConfigBoutique config = this.plugin.configBoutique();
        Messages m = this.plugin.messages();
        ItemStack fond = bouton(config.fond(), 1, Component.text(" "), List.of());
        for (int i = 0; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        ItemStack modele = ServiceEchanges.modele(this.shop);
        String nomObjet = Creation.nom(modele);
        int lot;
        long prixVente;
        long prixRachat;
        synchronized (this.shop) {
            lot = this.shop.lot();
            prixVente = this.shop.prixVente();
            prixRachat = this.shop.prixRachat();
        }
        ServiceEchanges echanges = this.plugin.echanges();
        CalculEchange.Raison refus = echanges.refusGeneral(this.client, this.shop);
        ServiceEchanges.Entrees e = echanges.entrees(this.client, this.shop);

        poser(config.caseInfos(), bouton(config.objetInfos(), 1, m.texte("menus.boutique.infos-nom", proprietaire()),
                infos(m, nomObjet, lot, prixVente, prixRachat, e)), null);
        ItemStack vitrine = modele.clone();
        vitrine.setAmount(Math.max(1, Math.min(lot, modele.getMaxStackSize())));
        poser(config.caseObjet(), vitrine, null);

        ServiceEchanges.Vu vuAchat = new ServiceEchanges.Vu(lot, prixVente);
        ServiceEchanges.Vu vuVente = new ServiceEchanges.Vu(lot, prixRachat);
        cote(config, config.acheter(), true, prixVente >= 0, refus, e, lot, nomObjet, vuAchat);
        cote(config, config.vendre(), false, prixRachat >= 0, refus, e, lot, nomObjet, vuVente);
    }

    private void cote(ConfigBoutique config, ConfigBoutique.Cote cote, boolean achat, boolean ouvert, CalculEchange.Raison refus,
                      ServiceEchanges.Entrees e, int lot, String nomObjet, ServiceEchanges.Vu vu) {
        Messages m = this.plugin.messages();
        if (!ouvert) {
            // un seul bouton gris contre l'objet, le reste du côté garde le fond
            String raison = m.brut(Retours.cleRaison(achat ? CalculEchange.Raison.NE_VEND_PAS : CalculEchange.Raison.NE_RACHETE_PAS),
                    Map.of());
            poser(cote.cases().getFirst(), bouton(config.impossible(), 1, Messages.depuisTexte(raison), List.of()), null);
            return;
        }
        for (int i = 0; i < 4; i++) {
            boolean tout = i == 3;
            int lots = tout ? Math.max(1, ((achat ? e.stock() : e.objetsClient()) + lot - 1) / lot) : cote.lots().get(i);
            CalculEchange.Decision d = refus != null ? null : achat
                    ? CalculEchange.achat(this.shop, lots, e.stock(), e.placeClient(), e.soldeClient(), e.partiel())
                    : CalculEchange.vente(this.shop, lots, e.objetsClient(), e.placeShop(), e.soldeProprietaire(), e.partiel());
            int caseMenu = cote.cases().get(i);
            if (d == null || !d.ok()) {
                CalculEchange.Raison raison = d == null ? refus : d.raison();
                String nom = tout ? (achat ? "menus.boutique.acheter-tout-nom" : "menus.boutique.vendre-tout-nom")
                        : (achat ? "menus.boutique.acheter-nom" : "menus.boutique.vendre-nom");
                Component titre = Messages.gris(m.texte(nom, Map.of("objets", String.valueOf((long) lots * lot))));
                List<Component> description = m.lignes("menus.boutique.impossible-description",
                        Map.of("raison", m.brut(Retours.cleRaison(raison), Map.of("objet", nomObjet))));
                poser(caseMenu, bouton(tout ? config.impossibleTout() : config.impossible(), tout ? 1 : lots, titre, description),
                        clic -> this.plugin.settings().sonRefus().jouer(this.client));
                continue;
            }
            Map<String, String> v = Map.of("objets", String.valueOf(d.objets()), "objet", nomObjet, "prix", Prix.ecrire(d.prix()));
            String nom = tout ? (achat ? "menus.boutique.acheter-tout-nom" : "menus.boutique.vendre-tout-nom")
                    : (achat ? "menus.boutique.acheter-nom" : "menus.boutique.vendre-nom");
            List<Component> description = m.lignes(achat ? "menus.boutique.acheter-description" : "menus.boutique.vendre-description", v);
            int lotsChoisis = lots;
            poser(caseMenu, bouton(tout ? cote.objetTout() : cote.objet(), tout ? 1 : lots, m.texte(nom, v), description),
                    clic -> echanger(achat, lotsChoisis, d, nomObjet, vu));
        }
    }

    private void echanger(boolean achat, int lots, CalculEchange.Decision apercu, String nomObjet, ServiceEchanges.Vu vu) {
        if (apercu.prix() > this.plugin.settings().confirmationCentimes()) {
            Messages m = this.plugin.messages();
            Map<String, String> v = Map.of("objets", String.valueOf(apercu.objets()), "objet", nomObjet, "prix", Prix.ecrire(apercu.prix()));
            this.client.closeInventory();
            this.plugin.dialogueConfirmation().demander(this.client,
                    List.of(m.texte("dialogues.confirmation.titre", Map.of()),
                            m.texte(achat ? "dialogues.confirmation.achat" : "dialogues.confirmation.vente", v)),
                    m.texte("dialogues.confirmation.oui", Map.of()), m.texte("dialogues.confirmation.non", Map.of()),
                    qui -> {
                        faire(achat, lots, nomObjet, vu);
                        rouvrir();
                    },
                    qui -> rouvrir());
            return;
        }
        faire(achat, lots, nomObjet, vu);
        construire();
    }

    private void faire(boolean achat, int lots, String nomObjet, ServiceEchanges.Vu vu) {
        ServiceEchanges.Resultat r = achat ? this.plugin.echanges().acheter(this.client, this.shop, lots, vu)
                : this.plugin.echanges().vendre(this.client, this.shop, lots, vu);
        Retours.annoncer(this.client, this.shop, achat, r, nomObjet, false, this.plugin.messages(), this.plugin.settings(),
                this.plugin.noms());
    }

    private void rouvrir() {
        if (this.client.isOnline() && !this.shop.retire()) {
            construire();
            ouvrir(this.client);
        }
    }

    private List<Component> infos(Messages m, String nomObjet, int lot, long prixVente, long prixRachat, ServiceEchanges.Entrees e) {
        List<Component> lignes = new ArrayList<>();
        if (prixVente >= 0) {
            lignes.add(m.texte("menus.boutique.infos-vend", Map.of("lot", String.valueOf(lot), "objet", nomObjet,
                    "prix", Prix.ecrire(prixVente))));
            if (lot > 1) {
                lignes.add(m.texte("menus.boutique.infos-unitaire", Map.of("unitaire", Prix.ecrire(Lots.prixAchat(prixVente, lot, 1)))));
            }
        }
        if (prixRachat >= 0) {
            lignes.add(m.texte("menus.boutique.infos-rachete", Map.of("lot", String.valueOf(lot), "objet", nomObjet,
                    "prix", Prix.ecrire(prixRachat))));
            if (lot > 1) {
                lignes.add(m.texte("menus.boutique.infos-unitaire", Map.of("unitaire", Prix.ecrire(Lots.prixRachat(prixRachat, lot, 1)))));
            }
        }
        lignes.add(Component.empty());
        lignes.add(m.texte("menus.boutique.infos-stock", Map.of("stock", Prix.ecrireEntier(e.stock()))));
        lignes.add(m.texte("menus.boutique.infos-possedes", Map.of("possedes", Prix.ecrireEntier(e.objetsClient()))));
        lignes.add(Component.empty());
        lignes.add(m.texte("menus.boutique.infos-accroupi", Map.of()));
        return lignes;
    }

    private Map<String, String> proprietaire() {
        Map<String, String> v = new HashMap<>();
        v.put("proprietaire", this.plugin.noms().nom(this.shop.proprietaire()));
        return v;
    }

    private static ItemStack bouton(Material materiau, int quantite, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau, Math.max(1, Math.min(quantite, materiau.getMaxStackSize())));
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
