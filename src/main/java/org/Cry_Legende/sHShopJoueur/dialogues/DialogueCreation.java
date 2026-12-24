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
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.Cry_Legende.sHShopJoueur.Messages;
import org.Cry_Legende.sHShopJoueur.boutique.SaisieCreation;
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

    /** choixMode : la fenêtre demande d'abord ce que fait le shop, puis montre seulement les champs utiles. */
    private record Attente(String jeton, Supplier<List<Component>> corps, Valeurs valeurs, boolean edition,
                           Validation validation, Runnable apresSucces, boolean choixMode, boolean rachatInterdit) {

        Attente avec(Valeurs nouvelles, boolean choix) {
            // objet que les shops ne rachètent pas : jamais d'autre mode que la vente
            return new Attente(this.jeton, this.corps, this.rachatInterdit ? versVente(nouvelles) : nouvelles, this.edition,
                    this.validation, this.apresSucces, choix && !this.rachatInterdit, this.rachatInterdit);
        }
    }

    private static Valeurs versVente(Valeurs v) {
        return new Valeurs(SaisieCreation.Mode.VEND, v.lot(), v.prixVente(), "");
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
        ouvrir(joueur, corps, valeurs, edition, validation, false);
    }

    /**
     * rachatInterdit : l'objet est dans la section rachat-interdit de config.yml ; la fenêtre ne propose que la vente et
     * dit pourquoi.
     */
    public void ouvrir(Player joueur, Supplier<List<Component>> corps, Valeurs valeurs, boolean edition,
                       Validation validation, boolean rachatInterdit) {
        String jeton = Long.toHexString(ThreadLocalRandom.current().nextLong());
        // création : d'abord ce que fait le shop ; réglage d'un shop : ses champs tout de suite (le mode se change)
        Attente attente = new Attente(jeton, corps, rachatInterdit ? versVente(valeurs) : valeurs, edition, validation, null,
                !edition && !rachatInterdit, rachatInterdit);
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
        ActionButton annuler = ActionButton.builder(m.texte("dialogues.creation.bouton-annuler", Map.of())).width(150)
                .action(DialogBlindness.closeAction()).build();
        if (attente.choixMode()) {
            // première étape : ce que fait le shop, en trois boutons
            corps.add(DialogBody.plainMessage(m.texte("dialogues.creation.question-mode", Map.of()), LARGEUR));
            List<ActionButton> modes = new ArrayList<>();
            for (SaisieCreation.Mode mode : SaisieCreation.Mode.values()) {
                modes.add(ActionButton.builder(m.texte("dialogues.creation.bouton-" + cleMode(mode), Map.of()))
                        .tooltip(m.texte("dialogues.creation.aide-" + cleMode(mode), Map.of())).width(100)
                        .action(DialogAction.customClick(Key.key(NAMESPACE, "creation/" + attente.jeton() + "/mode/" + mode.name().toLowerCase(java.util.Locale.ROOT)), null))
                        .build());
            }
            DialogBase base = DialogBlindness.stayOpen(DialogBase.builder(Component.empty())).canCloseWithEscape(true).body(corps).build();
            return Dialog.create(fabrique -> fabrique.empty().base(base).type(DialogType.multiAction(modes, annuler, 3)));
        }
        // seconde étape : seulement les champs du mode choisi
        corps.add(DialogBody.plainMessage(m.texte("dialogues.creation.mode-choisi-" + cleMode(v.mode()), Map.of()), LARGEUR));
        if (attente.rachatInterdit()) {
            corps.add(DialogBody.plainMessage(m.texte("dialogues.creation.rachat-interdit", Map.of()), LARGEUR));
        }
        List<DialogInput> champs = new ArrayList<>();
        if (v.mode() != SaisieCreation.Mode.RACHETE) {
            champs.add(DialogInput.text("vente", m.texte("dialogues.creation.champ-vente", Map.of())).width(LARGEUR).maxLength(24)
                    .initial(v.prixVente()).build());
        }
        if (v.mode() != SaisieCreation.Mode.VEND) {
            champs.add(DialogInput.text("rachat", m.texte("dialogues.creation.champ-rachat", Map.of())).width(LARGEUR).maxLength(24)
                    .initial(v.prixRachat()).build());
        }
        ActionButton valider = ActionButton.builder(m.texte(attente.edition() ? "dialogues.creation.bouton-enregistrer"
                        : "dialogues.creation.bouton-ouvrir", Map.of())).width(150)
                .action(DialogAction.customClick(Key.key(NAMESPACE, "creation/" + attente.jeton() + "/ok"), null)).build();
        ActionButton changer = ActionButton.builder(m.texte("dialogues.creation.bouton-changer-mode", Map.of())).width(150)
                .action(DialogAction.customClick(Key.key(NAMESPACE, "creation/" + attente.jeton() + "/changer"), null)).build();
        DialogBase base = DialogBlindness.stayOpen(DialogBase.builder(Component.empty()))
                .canCloseWithEscape(true)
                .body(corps)
                .inputs(champs)
                .build();
        List<ActionButton> boutons = attente.rachatInterdit() ? List.of(valider) : List.of(valider, changer);
        return Dialog.create(fabrique -> fabrique.empty().base(base).type(DialogType.multiAction(boutons, annuler, boutons.size())));
    }

    private static String cleMode(SaisieCreation.Mode mode) {
        return switch (mode) {
            case VEND -> "vend";
            case RACHETE -> "rachete";
            case LES_DEUX -> "les-deux";
        };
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
        Valeurs v = attente.valeurs();
        if ("mode".equals(morceaux[2]) && morceaux.length >= 4) {
            // mode choisi : la fenêtre des seuls champs utiles, valeurs déjà tapées gardées
            SaisieCreation.Mode choisi;
            try {
                choisi = SaisieCreation.Mode.valueOf(morceaux[3].toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return;
            }
            Attente suivante = attente.avec(new Valeurs(choisi, v.lot(), v.prixVente(), v.prixRachat()), false);
            if (attente.rachatInterdit()) {
                suivante = attente.avec(v, false);
            }
            this.attentes.put(joueur.getUniqueId(), suivante);
            this.aveuglement.show(joueur, construire(suivante, null));
            return;
        }
        // plus de champ « lot » : tout s'échange à l'unité
        String lot = "1";
        String vente = lireOu(vue, "vente", v.prixVente());
        String rachat = lireOu(vue, "rachat", v.prixRachat());
        Valeurs saisies = new Valeurs(v.mode(), lot, vente, rachat);
        if ("changer".equals(morceaux[2])) {
            Attente suivante = attente.avec(saisies, true);
            this.attentes.put(joueur.getUniqueId(), suivante);
            this.aveuglement.show(joueur, construire(suivante, null));
            return;
        }
        // une fenêtre se valide une fois : un double clic pendant l'enregistrement ne recommence rien
        if (!this.attentes.remove(joueur.getUniqueId(), attente)) {
            return;
        }
        SaisieCreation.Resultat resultat = attente.validation().valider(joueur, v.mode(), lot, vente, rachat);
        if (!resultat.ok()) {
            Attente suivante = attente.avec(saisies, false);
            this.attentes.put(joueur.getUniqueId(), suivante);
            this.aveuglement.show(joueur, construire(suivante, this.messages.get().chat(resultat.cleErreur(), resultat.variables())));
        }
    }

    /** Le champ tapé, ou la valeur d'avant s'il n'est pas dans cette fenêtre (champ caché pour ce mode). */
    private static String lireOu(DialogResponseView vue, String cle, String avant) {
        String lu = lire(vue, cle);
        return lu != null ? lu : avant == null ? "" : avant;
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
