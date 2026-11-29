package org.Cry_Legende.sHShopJoueur.echanges;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.Settings;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.donnees.Noms;
import org.Cry_Legende.sHShopJoueur.prix.Prix;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/**
 * Ce que voit et entend le client après un échange : une ligne de chat au format des gains de SkyHand, et pour un
 * échange accroupi le résultat sous le viseur (le joueur regarde le coffre). Un refus donne toujours sa raison, au même
 * endroit. Sons de la charte : validation pour un échange réussi, refus sinon.
 */
public final class Retours {

    private static final Title.Times RAPIDE = Title.Times.times(Duration.ZERO, Duration.ofMillis(1200), Duration.ofMillis(300));

    private Retours() {
    }

    /** Clé de messages.yml de la raison d'un refus, par exemple raisons.rupture. */
    public static String cleRaison(CalculEchange.Raison raison) {
        return "raisons." + raison.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static void annoncer(Player client, Shop shop, boolean achat, ServiceEchanges.Resultat resultat, String nomObjet,
                                boolean sousLeViseur, Messages messages, Settings settings, Noms noms) {
        if (!resultat.ok()) {
            Component raison = messages.texte(cleRaison(resultat.raison()), Map.of("objet", nomObjet));
            if (sousLeViseur) {
                client.showTitle(Title.title(Component.empty(), raison, RAPIDE));
            } else {
                client.sendMessage(messages.chat("erreur.echange", Map.of("raison", messages.brut(cleRaison(resultat.raison()),
                        Map.of("objet", nomObjet)))));
            }
            settings.sonRefus().jouer(client);
            return;
        }
        Map<String, String> v = Map.of("objets", String.valueOf(resultat.objets()), "objet", nomObjet,
                "prix", Prix.ecrire(resultat.prix()), "proprietaire", noms.nom(shop.proprietaire()));
        messages.envoyer(client, achat ? "succes.achat" : "succes.vente", v);
        if (sousLeViseur) {
            client.showTitle(Title.title(Component.empty(), messages.texte(achat ? "sous-titres.achat" : "sous-titres.vente", v),
                    RAPIDE));
        }
        settings.sonValidation().jouer(client);
    }
}
