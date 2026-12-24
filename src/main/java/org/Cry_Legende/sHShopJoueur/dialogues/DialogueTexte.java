package org.Cry_Legende.sHShopJoueur.dialogues;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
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
import java.util.function.BiConsumer;

/** Petite fenêtre avec un seul champ de texte (recherche d'un objet, d'un shop). */
public final class DialogueTexte implements Listener {

    private static final int LARGEUR = 300;

    private record Attente(String jeton, BiConsumer<Player, String> suite) {
    }

    private final DialogBlindness aveuglement;
    private final Map<UUID, Attente> attentes = new ConcurrentHashMap<>();

    public DialogueTexte(DialogBlindness aveuglement) {
        this.aveuglement = aveuglement;
    }

    /** « lignes » : titre sur deux lignes puis explication ; « suite » reçoit le texte tapé (fenêtre déjà fermée). */
    public void ouvrir(Player joueur, List<Component> lignes, Component champ, Component bouton, Component annuler,
                       BiConsumer<Player, String> suite) {
        String jeton = Long.toHexString(ThreadLocalRandom.current().nextLong());
        this.attentes.put(joueur.getUniqueId(), new Attente(jeton, suite));
        List<DialogBody> corps = new ArrayList<>();
        for (Component ligne : lignes) {
            corps.add(DialogBody.plainMessage(ligne, LARGEUR));
        }
        ActionButton valider = ActionButton.builder(bouton).width(150)
                .action(DialogAction.customClick(Key.key(DialogueCreation.NAMESPACE, "texte/" + jeton), null)).build();
        ActionButton fermer = ActionButton.builder(annuler).width(150).action(DialogBlindness.closeAction()).build();
        DialogBase base = DialogBase.builder(Component.empty()).canCloseWithEscape(true).body(corps)
                .inputs(List.of(DialogInput.text("texte", champ).width(LARGEUR).maxLength(48).build())).build();
        this.aveuglement.show(joueur, Dialog.create(f -> f.empty().base(base).type(DialogType.confirmation(valider, fermer))));
    }

    @EventHandler
    public void clic(PlayerCustomClickEvent evenement) {
        Key cle = evenement.getIdentifier();
        if (!DialogueCreation.NAMESPACE.equals(cle.namespace()) || !cle.value().startsWith("texte/")
                || !(evenement.getCommonConnection() instanceof PlayerGameConnection connexion)) {
            return;
        }
        Player joueur = connexion.getPlayer();
        Attente attente = this.attentes.remove(joueur.getUniqueId());
        if (attente == null || !cle.value().equals("texte/" + attente.jeton())) {
            return;
        }
        String texte;
        try {
            texte = evenement.getDialogResponseView() == null ? "" : evenement.getDialogResponseView().getText("texte");
        } catch (RuntimeException e) {
            texte = "";
        }
        attente.suite().accept(joueur, texte == null ? "" : texte.trim());
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.attentes.remove(evenement.getPlayer().getUniqueId());
    }
}
