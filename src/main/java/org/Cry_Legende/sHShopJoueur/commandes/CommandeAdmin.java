package org.Cry_Legende.sHShopJoueur.commandes;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.Cry_Legende.sHShopJoueur.coffre.Niveaux;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/** /shshopjoueur : sous-commandes du staff, chacune avec sa permission shshopjoueur.admin.<sous-commande>. */
public final class CommandeAdmin implements TabExecutor {

    private final SHShopJoueur plugin;
    private final Map<String, BiConsumer<CommandSender, String[]>> sousCommandes = new LinkedHashMap<>();

    public CommandeAdmin(SHShopJoueur plugin) {
        this.plugin = plugin;
        this.sousCommandes.put("info", this::info);
        this.sousCommandes.put("pause", (s, a) -> pause(s, true));
        this.sousCommandes.put("resume", (s, a) -> pause(s, false));
        this.sousCommandes.put("reload", this::reload);
        this.sousCommandes.put("give", this::give);
        this.sousCommandes.put("migration", this::migration);
    }

    /** Ajoute une sous-commande (les phases suivantes : close, transfer, history, migration, assets). */
    public void ajouter(String nom, BiConsumer<CommandSender, String[]> action) {
        this.sousCommandes.put(nom, action);
    }

    @Override
    public boolean onCommand(CommandSender expediteur, Command commande, String label, String[] args) {
        BiConsumer<CommandSender, String[]> action = args.length == 0 ? null : this.sousCommandes.get(args[0].toLowerCase());
        if (action == null || !expediteur.hasPermission("shshopjoueur.admin." + args[0].toLowerCase())) {
            List<String> permises = permises(expediteur);
            if (permises.isEmpty()) {
                this.plugin.messages().envoyer(expediteur, "erreur.permission");
            } else {
                this.plugin.messages().envoyer(expediteur, "info.usage",
                        Map.of("usage", "/" + label + " <" + String.join("|", permises) + ">"));
            }
            return true;
        }
        action.accept(expediteur, args);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender expediteur, Command commande, String label, String[] args) {
        if (args.length == 1) {
            return permises(expediteur).stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return null;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("migration")) {
            return java.util.stream.Stream.of("start", "status", "report").filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }

    private List<String> permises(CommandSender expediteur) {
        List<String> permises = new ArrayList<>();
        for (String nom : this.sousCommandes.keySet()) {
            if (expediteur.hasPermission("shshopjoueur.admin." + nom)) {
                permises.add(nom);
            }
        }
        return permises;
    }

    private void info(CommandSender expediteur, String[] args) {
        if (!(expediteur instanceof Player joueur)) {
            this.plugin.messages().envoyer(expediteur, "erreur.console");
            return;
        }
        Block vise = joueur.getTargetBlockExact(6);
        Optional<Shop> shop = vise == null ? Optional.empty() : this.plugin.registre().parBloc(CleBloc.de(vise));
        if (shop.isEmpty()) {
            this.plugin.messages().envoyer(joueur, "erreur.pas-de-shop-vise");
            return;
        }
        Shop s = shop.get();
        synchronized (s) {
            this.plugin.messages().envoyer(joueur, "info.fiche-shop", Map.of(
                    "id", String.valueOf(s.id()),
                    "proprietaire", this.plugin.noms().nom(s.proprietaire()),
                    "niveau", Niveaux.romain(s.niveau()),
                    "lot", String.valueOf(s.lot()),
                    "vente", s.vend() ? Prix.ecrire(s.prixVente()) : "-",
                    "rachat", s.rachete() ? Prix.ecrire(s.prixRachat()) : "-",
                    "stock", String.valueOf(this.plugin.stocks().stock(s).compter(s.identite())),
                    "identite", s.identite()));
        }
    }

    private void pause(CommandSender expediteur, boolean enPause) {
        this.plugin.echanges().pause(enPause);
        this.plugin.messages().envoyer(expediteur, enPause ? "alerte.echanges-coupes" : "succes.echanges-rouverts");
    }

    private void reload(CommandSender expediteur, String[] args) {
        try {
            this.plugin.recharger();
            this.plugin.messages().envoyer(expediteur, "succes.rechargement",
                    Map.of("fichiers", String.valueOf(SHShopJoueur.fichiersRelus())));
        } catch (Exception e) {
            String message = e.getMessage() == null ? "" : e.getMessage();
            int separation = message.indexOf(" : ");
            this.plugin.messages().envoyer(expediteur, "erreur.rechargement", Map.of(
                    "fichier", separation > 0 ? message.substring(0, separation) : "?",
                    "erreur", separation > 0 ? message.substring(separation + 3) : message));
        }
    }

    /** Reprise des shops ChestShop : start (la lancer), status (où elle en est), report (rapport par pancarte). */
    private void migration(CommandSender expediteur, String[] args) {
        String quoi = args.length < 2 ? "status" : args[1].toLowerCase();
        switch (quoi) {
            case "start" -> {
                if (this.plugin.conversion() == null) {
                    this.plugin.messages().envoyer(expediteur, "erreur.migration-sans-chestshop");
                } else {
                    this.plugin.conversion().demarrer(expediteur);
                }
            }
            case "report" -> this.plugin.annoncesMigration().rapport(expediteur);
            case "status" -> {
                if (this.plugin.conversion() == null) {
                    this.plugin.messages().envoyer(expediteur, "erreur.migration-sans-chestshop");
                } else {
                    this.plugin.messages().envoyer(expediteur, "info.migration-etat", this.plugin.conversion().etat());
                }
            }
            default -> this.plugin.messages().envoyer(expediteur, "info.usage", Map.of("usage", "/shshopjoueur migration <start|status|report>"));
        }
    }

    private void give(CommandSender expediteur, String[] args) {
        if (args.length < 2) {
            this.plugin.messages().envoyer(expediteur, "info.usage", Map.of("usage", "/shshopjoueur give <joueur> [niveau]"));
            return;
        }
        Player cible = Bukkit.getPlayerExact(args[1]);
        if (cible == null) {
            this.plugin.messages().envoyer(expediteur, "erreur.joueur-introuvable", Map.of("joueur", args[1]));
            return;
        }
        int niveau = 1;
        if (args.length >= 3) {
            try {
                niveau = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                niveau = 0;
            }
            if (niveau < 1 || niveau > this.plugin.settings().niveauMaximum()) {
                this.plugin.messages().envoyer(expediteur, "erreur.niveau-invalide",
                        Map.of("max", String.valueOf(this.plugin.settings().niveauMaximum())));
                return;
            }
        }
        ItemStack coffre = CoffreBoutique.creer(this.plugin.messages(), this.plugin.settings(), niveau, null, null);
        for (ItemStack reste : cible.getInventory().addItem(coffre).values()) {
            cible.getWorld().dropItemNaturally(cible.getLocation(), reste);
        }
        this.plugin.messages().envoyer(expediteur, "succes.coffre-donne",
                Map.of("niveau", Niveaux.romain(niveau), "joueur", cible.getName()));
    }
}
