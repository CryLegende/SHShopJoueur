package org.Cry_Legende.sHShopJoueur.etiquette;

import org.Cry_Legende.socle.PontServeur;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * Montre une entité aux joueurs sans qu'elle existe dans le monde, avec le pont commun {@link PontServeur} : apparition (ajout et données
 * en un paquet groupé), données seules (texte changé) et retrait. Si le serveur n'expose pas ce qu'il faut, la construction échoue et les
 * étiquettes ne sont pas dessinées (les shops marchent quand même).
 */
final class Paquets {

    private final PontServeur pont;

    Paquets() throws ReflectiveOperationException {
        this.pont = PontServeur.creer();
    }

    /** Apparition d'une entité construite mais jamais ajoutée au monde, sous le numéro et l'UUID donnés. */
    Object apparition(Entity entite, int id, UUID uuid, double x, double y, double z, float yaw, float pitch) {
        Object handle = this.pont.handle(entite);
        Object ajout = this.pont.apparition(this.pont.type(handle), id, uuid, x, y, z, pitch, yaw, 0, 0.0);
        Object donnees = this.pont.donnees(id, this.pont.valeurs(handle));
        return donnees == null ? ajout : this.pont.lot(List.of(ajout, donnees));
    }

    /** Toutes les données d'une entité construite, pour l'entité déjà montrée sous ce numéro (texte changé) ; null si elle n'en a pas. */
    Object donnees(Entity entite, int id) {
        return this.pont.donnees(id, this.pont.valeurs(this.pont.handle(entite)));
    }

    /** Ce qui arrête de dessiner une étiquette sans que le joueur l'oublie, pour {@link #donnees(List, int)}. */
    List<?> cachee(Display modele) {
        return this.pont.portee(modele, 0);
    }

    Object donnees(List<?> valeurs, int id) {
        return this.pont.donnees(id, valeurs);
    }

    /** Plusieurs paquets que le client applique dans la même image. */
    Object ensemble(List<Object> paquets) {
        return this.pont.lot(paquets);
    }

    Object retrait(int id) {
        return this.pont.retrait(id);
    }

    /** Envoie un paquet au joueur ; sans effet s'il n'est plus connecté ou si le paquet est null. */
    void envoyer(Player joueur, Object paquet) {
        this.pont.envoyer(joueur, paquet);
    }
}
