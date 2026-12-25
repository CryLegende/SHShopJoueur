package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.echanges.CalculEchange;
import org.Cry_Legende.sHShopJoueur.echanges.Retours;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.prix.Lots;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.Cry_Legende.socle.Voile;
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
 * (1, 64, un nombre précis, tout le stock) et pour vendre (1, 64, un nombre précis, tout ce qu'on a). Tout s'échange à
 * l'unité : le client choisit sa quantité, le prix suit. Chaque bouton dit exactement ce qui passera (quantité, prix)
 * ou pourquoi c'est impossible. Après un échange, le menu se met à jour sans se fermer.
 */
public final class MenuBoutique extends Menu {

    private final SHShopJoueur plugin;
    private final Player client;
    private final Shop shop;

    public MenuBoutique(SHShopJoueur plugin, Player client, Shop shop) {
        super(plugin.configBoutique().lignes(), plugin.messages().texte("menus.boutique.titre",
                Map.of("ile", plugin.nomDuShop(shop), "proprietaire", plugin.nomDuShop(shop))));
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
        String nomObjet = this.plugin.nomObjet(this.shop);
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
        vitrine.setAmount(1);
        poser(config.caseObjet(), vitrine, null);

        cote(config, config.acheter(), true, prixVente >= 0, refus, e, lot, nomObjet, prixVente);
        cote(config, config.vendre(), false, prixRachat >= 0, refus, e, lot, nomObjet, prixRachat);
    }

    /** Ce qui passerait pour « objets » objets demandés, avec les limites du moment (null : refus général). */
    private CalculEchange.Decision decision(boolean achat, int objets, ServiceEchanges.Entrees e) {
        return achat ? CalculEchange.achatObjets(this.shop, objets, e.stock(), e.placeClient(), e.soldeClient())
                : CalculEchange.venteObjets(this.shop, objets, e.objetsClient(), e.placeShop(), e.soldeShop());
    }

    private void cote(ConfigBoutique config, ConfigBoutique.Cote cote, boolean achat, boolean ouvert, CalculEchange.Raison refus,
                      ServiceEchanges.Entrees e, int lot, String nomObjet, long prixLot) {
        Messages m = this.plugin.messages();
        if (!ouvert) {
            // un seul bouton gris contre l'objet, le reste du côté garde le fond
            String raison = m.brut(Retours.cleRaison(achat ? CalculEchange.Raison.NE_VEND_PAS : CalculEchange.Raison.NE_RACHETE_PAS),
                    Map.of());
            poser(cote.cases().getFirst(), bouton(config.impossible(), 1, Messages.depuisTexte(raison), List.of()), null);
            return;
        }
        int leTout = Math.max(1, achat ? e.stock() : e.objetsClient());
        for (int i = 0; i < 4; i++) {
            int caseMenu = cote.cases().get(i);
            if (i == 2) {
                // « tout » passe pour ce qui est possible : s'il est refusé, aucun nombre ne passera
                CalculEchange.Decision possible = refus != null ? null : decision(achat, leTout, e);
                nombre(config, cote, achat, possible == null ? refus : possible.ok() ? null : possible.raison(), nomObjet,
                        achat ? Lots.prixAchat(prixLot, lot, 1) : Lots.prixRachat(prixLot, lot, 1));
                continue;
            }
            boolean tout = i == 3;
            int demandes = tout ? leTout : cote.quantites().get(i);
            CalculEchange.Decision d = refus != null ? null : decision(achat, demandes, e);
            if (d == null || !d.ok()) {
                CalculEchange.Raison raison = d == null ? refus : d.raison();
                String nom = tout ? (achat ? "menus.boutique.acheter-tout-nom" : "menus.boutique.vendre-tout-nom")
                        : (achat ? "menus.boutique.acheter-nom" : "menus.boutique.vendre-nom");
                // le bouton garde son objet et se voile ; un jeu qui ne dessine pas le voile montre l'objet gris
                boolean voile = Voile.visible(this.client);
                Component titre = Messages.gris(m.texte(nom, Map.of("objets", String.valueOf(demandes))));
                List<Component> description = m.lignes("menus.boutique.impossible-description",
                        Map.of("raison", m.brut(Retours.cleRaison(raison), Map.of("objet", nomObjet))));
                ItemStack objet = bouton(tout ? voile ? cote.objetTout() : config.impossibleTout() : voile ? cote.objet() : config.impossible(),
                        tout ? 1 : demandes, titre, description);
                poser(caseMenu, Voile.poser(this.client, objet, null), clic -> this.plugin.settings().sonRefus().jouer(this.client));
                continue;
            }
            Map<String, String> v = Map.of("objets", String.valueOf(d.objets()), "objet", nomObjet, "prix", Prix.ecrire(d.prix()));
            String nom = tout ? (achat ? "menus.boutique.acheter-tout-nom" : "menus.boutique.vendre-tout-nom")
                    : (achat ? "menus.boutique.acheter-nom" : "menus.boutique.vendre-nom");
            List<Component> description = m.lignes(achat ? "menus.boutique.acheter-description" : "menus.boutique.vendre-description", v);
            ServiceEchanges.Vu vu = new ServiceEchanges.Vu(lot, prixLot, d.objets());
            poser(caseMenu, bouton(tout ? cote.objetTout() : cote.objet(), tout ? 1 : d.objets(), m.texte(nom, v), description),
                    clic -> echanger(achat, d.objets(), d, nomObjet, vu, false));
        }
    }

    /** Le bouton « nombre précis » : le client tape combien d'objets, le prix à l'unité est sous ses yeux. */
    private void nombre(ConfigBoutique config, ConfigBoutique.Cote cote, boolean achat, CalculEchange.Raison refus, String nomObjet,
                        long prixUnite) {
        Messages m = this.plugin.messages();
        String cle = achat ? "menus.boutique.acheter-nombre" : "menus.boutique.vendre-nombre";
        Map<String, String> v = Map.of("objet", nomObjet, "prix", Prix.ecrire(prixUnite));
        int caseMenu = cote.cases().get(2);
        if (refus != null) {
            ItemStack objet = bouton(Voile.visible(this.client) ? cote.objetNombre() : config.impossible(), 1, Messages.gris(m.texte(cle + "-nom", v)),
                    m.lignes("menus.boutique.impossible-description", Map.of("raison", m.brut(Retours.cleRaison(refus), Map.of("objet", nomObjet)))));
            poser(caseMenu, Voile.poser(this.client, objet, null), clic -> this.plugin.settings().sonRefus().jouer(this.client));
            return;
        }
        poser(caseMenu, bouton(cote.objetNombre(), 1, m.texte(cle + "-nom", v), m.lignes(cle + "-description", v)), clic -> {
            this.plugin.settings().sonClic().jouer(this.client);
            demanderNombre(achat, nomObjet);
        });
    }

    /** Fenêtre « combien ? » ; le nombre tapé passe comme un bouton, avec confirmation s'il en passe moins que demandé. */
    private void demanderNombre(boolean achat, String nomObjet) {
        Messages m = this.plugin.messages();
        String cle = achat ? "dialogues.boutique-nombre.achat" : "dialogues.boutique-nombre.vente";
        this.client.closeInventory();
        this.plugin.dialogueTexte().ouvrir(this.client, m.lignes(cle, Map.of("objet", nomObjet)),
                m.texte("dialogues.boutique-nombre.champ", Map.of()), m.texte("dialogues.boutique-nombre.bouton", Map.of()),
                m.texte("dialogues.boutique-nombre.annuler", Map.of()), (qui, texte) -> this.plugin.surLeFilDuServeur(() -> {
                    if (!qui.isOnline() || this.shop.retire() || this.shop.enFermeture()) {
                        return;
                    }
                    Integer n = LimiteRachat.lire(texte);
                    if (n == null || n <= 0) {
                        this.plugin.settings().sonRefus().jouer(qui);
                        this.plugin.messages().envoyer(qui, "erreur.boutique-nombre-invalide", Map.of("texte", texte));
                        rouvrir();
                        return;
                    }
                    CalculEchange.Raison refus = this.plugin.echanges().refusGeneral(qui, this.shop);
                    ServiceEchanges.Entrees e = this.plugin.echanges().entrees(qui, this.shop);
                    CalculEchange.Decision d = refus != null ? null : decision(achat, n, e);
                    if (d == null || !d.ok()) {
                        this.plugin.settings().sonRefus().jouer(qui);
                        this.plugin.messages().envoyer(qui, Retours.cleRaison(d == null ? refus : d.raison()), Map.of("objet", nomObjet));
                        rouvrir();
                        return;
                    }
                    int lot;
                    long prixLot;
                    synchronized (this.shop) {
                        lot = this.shop.lot();
                        prixLot = achat ? this.shop.prixVente() : this.shop.prixRachat();
                    }
                    echanger(achat, d.objets(), d, nomObjet, new ServiceEchanges.Vu(lot, prixLot, d.objets()), d.objets() < n);
                }));
    }

    /**
     * « confirmer » : demande la fenêtre de confirmation même sous le seuil de prix (nombre tapé dont une partie
     * seulement passe : le client voit ce qui passera vraiment).
     */
    private void echanger(boolean achat, int objets, CalculEchange.Decision apercu, String nomObjet, ServiceEchanges.Vu vu, boolean confirmer) {
        if (confirmer || apercu.prix() > this.plugin.settings().confirmationCentimes()) {
            Messages m = this.plugin.messages();
            Map<String, String> v = Map.of("objets", String.valueOf(apercu.objets()), "objet", nomObjet, "prix", Prix.ecrire(apercu.prix()));
            this.client.closeInventory();
            this.plugin.dialogueConfirmation().demander(this.client,
                    List.of(m.texte("dialogues.confirmation.titre", Map.of()),
                            m.texte(achat ? "dialogues.confirmation.achat" : "dialogues.confirmation.vente", v)),
                    m.texte("dialogues.confirmation.oui", Map.of()), m.texte("dialogues.confirmation.non", Map.of()),
                    qui -> {
                        faire(achat, objets, nomObjet, vu);
                        rouvrir();
                    },
                    qui -> rouvrir());
            return;
        }
        faire(achat, objets, nomObjet, vu);
        if (this.client.getOpenInventory().getTopInventory().getHolder(false) == this) {
            construire();
        } else {
            rouvrir();
        }
    }

    private void faire(boolean achat, int objets, String nomObjet, ServiceEchanges.Vu vu) {
        ServiceEchanges.Resultat r = achat ? this.plugin.echanges().acheter(this.client, this.shop, objets, vu)
                : this.plugin.echanges().vendre(this.client, this.shop, objets, vu);
        Retours.annoncer(this.client, this.shop, achat, r, nomObjet, false, this.plugin.messages(), this.plugin.settings(),
                this.plugin.nomDuShop(this.shop));
    }

    private void rouvrir() {
        if (this.client.isOnline() && !this.shop.retire()) {
            construire();
            ouvrir(this.client);
        }
    }

    private List<Component> infos(Messages m, String nomObjet, int lot, long prixVente, long prixRachat, ServiceEchanges.Entrees e) {
        List<Component> lignes = new ArrayList<>();
        // à l'unité : le client choisit sa quantité dans le menu
        if (prixVente >= 0) {
            lignes.add(m.texte("menus.boutique.infos-vend", Map.of("objet", nomObjet, "prix", Prix.ecrire(Lots.prixAchat(prixVente, lot, 1)))));
        }
        if (prixRachat >= 0) {
            lignes.add(m.texte("menus.boutique.infos-rachete", Map.of("objet", nomObjet, "prix", Prix.ecrire(Lots.prixRachat(prixRachat, lot, 1)))));
        }
        lignes.addAll(this.plugin.prixDuShop().lignes(m, this.client, ServiceEchanges.modele(this.shop)));
        lignes.add(Component.empty());
        lignes.add(m.texte("menus.boutique.infos-stock", Map.of("stock", Prix.ecrireEntier(e.stock()))));
        lignes.add(m.texte("menus.boutique.infos-possedes", Map.of("possedes", Prix.ecrireEntier(e.objetsClient()))));
        lignes.add(Component.empty());
        lignes.add(m.texte("menus.boutique.infos-accroupi", Map.of()));
        return lignes;
    }

    /** Le nom du shop (celui de son île), sous {ile} et sous l'ancien nom {proprietaire}. */
    private Map<String, String> proprietaire() {
        Map<String, String> v = new HashMap<>();
        String nom = this.plugin.nomDuShop(this.shop);
        v.put("ile", nom);
        v.put("proprietaire", nom);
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
