package org.Cry_Legende.sHShopJoueur.commandes;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.donnees.DepotReglages;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** /cstoggle : active ou éteint les messages de vente en direct (ancienne commande de ChestShop gardée). */
public final class CommandeJoueur implements CommandExecutor {

    private final SHShopJoueur plugin;

    public CommandeJoueur(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender expediteur, @NotNull Command commande, @NotNull String etiquette,
                             @NotNull String[] arguments) {
        if (!(expediteur instanceof Player joueur)) {
            this.plugin.messages().envoyer(expediteur, "erreur.console");
            return true;
        }
        DepotReglages.Reglages actuels = this.plugin.notifications().reglages(joueur.getUniqueId());
        DepotReglages.Reglages nouveaux = new DepotReglages.Reglages(!actuels.direct(), actuels.alertes(), actuels.resume());
        this.plugin.notifications().changer(joueur.getUniqueId(), nouveaux);
        this.plugin.messages().envoyer(joueur, nouveaux.direct() ? "succes.direct-active" : "info.direct-eteint");
        this.plugin.settings().sonClic().jouer(joueur);
        return true;
    }
}
