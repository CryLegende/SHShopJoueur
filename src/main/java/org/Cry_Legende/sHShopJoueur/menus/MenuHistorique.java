package org.Cry_Legende.sHShopJoueur.menus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.DepotStats;
import org.Cry_Legende.sHShopJoueur.echanges.ServiceEchanges;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Historique des shops d'un joueur (/ventes, « Mes shops ») : ses ventes et ses rachats, du plus récent au plus ancien,
 * chacun montré avec l'objet échangé ; les échanges qui se suivent avec le même client ne font qu'une ligne. Un clic sur
 * une ligne emmène au shop. Au milieu de la ligne de vitre, le bilan du jour, de 7 et de 30 jours ; en bas, le filtre
 * (tout, ventes, rachats), les pages et Retour. Cases et objets dans menus/historique.yml.
 */
public final class MenuHistorique extends Menu {

    public static final List<String> BOUTONS = List.of("filtre", "precedent", "suivant", "retour", "bilan", "vide");

    /** Échanges lus au plus, les plus récents, avant d'être regroupés. */
    static final int LUS = 1000;

    /** Joueurs dont l'historique est en cours de lecture : un /ventes répété pendant ce temps n'en relance pas une autre. */
    private static final java.util.Set<UUID> EN_LECTURE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final SHShopJoueur plugin;
    private final Player joueur;
    /** Le joueur regarde ses propres shops (pas le staff par /shshopjoueur history) : clic vers le shop et Retour. */
    private final boolean siens;
    private final List<LignesHistorique.Ligne> toutes;
    private final DepotStats.Bilan bilan;
    /** Objet montré pour chaque identité (lu une fois par menu). */
    private final Map<String, ItemStack> modeles = new HashMap<>();
    private LignesHistorique.Filtre filtre = LignesHistorique.Filtre.TOUT;
    private int page;

    private MenuHistorique(SHShopJoueur plugin, Player joueur, boolean siens, List<LignesHistorique.Ligne> toutes,
                           DepotStats.Bilan bilan) {
        super(6, plugin.messages().texte("menus.historique.titre", Map.of()));
        this.plugin = plugin;
        this.joueur = joueur;
        this.siens = siens;
        this.toutes = toutes;
        this.bilan = bilan;
        construire();
    }

    private void construire() {
        vider();
        ConfigMenu config = this.plugin.configHistorique();
        Messages m = this.plugin.messages();
        poserCadreDeListe(config);
        List<LignesHistorique.Ligne> lignes = LignesHistorique.filtrer(this.toutes, this.filtre);
        int pages = Math.max(1, (lignes.size() + PAR_PAGE - 1) / PAR_PAGE);
        this.page = Math.min(this.page, pages - 1);
        if (lignes.isEmpty()) {
            String cle = switch (this.filtre) {
                case TOUT -> "menus.historique.vide";
                case VENTES -> "menus.historique.vide-ventes";
                case RACHATS -> "menus.historique.vide-rachats";
            };
            poser(config.caseDe("vide"), objetSimple(config.objet("vide", "objet"), m.texte(cle, Map.of()),
                    m.lignes("menus.historique.vide-description", Map.of())), null);
        }
        long maintenant = System.currentTimeMillis();
        int debut = this.page * PAR_PAGE;
        for (int i = 0; i < PAR_PAGE && debut + i < lignes.size(); i++) {
            LignesHistorique.Ligne ligne = lignes.get(debut + i);
            Shop shop = this.plugin.registre().parId(ligne.shopId()).filter(s -> !s.retire()).orElse(null);
            // le staff qui regarde l'historique d'un autre ne s'y fait pas emmener (ce serait une visite du shop)
            poser(i, icone(ligne, shop, m, maintenant), shop == null || !this.siens ? null : clic -> {
                this.joueur.closeInventory();
                this.plugin.teleportation().envoyer(this.joueur, shop);
            });
        }
        poser(config.caseDe("filtre"), boutonFiltre(config, m), clic -> {
            this.plugin.settings().sonClic().jouer(this.joueur);
            this.filtre = this.filtre.suivant();
            this.page = 0;
            construire();
        });
        poser(config.caseDe("bilan"), objetSimple(config.objet("bilan", "objet"), m.texte("menus.historique.bilan-nom", Map.of()),
                lignesBilan(m)), null);
        Map<String, String> v = Map.of("page", String.valueOf(this.page + 1), "pages", String.valueOf(pages));
        if (this.page > 0) {
            poser(config.caseDe("precedent"), objetSimple(config.objet("precedent", "objet"), m.texte("menus.annuaire.precedent-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page - 1));
        }
        if (this.page < pages - 1) {
            poser(config.caseDe("suivant"), objetSimple(config.objet("suivant", "objet"), m.texte("menus.annuaire.suivant-nom", Map.of()),
                    m.lignes("menus.annuaire.page", v)), clic -> tourner(this.page + 1));
        }
        if (this.siens) {
            poser(config.caseDe("retour"), objetSimple(config.objet("retour", "objet"), m.texte("menus.annuaire.retour-nom", Map.of()),
                    List.of()), clic -> {
                        this.plugin.settings().sonNavigation().jouer(this.joueur);
                        new MenuMesShops(this.plugin, this.joueur).ouvrir(this.joueur);
                    });
        }
    }

    /** L'objet échangé, à sa quantité (au plus une pile), avec qui, combien, quand et où. */
    private ItemStack icone(LignesHistorique.Ligne ligne, Shop shop, Messages m, long maintenant) {
        ItemStack modele = modele(ligne, shop);
        // le nom tel que l'étiquette l'écrit quand l'objet est connu, sinon le nom noté au moment de l'échange
        Component nomObjet = modele != null ? this.plugin.nomColore(modele) : Component.text(ligne.nom(), NamedTextColor.WHITE);
        Map<String, String> v = Map.of("client", ligne.client(), "objets", Prix.ecrireEntier(ligne.objets()),
                "prix", Prix.ecrire(ligne.prix()), "unite", Prix.ecrire(ligne.prixUnitaire()), "fois", Prix.ecrireEntier(ligne.fois()),
                "quand", depuis(m, maintenant - ligne.dernier()));
        Component nom = m.texteAvec(ligne.achat() ? "menus.historique.vente-nom" : "menus.historique.rachat-nom", v, "objet", nomObjet);
        List<Component> description = new ArrayList<>();
        description.add(Component.empty());
        description.add(m.texte(ligne.achat() ? "menus.historique.gain" : "menus.historique.cout", v));
        if (ligne.objets() > 1) {
            description.add(m.texte("menus.historique.unite", v));
        }
        if (ligne.fois() > 1) {
            description.add(m.texte("menus.historique.fois", v));
        }
        if (shop != null) {
            description.add(m.texte("menus.historique.lieu", Map.of("x", String.valueOf(shop.bloc().x()),
                    "y", String.valueOf(shop.bloc().y()), "z", String.valueOf(shop.bloc().z()))));
        } else {
            description.add(m.texte("menus.historique.retire", Map.of()));
        }
        description.add(Component.empty());
        description.add(m.texte("menus.historique.quand", v));
        if (shop != null && this.siens) {
            description.add(Component.empty());
            description.add(m.texte("menus.historique.clic", Map.of()));
        }
        ItemStack base = modele != null ? modele : ItemStack.of(materiauDe(ligne.identite()));
        int quantite = (int) Math.min(Integer.MAX_VALUE, Math.max(1, ligne.objets()));
        // seulement ce que l'historique dit : la description propre de l'objet allongerait chaque ligne
        ItemStack icone = vitrine(sansDescription(base), nom, description, quantite);
        return icone;
    }

    /**
     * L'objet de cet échange : celui du shop s'il vend toujours le même objet, sinon celui d'un autre shop du même objet,
     * sinon rien (l'icône prend alors le seul objet du jeu lu dans l'identité).
     */
    private ItemStack modele(LignesHistorique.Ligne ligne, Shop shop) {
        if (this.modeles.containsKey(ligne.identite())) {
            return this.modeles.get(ligne.identite());
        }
        ItemStack trouve = null;
        List<Shop> candidats = new ArrayList<>();
        if (shop != null && shop.identite().equals(ligne.identite())) {
            candidats.add(shop);
        }
        candidats.addAll(this.plugin.registre().parIdentite(ligne.identite()));
        for (Shop candidat : candidats) {
            try {
                trouve = ServiceEchanges.modele(candidat);
                break;
            } catch (RuntimeException e) {
                // objet de ce shop illisible : un autre shop du même objet le donne
            }
        }
        this.modeles.put(ligne.identite(), trouve);
        return trouve;
    }

    /** L'objet du jeu écrit dans une identité (« famille|minecraft:diamond|… »), ou un coffre si elle n'en dit rien. */
    static Material materiauDe(String identite) {
        String[] morceaux = identite == null ? new String[0] : identite.split("\\|");
        Material materiau = morceaux.length > 1 ? Material.matchMaterial(morceaux[1]) : null;
        return materiau != null && materiau.isItem() && !materiau.isAir() ? materiau : Material.CHEST;
    }

    private static ItemStack sansDescription(ItemStack objet) {
        ItemStack copie = objet.clone();
        org.bukkit.inventory.meta.ItemMeta meta = copie.getItemMeta();
        if (meta != null && meta.hasLore()) {
            meta.lore(null);
            copie.setItemMeta(meta);
        }
        return copie;
    }

    private ItemStack boutonFiltre(ConfigMenu config, Messages m) {
        List<Component> description = new ArrayList<>();
        description.add(Component.empty());
        for (LignesHistorique.Filtre f : LignesHistorique.Filtre.values()) {
            description.add(m.texte(f == this.filtre ? "menus.historique.filtre-actif" : "menus.historique.filtre-autre",
                    Map.of("filtre", nomFiltre(m, f))));
        }
        description.add(Component.empty());
        description.add(m.texte("menus.historique.filtre-clic", Map.of()));
        return objetSimple(config.objet("filtre", "objet"), m.texte("menus.historique.filtre-nom",
                Map.of("filtre", nomFiltre(m, this.filtre))), description);
    }

    private static String nomFiltre(Messages m, LignesHistorique.Filtre f) {
        return m.brut("menus.historique.filtres." + f.name().toLowerCase(Locale.ROOT), Map.of());
    }

    /** Ventes puis rachats, chacun sur aujourd'hui, 7 jours et 30 jours ; un côté vide sur 30 jours n'est pas montré. */
    private List<Component> lignesBilan(Messages m) {
        List<Component> lignes = new ArrayList<>();
        if (this.bilan == null) {
            lignes.add(Component.empty());
            lignes.add(m.texte("menus.historique.bilan-illisible", Map.of()));
            return lignes;
        }
        if (this.bilan.mois().vide()) {
            lignes.add(Component.empty());
            lignes.add(m.texte("menus.historique.bilan-aucun", Map.of()));
            return lignes;
        }
        DepotStats.Periode[] periodes = {this.bilan.jour(), this.bilan.semaine(), this.bilan.mois()};
        String[] noms = {"jour", "semaine", "mois"};
        if (this.bilan.mois().ventes() > 0) {
            lignes.add(Component.empty());
            lignes.add(m.texte("menus.historique.bilan-ventes", Map.of()));
            for (int i = 0; i < periodes.length; i++) {
                lignes.add(m.texte("menus.historique.bilan-gain", Map.of("periode", m.brut("menus.historique.periodes." + noms[i], Map.of()),
                        "prix", Prix.ecrire(periodes[i].gains()))));
            }
        }
        if (this.bilan.mois().rachats() > 0) {
            lignes.add(Component.empty());
            lignes.add(m.texte("menus.historique.bilan-rachats", Map.of()));
            for (int i = 0; i < periodes.length; i++) {
                lignes.add(m.texte("menus.historique.bilan-cout", Map.of("periode", m.brut("menus.historique.periodes." + noms[i], Map.of()),
                        "prix", Prix.ecrire(periodes[i].couts()))));
            }
        }
        return lignes;
    }

    private void tourner(int nouvelle) {
        this.plugin.settings().sonNavigation().jouer(this.joueur);
        this.page = nouvelle;
        construire();
    }

    /** L'historique des shops de l'île dont ce joueur gère les coffres, lu en arrière-plan puis ouvert. */
    public static void ouvrir(SHShopJoueur plugin, Player joueur) {
        lancer(plugin, joueur, plugin.acces().ileGeree(joueur.getUniqueId()).orElse(null), joueur.getUniqueId(), true);
    }

    /** L'historique des shops de l'île de ce joueur, montré à un membre du staff (/shshopjoueur history). */
    public static void ouvrir(SHShopJoueur plugin, Player joueur, UUID cible) {
        lancer(plugin, joueur, plugin.acces().numeroIleDuJoueur(cible).orElse(null), cible, joueur.getUniqueId().equals(cible));
    }

    /** « ile » null : les shops que « proprietaire » a posés hors d'une île. */
    private static void lancer(SHShopJoueur plugin, Player joueur, UUID ile, UUID proprietaire, boolean siens) {
        long ecart = plugin.settings().historiqueRegroupementMinutes() * 60_000L;
        if (!EN_LECTURE.add(joueur.getUniqueId())) {
            return;
        }
        plugin.arrierePlan().execute(() -> {
            try {
                lire(plugin, joueur, ile, proprietaire, siens, ecart);
            } finally {
                EN_LECTURE.remove(joueur.getUniqueId());
            }
        });
    }

    /** Sur le fil d'arrière-plan : l'historique et le bilan lus en base, puis le menu ouvert sur le fil du serveur. */
    private static void lire(SHShopJoueur plugin, Player joueur, UUID ile, UUID proprietaire, boolean siens, long ecart) {
        List<LignesHistorique.Ligne> lignes;
        try {
            lignes = LignesHistorique.regrouper(plugin.depotStats().historique(ile, proprietaire, plugin.noms().tous(), LUS), ecart);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Historique de " + joueur.getName() + " illisible : " + e.getMessage());
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.messages().envoyer(joueur, "erreur.base"));
            return;
        }
        DepotStats.Bilan bilan;
        try {
            ZonedDateTime minuit = ZonedDateTime.now(ZoneId.systemDefault()).truncatedTo(ChronoUnit.DAYS);
            long maintenant = System.currentTimeMillis();
            bilan = plugin.depotStats().bilan(ile, proprietaire, minuit.toInstant().toEpochMilli(), maintenant - 7L * 86_400_000L,
                    maintenant - 30L * 86_400_000L);
        } catch (Exception e) {
            // l'historique s'ouvre quand même, le bilan le dit
            plugin.getLogger().log(Level.WARNING, "Bilan des shops de " + joueur.getName() + " illisible : " + e.getMessage());
            bilan = null;
        }
        DepotStats.Bilan lu = bilan;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (joueur.isOnline()) {
                new MenuHistorique(plugin, joueur, siens, lignes, lu).ouvrir(joueur);
            }
        });
    }

    /** « à l'instant », « il y a 5 min », « il y a 3 h », « il y a 2 j » (textes de messages.yml). */
    static String depuis(Messages m, long ms) {
        long minutes = Math.max(0, ms) / 60_000;
        if (minutes < 1) {
            return m.brut("menus.historique.temps.instant", Map.of());
        }
        if (minutes < 60) {
            return m.brut("menus.historique.temps.minutes", Map.of("n", String.valueOf(minutes)));
        }
        long heures = minutes / 60;
        if (heures < 24) {
            return m.brut("menus.historique.temps.heures", Map.of("n", String.valueOf(heures)));
        }
        return m.brut("menus.historique.temps.jours", Map.of("n", String.valueOf(heures / 24)));
    }
}
