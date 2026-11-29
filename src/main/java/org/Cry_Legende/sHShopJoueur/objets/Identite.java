package org.Cry_Legende.sHShopJoueur.objets;

/**
 * Ce qui compte pour un shop : deux objets de même clé sont le même objet. « famille » nomme la règle d'objets.yml
 * qui a reconnu l'objet, ou vaut null pour un objet comparé à l'identique.
 */
public record Identite(String cle, String famille) {
}
