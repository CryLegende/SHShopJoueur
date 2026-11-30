# SHShopJoueur

*Shops des joueurs de SkyHand : Coffre boutique, stock par niveau, étiquette sur le coffre, liste « Shops joueurs ».*

## Pour les joueurs

Un joueur pose un **Coffre boutique** sur son île (1 éclat d'écho au stand du spawn, ou par le bouton « Obtenir un
Coffre boutique » des menus), choisit l'objet, le lot et ses prix dans une fenêtre, et le coffre devient un shop.

- Une étiquette collée sur la face du coffre montre l'objet, le prix de vente, le prix de rachat et une jauge du niveau
  (I à VI, une ligne de stock par niveau). En visant le coffre, l'étiquette donne le propriétaire, le stock et les clics.
- Clic droit : le menu du shop (1, 5, 10 lots ou tout). Accroupi + clic droit : un lot acheté tout de suite ;
  accroupi + clic gauche : un lot vendu tout de suite.
- Le propriétaire ouvre son stock par un clic droit, et « Mon shop » accroupi : prix, pause, sortie par le bas,
  amélioration, fermeture (le Coffre boutique lui revient avec ses réglages).
- Un entonnoir au-dessus remplit le stock ; un entonnoir dessous le vide quand la sortie par le bas est allumée.
- `/shopsjoueurs` (`/shopjoueur`, `/marche`) : tous les objets en vente, du plus acheté au moins acheté sur 7 jours,
  par catégorie, achat et vente rapides (un clic emmène devant le meilleur shop, son menu ouvert), recherche, et
  « Mes shops » (ses shops, son historique, ses objets à récupérer, ses messages).
- `/iteminfo` : la fiche de l'objet en main et ses offres. `/csn` : l'historique de ses shops. `/cstoggle` : les
  ventes en direct dans le chat.

## Pour le staff

`/shshopjoueur` (`/shsj`), chaque sous-commande avec sa permission `shshopjoueur.admin.<sous-commande>` :

| Sous-commande | Effet |
|---|---|
| `info` | fiche du shop visé |
| `history <joueur>` | historique des shops d'un joueur, en menu |
| `close` | ferme le shop visé, son stock et son Coffre boutique reviennent au propriétaire |
| `transfer <joueur>` | donne le shop visé à un autre joueur |
| `pause` / `resume` | coupe ou rouvre tous les échanges du serveur |
| `give <joueur> [niveau]` | donne un Coffre boutique |
| `migration <start\|status\|report>` | reprise des shops ChestShop (voir plus bas) |
| `reload` | relit les fichiers de configuration (rien ne change si l'un est illisible) |

Permissions des joueurs : `shshopjoueur.use` (acheter, vendre, la liste), `shshopjoueur.create` (poser un Coffre
boutique), toutes deux données à tout le monde. `shshopjoueur.bypass` ouvre, règle et retire n'importe quel shop.

## Configuration

Tout se règle dans des fichiers relus par `/shsj reload` :

- `config.yml` : base de données, prix et limites, prix du Coffre boutique, niveaux et coûts d'amélioration,
  étiquettes, sons, entonnoirs, stand du spawn (`stand.blocs`), reprise ChestShop (`migration`).
- `messages.yml` : tous les textes (une clé `…-un` donne le singulier quand un nombre vaut 1).
- `objets.yml` : familles d'objets spéciaux (clés, lucky blocks, spawners, chèques…) et ce qui fait leur identité.
- `categories.yml` : catégories de « Shops joueurs ».
- `menus/*.yml` : cases et objets des menus (boutique, mon-shop, mes-shops, annuaire).
- `assets/*.yml` : noms français des objets, largeur des lettres et icônes, tirés du client du jeu ; à régénérer
  après une mise à jour du jeu avec `outils/assets.py` (lit le client installé et ses langues).

Les fichiers de ce dépôt contiennent des valeurs d'exemple ; la base de données a un mot de passe à remplir.

## Reprise des shops ChestShop

Au redémarrage de la bascule, ChestShop encore installé : `migration.auto: true` (ou `/shsj migration start`).

- Chaque pancarte ChestShop (journal `ChestShop.log`, plus un fichier de positions issu d'un scan des régions) devient
  un shop sur le même coffre : propriétaire, objet lu par ChestShop, lot, prix, entonnoirs. Coffre double → niveau VI,
  coffre simple, piégé ou tonneau → niveau III. Ce qui n'est pas l'objet du shop va aux objets à récupérer.
- Plusieurs pancartes du même objet sur un coffre : un seul shop, le plus petit lot. Les pancartes sur un coffre
  amélioré ou collecteur (SHCoffres, AdvancedChests) restent telles quelles.
- Écriture en deux étapes (shop en base, puis coffre vidé s'il n'a pas bougé), sûre après un arrêt brutal : un shop
  n'est compté sûr qu'après un `save-all flush`, sinon il est revérifié au démarrage suivant.
- Chaque propriétaire reçoit un message à sa connexion ; `/shsj migration report` écrit le détail pancarte par
  pancarte dans `plugins/SHShopJoueur/migration/`. Les échanges des 30 derniers jours rejoignent l'historique.

## Construction et essais

```
mvn -q package          # Java 25, tests unitaires compris
```

Dépendances fournies par le serveur : Paper 26.3, Vault, SuperiorSkyblock2, PlaceholderAPI, SHWorldEditJoueur,
ChestShop (reprise seulement). HikariCP et le pilote MariaDB sont chargés par `libraries:` de `plugin.yml`.

Placeholders : `%shshopjoueur_shops%`, `%shshopjoueur_shops_serveur%`, `%shshopjoueur_achats_semaine%`,
`%shshopjoueur_retours%`.
