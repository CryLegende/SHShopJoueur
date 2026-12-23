package org.Cry_Legende.sHShopJoueur.demandes;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.annuaire.Annuaire;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.menus.MenuAlertes;
import org.Cry_Legende.sHShopJoueur.menus.MenuAnnuaire;
import org.Cry_Legende.sHShopJoueur.menus.MenuObjet;
import org.Cry_Legende.sHShopJoueur.objets.IndexObjets;
import org.Cry_Legende.sHShopJoueur.objets.Reconnaissance;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * « Qui vend du miel ? » dans le chat public : le joueur reçoit en privé, juste après sa ligne, combien de shops vendent
 * l'objet, les moins chers avec un bouton pour y aller, et la page de l'objet dans « Shops joueurs » ; si aucun shop n'en vend,
 * « Prévenez-moi ». Le chat est seulement écouté, une fois que plus aucun plugin ne peut le retenir. La phrase se lit et
 * l'objet se cherche en arrière-plan ; seuls les shops se regardent sur le fil du serveur. Au moindre doute, rien n'est dit :
 * un objet deviné (un mot de son nom, une faute) ne compte que si un shop le vend.
 */
public final class QuiVend implements Listener {

    /** Les boutons lancent cette commande, avec les mêmes contrôles que les menus de « Shops joueurs ». */
    static final String COMMANDE = "/shopsjoueurs";
    /** Objets dont les boutons marchent encore ; les plus anciens sont oubliés. */
    private static final int MONTRES_MAX = 500;

    /** Un objet montré à un joueur : ses boutons ne servent qu'à lui. */
    private record Montre(UUID joueur, String identite, ItemStack modele) {
    }

    private final SHShopJoueur plugin;
    private final Map<UUID, Long> reponses = new ConcurrentHashMap<>();
    private final AtomicInteger numeros = new AtomicInteger();
    private final Map<Integer, Montre> montres = Collections.synchronizedMap(new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Montre> plusAncien) {
            return size() > MONTRES_MAX;
        }
    });

    public QuiVend(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void chat(AsyncChatEvent evenement) {
        ConfigQuiVend config = this.plugin.configQuiVend();
        Player joueur = evenement.getPlayer();
        if (!config.actif() || !attenteFinie(joueur, config)) {
            return;
        }
        Component message = evenement.message();
        this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
                chercher(joueur, PlainTextComponentSerializer.plainText().serialize(message), config);
            } catch (RuntimeException e) {
                this.plugin.getLogger().log(Level.WARNING, "Phrase du chat non lue : " + e.getMessage(), e);
            }
        });
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.reponses.remove(evenement.getPlayer().getUniqueId());
    }

    private boolean attenteFinie(Player joueur, ConfigQuiVend config) {
        Long derniere = this.reponses.get(joueur.getUniqueId());
        return derniere == null || System.currentTimeMillis() - derniere >= config.attenteMs();
    }

    /** En arrière-plan : le premier objet reconnu de la phrase, puis la réponse sur le fil du serveur. */
    private void chercher(Player joueur, String texte, ConfigQuiVend config) {
        List<PhraseVendeur.Demande> demandes = config.phrases().lire(texte);
        if (demandes.isEmpty()) {
            return;
        }
        Reconnaissance<ItemStack> reconnaissance = IndexObjets.reconnaissance(this.plugin, config);
        for (PhraseVendeur.Demande demande : demandes) {
            Reconnaissance.Trouve<ItemStack> trouve = reconnaissance.reconnaitre(demande.objet(), demande.achat());
            if (!trouve.rien()) {
                this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> repondre(joueur, demande.objet(), trouve, config),
                        config.delaiTicks());
                return;
            }
        }
    }

    private void repondre(Player joueur, String nomTape, Reconnaissance.Trouve<ItemStack> trouve, ConfigQuiVend config) {
        // un joueur peut porter le nom d'un objet : « j'achète Cactus ! » lui parle
        if (!joueur.isOnline() || !joueur.hasPermission(Permissions.USE) || this.plugin.echanges().enPause()
                || this.plugin.getServer().getPlayerExact(nomTape) != null || !attenteFinie(joueur, config)) {
            return;
        }
        // le même objet sous plusieurs formes (un outil usé…) : celle que le plus de shops vendent, l'ordinaire à égalité
        ItemStack modele = null;
        String identite = null;
        List<Annuaire.Vendeur> vendeurs = List.of();
        for (ItemStack objet : trouve.objets()) {
            String sienne = this.plugin.lecteur().identite(objet).cle();
            List<Annuaire.Vendeur> siens = this.plugin.annuaire().vendeurs(joueur, sienne);
            if (modele == null || siens.size() > vendeurs.size()) {
                modele = objet;
                identite = sienne;
                vendeurs = siens;
            }
        }
        if (!vendeurs.isEmpty() || trouve.sur()) {
            this.reponses.put(joueur.getUniqueId(), System.currentTimeMillis());
            dire(joueur, modele, identite, vendeurs, config.shopsMontres());
        }
    }

    private void dire(Player joueur, ItemStack modele, String identite, List<Annuaire.Vendeur> vendeurs, int montres) {
        Messages m = this.plugin.messages();
        Map<String, String> v = Map.of("objet", this.plugin.nomObjet(modele), "n", Prix.ecrireEntier(vendeurs.size()));
        int numero = this.numeros.incrementAndGet();
        this.montres.put(numero, new Montre(joueur.getUniqueId(), identite, modele));
        if (vendeurs.isEmpty()) {
            if (this.plugin.alertesObjets().attend(joueur, identite)) {
                m.envoyer(joueur, "info.vendeurs.aucun-attendu", v);
            } else {
                joueur.sendMessage(m.chatAvec("info.vendeurs.aucun", v, m.bouton("info.vendeurs.bouton-prevenir", COMMANDE + " alerte " + numero)));
            }
            return;
        }
        m.envoyer(joueur, m.accord("info.vendeurs.titre", vendeurs.size()), v);
        for (Annuaire.Vendeur vendeur : vendeurs.subList(0, Math.min(montres, vendeurs.size()))) {
            joueur.sendMessage(m.texteAvec("info.vendeurs.ligne", Map.of("prix", Prix.ecrire(vendeur.prix()),
                    "ile", this.plugin.nomDuShop(vendeur.shop()), "stock", Prix.ecrireEntier(vendeur.stock())), "bouton", boutonAller(m, vendeur.shop())));
        }
        joueur.sendMessage(m.texteAvec("info.vendeurs.fin", v, "bouton", m.bouton("info.vendeurs.bouton-page", COMMANDE + " objet " + numero)));
    }

    /** « Y aller » : la même téléportation que « Shops joueurs ». */
    static Component boutonAller(Messages m, Shop shop) {
        return m.bouton("info.vendeurs.bouton-aller", COMMANDE + " aller " + shop.id());
    }

    /**
     * Le clic d'un bouton de ces messages : /shopsjoueurs aller <shop>, objet <numéro>, alerte <numéro> ou alerte liste. Faux si
     * ce n'en est pas un. Sur le fil du serveur, par un joueur qui a le droit d'ouvrir « Shops joueurs ».
     */
    public boolean clic(Player joueur, String action, String argument) {
        switch (action) {
            case "aller" -> {
                Optional<Shop> shop = nombre(argument).flatMap(this.plugin.registre()::parId).filter(s -> s.type() == Shop.Type.JOUEUR);
                if (shop.isPresent()) {
                    this.plugin.teleportation().envoyer(joueur, shop.get());
                } else {
                    refuser(joueur, "erreur.shop-parti");
                }
            }
            case "objet" -> montre(joueur, argument).ifPresent(montre -> {
                this.plugin.settings().sonNavigation().jouer(joueur);
                new MenuObjet(this.plugin, joueur, montre.identite(), MenuAnnuaire.Mode.POPULAIRE, null, 0).ouvrir(joueur);
            });
            case "alerte" -> {
                if (argument.equals("liste")) {
                    this.plugin.settings().sonNavigation().jouer(joueur);
                    new MenuAlertes(this.plugin, joueur).ouvrir(joueur);
                } else {
                    montre(joueur, argument).ifPresent(montre -> this.plugin.alertesObjets().poser(joueur, montre.modele()));
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private Optional<Montre> montre(Player joueur, String numero) {
        Optional<Montre> montre = nombre(numero).map(n -> this.montres.get(n.intValue())).filter(m -> m.joueur().equals(joueur.getUniqueId()));
        if (montre.isEmpty()) {
            refuser(joueur, "erreur.bouton-ancien");
        }
        return montre;
    }

    private void refuser(Player joueur, String cle) {
        this.plugin.settings().sonRefus().jouer(joueur);
        this.plugin.messages().envoyer(joueur, cle);
    }

    private static Optional<Long> nombre(String texte) {
        try {
            return Optional.of(Long.parseLong(texte));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
