package org.Cry_Legende.sHShopJoueur.dialogues;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.socle.DialogBlindness;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Fenêtre « Confirmer / Annuler » (gros achat, gros rachat). La suite se lance sur le fil du serveur. */
public final class DialogueConfirmation implements Listener {

    private static final int LARGEUR = 300;

    private record Attente(String jeton, Consumer<Player> siOui, Consumer<Player> siNon, List<Consumer<Player>> choix) {

        Attente(String jeton, Consumer<Player> siOui, Consumer<Player> siNon) {
            this(jeton, siOui, siNon, List.of());
        }
    }

    /** Un bouton d'une fenêtre à plusieurs choix : son texte, ce qu'il explique au survol, et sa suite. */
    public record Choix(Component texte, Component explication, Consumer<Player> action) {
    }

    private final DialogBlindness aveuglement;
    private final Consumer<Runnable> surLeFilDuServeur;
    private final Map<UUID, Attente> attentes = new ConcurrentHashMap<>();

    public DialogueConfirmation(DialogBlindness aveuglement, Consumer<Runnable> surLeFilDuServeur) {
        this.aveuglement = aveuglement;
        this.surLeFilDuServeur = surLeFilDuServeur;
    }

    /** « lignes » : titre puis question ; « siNon » est aussi appelé quand le joueur ferme la fenêtre autrement. */
    public void demander(Player joueur, List<Component> lignes, Component oui, Component non, Consumer<Player> siOui,
                         Consumer<Player> siNon) {
        String jeton = Long.toHexString(ThreadLocalRandom.current().nextLong());
        this.attentes.put(joueur.getUniqueId(), new Attente(jeton, siOui, siNon));
        List<DialogBody> corps = new ArrayList<>();
        for (Component ligne : lignes) {
            corps.add(DialogBody.plainMessage(ligne, LARGEUR));
        }
        ActionButton valider = ActionButton.builder(oui).width(150)
                .action(DialogAction.customClick(Key.key(DialogueCreation.NAMESPACE, "confirmation/" + jeton + "/oui"), null)).build();
        ActionButton annuler = ActionButton.builder(non).width(150)
                .action(DialogAction.customClick(Key.key(DialogueCreation.NAMESPACE, "confirmation/" + jeton + "/non"), null)).build();
        DialogBase base = DialogBase.builder(Component.empty()).canCloseWithEscape(true).body(corps).build();
        this.aveuglement.show(joueur, Dialog.create(f -> f.empty().base(base).type(DialogType.confirmation(valider, annuler))));
    }

    /**
     * Fenêtre à plusieurs choix, un bouton par ligne, puis « annuler » en bas ; « siAnnule » est aussi appelé quand le
     * joueur ferme la fenêtre autrement.
     */
    public void choisir(Player joueur, List<Component> lignes, List<Choix> choix, Component annuler, Consumer<Player> siAnnule) {
        String jeton = Long.toHexString(ThreadLocalRandom.current().nextLong());
        this.attentes.put(joueur.getUniqueId(), new Attente(jeton, qui -> { }, siAnnule, choix.stream().map(Choix::action).toList()));
        List<DialogBody> corps = new ArrayList<>();
        for (Component ligne : lignes) {
            corps.add(DialogBody.plainMessage(ligne, LARGEUR));
        }
        List<ActionButton> boutons = new ArrayList<>();
        for (int i = 0; i < choix.size(); i++) {
            Choix c = choix.get(i);
            boutons.add(ActionButton.builder(c.texte()).tooltip(c.explication()).width(LARGEUR)
                    .action(DialogAction.customClick(Key.key(DialogueCreation.NAMESPACE, "confirmation/" + jeton + "/choix" + i), null)).build());
        }
        ActionButton sortie = ActionButton.builder(annuler).width(150)
                .action(DialogAction.customClick(Key.key(DialogueCreation.NAMESPACE, "confirmation/" + jeton + "/non"), null)).build();
        DialogBase base = DialogBase.builder(Component.empty()).canCloseWithEscape(true).body(corps).build();
        this.aveuglement.show(joueur, Dialog.create(f -> f.empty().base(base)
                .type(DialogType.multiAction(boutons).exitAction(sortie).columns(1).build())));
    }

    @EventHandler
    public void clic(PlayerCustomClickEvent evenement) {
        Key cle = evenement.getIdentifier();
        if (!DialogueCreation.NAMESPACE.equals(cle.namespace()) || !cle.value().startsWith("confirmation/")
                || !(evenement.getCommonConnection() instanceof PlayerGameConnection connexion)) {
            return;
        }
        Player joueur = connexion.getPlayer();
        String[] morceaux = cle.value().split("/");
        Attente attente = this.attentes.get(joueur.getUniqueId());
        if (attente == null || morceaux.length < 3 || !attente.jeton().equals(morceaux[1])) {
            return;
        }
        this.attentes.remove(joueur.getUniqueId());
        this.surLeFilDuServeur.accept(() -> {
            this.aveuglement.close(joueur);
            if ("oui".equals(morceaux[2])) {
                attente.siOui().accept(joueur);
            } else if (morceaux[2].startsWith("choix")) {
                int numero;
                try {
                    numero = Integer.parseInt(morceaux[2].substring(5));
                } catch (NumberFormatException e) {
                    numero = -1;
                }
                if (numero >= 0 && numero < attente.choix().size()) {
                    attente.choix().get(numero).accept(joueur);
                } else {
                    attente.siNon().accept(joueur);
                }
            } else {
                attente.siNon().accept(joueur);
            }
        });
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.attentes.remove(evenement.getPlayer().getUniqueId());
    }
}
