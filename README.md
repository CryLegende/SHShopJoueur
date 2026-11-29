# SHShopJoueur

*Shops des joueurs de SkyHand : Coffre boutique, stock par niveau, étiquette sur le coffre, liste « Shops joueurs ».*

## Présentation

Un joueur pose un **Coffre boutique** sur son île, choisit l'objet et ses prix dans une fenêtre, et le coffre devient
un shop. Une étiquette collée sur la face avant montre l'objet, son nom, le prix de vente et le prix de rachat, et une
jauge donne le niveau du coffre (1 à 6 lignes de stock). Les autres joueurs achètent et vendent par un menu, ou
directement en étant accroupis. La liste « Shops joueurs » réunit toutes les offres du serveur.

Le plugin remplace ChestShop, ChestShopNotifier et la conversion des anciens shops se fait toute seule.

## Configuration

Toutes les valeurs se règlent dans `config.yml` (résumé des commandes et des permissions en tête du fichier), les
textes dans `messages.yml`. Les fichiers livrés dans ce dépôt contiennent des valeurs d'exemple.

## Construction

`mvn package` (Java 25, paper-api 26.3). HikariCP et le pilote MariaDB sont chargés par Paper (`libraries:`).
