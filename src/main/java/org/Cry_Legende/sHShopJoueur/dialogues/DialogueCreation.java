package org.Cry_Legende.sHShopJoueur.dialogues;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.boutique.SaisieCreation;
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
import java.util.function.Supplier;

/**
 * Fenêtre d'un shop : ce que fait le shop (vendre, racheter, les deux), la taille du lot et les deux prix. Sert à la
 * création et au changement des prix. Une saisie refusée rouvre la fenêtre avec le message en haut, sans clignoter.
 */
public final class DialogueCreation implements Listener {

    public static final String NAMESPACE = "shshopjoueur";
    private static final int LARGEUR = 300;

    /** Valeurs déjà connues (changement de prix) ou proposées par défaut (création). */
    public record Valeurs(SaisieCreation.Mode mode, String lot, String prixVente, String prixRachat) {
    }

    /** Ce qui se passe quand le joueur valide ; rend la clé d'erreur à montrer, ou null si c'est accepté. */
    public interface Validation {
        SaisieCreation.Resultat valider(Player joueur, SaisieCreation.Mode mode, String lot, String vente, String rachat);
    }

    private record Attente(String jeton, Supplier<List<Component>> corps, Valeurs valeurs, boolean edition,
                           Validation validation, Runnable apresSucces) {
    }

    private final DialogBlindness aveuglement;
    private final Supplier<Messages> messages;
    private final Map<UUID, Attente> attentes = new ConcurrentHashMap<>();

    public DialogueCreation(DialogBlindness aveuglement, Supplier<Messages> messages) {
        this.aveuglement = aveuglement;
        this.messages = messages;
    }

    /**
     * Ouvre la fenêtre. « corps » donne les lignes d'explication (objet, ce que le shop acceptera, prix de référence) ;
     * « validation » vérifie et applique la saisie ; « apresSucces » ferme la fenêtre (appelé par le plugin quand
     * l'enregistrement est fini).
     */
    public void ouvrir(Player joueur, Supplier<List<Component>> corps, Valeurs valeurs, boolean edition,
                       Validation validation) {
        String jeton = Long.toHexString(ThreadLocalRandom.current().nextLong());
        Attente attente = new Attente(jeton, corps, valeurs, edition, validation, null);
        this.attentes.put(joueur.getUniqueId(), attente);
        this.aveuglement.show(joueur, construire(attente, null));
    }

    /** Ferme la fenêtre de ce joueur (enregistrement terminé ou annulé). */
    public void fermer(Player joueur) {
        this.attentes.remove(joueur.getUniqueId());
        this.aveuglement.close(joueur);
    }

    /** Garde la fenêtre affichée pendant un enregistrement en base. */
    public void patienter(Player joueur) {
        this.aveuglement.awaitReply(joueur);
    }

    private Dialog construire(Attente attente, Component erreur) {
        Messages m = this.messages.get();
        List<DialogBody> corps = new ArrayList<>();
        corps.add(DialogBody.plainMessage(m.texte("dialogues.creation.titre-1", Map.of()), LARGEUR));
        corps.add(DialogBody.plainMessage(m.texte(attente.edition() ? "dialogues.creation.titre-edition"
                : "dialogues.creation.titre-2", Map.of()), LARGEUR));
        if (erreur != null) {
            corps.add(DialogBody.plainMessage(erreur, LARGEUR));
        }
        for (Component ligne : attente.corps().get()) {
            corps.add(DialogBody.plainMessage(ligne, LARGEUR));
        }
        Valeurs v = attente.valeurs();
        List<SingleOptionDialogInput.OptionEntry> modes = List.of(
                SingleOptionDialogInput.OptionEntry.create("VEND", m.texte("dialogues.creation.mode-vend", Map.of()), v.mode() == SaisieCreation.Mode.VEND),
                SingleOptionDialogInput.OptionEntry.create("RACHETE", m.texte("dialogues.creation.mode-rachete", Map.of()), v.mode() == SaisieCreation.Mode.RACHETE),
                SingleOptionDialogInput.OptionEntry.create("LES_DEUX", m.texte("dialogues.creation.mode-les-deux", Map.of()), v.mode() == SaisieCreation.Mode.LES_DEUX));
        List<DialogInput> champs = List.of(
                DialogInput.singleOption("mode", m.texte("dialogues.creation.champ-mode", Map.of()), modes).width(LARGEUR).build(),
                DialogInput.text("lot", m.texte("dialogues.creation.champ-lot", Map.of())).width(LARGEUR).maxLength(5)
                        .initial(v.lot()).build(),
                DialogInput.text("vente", m.texte("dialogues.creation.champ-vente", Map.of())).width(LARGEUR).maxLength(24)
                        .initial(v.prixVente()).build(),
                DialogInput.text("rachat", m.texte("dialogues.creation.champ-rachat", Map.of())).width(LARGEUR).maxLength(24)
                        .initial(v.prixRachat()).build());
        ActionButton valider = ActionButton.builder(m.texte(attente.edition() ? "dialogues.creation.bouton-enregistrer"
                        : "dialogues.creation.bouton-ouvrir", Map.of())).width(150)
                .action(DialogAction.customClick(Key.key(NAMESPACE, "creation/" + attente.jeton() + "/ok"), null)).build();
        ActionButton annuler = ActionButton.builder(m.texte("dialogues.creation.bouton-annuler", Map.of())).width(150)
                .action(DialogBlindness.closeAction()).build();
        DialogBase base = DialogBlindness.stayOpen(DialogBase.builder(Component.empty()))
                .canCloseWithEscape(true)
                .body(corps)
                .inputs(champs)
                .build();
        return Dialog.create(fabrique -> fabrique.empty().base(base).type(DialogType.confirmation(valider, annuler)));
    }

    @EventHandler
    public void clic(PlayerCustomClickEvent evenement) {
        Key cle = evenement.getIdentifier();
        if (!NAMESPACE.equals(cle.namespace()) || !cle.value().startsWith("creation/")
                || !(evenement.getCommonConnection() instanceof PlayerGameConnection connexion)) {
            return;
        }
        Player joueur = connexion.getPlayer();
        Attente attente = this.attentes.get(joueur.getUniqueId());
        String[] morceaux = cle.value().split("/");
        if (attente == null || morceaux.length < 3 || !attente.jeton().equals(morceaux[1])) {
            return;
        }
        DialogResponseView vue = evenement.getDialogResponseView();
        String modeTexte = lire(vue, "mode");
        SaisieCreation.Mode mode;
        try {
            mode = SaisieCreation.Mode.valueOf(modeTexte == null ? "VEND" : modeTexte);
        } catch (IllegalArgumentException e) {
            mode = SaisieCreation.Mode.VEND;
        }
        String lot = lire(vue, "lot");
        String vente = lire(vue, "vente");
        String rachat = lire(vue, "rachat");
        SaisieCreation.Resultat resultat = attente.validation().valider(joueur, mode, lot, vente, rachat);
        if (!resultat.ok()) {
            Valeurs saisies = new Valeurs(mode, lot == null ? "" : lot, vente == null ? "" : vente, rachat == null ? "" : rachat);
            Attente suivante = new Attente(attente.jeton(), attente.corps(), saisies, attente.edition(), attente.validation(), null);
            this.attentes.put(joueur.getUniqueId(), suivante);
            this.aveuglement.show(joueur, construire(suivante, this.messages.get().chat(resultat.cleErreur(), resultat.variables())));
        }
    }

    @EventHandler
    public void depart(PlayerQuitEvent evenement) {
        this.attentes.remove(evenement.getPlayer().getUniqueId());
    }

    private static String lire(DialogResponseView vue, String cle) {
        if (vue == null) {
            return null;
        }
        try {
            return vue.getText(cle);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
