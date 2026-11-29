package org.Cry_Legende.sHShopJoueur.stock;

/**
 * Une case du stock vue par les calculs : « exacte » réunit les objets qui s'empilent ensemble (identiques),
 * « identite » ceux qui comptent comme le même objet pour le shop, « max » la taille d'une pile pleine.
 */
public record Pile(String exacte, String identite, int quantite, int max) {
}
