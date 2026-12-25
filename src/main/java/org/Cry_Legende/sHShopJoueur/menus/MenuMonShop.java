package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Amelioration;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.Cry_Legende.socle.Voile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * « Mon shop » : changer les prix ou l'objet, mettre les échanges en pause, la sortie par le bas, améliorer le coffre,
 * retirer le shop (en gardant ses réglages ou en coffre vierge), ouvrir le stock. La fiche montre aussi les visites par
 * « Shops joueurs ». Les interrupteurs prennent la couleur de leur état et basculent sans fermer le menu. Le shop est à
 * l'île : ses gérants (droit d'ouvrir les coffres de l'île) le règlent, retirer le shop demande en plus le droit d'y
 * casser, et l'amélioration est payée par celui qui la fait.
 */
public final class MenuMonShop extends Menu {

    public static final List<String> BOUTONS = List.of("infos", "prix", "changer-objet", "echanges", "sortie-bas", "limite-rachat",
            "ameliorer", "fermer", "stock");

    /** La fiche du shop montre l'objet du shop lui-même, pas un objet du fichier. */
    public static final java.util.Set<String> SANS_OBJET = java.util.Set.of("infos");

    private final SHShopJoueur plugin;
    private final Player joueur;
    private final Shop shop;
    private final Block bloc;

    public MenuMonShop(SHShopJoueur plugin, Player joueur, Shop shop, Block bloc) {
        super(plugin.configMonShop().lignes(), plugin.messages().texte("menus.mon-shop.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.shop = shop;
        this.bloc = bloc;
        construire();
    }

    private boolean reglable() {
        return this.plugin.acces().gere(this.joueur, this.shop);
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configMonShop();
        Messages m = this.plugin.messages();
        Settings settings = this.plugin.settings();
        ItemStack fond = bouton(config.fond(), Component.text(" "), List.of());
        for (int i = 0; i < config.lignes() * 9; i++) {
            poser(i, fond, null);
        }
        ItemStack modele = ServiceEchanges.modele(this.shop);
        String nomObjet = this.plugin.nomObjet(this.shop);
        int lot;
        long vente;
        long rachat;
        int niveau;
        boolean pause;
        boolean sortieBas;
        synchronized (this.shop) {
            lot = this.shop.lot();
            vente = this.shop.prixVente();
            rachat = this.shop.prixRachat();
            niveau = this.shop.niveau();
            pause = this.shop.enPause();
            sortieBas = this.shop.sortieBas();
        }
        org.Cry_Legende.sHShopJoueur.stock.Stock reserve = this.plugin.stocks().stock(this.shop);
        int stock = reserve.compter(this.shop.identite());
        int capacite = reserve.capacite();
        Settings.Niveau actuel = settings.niveau(niveau);
        List<Component> lecture = reglable() ? List.of() : List.of(Component.empty(), m.texte("menus.mon-shop.lecture-seule", Map.of()));

        List<Component> infos = new ArrayList<>();
        if (vente >= 0) {
            infos.add(m.texte("menus.boutique.infos-vend", Map.of("objet", nomObjet, "prix", Prix.ecrire(
                    org.Cry_Legende.sHShopJoueur.prix.Lots.prixAchat(vente, lot, 1)))));
        }
        if (rachat >= 0) {
            infos.add(m.texte("menus.boutique.infos-rachete", Map.of("objet", nomObjet, "prix", Prix.ecrire(
                    org.Cry_Legende.sHShopJoueur.prix.Lots.prixRachat(rachat, lot, 1)))));
        }
        infos.add(Component.empty());
        infos.add(reserve.illisible() ? m.texte("menus.mes-shops.shop-bloque", Map.of())
                : m.texte("menus.mon-shop.infos-reserve", Map.of("stock", Prix.ecrireEntier(stock), "capacite", Prix.ecrireEntier(capacite))));
        infos.add(m.texte("menus.mon-shop.infos-niveau", Map.of("romain", Niveaux.romain(niveau),
                "jauge", Niveaux.jauge(actuel, settings.niveauMaximum()), "capacite", Prix.ecrireEntier(actuel.capacite()))));
        infos.add(MenuMesShops.ligneVisites(this.plugin, this.shop));
        // l'objet lui-même (nom donné, description, enchantements), la fiche du shop sous sa description
        ItemStack vitrine = modele.clone();
        vitrine.setAmount(1);
        org.bukkit.inventory.meta.ItemMeta meta = vitrine.getItemMeta();
        List<Component> description = new ArrayList<>();
        if (meta.hasLore() && meta.lore() != null) {
            description.addAll(meta.lore());
        }
        description.add(Component.empty());
        description.addAll(infos);
        meta.lore(description);
        vitrine.setItemMeta(meta);
        montrerDescription(vitrine);
        poser(config.caseDe("infos"), vitrine, null);

        poser(config.caseDe("prix"), bouton(config.objet("prix", "objet"), m.texte("menus.mon-shop.prix-nom", Map.of()),
                avec(m.lignes("menus.mon-shop.prix-description", Map.of()), lecture)), clic -> {
            if (verifier()) {
                this.joueur.closeInventory();
                this.plugin.creation().modifierPrix(this.joueur, this.shop);
            }
        });

        poser(config.caseDe("changer-objet"), bouton(config.objet("changer-objet", "objet"), m.texte("menus.mon-shop.changer-objet-nom", Map.of()),
                avec(m.lignes("menus.mon-shop.changer-objet-description", Map.of("stock", Prix.ecrireEntier(reserve.total()))), lecture)), clic -> {
            if (verifier()) {
                this.plugin.settings().sonNavigation().jouer(this.joueur);
                this.plugin.creation().changerObjet(this.joueur, this.shop);
            }
        });

        boolean echanges = !pause;
        poser(config.caseDe("echanges"), bouton(config.objet("echanges", echanges ? "objet-active" : "objet-eteint"),
                m.texte(echanges ? "menus.mon-shop.echanges-active-nom" : "menus.mon-shop.echanges-eteint-nom", Map.of()),
                avec(m.lignes(echanges ? "menus.mon-shop.echanges-active-description" : "menus.mon-shop.echanges-eteint-description",
                        Map.of()), lecture)), clic -> {
            if (verifier()) {
                // relancer un shop qui rachète, c'est rouvrir les dépenses de la banque de l'île (un autre gérant a pu fixer un
                // prix de rachat depuis l'ouverture du menu)
                if (!echanges && this.shop.rachete() && !rachatPermis()) {
                    return;
                }
                this.shop.mettreEnPause(echanges);
                basculer();
            }
        });

        poser(config.caseDe("sortie-bas"), bouton(config.objet("sortie-bas", sortieBas ? "objet-active" : "objet-eteint"),
                m.texte(sortieBas ? "menus.mon-shop.sortie-bas-active-nom" : "menus.mon-shop.sortie-bas-eteint-nom", Map.of()),
                avec(m.lignes(sortieBas ? "menus.mon-shop.sortie-bas-active-description" : "menus.mon-shop.sortie-bas-eteint-description",
                        Map.of()), lecture)), clic -> {
            if (verifier()) {
                this.shop.sortieBas(!sortieBas);
                basculer();
            }
        });

        if (rachat >= 0) {
            poserLimiteRachat(config, m, lecture);
        }

        poserAmelioration(config, m, settings, niveau, actuel, lecture);

        poser(config.caseDe("fermer"), bouton(config.objet("fermer", "objet"), m.texte("menus.mon-shop.fermer-nom", Map.of()),
                avec(m.lignes("menus.mon-shop.fermer-description", Map.of()), lecture)), clic -> {
            if (verifier()) {
                if (!this.plugin.acces().peut(this.joueur, this.shop, org.Cry_Legende.sHShopJoueur.ile.AccesIle.Droit.RETIRER)) {
                    this.plugin.settings().sonRefus().jouer(this.joueur);
                    this.plugin.messages().envoyer(this.joueur, "info.retrait-droit-ile");
                    return;
                }
                demanderFermeture(nomObjet, niveau);
            }
        });

        poser(config.caseDe("stock"), bouton(config.objet("stock", "objet"), m.texte("menus.mon-shop.stock-nom", Map.of()),
                m.lignes("menus.mon-shop.stock-description", Map.of("stock", Prix.ecrireEntier(stock),
                        "capacite", Prix.ecrireEntier(capacite), "objet", nomObjet))),
                clic -> {
                    if (this.shop.retire() || this.shop.enFermeture()) {
                        this.plugin.settings().sonRefus().jouer(this.joueur);
                        return;
                    }
                    this.plugin.settings().sonNavigation().jouer(this.joueur);
                    this.plugin.vueStock().ouvrir(this.joueur, this.shop, this.bloc);
                });
    }

    /** Combien d'objets le shop rachète encore : un nombre (0 arrête le rachat) ou rien pour ne plus limiter. */
    private void poserLimiteRachat(ConfigMenu config, Messages m, List<Component> lecture) {
        int limite = this.shop.limiteRachat();
        String identite = this.shop.identite();
        Map<String, String> v = Map.of("limite", Prix.ecrireEntier(Math.max(0, limite)));
        List<Component> description = new ArrayList<>(m.lignes(limite >= 0 ? "menus.mon-shop.limite-rachat-description"
                : "menus.mon-shop.limite-rachat-sans-description", v));
        poser(config.caseDe("limite-rachat"), bouton(config.objet("limite-rachat", "objet"),
                m.texte("menus.mon-shop.limite-rachat-nom", v), avec(description, lecture)), clic -> {
            if (!verifier()) {
                return;
            }
            this.joueur.closeInventory();
            this.plugin.dialogueTexte().ouvrir(this.joueur, m.lignes("dialogues.limite-rachat.lignes", v),
                    m.texte("dialogues.limite-rachat.champ", Map.of()), m.texte("dialogues.limite-rachat.bouton", Map.of()),
                    m.texte("dialogues.limite-rachat.annuler", Map.of()), (joueur, texte) -> {
                        // la fenêtre a pu rester ouverte : droits perdus, shop retiré ou objet changé depuis
                        String refus = org.Cry_Legende.sHShopJoueur.coffre.Creation.refusDeReglage(
                                this.plugin.acces().gere(joueur, this.shop), this.shop, identite);
                        if (refus != null) {
                            this.plugin.settings().sonRefus().jouer(joueur);
                            this.plugin.messages().envoyer(joueur, refus);
                            return;
                        }
                        Integer nouvelle = LimiteRachat.lire(texte);
                        if (nouvelle == null) {
                            this.plugin.settings().sonRefus().jouer(joueur);
                            this.plugin.messages().envoyer(joueur, "erreur.limite-rachat-invalide", Map.of("texte", texte));
                        } else if (!LimiteRachat.plusGrande(this.shop.limiteRachat(), nouvelle) || rachatPermis(joueur)) {
                            this.shop.limiteRachat(nouvelle);
                            this.plugin.etiquettes().redessiner(this.shop);
                            this.plugin.settings().sonClic().jouer(joueur);
                            this.plugin.messages().envoyer(joueur, nouvelle < 0 ? "succes.limite-rachat-sans"
                                    : "succes.limite-rachat", Map.of("limite", Prix.ecrireEntier(Math.max(0, nouvelle))));
                        }
                        new MenuMonShop(this.plugin, joueur, this.shop, this.bloc).ouvrir(joueur);
                    });
        });
    }

    private void poserAmelioration(ConfigMenu config, Messages m, Settings settings, int niveau, Settings.Niveau actuel,
                                   List<Component> lecture) {
        long solde = this.plugin.economie().solde(payeur());
        Amelioration.Decision d = Amelioration.decider(settings.niveaux(), niveau, solde);
        if (d.raison() == Amelioration.Raison.MAXIMUM) {
            poser(config.caseDe("ameliorer"), Voile.poser(this.joueur, bouton(config.objet("ameliorer", "objet-maximum"),
                    m.texte("menus.mon-shop.ameliorer-maximum-nom", Map.of()),
                    m.lignes("menus.mon-shop.ameliorer-maximum-description", Map.of())), null), null);
            return;
        }
        Settings.Niveau suivant = d.suivant();
        Map<String, String> v = Map.of("romain", Niveaux.romain(suivant.numero()), "capacite", Prix.ecrireEntier(suivant.capacite()),
                "capacite-actuelle", Prix.ecrireEntier(actuel.capacite()), "cout", Prix.ecrire(suivant.coutCentimes()),
                "manque", Prix.ecrire(Math.max(0, suivant.coutCentimes() - solde)));
        List<Component> description = new ArrayList<>(m.lignes("menus.mon-shop.ameliorer-description", v));
        description.add(m.texte(d.ok() ? "menus.mon-shop.ameliorer-cliquez" : "menus.mon-shop.ameliorer-argent", v));
        poser(config.caseDe("ameliorer"), bouton(config.objet("ameliorer", "objet"), m.texte("menus.mon-shop.ameliorer-nom", v),
                avec(description, lecture)), clic -> {
            if (verifier()) {
                ameliorer(niveau);
            }
        });
    }

    /** Celui qui améliore le coffre la paie, de son porte-monnaie. */
    private org.bukkit.OfflinePlayer payeur() {
        return this.joueur;
    }

    /** Seuls les gérants de l'île et le staff changent les réglages ; les autres entendent le refus. */
    private boolean verifier() {
        String refus = org.Cry_Legende.sHShopJoueur.coffre.Creation.refusDeReglage(reglable(), this.shop, this.shop.identite());
        if (refus == null) {
            return true;
        }
        this.plugin.settings().sonRefus().jouer(this.joueur);
        this.plugin.messages().envoyer(this.joueur, refus);
        return false;
    }

    /**
     * Ce qui fait dépenser plus la banque de l'île (relancer un shop qui rachète, monter ou retirer sa limite de rachat)
     * demande le droit d'en retirer ; sans lui, le refus est dit.
     */
    private boolean rachatPermis() {
        return rachatPermis(this.joueur);
    }

    private boolean rachatPermis(Player qui) {
        if (this.plugin.acces().peut(qui, this.shop, org.Cry_Legende.sHShopJoueur.ile.AccesIle.Droit.RACHETER)) {
            return true;
        }
        this.plugin.settings().sonRefus().jouer(qui);
        this.plugin.messages().envoyer(qui, "erreur.rachat-droit");
        return false;
    }

    private void basculer() {
        this.plugin.settings().sonClic().jouer(this.joueur);
        this.plugin.etiquettes().redessiner(this.shop);
        construire();
    }

    /** « montre » : le niveau du shop que le bouton montrait. Un autre gérant vient de le monter : le prix n'est plus celui lu. */
    private void ameliorer(int montre) {
        Settings settings = this.plugin.settings();
        if (this.shop.niveau() != montre) {
            settings.sonRefus().jouer(this.joueur);
            construire();
            return;
        }
        long solde = this.plugin.economie().solde(payeur());
        Amelioration.Decision d = Amelioration.decider(settings.niveaux(), montre, solde);
        if (!d.ok()) {
            settings.sonRefus().jouer(this.joueur);
            if (d.raison() == Amelioration.Raison.ARGENT) {
                this.plugin.messages().envoyer(this.joueur, "erreur.niveau-argent",
                        Map.of("manque", Prix.ecrire(d.suivant().coutCentimes() - solde)));
            }
            construire();
            return;
        }
        Settings.Niveau suivant = d.suivant();
        if (suivant.coutCentimes() > 0 && !this.plugin.economie().retirer(payeur(), suivant.coutCentimes())) {
            settings.sonRefus().jouer(this.joueur);
            this.plugin.messages().envoyer(this.joueur, "erreur.base");
            construire();
            return;
        }
        synchronized (this.shop) {
            this.shop.niveau(suivant.numero());
            this.plugin.stocks().stock(this.shop).capacite(suivant.capacite());
        }
        if (this.bloc.getType() == Material.CHEST) {
            CoffreBoutique.marquerBloc(this.bloc, suivant.numero(), this.shop.proprietaire());
        }
        World monde = this.bloc.getWorld();
        Location centre = this.bloc.getLocation().add(0.5, 0.8, 0.5);
        monde.playSound(centre, Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.0f);
        monde.spawnParticle(Particle.HAPPY_VILLAGER, centre, 20, 0.4, 0.4, 0.4, 0);
        this.plugin.etiquettes().redessiner(this.shop);
        this.plugin.messages().envoyer(this.joueur, "succes.niveau", Map.of("romain", Niveaux.romain(suivant.numero()),
                "capacite", Prix.ecrireEntier(suivant.capacite()), "cout", Prix.ecrire(suivant.coutCentimes())));
        construire();
    }

    /**
     * Retirer le shop : deux choix bien séparés. Garder les réglages (le Coffre boutique reposé rouvre le même shop, même
     * objet et mêmes prix) ou récupérer un coffre vierge du même niveau (à régler de nouveau). La réserve revient
     * au propriétaire dans les deux cas.
     */
    private void demanderFermeture(String nomObjet, int niveau) {
        Messages m = this.plugin.messages();
        org.Cry_Legende.sHShopJoueur.stock.Stock reserve = this.plugin.stocks().stock(this.shop);
        if (reserve.illisible()) {
            this.plugin.settings().sonRefus().jouer(this.joueur);
            m.envoyer(this.joueur, "erreur.reserve-illisible");
            return;
        }
        int stock = reserve.total();
        boolean vide = stock == 0;
        Map<String, String> v = Map.of("objet", nomObjet, "stock", Prix.ecrireEntier(stock), "romain", Niveaux.romain(niveau));
        this.joueur.closeInventory();
        this.plugin.dialogueConfirmation().choisir(this.joueur,
                List.of(m.texte("dialogues.fermeture.titre", Map.of()), m.texte(vide ? "dialogues.fermeture.vide" : "dialogues.fermeture.plein", v)),
                List.of(new org.Cry_Legende.sHShopJoueur.dialogues.DialogueConfirmation.Choix(m.texte("dialogues.fermeture.garder", v),
                                m.texte("dialogues.fermeture.garder-explication", v), qui -> fermer(qui, true)),
                        new org.Cry_Legende.sHShopJoueur.dialogues.DialogueConfirmation.Choix(m.texte("dialogues.fermeture.vierge", v),
                                m.texte("dialogues.fermeture.vierge-explication", v), qui -> fermer(qui, false))),
                m.texte("dialogues.fermeture.non", Map.of()),
                qui -> {
                    if (!this.shop.retire()) {
                        construire();
                        ouvrir(qui);
                    }
                });
    }

    private void fermer(Player qui, boolean garderReglages) {
        if (this.plugin.acces().peut(qui, this.shop, org.Cry_Legende.sHShopJoueur.ile.AccesIle.Droit.RETIRER) && !this.shop.retire()) {
            this.plugin.fermeture().fermer(qui, this.shop, "fermeture", garderReglages);
        }
    }

    private static List<Component> avec(List<Component> lignes, List<Component> ajout) {
        if (ajout.isEmpty()) {
            return lignes;
        }
        List<Component> toutes = new ArrayList<>(lignes);
        toutes.addAll(ajout);
        return toutes;
    }

    private static ItemStack bouton(Material materiau, Component nom, List<Component> description) {
        ItemStack objet = ItemStack.of(materiau);
        ItemMeta meta = objet.getItemMeta();
        meta.itemName(nom);
        meta.lore(description);
        objet.setItemMeta(meta);
        return objet;
    }
}
