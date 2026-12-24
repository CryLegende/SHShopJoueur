<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHShopJoueur

*Shops joueurs : Coffre boutique, réserve comptée à l'unité par niveau, étiquette sur le coffre, annuaire « Shops joueurs ».*

<img src="https://img.shields.io/badge/Paper-26.3-f2a900?style=for-the-badge" alt="Paper 26.3"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20(pr%C3%A9vu)-3aa655?style=for-the-badge" alt="SkyHand Opale (prévu)">

</div>

---

## Présentation

Shops joueurs : Coffre boutique, réserve comptée à l'unité par niveau, étiquette sur le coffre, annuaire « Shops joueurs ».

Un joueur pose un **Coffre boutique** sur son île (500 XP au stand du spawn, ou par le bouton « Obtenir un Coffre
boutique » des menus ; le premier est offert après 4 h de jeu), choisit l'objet et son prix à l'unité dans une fenêtre, et le coffre devient un shop. Tout
s'échange à l'unité : le client choisit sa quantité, jamais un lot imposé par le shop.

Un shop appartient à l'**île** où il est posé, pas au joueur qui l'a posé (gardé en base comme « posé par », sans droit
ni argent). Son argent est celui de la **banque de l'île** (SuperiorSkyblock2) : un achat y est versé, un rachat y est
pris, et refusé si la banque n'a pas de quoi payer. Ses droits sont les privilèges de l'île, réglés par le chef dans
`/is permissions` :

| Action | Privilège de l'île |
|---|---|
| Gérer un shop (réserve, « Mon shop », prix, pause, objet, étiquette de gérant), poser un Coffre boutique | `CHEST_ACCESS` |
| Retirer un shop (le casser, « Retirer le shop ») | `CHEST_ACCESS` et `BREAK` |
| Ce qui fait dépenser la banque : fixer ou monter un prix de rachat, racheter un autre objet, monter ou retirer la limite de rachat, relancer un shop en pause qui rachète, reposer un Coffre boutique qui garde un rachat | `CHEST_ACCESS` et `WITHDRAW_MONEY` |

Le chef a tout, le staff (`shshopjoueur.bypass`) aussi. Les membres et coops de l'île n'échangent jamais avec ses shops.
Ventes en direct, alertes de stock et résumé à la connexion vont aux membres qui ont `CHEST_ACCESS`, chacun avec ses
réglages ; `/ventes` et « Shops de mon île » montrent les shops de leur île et leur bilan. Ce qu'un shop retiré rend
va au gérant qui le retire, sinon au chef de l'île. L'île de chaque shop est gardée en base (`ile`), retrouvée d'après sa
position au démarrage pour un shop qui n'en a pas encore, et chaque échange la garde aussi. Un shop hors d'une île (sans
SuperiorSkyblock2) reste à qui l'a posé, payé dans son porte-monnaie.

Utilisé sur : **Opale**.

## Pour les joueurs

- Une étiquette collée sur la face du coffre montre l'objet, le prix de vente, le prix de rachat et une jauge du niveau
  (I à VI). En visant le coffre, l'étiquette s'agrandit sur un fond gris (`etiquettes.fond-visee`) et donne le
  nom de l'île, le stock et les clics ; accroupi, elle dit ce que fait chaque clic (clic droit : en acheter 1, clic
  gauche : en vendre un, selon ce que fait le shop ; réglages pour qui gère le shop).
- Le stock d'un shop est une réserve comptée à l'unité, quelle que soit la taille des piles : 192 objets au niveau I,
  576 au II, 1 728 au III, 3 456 au IV, 6 912 au V, 17 280 au VI (`niveaux` de config.yml).
- Clic droit : le menu du shop (1, 64, un nombre précis tapé dans une fenêtre, ou tout). Accroupi + clic droit : 1 objet
  acheté tout de suite ; accroupi + clic gauche : 1 objet vendu tout de suite. Un shop repris d'une pancarte « 64 pour
  1 000 » garde son prix exact au prorata (64 objets coûtent 1 000, 1 objet 15,63).
- Un Coffre boutique posé mais pas encore réglé (sans objet) se casse et revient comme objet, à son niveau : il n'est
  jamais perdu, même quand un autre plugin ramasse les objets tombés.
- Un gérant (membre ou coop de l'île avec `CHEST_ACCESS`) ouvre la réserve par un clic droit : son contenu
  sur sa capacité, « Tout déposer », « Retirer une pile », « Retirer ce qui rentre », « Retirer un nombre précis », un
  clic sur un objet de son inventaire le dépose. « Tout déposer » prend l'objet du shop sur lui, puis dans ses autres pages
  d'inventaire (SHInventoryPages), jamais dans une page qu'il s'est réservée et jamais plus que la place de la réserve ; un
  seul message donne le total. « Mon shop » accroupi : prix, changer l'objet (la réserve revient à qui
  le change, même objet : elle reste), limite de rachat, pause, sortie par le bas, amélioration (payée par qui la fait),
  la réserve dessous,
  et seul dans le coin le retrait du shop au choix « garder les réglages » (reposé, le coffre rouvre le même shop) ou
  « coffre vierge » (même niveau, à régler) ; la fiche montre les visites reçues par « Shops joueurs ».
- En visant un shop de son île, un gérant lit ce qu'il rachète encore et ce qui l'arrête là : la place de la réserve, la
  banque de l'île, ou sa limite. Le client voit aussi ce que la banque permet de racheter.
- Un bâton de vente de la boutique (SellStick, SHShop) en main, un clic droit sur la réserve la vend au shop du serveur,
  comme un coffre : prix de SHShop, multiplicateur et utilisations du bâton (gérants de l'île seulement ; un visiteur
  ouvre le menu du shop). Seul ce qui sort vraiment de la réserve est payé.
- Un entonnoir au-dessus remplit la réserve tant qu'elle a de la place ; un entonnoir dessous la vide quand la sortie
  par le bas est allumée.
- `/shopsjoueurs` : les objets qu'un shop vend ou rachète en ce moment, des plus échangés aux moins échangés (joueurs
  différents qui ont acheté ou vendu sur 30 jours : un joueur ne compte qu'une fois, ses propres shops ne comptent pas),
  puis par nombre de shops et par nom ; 4 lignes d'objets, une ligne de vitre avec la fiche de la page au milieu (l'aide,
  ou l'objet sur sa page), puis les mêmes boutons aux mêmes cases sur toutes ses pages, comme le /shop : Retour au
  milieu (sur la liste, retour au /shop), les pages juste à côté. Le nom et la description
  des objets custom sont ceux de l'objet. Un clic ouvre la page de l'objet : ses shops, le meilleur d'abord (clic gauche :
  y aller, son menu ouvert ; clic droit : tous les shops de son île). « Par catégorie », « Chercher » (montre aussi les
  objets qu'aucun shop n'échange en ce moment), « Shops de mon île » (les shops de son île et leurs visites, leur
  historique, ses objets à récupérer, ses messages : ventes en direct, alertes, résumé, visites).
- `/shopsjoueurs <pseudo>` : les shops de l'île de ce joueur.
- « Qui vend du miel ? » écrit dans le chat public : le joueur reçoit en privé, juste après sa ligne, combien de shops
  vendent l'objet, les 3 moins chers (île, prix à l'unité, stock) avec « Y aller » (la même téléportation que « Shops
  joueurs »), et « Voir tous les shops ». Le plugin ne répond que s'il reconnaît l'objet sans doute possible, jamais avec les
  shops de l'île du joueur, en pause, vides ou où il ne peut pas aller, et au plus une fois toutes les 30 secondes
  (`qui-vend.yml`). Le chat n'est pas touché.
- « Prévenez-moi » : quand aucun shop ne vend un objet (cette réponse, une recherche dans « Shops joueurs », la page d'un objet
  épuisé), le joueur peut demander un message dès qu'un shop en vend. Présent, il le reçoit en quelques secondes avec un son
  et « Y aller » ; absent, à sa connexion si l'objet est encore en vente. Une alerte sert une fois, dure 30 jours, et un
  joueur en a 5 au plus (`alertes-objets` de config.yml). Il les voit et les retire dans « Mes alertes ».
- « Objets demandés » (depuis « Shops de mon île » et « Mes alertes ») : ce que les joueurs attendent et combien ils sont,
  pour savoir quoi vendre.
- Les prix du /shop (SHShop), à l'achat et à la vente, sont montrés dans « Shops joueurs » et dans le menu d'un shop
  pour comparer, quand l'objet y est.
- Les gérants reçoivent un message quand un joueur arrive devant un shop de l'île par « Shops joueurs » (une fois par
  joueur et par demi-heure), sauf s'ils l'ont éteint.
- `/ventes` (aussi le bouton « Historique » de « Shops de mon île ») : les ventes et les rachats des shops de l'île, du plus récent
  au plus ancien, chacun montré avec l'objet échangé (qui, combien, le prix d'un objet, où, quand) ; les échanges qui se
  suivent avec le même client ne font qu'une ligne (`historique.regroupement-minutes`), un clic emmène au shop. Au
  milieu, le bilan d'aujourd'hui, de 7 et de 30 jours ; en bas, un filtre tout / ventes / rachats. À la connexion, le
  résumé de l'absence finit par « Retrouvez le détail dans [/ventes] », cliquable. `absence.message: false` dans config.yml
  retire ce résumé du chat : deux placeholders le donnent alors à un autre message de connexion.
- Un Coffre boutique se vend et se rachète en shop comme un objet : son niveau fait son identité (« Coffre boutique
  III »), et il entre dans la réserve comme un coffre neuf de ce niveau, sans les réglages d'un ancien shop.
- `/iteminfo` : la fiche de l'objet en main et ses offres. `/cstoggle` : les ventes en direct dans le chat.
- Limite de shops par île (`limites.shops-par-ile`, vide par défaut : aucune). Un nombre, ou un texte avec des
  placeholders que PlaceholderAPI résout pour le chef de l'île où le Coffre boutique est posé et qui doit donner un
  entier de 0 ou plus. Les shops de l'île et ses Coffres boutique posés pas encore réglés sont comptés ; quand le compte
  atteint la limite, la pose d'un Coffre boutique de plus est refusée (le joueur garde son coffre) avec le message
  `erreur.limite-shops-ile` (`{nombre}` shops déjà là, `{limite}`). Rien n'est jamais retiré, et régler, vider ou
  ramasser un shop reste possible. Un shop ramassé (« Mon shop », casse, fermeture) rend un Coffre boutique qui porte le numéro de
  l'île d'où il vient et le nombre de shops qu'elle portait avant le ramassage : reposé sur cette île, il n'est accepté
  que si elle porte moins de shops qu'avant (un déplacement), même au-dessus de la limite ; une île ne dépasse donc
  jamais le plus grand de sa limite et de ce qu'elle portait déjà. Un coffre neuf, venu d'une autre île ou sans cette
  marque suit la limite. Texte vide ou qui ne donne pas un
  entier (un avertissement est écrit une fois dans la console) : pas de limite. Hors d'une île, sans SuperiorSkyblock2 ou
  avec `shshopjoueur.bypass.limite`, rien n'est limité. La reprise des shops ChestShop n'est jamais limitée.

## Réserve illisible

La réserve d'un shop est enregistrée en base (table `shopjoueur_stock`). Au démarrage, toutes sont lues hors du fil du
serveur et la console en écrit le compte (`Réserves vérifiées : 1724, aucune illisible.`). Une réserve abîmée bloque son
shop : ni achat, ni vente, ni dépôt, ni retrait, ni entonnoir, ni fermeture, et ses données restent telles quelles en base.
La console nomme le shop, qui l'a posé et où il est, et `/shsj info` montre « illisible ». Pour le débloquer, réparer sa
ligne depuis une sauvegarde, ou la supprimer pour repartir d'une réserve vide
(`DELETE FROM shopjoueur_stock WHERE shop_id = <numéro>;`), puis redémarrer.

## Reprise des shops ChestShop

Au redémarrage de la bascule, ChestShop encore installé : `migration.auto: true` (ou `/shsj migration start`).

- Chaque pancarte ChestShop (journal `ChestShop.log`, plus un fichier de positions issu d'un scan des régions) devient
  un shop sur le même coffre : propriétaire, objet lu par ChestShop, lot, prix, entonnoirs. Coffre double → niveau IV
  (3 456 objets, ses 54 piles), coffre simple, piégé ou tonneau → niveau III (1 728, ses 27 piles). Ce qui n'est pas l'objet du shop va aux objets à récupérer.
- Le shop devient un Coffre boutique comme ceux qu'on pose : un coffre simple dont l'avant est là où était la pancarte
  (au-dessus ou en dessous : dans le sens où elle se lisait). L'autre moitié d'un coffre double disparaît, un tonneau ou
  un coffre piégé devient un coffre. Ce qui tenait sur un bloc retiré ou changé (cadre et son objet, pancarte, torche)
  va aux objets à récupérer ; un entonnoir qui touchait la moitié retirée est signalé au propriétaire.
- Plusieurs pancartes du même objet sur un coffre : un seul shop, le plus petit lot. Les pancartes sur un coffre
  amélioré ou collecteur (SHCoffres, AdvancedChests) restent telles quelles.
- Écriture en deux étapes (shop en base, puis coffre vidé et mis en forme s'il n'a pas bougé), sûre après un arrêt
  brutal : un shop n'est compté sûr qu'après un `save-all flush`, sinon il est revérifié au démarrage suivant, bloc par
  bloc (les deux moitiés d'un coffre double peuvent dater de deux enregistrements différents).
- Chaque propriétaire reçoit un message à sa connexion ; `/shsj migration report` écrit le détail pancarte par
  pancarte dans `plugins/SHShopJoueur/migration/`. Les échanges des 30 derniers jours rejoignent l'historique.

## Placeholders

| Placeholder | Valeur |
|---|---|
| `%shshopjoueur_shops%` | Nombre de shops posés par le joueur. |
| `%shshopjoueur_shops_serveur%` | Nombre de shops du serveur. |
| `%shshopjoueur_achats_semaine%` | Achats aux shops sur 7 jours, tout le serveur. |
| `%shshopjoueur_retours%` | Objets que le joueur a à récupérer. |
| `%shshopjoueur_ile_shops%` | Shops posés sur l'île du joueur (chef ou membre), Coffres boutique pas encore réglés compris ; 0 sans île. |
| `%shshopjoueur_absence_ventes%` | Ce que les shops ont vendu pendant l'absence du joueur, une ligne en couleurs (`textes.absence` de messages.yml) ; vide s'il n'y a rien, s'il a éteint son résumé ou s'il n'est pas là. Connu dès la connexion, gardé jusqu'au départ. |
| `%shshopjoueur_absence_rachats%` | La même chose pour ce que les shops ont racheté. |
| `%shshopjoueur_direct%` | Messages de vente en direct du joueur, que `/cstoggle` bascule : `on` ou `off`. |

## Dépendances

- Optionnelles : `Vault` (argent des échanges), `SuperiorSkyblock2` (droits d'île, shops d'une île), `PlaceholderAPI` (placeholders), `SHShop` (prix de référence du `/shop`), `ChestShop` (lecture des shops à reprendre), `SHCoffres` et `AdvancedChests` (reconnaître les coffres améliorés), `SHWorldEditJoueur` (`/cut` sur un Coffre boutique), `SHInventoryPages` (« Tout déposer » prend aussi dans les autres pages, service `ISHInventoryPagesAPI`) ; `SHShop` sert aussi aux bâtons de vente, qui vendent la réserve d'un shop (service `ConteneurVente`)

HikariCP et le pilote MariaDB sont chargés par `libraries:` de `plugin.yml`.

## Commandes

Les commandes du staff sont des sous-commandes de `/shshopjoueur`, utilisables aussi depuis la console, chacune avec sa permission `shshopjoueur.admin.<sous-commande>`.
Les boutons des messages du chat lancent `/shopsjoueurs aller <shop>`, `/shopsjoueurs objet <numéro>` et `/shopsjoueurs alerte <numéro>`, avec les contrôles des menus.

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shopsjoueurs [joueur]` | `/shopjoueur`, `/sj`, `/shopj`, `/marche` | Ouvre la liste des shops des joueurs, ou les shops de l'île d'un joueur. | `shshopjoueur.use` |
| `/iteminfo` | — | Fiche de l'objet en main et offres des shops joueurs. | `shshopjoueur.use` |
| `/ventes` | `/csn` | Historique des shops de votre île (ventes, rachats et bilan). | `shshopjoueur.use` |
| `/cstoggle` | — | Active ou éteint les messages de vente en direct. | — |
| `/shshopjoueur info` | `/shsj info` | Fiche du shop visé. | `shshopjoueur.admin.info` |
| `/shshopjoueur history <joueur>` | `/shsj history <joueur>` | Historique des shops de l'île d'un joueur, en menu. | `shshopjoueur.admin.history` |
| `/shshopjoueur close` | `/shsj close` | Ferme le shop visé : son stock et son Coffre boutique reviennent au chef de l'île. | `shshopjoueur.admin.close` |
| `/shshopjoueur pause` | `/shsj pause` | Coupe tous les échanges du serveur. | `shshopjoueur.admin.pause` |
| `/shshopjoueur resume` | `/shsj resume` | Rouvre les échanges. | `shshopjoueur.admin.resume` |
| `/shshopjoueur give <joueur> [niveau]` | `/shsj give <joueur> [niveau]` | Donne un Coffre boutique (niveau 1 par défaut). | `shshopjoueur.admin.give` |
| `/shshopjoueur migration <start\|status\|report>` | `/shsj migration <start\|status\|report>` | Reprise des shops ChestShop : lancement, état, rapport. | `shshopjoueur.admin.migration` |
| `/shshopjoueur reload` | `/shsj reload` | Relit les fichiers de configuration ; rien ne change si l'un est illisible. | `shshopjoueur.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shshopjoueur.use` | Acheter et vendre dans les shops joueurs, ouvrir la liste des shops. | `true` |
| `shshopjoueur.create` | Poser un Coffre boutique et ouvrir un shop. | `true` |
| `shshopjoueur.bypass` | Ouvrir, régler et retirer n'importe quel shop, sans les droits de l'île. Contient `shshopjoueur.bypass.limite`. | `op` |
| `shshopjoueur.bypass.limite` | Poser des Coffres boutique au-delà de la limite de shops de l'île (`limites.shops-par-ile`). | `op` |
| `shshopjoueur.admin` | Toutes les sous-commandes de `/shshopjoueur`. | `op` |
| `shshopjoueur.admin.info` | `/shshopjoueur info`, fiche du shop visé. | `op` |
| `shshopjoueur.admin.history` | `/shshopjoueur history <joueur>`, échanges des shops de l'île d'un joueur. | `op` |
| `shshopjoueur.admin.close` | `/shshopjoueur close`, ferme le shop visé (stock rendu au chef de l'île). | `op` |
| `shshopjoueur.admin.pause` | `/shshopjoueur pause`, coupe tous les échanges du serveur. | `op` |
| `shshopjoueur.admin.resume` | `/shshopjoueur resume`, rouvre les échanges. | `op` |
| `shshopjoueur.admin.migration` | `/shshopjoueur migration`, conversion des shops ChestShop. | `op` |
| `shshopjoueur.admin.reload` | `/shshopjoueur reload`, recharge les fichiers de configuration. | `op` |
| `shshopjoueur.admin.give` | `/shshopjoueur give <joueur> [niveau]`, donne un Coffre boutique. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple (le mot de passe de la base de données est à remplir). Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHShopJoueur/
├── <a href="src/main/resources/config.yml">config.yml</a>       base de données, prix et limites, niveaux, étiquettes, sons, entonnoirs, stand, reprise ChestShop
├── <a href="src/main/resources/messages.yml">messages.yml</a>     tous les textes
├── <a href="src/main/resources/objets.yml">objets.yml</a>       familles d'objets spéciaux
├── <a href="src/main/resources/categories.yml">categories.yml</a>   catégories de « Shops joueurs »
├── <a href="src/main/resources/recherche.yml">recherche.yml</a>    recherche d'objets par leur nom (fautes, petits mots, synonymes)
├── <a href="src/main/resources/qui-vend.yml">qui-vend.yml</a>     réponse à « qui vend … ? » dans le chat (phrases, mots ignorés, abréviations)
├── <a href="src/main/resources/corrections.yml">corrections.yml</a>  noms et icônes du jeu à remplacer
├── menus/
│   ├── <a href="src/main/resources/menus/annuaire.yml">annuaire.yml</a>
│   ├── <a href="src/main/resources/menus/boutique.yml">boutique.yml</a>
│   ├── <a href="src/main/resources/menus/historique.yml">historique.yml</a>
│   ├── <a href="src/main/resources/menus/mes-shops.yml">mes-shops.yml</a>
│   ├── <a href="src/main/resources/menus/mon-shop.yml">mon-shop.yml</a>
│   └── <a href="src/main/resources/menus/reserve.yml">reserve.yml</a>
└── assets/              fichiers du jeu, tenus à jour par le plugin
    ├── <a href="src/main/resources/assets/icones.yml">icones.yml</a>
    ├── <a href="src/main/resources/assets/largeurs.yml">largeurs.yml</a>
    ├── <a href="src/main/resources/assets/noms.yml">noms.yml</a>
    ├── <a href="src/main/resources/assets/noms-anglais.yml">noms-anglais.yml</a>
    └── <a href="src/main/resources/assets/version">version</a>
</pre>

`config.yml`, `messages.yml`, `objets.yml`, `categories.yml`, `recherche.yml`, `qui-vend.yml`, `corrections.yml`, `menus/*.yml` et `assets/*.yml` se relisent avec `/shsj reload`, sauf la section `base-de-donnees` de `config.yml` qui demande un redémarrage.

- `config.yml` : base de données, prix et limites, prix du Coffre boutique et premier coffre offert
  (`coffre.premier-offert` : un joueur qui n'a jamais eu de coffre ni de shop reçoit le premier sans payer une fois
  qu'il a `permission`, par défaut `thesearch.search.*` donnée à 4 h de jeu ; avant, le prix reste payable et le menu
  dit quand il devient offert ; un coffre payé, posé ou offert est noté en base et le suivant est payant), niveaux et
  coûts d'amélioration, limite de shops par île (`limites.shops-par-ile`), « Prévenez-moi » (`alertes-objets`), résumé de
  l'absence dans le chat (`absence.message`), regroupement des lignes de l'historique (`historique.regroupement-minutes`),
  étiquettes, sons, entonnoirs, stand du spawn (`stand.blocs` : un clic droit donne un Coffre boutique ;
  `stand.pancartes` : le plugin y écrit `menus.stand.pancarte`), reprise ChestShop (`migration`), objets qu'aucun
  shop ne peut racheter (`rachat-interdit.objets` : une famille de `objets.yml`, une identité exacte telle que
  `/iteminfo` la montre au staff, ou un début suivi de `*` ; la vente reste possible, la fenêtre de création ne propose
  que la vente, et au démarrage comme à chaque `/shsj reload` les shops qui les rachetaient arrêtent tout seuls, leurs
  gérants de l'île prévenus à leur connexion).
- `messages.yml` : tous les textes (une clé `…-un` donne le singulier quand un nombre vaut 1).
- `objets.yml` : familles d'objets spéciaux (clés, lucky blocks, spawners, chèques…) et ce qui fait leur identité, et
  les lignes de description qui ne comptent pas (`ignorer-lignes`, par défaut la ligne « 1000 Niv. d'île » que
  SHLoreValue montre et qu'un passage en créatif a pu garder sur un vrai objet). `anciens-chemins` fait reconnaître
  l'ancienne forme d'un objet comme la nouvelle (les coffres améliorés d'avant SHCoffres). L'usure d'un objet qui ne
  s'use jamais ne compte pas (fève de cacao gardant un « dommage » des anciennes versions du jeu).
- `categories.yml` : catégories de « Shops joueurs ».
- `recherche.yml` : la recherche d'un objet par son nom (« Chercher » de « Shops joueurs », choix de l'objet d'un
  shop). Le texte tapé est comparé au nom français, au nom anglais, à l'identifiant, au nom donné par un plugin, aux
  enchantements, à la potion et à la créature d'un spawner ; chaque mot peut être entier, un début (« diam »), un
  morceau (« stone ») ou mal écrit (« tere », « dert ») et les plus proches passent en premier. Le fichier règle les
  fautes acceptées selon la longueur des mots (`fautes`), les petits mots ignorés (`mots-ignores` : « de la terre »
  = « terre ») et les synonymes des joueurs (`synonymes` : « notch » = Pomme dorée enchantée).
- `qui-vend.yml` : la réponse à une phrase du chat qui cherche un vendeur. `phrases` donne les formes reconnues (`{qui}`,
  `{objet}`), `mots-ignores` ce qui n'a pas d'importance (« svp », « pas cher »), `silences` ce qui montre que la phrase ne
  cherche pas un vendeur, `abreviations` (« sp » = spawner), `objets-courants` (« fer » = lingot de fer) et `trop-vagues`
  (« spawner ») comment lire le nom de l'objet ; `actif: false` éteint le tout.
- `menus/*.yml` : cases et objets des menus (boutique, mon-shop, mes-shops, historique, réserve, annuaire).
- `corrections.yml` : noms français ou anglais et icônes qui remplacent ceux du jeu ; ils passent avant `assets/` et
  restent après chaque mise à jour du jeu.
- `assets/` : noms français et anglais des objets, largeur des lettres de la police et icône de chaque objet, tirés des
  fichiers du jeu de la version du serveur (`assets/version`). Rien à faire après une mise à jour du jeu : au démarrage,
  si la version du serveur a changé, le plugin télécharge chez Mojang le français et le client du jeu (empreintes
  SHA-1 vérifiées), lit l'anglais dans le serveur, refait les quatre fichiers en arrière-plan puis redessine les
  étiquettes. Si Mojang ne répond pas, il garde les fichiers d'avant et réessaie au démarrage suivant. Le jar en livre
  une copie pour le premier démarrage. On ne modifie pas ces fichiers : les corrections vont dans `corrections.yml`.

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le jar est généré dans `target/`. Les tests unitaires sont lancés par la construction.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
