# Piko — Guide du joueur

Toutes les recettes sont visibles dans **JEI** (touche `R` sur un objet, `U` pour ses usages).

**Tutos 3D animés** : survole un bloc ou un objet Piko et maintiens la touche **Ponder** (`W` par défaut, modifiable dans les commandes). Une scène 3D animée (Ponder, comme dans Create) montre comment l'utiliser. La catégorie **Piko** de l'index Ponder regroupe :
- ta première centrale ;
- les câbles et les batteries ;
- les tuyaux d'objets et de liquide ;
- les énergies renouvelables ;
- les machines ;
- l'armure Nova ;
- le stockage ;
- la fabrication automatique (fournisseur, grappe du cœur, assembleur, mainteneur) ;
- le réacteur ;
- la Forge Stellaire, la table de moulage, l'autel d'imprégnation, le distillateur et les outils Piko ;
- la chimie stellaire (pompe, électrolyse, gaz) et la vapeur du réacteur ;
- le portail stellaire et les téléporteurs.

Les tutos marchent aussi sans Create.

**Codex** : à ta première connexion, tu reçois le **Codex de Piko**, le guide dans le jeu : les 18 chapitres rangés en quatre actes et une annexe, et pour chacun un bouton qui ouvre son tuto 3D. Il se fabrique aussi avec un livre et de la stellarite brute.

**Progrès** : l'onglet **Piko** des progrès (touche `L`) suit ta progression, du premier minerai à l'outil en astralium, puis aux boss de Stellaria (le feu du gardien, la prière exaucée, l'aurore forgée, le seigneur de l'abîme, le fond du néant, la dernière lumière pour l'Étoile mourante, le maître des heures pour le Chronarque, le défi « Au-delà des étoiles » pour le Dévoreur d'étoiles, et « Mythique » pour une pièce en abyssium) ; « Explorateur des étoiles », un défi qui récompense de 100 points d'expérience celui qui a visité les dix biomes de Stellaria ; chaque progrès dit quoi faire ensuite. Une branche suit la fabrication automatique : le motif gravé, le premier lancement, puis le fournisseur, l'assembleur, la grappe du cœur, le mainteneur et le terminal de fabrication sans fil.

## 1. Premiers pas

1. **Stellarite** : minerai violet entre Y −48 et Y 32 (pioche en fer). Cuit → lingot de Stellarite.
2. **Nébuleuse** : minerai magenta très profond (Y −64 à −32). Donne des cristaux de Nébuleuse.
3. **Acier** : un lingot de fer au **haut fourneau** donne un lingot d'acier, sauf si le serveur a retiré cette recette (dans ce cas, passe par le mixeur chauffé de Create ou par un autre mod, JEI montre lesquels). La **fonderie d'alliage** prend ensuite le relais. Deux lingots d'acier à l'établi donnent une plaque d'acier.
4. **Circuits basiques** et **bobines de cuivre** se font à l'établi au début.
5. **Orichalque** (Nether, dans la netherrack, Y 8 à 120) : orichalque brut → lingot au four, 2 poudres au broyeur, 3 lingots au purificateur.
6. **Astralite** (End, dans la pierre de l'End) : 1 à 2 éclats d'astralite par minerai (Fortune s'applique).

## PikoCat, ta mascotte

- **L'obtenir** : 1 poisson cru + 1 poudre de stellarite à l'établi donnent 4 **croquettes stellaires**. Donne-en une à **ton** chat apprivoisé : il devient un PikoCat, garde son nom et naît violet. Un seul par joueur ; si tu en as déjà un, la croquette n'est pas prise.
- **Ses ordres** (toi seul) :
  - clic droit main vide : il s'assoit ou se relève ;
  - avec une croquette : +4 PV ;
  - avec un colorant : il prend sa couleur (16 au choix) ;
  - avec une amélioration : il la pose ; s'il en avait déjà une du même type, l'ancienne te revient ;
  - avec la clé à molette Piko : il te rend toutes ses améliorations.
- **Ses améliorations** (établi) :
  - **griffes** (2 lingots + 1 silex), de stellarite, d'acier stellaire, de nébulite, d'orichalque ou d'astralium : 4, 5, 6, 7 ou 9 dégâts. Sans griffes, il ne se bat pas ; avec, il te défend et attaque ce que tu frappes ;
  - **collier stellaire** : +20 PV (36 en tout), et il se soigne de 1 PV toutes les 3 s hors combat ;
  - sur l'épaule seulement : la **clochette** fait briller le minerai le plus proche (toutes les 10 s, 8 blocs autour de toi), les **lunettes** donnent la vision nocturne, les **coussinets** divisent tes dégâts de chute par deux.
- **L'épaule** : accroupi + clic droit main vide, il monte sur ton épaule droite. Accroupis-toi deux fois de suite pour qu'il redescende à tes pieds (s'il n'y a pas la place, il reste et te le dit).
- **Jamais séparés** : il te suit à travers les portails, les téléportations et les déconnexions. S'il est loin, assis ou dans un chunk déchargé, même dans une autre dimension : accroupi + clic droit dans le vide avec les croquettes (tu secoues le sachet), et il accourt. Rien n'est consommé ; 10 s entre deux appels.
- **Il ne meurt pas** : à 0 PV, il dort une minute sans que rien ne puisse le toucher, puis se réveille avec la moitié de ses PV. S'il tombe dans le vide, il revient près de toi. Seul `/kill` le tue vraiment.
- Un admin peut libérer la place d'un joueur avec `/pikocat oublier <joueur>` (si son chat a disparu).

## 2. Ta première centrale

| Générateur | Production | Notes |
|---|---|---|
| Générateur à combustion | 40 FE/t | Tout combustible du four sauf la lave (charbon = 64 000 FE) |
| Panneau solaire / avancé | 8 / 40 FE/t | De jour, à ciel ouvert (moitié sous la pluie) |
| Générateur géothermique | 80 FE/t | Lave : seau, clic droit avec un seau, ou tuyaux |
| Dynamo cinétique *(Create)* | ½ FE par tr/min | 256 tr/min = 128 FE/t, impact de stress 8 su/tr·min |
| Réacteur Stellaire | 100 000 à 4 900 000 FE/t | Fin de jeu, selon sa taille, voir §8 |

Les générateurs poussent l'énergie dans **tous les blocs voisins** qui l'acceptent.

**Câbles** : cuivre (1 000 FE/t), acier (8 000), cosmique (64 000), **stellaire** (5 000 000 : 8 câbles cosmiques autour d'un lingot d'astralium donnent 8 câbles stellaires). Le câble le plus faible fixe le débit d'un réseau. L'énergie est répartie instantanément, sans perte.

**Batteries** : 4 M / 32 M / 256 M FE, avec un débit de 8 000 / 64 000 / 512 000 FE/t, en entrée comme en sortie (entre les cubes d'énergie de Mekanism et les stockages de Flux Networks).
- **Chaque face se règle** dans l'écran de la batterie, comme la configuration des faces de Mekanism : **entrée** (bleu), **sortie** (orange), **les deux** (violet) ou **désactivée** (gris). Le patron du cube montre les six faces, l'avant encadré ; clic gauche pour le mode suivant, clic droit pour le précédent. Le bloc montre aussi chaque mode par un cadre de sa couleur.
- Les faces se règlent **par rapport à l'avant** : tourne la batterie à la clé, ses règles tournent avec elle. Par défaut, l'avant sort et les autres faces reçoivent (une batterie d'un ancien monde garde ce réglage).
- Une face qui sort pousse dans la machine ou le câble qu'elle touche ; une face désactivée ne se relie à rien.
- **Pas de boucle** : deux réserves reliées (batteries, accès d'énergie), collées ou par un câble, ne se renvoient jamais l'énergie. La plus pleine (en part de sa capacité) donne à la moins pleine jusqu'à l'équilibre, puis plus rien ne bouge. L'énergie continue de passer : un générateur qui charge une batterie qui se vide dans un accès remplit les disques, la batterie restant au niveau des disques. Sur un câble, les machines sont servies avant les batteries.
- Cassée ou démontée à la clé (accroupi + clic droit), une batterie garde sa charge **et** le réglage de ses faces.

**Indicateurs** (lumineux, visibles de nuit) :
- un câble **sous tension** s'illumine et un flux lumineux y défile. Il redevient terne une seconde après la coupure du courant ;
- les tubes des **batteries** affichent de 0 à 5 barres selon leur charge ;
- le **voyant vert** d'une machine indique qu'elle a du courant ;
- quand une machine **travaille**, son écran s'anime et s'éclaire : rouleaux qui tournent, flammes, balayage. Elle émet aussi des étincelles ou de la fumée ;
- les **câbles de données** s'allument quand l'ordinateur central est alimenté.

## 3. Tuyaux et réservoir

**Tuyaux d'objets** (tube de verre, on voit les objets circuler) :

| Niveau | Aspiration | Vitesse |
|---|---|---|
| Cuivre | 1 objet / ½ s | 2 blocs/s |
| Acier | 8 objets / ½ s | 4 blocs/s |
| Cosmique | 1 pile / ½ s | 8 blocs/s |

- Ils se relient seuls aux coffres, aux entonnoirs et aux machines.
- Par défaut, un tuyau **livre** : les objets vont à la machine ou au coffre le plus proche qui les accepte. Une machine ne prend que ce qu'elle sait traiter.
- Pour **aspirer** dans un coffre ou dans la sortie d'une machine, fais un clic droit avec la **clé** sur ce côté : il passe en *extraction* (bride cyan). Un nouveau clic le **coupe**, un troisième le remet en normal.
- Si plus rien n'accepte un objet, il revient à son coffre de départ.

**Tuyaux de liquide** (cuivre 250 mB/t, acier 1 000 mB/t, cosmique 8 000 mB/t) :
- même réglage à la clé ;
- le liquide se voit dans le tube ;
- un réseau ne transporte **qu'un seul liquide**, et deux réseaux de liquides différents ne se relient pas ;
- ils amènent par exemple la lave d'un réservoir au générateur géothermique.

**Filtre Piko** (l'ancien filtre de tuyau : même objet, même recette ; tuyaux d'objets, importeur, exportateur) :
- clic droit dans le vide avec le filtre : on remplit jusqu'à **18 cases**, en **liste blanche** (seul ce qu'il nomme passe) ou **liste noire** (tout sauf cela). Une liste blanche vide ne laisse rien passer dans un tuyau ; dans un **importeur**, un filtre vide laisse tout passer, comme l'absence de filtre ;
- une case nomme son **objet** ; un seau ou une bonbonne pleine nomme aussi son **liquide**, et, avec Mekanism, une cuve chimique remplie son **produit chimique** ;
- **étiquettes** : clic droit main vide sur une case remplie, et la case passe à la première étiquette de son objet (`#c:ores` pour un minerai, par exemple), puis à la suivante, puis à aucune. La case montre alors un « # » et nomme **tout** ce qui porte cette étiquette. Pour un seau plein, les étiquettes de son liquide suivent celles de l'objet. L'infobulle de la case dit l'étiquette choisie ;
- bouton **Objet seul / Composants exacts** : « objet seul » (par défaut, comme l'ancien filtre) laisse passer une épée enchantée comme une épée neuve ; « composants exacts » demande les mêmes enchantements, le même nom, le même contenu ;
- clic droit sur un côté de tuyau : le filtre s'y fixe (sa grille se voit sur le tuyau). Sur un côté normal, seuls les objets acceptés partent par là ; sur un côté en extraction, seuls eux sont aspirés ; entre deux tuyaux, il trie les embranchements ;
- clé à molette accroupi sur ce côté : on récupère le filtre ;
- dans un **importeur** ou un **exportateur** : ouvre son écran (clic droit sur le bloc) et pose le filtre dans sa case (voir le stockage, plus bas) ;
- si le modèle contient déjà des objets (boîte de Shulker ou sac garni, terminal de fabrication sans fil dont la grille porte quelque chose, motif gravé) ou pèse trop (plus de 2 Kio de données), le filtre garde l'objet nu, sans son contenu ;
- les filtres déjà posés sur un tuyau, ou rangés dans un coffre, gardent leurs objets et leur mode, et filtrent exactement comme avant.

**Réservoir** : il stocke 32 000 mB d'un liquide. Un clic droit avec un seau le remplit ou le vide. Il garde son contenu quand on le casse.

## 4. Machines

Toutes les machines se construisent autour d'un **châssis de machine**.

| Machine | Rôle |
|---|---|
| Broyeur | minerai → 2 poudres ; 3 bruts → 4 poudres ; avec Create, plus de charbon, de gemmes et de redstone par minerai, et les colorants du moulin |
| Purificateur | minerai → 3 lingots |
| Four électrique | cuisson rapide |
| Fonderie d'alliage | 4 lingots ou poudres de fer + 1 charbon → 4 aciers ; avec Create, 1 cuivre + 1 zinc → 2 laitons |
| Presse électrique | lingot d'acier → plaque (1:1) ; avec Create, plaques de fer, d'or, de cuivre et de laiton |
| Assembleur de circuits | circuits, cellules d'énergie, alliage cosmique, disques, noyau stellaire |
| Chargeur | recharge l'armure Nova et les batteries |
| Transmutateur (200 FE/t) | 4 poudres de stellarite + 1 cristal de nébuleuse → 1 poudre d'orichalque ; 2 poudres d'orichalque + 1 perle de l'Ender → 1 éclat d'astralite ; 8 poudres de stellarite + 1 diamant → 1 cristal de nébuleuse |
| Distillateur (40 FE/t) | 500 mB d'eau + 1 poudre de nébuleuse → 500 mB d'éther ; 1 000 mB d'eau + 1 glace compactée → 1 000 mB de réfrigérant |

Deux machines **empilées** se joignent en une seule colonne : celle du bas cache ses détails du dessus et montre un joint à sa couleur. Il en va de même sous un bloc plein, un entonnoir ou une lanterne (pas sous une torche ni un câble qui passe au-dessus).

Les machines à réservoir (générateur géothermique, distillateur, autel, table de moulage) se remplissent d'un **clic droit avec un seau**. Le distillateur ne laisse entrer que l'eau et ne laisse sortir que ce qu'il produit.

**Améliorations** (8 max par machine) :
- **vitesse** : ×1,5 avec une, ×2 avec deux, puis de plus en plus fort : ×2,75, ×3,5, ×4,5, ×5,75, ×7,5 et **×10 avec huit**. La machine consomme plus par tick, mais pas plus par opération : il faut que l'énergie suive (un transmutateur à 8 cartes demande 2 000 FE/t, deux fois ce qu'il reçoit sans carte de capacité) ;
- **efficacité** : −15 % d'énergie.

Les **entonnoirs** n'insèrent que dans les entrées et ne retirent que des sorties.

**Paliers** (toutes les machines de traitement : broyeur, purificateur, four électrique, fonderie d'alliage, presse électrique, assembleur de circuits, transmutateur) : un **kit de palier**, fait à l'établi d'ingénieur, fait monter la machine d'un palier d'un **clic droit**, sans la casser. Elle garde ses objets, son énergie et ses améliorations. Sur une autre machine (générateur, batterie, chargeur...), le kit dit qu'elle n'a pas de paliers et n'est pas consommé.

| Palier | Traitements à la fois | Kit |
|---|---|---|
| Base | 1 | — |
| Avancé | 3 | acier stellaire et circuit avancé |
| Élite | 5 | nébulite et circuit élite |
| Ultime | 7 | astralium et circuit cosmique |

- Un palier à la fois : de base à avancé, puis élite, puis ultime. Un kit qui ne convient pas le dit et n'est pas consommé.
- Chaque traitement a ses entrées et sa sortie, en colonne dans l'écran, et sa propre flèche. Ils partagent la batterie et les améliorations : la réserve d'énergie grandit avec le palier (140 000 FE à l'ultime), mais chaque traitement consomme comme une machine seule.
- La **fonderie d'alliage** et le **transmutateur** ont deux entrées par colonne, l'une sous l'autre : leur écran est un peu plus haut. Remplis chaque colonne avec les deux ingrédients d'une recette (leur ordre ne compte pas).
- L'**assembleur de circuits** garde ses trois entrées et sa sortie : à l'avancé, il fait **3 lots** par opération (trois fois les ingrédients, trois fois le produit, trois fois l'énergie), 5 à l'élite, 7 à l'ultime. S'il manque des ingrédients ou de la place en sortie, il fait les lots qu'il peut.
- La case **Trier** (machines à une entrée, cochée d'office) répartit les entrées entre les traitements, pour qu'ils travaillent tous : pose 64 minerais dans la première case, la machine les partage. Décochée, chaque case garde ce que tu y mets.
- Une bande de couleur au pied de la machine montre son palier. Démontée, elle le garde ; l'infobulle le dit.
- Un four électrique ultime à 8 améliorations de vitesse cuit **14 objets par seconde**.

**Clé à molette** :
- clic droit : tourne le bloc ;
- accroupi + clic droit : démonte le bloc en gardant son énergie.

## 5. Forge Stellaire, outils et imprégnations

*Inspiré de la fonderie de Tinkers' Construct, de l'infuseur de Mekanism et des outils évolutifs de Silent Gear.*

### Établi d'ingénieur

Un établi 3×3 qui **garde ses objets** quand on le ferme. Il fait tout ce que fait l'établi normal, plus les **recettes d'ingénieur** : blocs de la forge, autel, table de moulage, distillateur, transmutateur et port à plasma. Il se fabrique à l'établi normal.

### Outils Piko

Six outils se font **à l'établi en stellarite** : pioche, hache, pelle, épée, **marteau** (mine en 3×3) et **excavatrice** (creuse en 3×3). Le marteau et l'excavatrice ne cassent autour que les blocs qu'ils savent miner, jamais la bedrock.

Chaque outil monte de niveau à l'autel d'imprégnation :

| Niveau | Métal | Durabilité | Vitesse | Mine comme | Imprégnations |
|---|---|---|---|---|---|
| 1 | Stellarite | 900 | 7 | le fer | 1 |
| 2 | Acier stellaire | 1 600 | 8 | le diamant | 2 |
| 3 | Nébulite | 2 200 | 10 | la netherite | 3 |
| 4 | Orichalque | 3 000 | 11 | la netherite | 3 |
| 5 | Astralium | 5 000 | 14 | la netherite | 4 |
| 6 | Célestium ardent | 6 500 | 16 | la netherite et l'aurorite | 4 |
| 7 | Aurorium | 8 500 | 18 | la netherite, l'aurorite et l'abyssite | 5 |
| 8 | Abyssium | 11 000 | 20 | la netherite, l'aurorite et l'abyssite | 5 |

**L'épée en abyssium** frappe à **50** de dégâts d'attaque (11 en aurorium, 8 pour une épée en netherite). Une épée en abyssium forgée avant se met à jour seule dès qu'elle passe dans un inventaire.

Les niveaux 6 à 8 se gagnent sur les boss de Stellaria : leurs métaux sortent de la forge avec un objet de boss (voir **Alliages** plus bas et **La suite des boss**, dans Stellaria). L'**aurorite** ne se récolte qu'avec un outil Piko de niveau 6 ou plus, l'**abyssite** avec un outil de niveau 7 ou plus.

### Armure stellaire

Casque, plastron, jambières et bottes se font **à l'établi en stellarite**, comme l'armure en fer. Comme les outils, chaque pièce monte de niveau à l'autel, change de couleur et ouvre des emplacements d'imprégnation (1, 2, 3, 3, 4, 4, 5 puis 5). Dès l'orichalque, elle ne brûle plus dans la lave.

| Niveau | Protection (casque, plastron, jambières, bottes) | Robustesse | Recul | Durabilité du plastron |
|---|---|---|---|---|
| 1 | 2, 6, 5, 2 (comme le fer) | 0 | 0 | 320 |
| 2 | 3, 7, 5, 3 | 1 | 0 | 480 |
| 3 | 3, 8, 6, 3 (comme la netherite) | 2 | 0 | 640 |
| 4 | 3, 8, 6, 3 | 3 | 10 % | 800 |
| 5 | 3, 9, 7, 3 | 4 | 10 % | 1 200 |
| 6 | 4, 9, 7, 4 | 5 | 15 % | 1 440 |
| 7 | 4, 10, 8, 4 | 5 | 15 % | 1 760 |
| 8 | 8, 13, 11, 9 | 7 | 25 % | 5 440 |

Au niveau 8, l'abyssium passe au-dessus de toutes les armures du serveur : la meilleure des autres mods, le suprémium éveillé de Mystical Agriculture, a 36 de protection en tout, l'abyssium 41. Ses quatre pièces ensemble suppriment le recul.

**Garde de l'abîme** : les quatre pièces d'abyssium portées ensemble absorbent les dégâts avant l'armure.

| Dégâts | Absorbé |
|---|---|
| Feu, lave, chute, wither, foudre, étouffement, cactus, gel, souffle du dragon | tout |
| Mobs, flèches, explosions, joueurs | 92 % |
| Magie | 60 % |
| Vide, `/kill`, noyade, faim | rien |

Sur un coup de 10, il passe 0,8 avant l'armure (avec la MekaSuit chargée : 1). Chaque point absorbé use l'armure d'un point en moyenne, partagé entre les quatre pièces ; Trempe (Solidité III) réduit cette usure. Une pièce Incassable (Trempe + Écho) s'arrête à son dernier point : la garde s'éteint, la barre d'action le dit, jusqu'à ce qu'on la répare. La garde ne casse jamais une pièce : elle n'absorbe que ce que l'armure peut payer, puis s'éteint au dernier point. Un coup paré au bouclier ne lui coûte rien ; dans la lave, elle ne paie qu'un coup toutes les demi-secondes, comme le joueur sans elle. De même, quand plusieurs monstres frappent dans la même demi-seconde, elle ne paie un coup que pour ce qu'il dépasse le plus gros reçu.

Les pièces **Nova d'abyssium** (chapitre 6) comptent aussi : un ensemble peut mélanger pièces stellaires et pièces Nova d'abyssium. Chaque pièce Nova paie sa part en énergie au lieu de durabilité.

Elle se répare à l'enclume avec un lingot de son niveau. Elle ne remplace pas l'**armure Nova** : c'est l'armure de combat sans énergie.

### Construire la Forge Stellaire

- **Sol** (3×3) : briques réfractaires et au moins un **chauffage à induction** (100 FE/t chacun).
- **Murs** (pourtour de chaque étage, sans les coins) : briques réfractaires, **verre de forge** et **drains**, sur 1 à 4 étages.
- **Contrôleur** : un seul, dans un mur, la façade vers l'extérieur.
- L'intérieur 3×3 reste vide. Il contient 4 000 mB par étage.

Briques réfractaires : brique du Nether au broyeur → poudre réfractaire ; poudre + argile à la fonderie d'alliage → 2 briques ; 4 briques à l'établi → 1 bloc. Verre de forge : verre + poudre réfractaire à la fonderie d'alliage.

**Chaleur** : 600 °C + 400 °C par chauffage alimenté, jusqu'à 2 400 °C. Du **plasma stellaire** versé dans la forge ajoute 800 °C (1 mB/t), et de l'**oxygène** 300 °C (2 mB/t) : avec les deux, elle monte à 3 500 °C. La forge en garde au plus **1 000 mB** : le port à plasma du réacteur en donne 5 mB/t, plus qu'elle n'en brûle, et le reste attend dans le tuyau.

**Fonte** : les 9 emplacements du contrôleur se remplissent à la main, à l'entonnoir ou au tuyau. Pépite 16 mB, lingot/poudre/éclat/cristal 144 mB, minerai 288 mB (doublé), brut 216 mB (une fois et demie), bloc 1 296 mB.

**Alliages** (automatiques, aux proportions exactes ; le reste demeure) :
- 2 acier + 1 stellarite → 3 **acier stellaire** (1 500 °C) ;
- 1 stellarite + 1 nébuleuse → 2 **nébulite** (1 800 °C) ;
- 1 orichalque + 1 astralite + un peu de plasma → 2 **astralium** (2 600 °C : le plasma est indispensable) ;
- 3 célestium + 1 **essence du gardien** → 4 **célestium ardent** (2 800 °C, plasma indispensable) ;
- 3 aurorite + 1 **essence de l'Archonte** → 4 **aurorium** (3 100 °C, plasma indispensable) ;
- 3 abyssite + 1 **essence du Léviathan** → 4 **abyssium** (3 400 °C : le plasma ne suffit pas, il faut aussi de l'**oxygène**).

Les essences viennent des boss : le **noyau du gardien**, le **halo de l'Archonte** et le **cœur du néant** fondent chacun en 288 mB d'essence, de quoi faire **8 lingots** d'alliage (pour 6 lingots de célestium, d'aurorite ou d'abyssite). Le halo de l'Archonte et le cœur du néant sont donnés à chaque participant au combat ; le noyau du gardien tombe une seule fois, comme un butin.

**Drain** : il pousse la couche du **bas** vers le bloc qu'il touche (table de moulage, autel, réservoir, tuyau) à 144 mB/t. Les gaz et le plasma ne sortent jamais : ils restent pour chauffer. Dans l'interface du contrôleur, un **clic sur une couche** la fait passer en bas, et **Maj + clic** la **purge** (elle est perdue) : c'est ce qui débloque une forge pleine d'une couche dont on ne veut plus.

⚠️ Si un mur casse, la forge se met en pause et **garde** son métal. Si tu casses le **contrôleur**, le métal fondu est **perdu** (comme dans Tinkers).

### Table de moulage

On y verse un métal (drain ou tuyau) et on pose un **moule** :
- **moule à lingot** : 144 mB → un lingot ;
- **moule à bloc** : 1 296 mB → un bloc.

Le métal refroidit 3 secondes et le moule reste. C'est le **seul moyen** d'obtenir les lingots d'acier stellaire, de nébulite, d'astralium, de célestium ardent, d'aurorium et d'abyssium. Les moules se font à la presse électrique : une plaque d'acier → moule à lingot, un bloc d'acier → moule à bloc.

### Autel d'imprégnation

50 FE/t, 2 000 mB de réservoir, un emplacement d'**outil** et un de **catalyseur**, 10 secondes par opération. S'il n'y a rien à faire (outil plein, imprégnation déjà présente), il ne consomme rien.

**Montée de niveau** (outils et armure stellaire) : 432 mB du métal du niveau suivant, **ou 3 lingots** de ce métal posés dans l'emplacement du catalyseur. Si les deux sont là, le métal fondu passe en premier et les lingots restent. La pièce garde ses imprégnations, son énergie et son usure relative.

| Imprégnation | Ingrédient | Effet |
|---|---|---|
| Célérité | 250 mB de stellarite en fusion | comme Efficacité III |
| Fortune nébulaire | 250 mB de nébuleuse liquide | Fortune II |
| Toucher délicat | 250 mB d'or en fusion | Toucher de soie |
| Autofonte | 1 000 mB de lave | les blocs minés sortent cuits, avec l'expérience de la cuisson, comme d'un four |
| Trempe | 500 mB de réfrigérant | Solidité III |
| Écho | 250 mB d'éther | se répare de 1 point toutes les 5 s |
| Surcharge | 250 mB de plasma | stocke 100 000 FE et use l'énergie avant la durabilité ; se recharge au chargeur |
| Portée | catalyseur : bloc de redstone | +1,5 bloc de portée |
| Aimant | catalyseur : cristal de nébuleuse | les objets minés vont dans l'inventaire |

Trempe et Écho vont sur les outils **et** sur l'armure stellaire (Trempe + Écho = Incassable, là aussi). Les autres imprégnations du tableau ci-dessus sont pour tous les outils.

Chaque sorte d'outil a aussi les siennes, que l'autel refuse aux autres :

| Imprégnation | Pour | Catalyseur | Effet |
|---|---|---|---|
| Coupe-Monde | épée | lingot de célestium | +25 % de dégâts (poing compris : +12,5 sur une épée en abyssium) ; s'ajoute à Tranchant (+15,5 avec Tranchant V) |
| Moisson | épée | patte de lapin | Butin II (avec un enchantement Butin, le plus haut des deux compte) |
| Abatteur | hache | pomme dorée | coupe l'arbre entier : les bûches du même bois reliées, 64 au plus, si l'arbre touche des feuilles naturelles (une maison en bois ne tombe pas) |
| Filon | pioche | éclat céleste | casse les minerais du même bloc reliés, 32 au plus ; un minerai d'une autre sorte arrête le filon |
| Éboulement | pelle | TNT | casse la colonne de sable, de gravier (blocs qui tombent) au-dessus du bloc, 32 au plus |

Abatteur, Filon et Éboulement usent l'outil d'un point par bloc et s'arrêtent avant de le casser. Accroupi, l'outil ne casse qu'un bloc. Chaque bloc est cassé comme à la main : l'Autofonte et l'Aimant s'y appliquent, et une zone protégée le reste. Le marteau et l'excavatrice ne prennent pas ces imprégnations : avec leur 3 × 3, elles casseraient trop d'un coup.

**Reliques** (épée en abyssium seulement) : une relique se pose dans un **emplacement à part**, en plus des cinq imprégnations, et une épée n'en porte qu'une à la fois. Mets l'épée dans l'emplacement d'outil et la relique dans celui du catalyseur : l'autel la pose comme une imprégnation (même durée, même énergie, pas de liquide). Si l'épée en portait déjà une, l'**ancienne revient** dans l'emplacement du catalyseur : rien ne se perd, et l'autel n'en échange pas une autre tant que tu n'as pas changé l'épée ou la relique. Il refuse la relique pour tout autre outil, pour une épée d'un autre niveau et pour une épée qui porte déjà la même. Une épée sans relique se lit comme avant ; sa relique et son effet s'affichent dans l'infobulle, sous les imprégnations. L'effet ne joue que pour un vrai joueur qui tient l'épée en main principale : une machine ne le déclenche pas.

| Relique | Vient de | Effet |
|---|---|---|
| Nova | l'Étoile mourante | un coup chargé à fond (au moins 90 % de la force d'attaque) fait éclater du feu stellaire à 3 blocs de la cible : chaque autre monstre hostile dans le rayon prend 40 % des dégâts du coup et brûle 3 s. Recharge : 1,5 s par joueur. L'éclat ne touche ni les joueurs, ni les animaux apprivoisés, ni les villageois, ni les boss eux-mêmes ; il touche leurs aides (naines blanches, sentinelles). Aucun bloc ne casse. |
| Contretemps | le Chronarque | chaque coup au corps à corps sur une cible vivante qui n'est pas un joueur ouvre une **marque** sur elle, ou remplit celle qui est ouverte : elle garde 30 % des dégâts finaux du coup (après l'armure et les plafonds des boss). 2 s après son ouverture, elle éclate : la somme, d'un seul coup, en dégâts qui passent l'armure et ne repoussent pas. Une marque par joueur et par cible ; le coup suivant en ouvre une nouvelle. Sur un boss, l'éclat compte pour toi, sans le délai de 10 ticks, mais avec ses plafonds. |
| Horizon | le Dévoreur d'étoiles | chaque coup au corps à corps sur une cible vivante qui n'est pas un joueur te rend 10 % de ses dégâts finaux en points de vie, 4 PV au plus par coup. Le **dixième coup** (le compte repart de zéro après 10 s sans frapper) ouvre un **puits** sur la cible : les monstres hostiles à 6 blocs ou moins sont attirés vers elle 1 s et ralentis (Lenteur II) 3 s. Le puits n'attire ni les joueurs, ni les animaux, ni les villageois, ni les boss. |

L'armure a les siennes, une par pièce :

| Imprégnation | Pièce | Catalyseur | Effet |
|---|---|---|---|
| Bulle | casque | poisson-globe | Respiration III et Affinité aquatique |
| Braise | plastron | crème de magma | Protection contre le feu IV |
| Élan | jambières | sucre | +15 % de vitesse de marche |
| Plume | bottes | membrane de phantom | Chute amortie IV |

**Combinaisons** (automatiques) :
- Autofonte + Fortune nébulaire = **Forge d'étoiles** : une fois et demie plus de lingots par minerai ;
- Célérité + Surcharge = **Hypervitesse** : vitesse ×3 tant qu'il reste de l'énergie ;
- Trempe + Écho = **Incassable** : l'outil s'arrête à 1 de durabilité ;
- Portée + Aimant = **Bras long** : +2 blocs de portée en plus ;
- Fortune nébulaire + Écho = **Trésor stellaire** : 1 % de chance de trouver un cristal de nébuleuse en minant de la pierre.

### Liquides

Fer, or, cuivre, acier, stellarite, orichalque, astralite, célestium, aurorite et abyssite en fusion, nébuleuse liquide, les six alliages en fusion, les essences du gardien, de l'Archonte et du Léviathan, plasma stellaire, éther et réfrigérant. Chacun a son seau et se transporte par tuyau.

## 6. Armure Nova

Chaque pièce stocke **1 MFE** et se recharge dans le **Chargeur** (ou au soleil avec le module solaire, ou portée, à distance, par le **chargeur sans fil** du réseau de stockage). Une pièce déchargée perd ses effets et ses néons s'éteignent.

Les **modules** se fabriquent à partir d'un *module vierge* et s'installent à la **Station de Modification** : pose la pièce, pose le module, puis clique sur **OK**. Le bouton **−** retire un niveau et te rend le module.

| Pièce | Modules |
|---|---|
| Casque | Vision nocturne, Respiration aquatique, HUD, Scanner de minerais |
| Plastron | **Vol** (40 FE/t en vol), Bouclier énergétique I–III (un sixième des dégâts par niveau, la moitié au niveau III, 2 000 FE par point absorbé), Aimant |
| Jambières | Vitesse I–III, Sprint sans faim |
| Bottes | Super saut I–III, Anti-chute, Montée automatique |
| Toutes | Protection renforcée I–III (+1 robustesse par niveau), Recharge solaire |

**Nova d'abyssium** : à l'établi, une pièce Nova et la pièce stellaire d'abyssium (niveau 8) de la même case donnent la même pièce Nova, « d'abyssium ».
- Elle garde son énergie, ses modules, son nom et ses enchantements. La pièce stellaire est consommée, avec ses imprégnations et ses enchantements.
- Elle a les valeurs de l'abyssium : 8, 13, 11, 9 de protection, 7 de robustesse, 25 % de recul en moins par pièce. Ses modules marchent comme avant, et Protection renforcée ajoute toujours sa robustesse. Vide, elle garde ses valeurs, mais ses modules s'arrêtent.
- Quatre pièces d'abyssium, Nova ou stellaires mélangées, forment la **Garde de l'abîme** (chapitre 5, « Armure stellaire »). Une pièce Nova paie sa part en énergie : 2 000 FE par point, soit 4 600 FE par pièce pour un coup de zombie de 10. Une charge complète paie 500 points. Sous 2 000 FE, la pièce éteint la garde : recharge-la.
- Le **bouclier énergétique** passe après la garde et prend ce qu'elle laisse : sur un coup de 10, la garde laisse 0,8, le bouclier III en prend la moitié pour 800 FE, et il passe 0,4.

Comme la garde, le bouclier énergétique ne paie rien pour un coup paré au bouclier, ni pour un coup que l'invulnérabilité qui suit un coup rejette.

**Menu des modules (`]`)** :
- à gauche, ton armure en 3D, à faire tourner en glissant la souris ;
- au milieu, un onglet par pièce ;
- à droite, la charge de la pièce et ses modules, chacun avec son interrupteur.

Dans l'inventaire, les pièces Nova s'affichent en 3D. La Station de Modification montre la pièce posée en 3D. Le HUD (casque) est compact : une jauge par pièce et les modules actifs en icônes.

**Touches** (modifiables dans *Options › Commandes › Piko*) :
- `]` : activer ou couper chaque module ;
- `[` : afficher ou masquer le HUD ;
- `N` : scanner les minerais (10 000 FE).
- *Ouvrir le terminal sans fil* : **sans touche par défaut**, à choisir toi-même (voir « Terminal sans fil » au chapitre 7).

## 7. Stockage informatique

1. **Ordinateur central** : le cœur du réseau, il consomme 20 FE/t. **Un seul par réseau.** Si un câble ou un assembleur moléculaire joint deux réseaux qui ont chacun le leur, le réseau joint en a deux. Il est alors en ligne dès que l'un d'eux a de l'énergie, et les disques des deux côtés sont mis en commun. L'écran de chaque ordinateur central le dit en rouge : « Plusieurs ordinateurs centraux ». Retire l'un des deux.
2. **Lecteur de disques** : 8 disques de 1k, 4k, 16k ou 64k objets, sans limite de types : seul le nombre d'objets compte.
3. **Câbles de données** : relient tous les blocs du réseau, **8 192 au plus** (chaque bloc d'une grappe compte) : au-delà, les blocs en trop sont ignorés et l'écran de l'ordinateur central le dit en rouge.
4. **Terminal** : une seule grille pour tout le réseau, objets, liquides et (avec Mekanism) produits chimiques mêlés, comme dans AE2. Posé **sur l'ordinateur central** (ou sur une autre machine), il s'y emboîte : son pied laisse place à une semelle qui se loge dans la machine. Les terminaux de fabrication et d'accès aux motifs font de même.
   - clic : prendre une pile ; clic droit : la moitié ; Maj + clic : directement dans l'inventaire ;
   - cliquer avec un objet en main le range ; Maj + clic dans ton inventaire range la pile ;
   - recherche par nom ou par identifiant (`minecraft:`, `piko:`…), ou par mod avec `@` (`@create`). **Échap**, ou un clic ailleurs, quitte la saisie sans fermer le terminal ; un second Échap le ferme ;
   - avec JEI, **R** (recettes) et **U** (usages) marchent sur les objets et les liquides de la grille ;
   - le bouton à gauche de la recherche **filtre les sortes** : tout (✱, par défaut), objets (▦), liquides (≋), chimie (⚗, avec Mekanism). Clic gauche : le suivant ; clic droit : le précédent ;
   - la **barre de réglages**, à gauche du terminal : **trier par** quantité (#, par défaut), nom (Az) ou mod (@) ; **ordre** décroissant (↓) ou croissant (↑), et changer de tri remet son ordre naturel (les plus abondants d'abord, les noms et les mods de A à Z) ; **lignes** (↕) et **colonnes** (↔) de la grille. Clic gauche : plus ; clic droit : moins ; la molette règle ; après le maximum vient **plein écran** (ou toute la largeur), qui suit la taille de la fenêtre. Le terminal grandit sans couvrir JEI ni le panneau d'XP. Une quantité se compare en seaux pour un liquide (1 seau = 1 objet) ;
   - ces réglages sont **les tiens** (fichier `config/piko-client.toml`) : ils valent pour tous tes terminaux, sans fil compris, et ne changent rien pour les autres joueurs. Le terminal de fabrication a sa propre taille (4 lignes par défaut, à cause de sa grille 3×3) ;
   - tant que **Maj** est tenu, les cases ne bougent pas : un Maj + clic qui vide une pile ne fait pas sauter la grille.
5. **Importeur** : aspire le coffre ou la machine contre lequel il est posé. Son écran (clic droit) a une case pour un **filtre Piko** : il n'aspire alors que ce que le filtre laisse passer (objets, liquides, produits chimiques ; liste blanche ou noire). Sans filtre, il aspire tout. Sa case de droite prend jusqu'à 8 **Améliorations de vitesse** : un passage (toutes les 10 ticks) aspire alors 16, 24, 32, 44, 56, 72, 92, 120 puis 160 objets de 0 à 8 cartes (de 1 000 à 10 000 mB de liquide ou de chimie), sans énergie. Il revient sur une même case tant qu'elle donne : un tiroir, qui ne rend qu'une pile à la fois, suit aussi.
6. **Exportateur** : y envoie l'objet placé dans son filtre, à l'identique (mêmes enchantements, même contenu). Un **filtre Piko** dans cette case : il envoie tout ce que le filtre nomme (objets, liquides, étiquettes), **à tour de rôle**, une case par passage (16 objets ou 1 000 mB). Une liste noire n'exporte **rien** (« tout sauf ceci » viderait le réseau dans la cible) : l'écran le dit en rouge. Attention : un filtre Piko posé dans l'exportateur n'est plus exporté comme un objet, il sert de filtre. Avec une **carte de fabrication** dans sa seconde case, il fait fabriquer ce qui manque (voir la fabrication automatique, plus bas). La case en haut à droite prend jusqu'à 8 **Améliorations de vitesse**, avec la même table que l'importeur : jusqu'à 160 objets par passage avec 8, envoyés pile par pile (10 pour un objet qui ne s'empile pas, comme une épée), ou 10 000 mB. Un filtre Piko garde son tour de rôle, une case par passage.
7. **Interface d'inventaire** : posée contre un coffre, un tiroir (Storage Drawers), un baril ou un réservoir, elle en fait une partie du réseau. Son contenu apparaît dans le terminal comme s'il était sur un disque ; ranger depuis le terminal le remplit, prendre le vide, et rien ne bouge tant qu'on ne demande rien (l'importeur, lui, aspire tout). Sa façade s'allume quand elle est reliée. Son écran :
   - **priorité** de −99 à 99 (Maj : de 10) : le réseau range d'abord dans la priorité la plus haute, et prend d'abord dans la plus basse. À priorité égale, ce qui a déjà l'objet (ou un filtre qui le nomme) passe d'abord, puis les disques avant les interfaces ;
   - **filtre** de 18 cases fantômes, en liste blanche ou noire (un seau plein filtre son liquide) ; **Partitionner** le remplit avec ce que l'inventaire contient ;
   - **accès** : lecture et écriture, lecture seule (le réseau prend, ne range pas) ou écriture seule (il range, mais ne montre ni ne prend rien).
   Contre un bloc de son propre réseau (un fournisseur de motifs, un lecteur…), elle refuse : voyant rouge, et son écran le dit. L'inventaire est relu au plus toutes les 20 ticks (et 5 ticks après un changement), 2 048 cases au plus ; un retrait lit toujours le vrai inventaire.
8. **Priorité des lecteurs** : l'écran du lecteur a les mêmes boutons de priorité (0 par défaut), pour dire « les tiroirs d'abord, les disques ensuite », ou l'inverse.

**Disque massif** : un seul objet, en quantité sans limite (jusqu'à 9,2 × 10¹⁸). Clic droit dans le vide, disque en main, pour choisir son objet dans la case fantôme ; sans objet choisi, il n'accepte rien. Le réseau le remplit avant les disques ordinaires pour son objet (à priorité égale). Si tu changes l'objet d'un disque qui n'est pas vide, il n'accepte plus rien mais se vide normalement ; vide, il prend le nouvel objet. Son infobulle dit ce qu'il garde et combien. Il ne compte pas dans la jauge du terminal. Il se fabrique à l'assembleur de circuits (2 circuits cosmiques, 4 lingots d'astralium, 1 bloc de stellarite), sans consommer de disque.

**Terminal sans fil** : accroupi + clic droit sur l'ordinateur central pour le relier, puis clic droit dans le vide pour ouvrir le réseau à distance : **64 blocs** autour de l'ordinateur central, ou autour d'un **point d'accès sans fil** du même réseau, dans la même dimension (voir « Étendre la portée » juste après). Sa batterie de 200 000 FE se vide de 10 FE/t tant qu'il est ouvert ; il se recharge au chargeur, ou à distance au chargeur sans fil. La case de l'objet que tu portes est verrouillée tant que son menu est ouvert, pour ce terminal comme pour celui de fabrication : on ne le déplace plus (ni clic, ni Q, ni touche numérique, ni F). Le terminal simple refuse toujours de s'ouvrir hors de portée, et se ferme si tu t'éloignes. Son message dit **depuis où se compte la portée** : l'ordinateur central ou le point d'accès le plus proche, ta distance et sa portée.

**Sans le tenir** : la touche **Ouvrir le terminal sans fil** (*Options › Commandes › Piko*, sans touche par défaut) ouvre un terminal sans fil, simple ou de fabrication, où qu'il soit sur toi. Il est cherché dans cet ordre : la case d'**accessoire** (avec Curios), la main, la seconde main, la barre, puis le reste de l'inventaire. Le premier qui peut s'ouvrir gagne, quelle que soit sa sorte : un terminal simple non relié, hors de portée ou déchargé est sauté pour le suivant (seul, il dit pourquoi en rouge). Sans terminal : « Aucun terminal sans fil sur toi ». Ouvert depuis l'inventaire, sa case est verrouillée comme en main ; si un mod de tri le déplace quand même, le menu se ferme.

**En accessoire** (avec **Curios**) : les deux terminaux sans fil vont dans une case **« charme »** de Curios, que Piko donne à chaque joueur ; Piko en ajoute une **deuxième**, pour que les totems de Friends & Foes gardent la leur. Porté là, il s'ouvre par la touche, se décharge comme en main, garde sa grille (terminal de fabrication), et le chargeur sans fil le recharge. La batterie portable, elle, ne recharge pas les accessoires. Sans Curios, rien ne change : la touche cherche dans la main et l'inventaire.

**Clic molette** (*Choisir le bloc*), en survie, avec un terminal sans fil sur toi (n'importe où, comme pour la touche) : vise un bloc dont l'objet **n'est pas dans ton inventaire**.
- S'il est **en stock**, une pile (64, ou moins si le réseau en a moins) sort du réseau et arrive **dans ta main**. Rien n'est écrasé : la pile va dans la case choisie si elle est vide, sinon dans une case vide de la barre, sinon l'objet que tu tiens part dans le reste de l'inventaire. **Inventaire plein** : rien ne sort du réseau. Chaque prise coûte au terminal une seconde d'ouverture (200 FE à portée).
- S'il n'est **pas en stock mais qu'un motif le fabrique**, le terminal s'ouvre (le premier trouvé qui atteint son réseau) sur l'**écran de quantité** de son plan. Échap, ou « Lancer », te ramène au jeu.
- Sinon, rien ne se passe, comme au vanilla. Hors de portée ou déchargé, le message rouge du terminal.
- Le terminal doit être **relié, à portée et chargé**. L'objet doit être **exactement** celui du bloc (un objet renommé ou une machine qui garde son contenu ne compte pas pour l'objet nu, comme au vanilla).
- Si l'objet est déjà dans ton inventaire, en créatif, ou sans terminal relié, la touche fait ce qu'elle fait d'habitude. Pour la couper : `wirelessPickBlock = false` dans `config/piko-client.toml`.

**Étendre la portée** : la portée se compte depuis la source la plus proche du réseau, l'ordinateur central ou un point d'accès en service, comme dans AE2. Un terminal déjà relié n'a rien à refaire : sa liaison désigne toujours l'ordinateur central.
1. **Point d'accès sans fil** (établi d'ingénieur : 2 cristaux de Nébuleuse, 1 circuit élite, 2 bobines de cuivre, 1 câble de données, 3 plaques d'acier) : un bloc du réseau, relié par un câble de données, à poser où il faut. Il porte les terminaux à **64 blocs autour de lui**. Il est en service (son antenne s'allume) tant que le réseau est en ligne et qu'il peut payer **25 FE/t**, pris au réseau comme le chargeur sans fil (disques d'énergie, puis la réserve de l'ordinateur central au-delà de sa minute). Clic droit main vide : sa portée, ses amplificateurs et son état. Plusieurs points d'accès couvrent une grande base.
2. **Amplificateur de portée** (établi : 2 cristaux de Nébuleuse, 2 bobines de cuivre, 1 circuit élite) : clic droit sur un point d'accès, l'amplificateur en main. Chacun ajoute **64 blocs** et **25 FE/t**, **4 au plus** (320 blocs pour 125 FE/t). Accroupi + clic droit main vide en reprend un ; cassé, le point d'accès rend ses amplificateurs.
3. **Cartes de portée**, posées dans le terminal à l'établi (le terminal et la carte, sans forme) : le terminal garde sa liaison, son énergie, son nom et sa grille. Le terminal de fabrication fait d'un terminal muni d'une carte la garde.
   - **Carte de portée illimitée** (établi d'ingénieur : 4 cristaux de Nébuleuse, 1 œil de l'Ender, 2 plaques d'acier, 1 circuit cosmique, 1 Noyau Stellaire) : partout dans la dimension de l'ordinateur central. Loin de toute source, le terminal prend **20 FE/t** au lieu de 10 ;
   - **Carte de portée interdimensionnelle** (établi : la carte de portée illimitée, 1 Noyau du Gardien, 2 lingots de célestium) : partout, toutes dimensions, **50 FE/t** depuis une autre dimension. Posée sur un terminal qui avait la carte de portée illimitée, elle te la rend.
4. **La base doit rester chargée** : Piko ne charge aucun chunk. Loin de chez toi, si personne n'y est et qu'elle n'est pas gardée chargée (claim FTB Chunks, par exemple), le terminal dit « Base non chargée ».

**Disques de liquides** : 64, 256 ou 1 024 seaux, autant de liquides et de gaz différents qu'on veut. Ils se rangent dans les lecteurs comme les disques d'objets.
- L'**importeur** aspire aussi le réservoir, la bonbonne ou la machine qu'il touche ;
- l'**exportateur** remplit le réservoir qu'il touche avec le liquide de son filtre : pose dans le filtre un seau plein ou une bonbonne remplie du liquide voulu ;
- dans le **terminal**, les liquides sont dans la grille avec les objets (le filtre ≋ ne montre qu'eux). Clique sur un liquide avec un seau ou une bonbonne vide pour la remplir ; clique sur un liquide avec un contenant plein pour le vider dans le réseau. Un **clic droit** avec un contenant plein le vide aussi, n'importe où sur la grille (une infobulle le dit) ; un clic gauche sur une case d'objet, lui, range le seau plein comme un objet.

**Disques d'expérience** : 100 000, 1 million ou 10 millions de points d'XP, dans les lecteurs comme les autres disques.
- l'**importeur** posé contre un four (vanilla, haut fourneau, fumoir, four électrique Piko) prend l'XP de ses cuissons en même temps que ses sorties. Il la prend en entier ou pas du tout : si les disques n'ont pas la place, elle reste dans le four, et le joueur la récupère en vidant la sortie à la main. Les fractions de point restent dans le four pour la cuisson suivante. Le fournisseur de motifs fait de même quand il ramène les sorties d'un four ;
- le **panneau du terminal**, à gauche de la grille, montre l'XP du réseau en niveaux et en points, avec quatre boutons : **+1 niveau**, **+10 niveaux**, **Tout prendre** et **Tout déposer** ;
- le réseau range aussi l'XP liquide (`c:experience`, 20 mB par point) qui y entre, par l'importeur par exemple : elle va aux disques d'expérience, pas aux disques de liquides.
Recettes : le 100k à l'établi (lapis, émeraudes, circuit avancé, plaques d'acier), le 1M et le 10M à l'assembleur de circuits.

**Disques d'énergie** : 4, 32, 256 ou 2 048 millions de FE (recettes d'ingénierie). Ils n'ont pas besoin du réseau en ligne : c'est même eux qui rallument l'ordinateur central quand il est à sec.
- l'**ordinateur central** et les **cœurs de fabrication** s'y servent une fois par seconde, sans câble ;
- l'**accès d'énergie**, posé sur le réseau, range dans les disques l'énergie qu'il reçoit par ses cinq faces arrière, et la donne par sa face avant (512 000 FE/t au plus) à la machine ou au câble qu'elle touche. La face avant ne reçoit rien ;
- le **panneau du terminal** montre l'énergie du réseau sous l'XP.

**L'énergie du réseau** : un bloc est **relié** quand il fait partie d'un réseau qui a un ordinateur central (les câbles de données et tous les blocs du réseau). Le réseau porte alors de l'énergie, comme dans AE2 :
- ce qu'il donne vient de ses **disques d'énergie** d'abord, puis de la réserve des ordinateurs centraux au-delà d'une minute de leur consommation (ils gardent 24 000 FE pour rester allumés) ;
- les blocs du réseau qui consomment (**processeur**, **assembleur moléculaire**, **cœur de fabrication**) s'y servent **sans câble d'énergie** ;
- chaque bloc du réseau donne aussi de l'énergie à la **machine qui le touche** (de Piko ou d'un autre mod), jusqu'à 8 000 FE/t par machine : une machine collée à un fournisseur de motifs, un importeur ou un câble de données marche sans câble d'énergie ;
- **pas de boucle** : le réseau ne donne jamais à un câble d'énergie, à une batterie, à un accès d'énergie, ni à un stockage d'un autre mod (un cube d'énergie de Mekanism…). Pour remplir une batterie avec le réseau, passe par la face avant d'un accès d'énergie : elle se remplit jusqu'au niveau des disques ;
- les machines ne relaient rien : une machine nourrie par le réseau ne passe pas l'énergie à sa voisine.

**Chargeur sans fil** : il recharge à distance ce que portent ses joueurs, avec l'énergie du réseau (ses disques d'énergie, puis la réserve des ordinateurs centraux au-delà de leur minute).
- pose-le contre un câble de données (toutes ses faces s'y relient) : celui qui le pose en est le propriétaire, et y est lié ;
- un autre joueur s'y lie d'un **clic droit accroupi, main vide** (le même geste le délie). Un joueur n'a qu'un chargeur à la fois : se lier à un autre le délie du premier. Le propriétaire retire tous les autres d'un clic droit à la **clé** ;
- il charge **tout objet à FE**, de Piko ou d'un autre mod : l'armure portée (casque d'abord), la main, l'autre main, les Curios, puis l'inventaire. **Partout**, même dans une autre dimension, tant que sa base reste chargée (FTB Chunks) ;
- **10 000 FE/t** au plus, partagés à parts égales entre ses joueurs (chaque objet garde son propre débit), un passage toutes les demi-secondes. Le réseau paie 10 % de perte en plus : 11 000 FE pour 10 000 FE donnés. Réseau vide ou hors ligne : il ne donne rien ;
- **clic droit** : son état dans la discussion (propriétaire, joueurs liés, énergie du réseau, ce qu'il vient de donner). Un **signal de redstone** l'arrête. Il s'illumine quand il charge.
Recette d'ingénierie : 2 cristaux de Nébuleuse, 1 circuit élite, 2 cellules d'énergie, 1 Chargeur, 2 plaques d'acier, 1 câble de données. Le serveur règle son débit, sa perte, sa portée (0 = partout) et les objets qu'il ne charge jamais (section `chargeur_sans_fil` de la config).

**Disques chimiques** (avec Mekanism) : 64, 256 ou 1 024 seaux de produits chimiques de Mekanism (hydrogène, oxygène, chlore…), autant de produits différents qu'on veut. Les produits radioactifs (déchets nucléaires, plutonium, polonium…) sont refusés : ils restent dans la cuve.
- l'**importeur** vide la cuve chimique ou la machine de Mekanism qu'il touche, par une face qui donne (la sortie de la cuve) ;
- l'**exportateur** remplit la cuve qu'il touche avec le produit de son filtre : pose dans le filtre une cuve chimique qui contient ce produit ;
- dans le **terminal**, les produits chimiques sont dans la grille avec le reste (le filtre ⚗ ne montre qu'eux). Clique sur un produit avec une cuve chimique vide pour la remplir ; clique avec une cuve pleine pour la vider dans le réseau (un clic droit la vide aussi, n'importe où sur la grille).
Sans Mekanism, le disque chimique n'apparaît ni dans le menu créatif ni dans JEI, son infobulle dit « Demande Mekanism » et il ne prend rien ; un disque rempli garde ses produits, prêts pour le retour de Mekanism. Recettes à l'assembleur de circuits, seulement avec Mekanism.

**Fabrication automatique** :
1. **Motifs vierges** (établi) et **encodeur de motifs** (établi d'ingénieur) : dans l'encodeur, pose une recette en 3×3 (les objets ne sont pas consommés), un motif vierge, puis clique sur **Encoder**.
2. **Processeur de fabrication** : un bloc du réseau, relié par les câbles de données, avec 9 emplacements de motifs. Il fait 2 fabrications par seconde (20 FE chacune). Il a sa propre batterie (20 000 FE), que le réseau remplit sans câble (voir « L'énergie du réseau »). Renomme-le à l'enclume pour le reconnaître dans les écrans de plan et de tâches. Pour de grosses tâches, bâtis plutôt une **grappe** (voir plus bas).
3. Dans le terminal, les objets fabricables portent une marque violette et apparaissent même sans stock. **Ctrl + clic** (ou un clic sur un objet fabricable à 0) ouvre l'écran de plan. La quantité s'y tape en nombre ou en **calcul** : `64*5` donne 320 (+ − × ÷ et parenthèses ; `x` multiplie aussi ; un résultat non entier est arrondi au-dessus, au-delà de 1 000 000 il est ramené à 1 000 000). La ligne sous le nom donne le résultat, ou dit « Calcul invalide » ; **Entrée** remplace d'abord le calcul par son résultat, puis lance la fabrication si rien ne manque et qu'une unité est libre (comme **Lancer**), sinon calcule le plan (comme **Calculer**) et lance dès qu'il arrive s'il peut partir. Les boutons **+16, +32 et +64** ajoutent à la quantité ; Maj tenue, ils retirent ; les boutons 1, 16 et 64, à droite, la posent (le plan d'un liquide garde ses pas en mB) ; **Ctrl + Maj + clic** lance tout de suite 16 fois ce que donne le motif ; le bouton **Tâches** ouvre l'écran des tâches, et un nombre à son coin dit combien de tâches tournent.
4. Les sous-ingrédients qui ont un motif sont fabriqués aussi, en chaîne (bûches → planches → bâtons…). S'il manque quelque chose, rien n'est consommé et le terminal dit ce qui manque.
5. **Ce qu'un motif refuse** : un motif garde une copie de chaque objet de sa recette, et une copie qui en contient d'autres ne s'arrêterait jamais (un motif qui copie une boîte de Shulker pleine, qui contient un motif, qui copie la boîte…) jusqu'à déconnecter tous ceux qui voient l'objet. L'encodeur refuse donc, avec un message :
   - une boîte de Shulker ou un sac **qui contient quelque chose**, un terminal de fabrication sans fil **dont la grille porte quelque chose**, un filtre Piko réglé, un autre **motif gravé** ;
   - tout objet dont les données pèsent plus de **2 Kio** (un livre de plus de quelques pages, par exemple) : les objets ordinaires d'une recette, fusée de feu d'artifice la plus chargée comprise, passent ;
   - une boîte de Shulker **vide**, elle, se grave : l'autocraft des boîtes marche.
   Ça vaut pour le clic, le glissé et le « + » de JEI (qui saute une variante refusée, et refuse la recette si toutes le sont, ou si la sortie l'est), pour les liquides d'un motif comme pour ses objets, et pour le bouton **Encoder** lui-même, qui dit quelle pile il refuse. Le serveur le vérifie de lui-même. Un motif d'un ancien monde qui porte une telle pile se charge **illisible** : l'objet reste, sans motif, voilé de rouge dans le terminal d'accès (à la lecture la borne de taille vaut le double, 4 Kio, pour qu'une mise à jour du jeu ne tue pas un motif légitime). Pose-le dans la **sortie** de l'encodeur : elle accepte un motif illisible, et le re-graver ne consomme pas de motif vierge.

**Fabrication automatique avec des machines** : le réseau peut aussi faire travailler un broyeur, un four, une électrolyse… (ou la machine d'un autre mod) et récupérer ce qu'elle produit.
1. **Fournisseur de motifs** (établi d'ingénieur) : un bloc du réseau qui sert **la machine posée contre lui**.
   - Clique sur la machine pour le poser : sa plaque d'interface se colle à elle. Il rejoint le réseau en touchant un câble de données, ou n'importe quel bloc du réseau ;
   - il a 9 emplacements de motifs. La machine garde sa propre batterie, mais le fournisseur, bloc du réseau, la nourrit avec l'énergie du réseau (8 000 FE/t au plus) : pas besoin de câble d'énergie tant que le réseau en a ;
   - quand une tâche a besoin d'une opération, il envoie **toutes** les entrées d'un coup, ou rien : si la machine ne peut pas tout prendre (occupée, entrée qu'elle n'accepte pas), la tâche attend et le dit (« aucune machine devant le fournisseur », « la machine refuse les entrées ») ;
   - il vient lui-même chercher les produits dans la machine **quand une tâche les attend** (toutes les 10 ticks, jusqu'à 16 objets ou 1 000 mB par produit) : pas besoin d'importeur. Une amélioration d'éjection, un tuyau ou un entonnoir peuvent aussi les lui rendre ;
   - **machines à faces** (four, haut-fourneau, fumoir, alambic de Minecraft…) : chaque face ne montre qu'une partie de la machine, donc par une seule face le fournisseur ne peut pas à la fois remplir l'entrée et tirer la sortie. Pose-le **au-dessus** de la machine (il remplit l'entrée) et mets un **entonnoir sous la machine**, qui se vide dans un fournisseur ou un importeur du réseau. Les machines Piko n'ont pas ce souci : entrée et sortie passent par la même face, le fournisseur suffit ;
   - **machines de Mekanism** : le fournisseur les sert **par toutes leurs faces**, quelle que soit celle qu'il touche, même le dos. Chaque case passe par une face qui l'ouvre selon la configuration des faces de la machine : l'entrée par l'avant, le haut ou les côtés, l'entrée secondaire par le dessous (combineur, infuseur métallurgique…), la sortie par la droite. Rien à régler au configurateur, et une face que tu désactives reste fermée. Un motif peut aussi porter des **produits chimiques** (l'infusion de redstone de l'infuseur, le dioxyde de soufre de l'oxydeur…) : le fournisseur les prend aux disques chimiques et les verse dans le réservoir de la machine, puis rend au réseau ceux qu'elle produit. Les produits radioactifs n'entrent jamais dans un motif ;
   - il ne garde jamais rien : les produits vont à la tâche qui les attend, sinon au stockage, et seulement s'il y a de la place. Cassé, il fait tomber ses motifs.
2. **Motif de traitement** : on le grave dans l'encodeur, sur l'onglet **Traitement**, avec un motif vierge (il n'a pas de recette). De 1 à 9 entrées et de 1 à 3 sorties : objets, liquides et, avec Mekanism, produits chimiques. La **première sortie** est la sortie principale : c'est celle qu'on demande au terminal ; les autres sont des sorties secondaires, comptées dans le stock pour la suite du plan. Une sortie principale liquide se lance depuis l'onglet Liquides du terminal (voir « Dans le terminal » plus bas).
3. **Graver un motif de traitement** (les cases sont fantômes : rien n'est consommé, l'objet en main reste dans ton inventaire) :
   - **clic gauche** avec un objet en main : l'objet, de la quantité de la pile (un seau plein reste un seau) ;
   - **clic droit** avec un seau ou une bonbonne pleine : son **liquide, 1 000 mB** ; avec une cuve chimique de Mekanism pleine : son **produit chimique, 1 000 mB** ; avec un autre objet : 1 objet ;
   - **molette** sur une case remplie : ±1 objet ou ±100 mB (liquide ou produit chimique) ; **Maj + molette** : ±16 objets ou ±1 000 mB ;
   - **clic milieu** sur une case remplie : saisir la quantité exacte (au plus 64 piles ou 64 000 mB ; 0 vide la case, un champ vide ne valide rien) ;
   - main vide : vide la case. **Tourner les sorties** change la sortie principale, **Vider** vide l'onglet ;
   - **Encoder** consomme un motif vierge. Encoder par-dessus un motif déjà gravé (laissé dans la sortie) le remplace sans consommer de vierge ; le re-graver à l'identique ne fait rien.
4. **Priorité** (fournisseur et processeur) : de −99 à 99, à 0 par défaut. Les boutons **−** et **+** changent la priorité de 1, avec Maj de 10. Un motif de priorité haute est essayé avant un autre ; à priorité égale, l'ordre de découverte décide.
5. **Mode bloquant** (fournisseur) : il n'envoie plus rien tant que la machine contient encore une entrée de ses motifs, objets et liquides comparés sans leurs composants : **un lot à la fois**. Utile pour une machine qui ne doit pas mélanger deux opérations. Sans lui, le fournisseur remplit la machine tant qu'elle a de la place : il peut recevoir plusieurs opérations dans le même passage d'un cœur (64 par tick au plus).
6. **Substitution** : sur l'onglet **Établi** de l'encodeur, la case **Substituer** grave un motif qui accepte, à la place des objets de la grille, d'autres objets que la recette admet à cette case (des planches de bouleau au lieu du chêne). Le plan prend d'abord l'objet gravé s'il est en stock, puis les autres, du plus abondant au plus rare. Les motifs de traitement n'ont pas de substitution.
7. **Liquides** : sur l'onglet **Établi**, la case **Liquides** (cochée d'office) grave un motif dont les seaux pleins se prennent comme **liquide du réseau**, 1 000 mB par seau : le gâteau se fait au lait de tes disques de liquides, sans un seul seau. Le plan prend d'abord le liquide, puis les seaux pleins du stock pour ce qui manque ; seuls ces vrais seaux rendent un seau vide. Aucun seau n'est jamais créé : une fabrication ratée rend le liquide au réseau. Le lait se range comme liquide, avec ou sans Create. Seule une case de seau dont la recette rend un seau vide passe au liquide ; les motifs gravés avant la case gardent leurs seaux.
8. **Voir ce qui est déjà automatisé** : colle l'encodeur à un bloc du réseau (câble, lecteur, processeur…). Il lit ce réseau sans en devenir un bloc : il ne joint jamais deux réseaux. Un ingrédient que le réseau sait déjà fabriquer (la sortie principale d'un motif d'un processeur ou d'un fournisseur) porte le **coin violet** du terminal, et son infobulle dit « Fabricable par le réseau ». Le résultat porte la même marque si le réseau a déjà un motif pour lui : pas besoin d'en graver un second. La ligne au-dessus de l'inventaire compte les ingrédients déjà automatisés de l'onglet (« Automatisés : 3 / 5 ») ; sans réseau en ligne à côté, elle dit « Hors réseau ».
9. **JEI** : encodeur ouvert, le bouton **+** d'une recette de JEI l'envoie à l'encodeur.
   - Une recette d'établi ou d'établi d'ingénieur remplit l'onglet Établi ;
   - toute autre recette (broyeur, four, fonderie, électrolyse, distillation…) remplit l'onglet Traitement, avec ses entrées et ses sorties, liquides compris, et leurs quantités (9 entrées et 3 sorties au plus, sinon le bouton le dit) ;
   - quand une entrée a plusieurs choix (andésite, pierre ou diorite), l'encodeur prend d'abord celui que le réseau sait déjà fabriquer, puis celui que le réseau a en stock, puis celui que tu as dans ton inventaire, puis le premier de la liste. C'est le serveur qui choisit. Encodeur hors réseau : celui de ton inventaire, puis le premier. Le bon choix compte : même avec **Substituer**, le plan ne fabrique que l'objet gravé, jamais une autre alternative ;
   - encodeur collé à un réseau, les cases de la recette que le réseau sait déjà fabriquer sont **bleues** dans JEI, et l'infobulle du **+** dit combien restent à automatiser ;
   - les sorties **« à chance »** d'une recette (JEI les affiche comme les autres sorties : la meule de Create, par exemple) ne sont pas garanties. Si la suite d'une chaîne en dépend, retire-les du motif (main vide sur la case). La tâche se termine quand même dès que l'objet demandé est là : ce qui revient après (éjection, entonnoir, tuyau) va au stockage, mais le fournisseur ne va plus le chercher dans la machine ;
   - une sortie qui apparaît deux fois (« Farine + 25 % farine ») est gardée une seule fois, avec la quantité de la première ;
   - les **produits chimiques** de Mekanism d'une recette (oxydation, lavage, cristallisation, infusion…) vont dans le motif avec leurs quantités, comme les liquides. Une recette qui contient un produit radioactif est refusée, et le bouton le dit ;
   - tu peux aussi **glisser** un objet ou un liquide de la liste de JEI sur une case : un objet donne 1, un liquide 1 000 mB. Sur l'onglet Établi, seuls les objets, un par case.
10. **Motifs de fabrication dans un fournisseur** : un fournisseur ne sait pas fabriquer à l'établi tout seul. Sans machine adaptée, ces motifs restent ignorés : la case a un cadre violet et l'écran dit « N motifs de fabrication ignorés ». Pose un **assembleur moléculaire** devant lui (voir plus bas) et ils marchent ; sinon, un processeur ou un cœur les fabrique.

**Fabrication automatique avec une grappe de calcul** : une grappe a plus de mémoire qu'un processeur et peut lancer plusieurs opérations à la fois.
1. **Bâtir une grappe** : pose un **cœur de fabrication**, puis colle-lui des **mémoires de fabrication** (1k, 4k, 16k, 64k), des **coprocesseurs** et, si tu veux, un **écran de fabrication**.
   - Les blocs doivent se **toucher par une face**.
   - Une grappe n'a qu'**un seul cœur** et **512 blocs au plus**.
   - Un câble, ou n'importe quel autre bloc, entre deux pièces les sépare en deux grappes.
   - Les pièces sont des blocs du réseau : il suffit qu'une seule touche un câble de données pour relier toute la grappe.
   - Le cœur a sa propre batterie de 100 000 FE, que le réseau remplit sans câble.
2. **Lire l'état éteint** : une grappe valide a ses bandes de couleur et ses voyants allumés. Si les blocs sont **sombres**, la grappe ne peut pas travailler : elle n'a pas de cœur, elle en a deux, ou elle fait plus de 512 blocs. Ouvre l'écran du cœur : une ligne rouge dit pourquoi (« Plusieurs cœurs dans la grappe », « Grappe trop grande »). Attention : un cœur **sans énergie** reste allumé. Seule la ligne rouge « Cœur sans énergie » de son écran, avec sa jauge vide, le dit.
3. **Mémoire et coprocesseurs** :
   - les mémoires s'additionnent sur toute la grappe : 1k = 1 024, 4k = 4 096, 16k = 16 384 et 64k = 65 536 unités ;
   - une tâche prend 1 unité par objet et 1 unité par 1 000 mB de liquide ;
   - un cœur lance **1 opération toutes les 5 ticks**, plus **1 de plus par coprocesseur** (le processeur n'en lance qu'une) ;
   - **un seul fournisseur suffit** : ces opérations peuvent toutes aller à la même machine, tant qu'elle a de la place (un four prend jusqu'à 64 minerais dans sa case d'entrée). Avec plusieurs fournisseurs de même priorité, elles se répartissent : chacun en reçoit une avant qu'un autre en reçoive deux. En mode bloquant, la machine ne reçoit qu'un lot à la fois ;
   - la mémoire n'est vérifiée qu'au lancement : casser une mémoire en pleine tâche ne fait tomber que le bloc, et la tâche continue.
4. **L'énergie du cœur** :
   - il prend **10 FE/t** tant qu'une tâche tourne, **2 FE/t de plus par coprocesseur**, et **20 FE par opération lancée** ;
   - il ne prend rien quand il n'a pas de tâche, quand la grappe est cassée (deux cœurs, trop grande) ou quand le réseau est hors ligne ;
   - sans énergie, la tâche se met en pause (« cœur sans énergie ») et reprend quand elle revient : rien ne part à crédit.
5. **Renommer un cœur** : à l'enclume, comme le processeur. Son nom apparaît dans les écrans de plan et de tâches, et reste dans l'objet. Sans nom, il s'appelle « Cœur n°1 », « Cœur n°2 »… dans l'ordre du réseau.
6. **Le mode de choix** : sur l'écran du cœur, un bouton passe de « Choix : tout » à « joueurs seulement » puis « automatismes seulement ». Il joue quand l'écran de plan choisit l'unité tout seul (« Unité : Automatique ») : il prend le cœur qui a le plus de coprocesseurs, puis le plus petit qui suffit. Si tu choisis une unité précise avec le bouton **Unité**, le mode ne compte pas, mais l'unité doit être libre et alimentée.
7. **Lire « aucune unité libre »** : quand « Lancer » reste grisé, la ligne sous le plan dit pourquoi, par exemple « Aucune unité libre : 2 occupées, 1 réservée aux automatismes ». Les raisons possibles : hors service (grappe cassée), occupée, sans énergie, trop petite, réservée.
8. **Quand la grappe change en pleine tâche** : la tâche continue tant que le cœur existe. Un **second cœur** collé à la grappe, ou une grappe de plus de 512 blocs, la met **en pause** (l'écran des tâches dit pourquoi) : elle reprend quand tu retires le second cœur.
9. **L'écran de fabrication** : il montre sur sa vitre l'objet que fabrique le cœur et combien il en reste. Le nombre baisse quand le produit final arrive. Quand la tâche finit, l'écran se vide de lui-même, en une seconde au plus.
10. **Casser un cœur** : avec la pioche, la mémoire part dans le réseau, et ce qui n'y entre pas reste dans l'objet (liquides compris).

**L'assembleur moléculaire** : il fabrique les motifs d'établi d'un fournisseur.
1. **Pose-le devant un fournisseur de motifs**, contre sa plaque d'interface. Pas besoin de câble d'énergie : sa batterie (10 000 FE) se remplit avec l'énergie du réseau. Un câble d'énergie peut aussi la remplir.
   - C'est un **bloc du réseau**, comme dans AE2 : il relie ses six faces, comme un câble. Un câble de données contre l'assembleur relie aussi le fournisseur collé à lui, et ce qui touche ce fournisseur (une grappe, un mainteneur).
   - Il ne fait que relier : il ne compte ni comme unité de calcul, ni comme porteur de motifs, et il n'entre dans aucune grappe.
   - Comme un câble, un assembleur collé à deux réseaux les relie en un seul. Si chacun a son ordinateur central, retire l'un des deux : un réseau n'en garde qu'un (voir l'ordinateur central, plus haut).
2. Mets des **motifs de fabrication** dans le fournisseur : la case n'a plus de cadre violet, et la ligne « motifs ignorés » disparaît.
3. Une tâche donne la grille au fournisseur, qui la donne à l'assembleur. Il fabrique **en 10 ticks pour 20 FE**, une fabrication à la fois. Les **améliorations de vitesse** (8 au plus) suivent la courbe des machines : avec 8, **1 tick et 200 FE** par fabrication. Pour fabriquer plus vite, pose plusieurs fournisseurs et plusieurs assembleurs.
4. Quand il travaille, il s'allume et l'objet **flotte** dans sa chambre de verre. Sans énergie, il reste éteint.
5. Il rend le résultat et les restes (le seau d'un gâteau, par exemple) **au fournisseur qui lui a donné la grille**, qui les verse au réseau. Si le fournisseur est plein, l'assembleur **garde sa sortie** et reste occupé : rien ne tombe au sol, et il réessaie toutes les 5 ticks.
6. **Vider son tampon à la main** : ouvre son écran. Les 9 premières piles du tampon sont à droite de la grille : clique dessus, ou Maj + clic, pour les prendre. Le Maj + clic ne range jamais rien dans une case de sortie, sur aucune machine.

**Le terminal de fabrication** : un terminal avec un établi 3×3 dont les ingrédients viennent du réseau. Il se fabrique à l'établi d'ingénieur, avec un établi d'ingénieur au centre du haut de sa grille (recette dans JEI) : c'est la table de fabrication dans le terminal.
1. **Pose-le** contre un câble de données ou un bloc du réseau. Il a la même grille que le terminal (objets et liquides mêlés, filtre, tri, recherche, taille réglable) et, dessous, une grille 3×3 et une case résultat. La grille reste dans le bloc : cassé, il la rend.
2. **Fabriquer** : mets une recette dans la grille, le résultat apparaît.
   - **clic** sur le résultat : une fabrication, au curseur (le clic droit fait pareil) ;
   - **Maj + clic** : une pile de résultat, directement dans l'inventaire (16 fabrications pour une recette qui donne 4 bâtons) ;
   - **Espace + clic** : de quoi remplir l'inventaire, 2 304 fabrications au plus d'un coup. Il s'arrête quand l'inventaire est plein ou que le réseau n'a plus de quoi.
3. **Réapprovisionnement** : après chaque fabrication, chaque case vidée reprend **1 objet identique pris dans le réseau**. Une case qui ne trouve rien reste vide, et la fabrication s'arrête quand le résultat change.
   - un seau plein (le lait d'un gâteau) garde sa case : le seau vide que rend la recette s'y **remplit du liquide du réseau** (1 000 mB). Sans assez de liquide, le seau vide part avec les restes, et la case reprend un seau plein du réseau s'il en a. Le terminal ne crée jamais de seau.
4. **Restes** : le seau d'un gâteau, par exemple, va dans ton inventaire, sinon dans le réseau, sinon au sol. Rien ne se perd.
   - un objet que la recette rend lui-même (le **cristal d'infusion** de Mystical Agriculture, abîmé d'un usage, ou le cristal maître, intact) **reste dans sa case**, comme à l'établi : Maj + clic fabrique toutes les essences d'un coup. Usé, le cristal disparaît et la fabrication s'arrête.
5. **Boutons de vidage** : « Tout vers le réseau » et « Tout vers l'inventaire » vident la grille, avec le même repli (inventaire plein, réseau plein : au sol).
6. Il fabrique aussi les recettes de l'établi d'ingénieur, et ne consomme aucune énergie.
   - avec la règle de jeu `doLimitedCrafting` active, seules se fabriquent les recettes de ton livre de recettes, celles d'ingénierie et les recettes spéciales (feux d'artifice, teinture d'armure…) exceptées. Le résultat reste vide tant que la recette est cachée, et rien ne se fabrique, ni au clic ni par Espace + clic ;
   - les fonctionnalités du monde sont respectées aussi, comme à l'établi vanilla : un objet qu'une fonctionnalité désactivée cache ne se montre pas et ne se fabrique pas.
7. **Ligne des tâches** : entre l'en-tête et la grille, une ligne de cases montre les fabrications en cours, de la plus ancienne à la plus récente. Chaque case porte l'icône du produit, **ce qu'il reste à fabriquer** au coin et une barre d'avancement (les opérations lancées) ; son contour est violet quand la tâche attend. L'infobulle dit la quantité demandée, l'état et **qui l'a lancée** (« Automatisme » pour le mainteneur de stock ou la carte de fabrication).
   - le **bouton** au bout gauche passe de **Mes tâches** (celles que tu as lancées, sans les automatismes) à **Tâches du réseau** (toutes). Ce réglage est le tien (`config/piko-client.toml`), comme la taille et le tri ;
   - un **clic** sur une case ouvre l'écran des tâches sur cette tâche ; quand elles ne tiennent pas toutes, la dernière case dit « +n » et ouvre l'écran des tâches ;
   - rien ne tourne : la ligne dit « Aucune tâche » et garde sa place. Elle prend la hauteur d'une ligne de grille : en plein écran, la grille a une ligne de moins qu'avant ;
   - le terminal de fabrication sans fil a la même ligne.

**Le « + » de JEI sur le terminal de fabrication** : recette ouverte dans JEI, clique sur le **+**.
1. Il **garde les cases déjà bonnes**, puis prend ce qui manque dans la grille, le réseau, puis ton inventaire. Ce qui était dans la grille et ne sert plus retourne au réseau, puis à ton inventaire, puis dans sa case ; en tout dernier recours, au sol.
   - un seau plein introuvable se fait d'un **seau vide** (de la grille, du réseau, puis de ton inventaire) rempli de 1 000 mB du liquide du réseau. Sans seau vide, la case reste rouge : le terminal ne crée pas de seau.
2. **Maj + « + »** pose le plus de jeux entiers possible, 64 au plus, quand toutes les cases de la recette peuvent être remplies ; sinon, un seul jeu.
3. **Ctrl + « + »** pose ce qu'il peut, puis ouvre un écran de plan **par objet fabricable**, à la file : lance la fabrication, ou appuie sur Échap, pour passer au suivant. Quand la file est vide, tu retrouves le terminal.
4. **Les couleurs** : une case **rouge** est introuvable dans le réseau et l'inventaire, une case **bleue** se fabrique. Le bouton **+** est **bleu** quand tout ce qui manque se fabrique, **orange** sinon. Si rien ne se trouve ni ne se fabrique, le « + » est refusé.
5. Le même **+** marche sur l'**établi d'ingénieur** : il remplit la grille avec ce que tu as sur toi, pour les recettes d'ingénierie comme pour celles de l'établi.

**Le terminal de fabrication sans fil** : le terminal de fabrication dans la poche.
1. **Recette d'amélioration** : à l'établi, sans forme, avec un **terminal sans fil**, un **établi** et un **circuit avancé**. Le terminal de fabrication garde la liaison, l'énergie et le nom du terminal sans fil.
2. **Le relier** : accroupi + clic droit sur l'ordinateur central, puis clic droit dans le vide pour l'ouvrir. Même portée que le terminal sans fil : **64 blocs** autour de l'ordinateur central ou d'un point d'accès sans fil, plus loin avec une carte de portée (voir « Étendre la portée »). Il prend **10 FE/t** tant qu'il est ouvert et qu'il atteint son réseau (20 FE/t loin de toute source avec la carte de portée illimitée, 50 FE/t depuis une autre dimension) ; sa batterie de 200 000 FE se recharge au chargeur.
3. **Sa grille 3×3 est rangée dans l'objet** : ferme-le, rouvre-le, elle est toujours là. Détruit au sol, il rend sa grille.
4. **Hors de portée**, non relié ou déchargé, il **s'ouvre quand même** : un voile dit pourquoi (hors de portée : depuis où elle se compte, ta distance et la portée de cette source), la vue du réseau est vide et seul ton inventaire sert (rien ne sort du réseau, rien n'y entre).
5. La case de l'objet que tu portes ne bouge pas : il ne sert pas d'ingrédient, et ni un clic, ni Q, ni les touches numériques, ni F ne le déplacent. Il s'ouvre aussi sans le tenir, par la touche **Ouvrir le terminal sans fil**, depuis l'inventaire ou la case « charme » de Curios (voir « Terminal sans fil » plus haut) ; sa grille reste sur l'objet, là où il est. Le **clic molette** marche aussi avec lui (voir « Clic molette » plus haut).
6. Sa grille n'accepte ni boîte de Shulker, ni conteneur chargé (un tiroir plein, par exemple ; un tiroir vide entre, pour la recette du contrôleur de Storage Drawers), ni autre terminal de fabrication sans fil (ni au clic, ni par le **+**, qui le dit dans JEI pour une recette qui en demande). Lui se range dans une boîte de Shulker ou un sac, mais **vide d'abord sa grille** : un terminal qui porte quelque chose n'y entre pas.

**Le mainteneur de stock** : « garde X de ceci ». Il se fabrique à l'établi d'ingénieur (recette dans JEI). C'est un bloc du réseau, relié par un câble de données ; clic droit pour ouvrir son écran.
1. **Six lignes**. Pour en remplir une, clique sur sa case avec un objet en main (le curseur le garde), ou clic droit avec un seau ou une bonbonne pleine pour un liquide. Main vide : la case se vide. Une clé n'apparaît qu'une fois.
2. **Visé et lot** : le **visé** est la quantité à garder en stock, le **lot** la quantité lancée à chaque fois. Au départ : 64 et 64 pour un objet, 16 000 et 16 000 mB pour un liquide. Molette sur un champ : ±1 (Maj ±16), liquides ±100 mB (Maj ±1 000 mB) ; ou clique dans le champ, tape un nombre et valide avec Entrée. De 1 à 1 000 000.
3. **Ce qu'il fait** : toutes les 100 ticks (5 secondes), pour chaque ligne dont le stock est sous le visé et qui n'a pas déjà une tâche en cours, il lance **le plus petit du manque et du lot**. S'il échoue, il réessaie plus tard, sans message dans la discussion (l'état de la ligne reste sur son écran) :
   - un échec qui lui a demandé de calculer tout le plan (il manque un ingrédient, aucune unité libre, plan trop complexe, stock changé) le fait **patienter de plus en plus** : 5 s, puis 10 s, 20 s, 40 s, et enfin une minute entre deux essais. L'infobulle de l'état dit « Nouvel essai dans N s » ;
   - il repart à 5 s dès qu'un lancement réussit, que le stock atteint le visé, que tu changes la ligne (objet, visé ou lot), ou que le réseau revient en ligne. Pressé ? Touche au visé ou au lot : la ligne réessaie au passage suivant ;
   - « Pas de motif » et « Réseau hors ligne » réessaient à chaque passage : ils ne coûtent rien.
4. **Lire l'état** d'une ligne (l'infobulle donne le détail) :
   - **Stock suffisant** : le visé est atteint ;
   - **En cours (n)** : une tâche de n unités (objets, ou mB pour un liquide) est lancée ;
   - **Manque : X** : il manque X d'un ingrédient, qu'aucun motif ne fabrique. Quand la ligne dit autre chose à la place (« Le stock a changé, recalcule » ou « Le lancement a échoué, la ligne réessaiera »), le lancement n'a pas pu se faire : il réessaie plus tard ;
   - **Aucune unité libre**, **Pas de motif**, **Réseau hors ligne**, **Plan trop complexe** : voir ci-dessous.
5. **Quelle unité il prend, et pourquoi il attend** : il lance ses tâches comme un automatisme, sur une unité de calcul (un cœur ou un processeur) choisie toute seule.
   - Il ne peut pas prendre une unité occupée, hors service, sans énergie, trop petite pour la mémoire de la tâche, ni un cœur réglé sur « joueurs seulement ». Un cœur réglé sur « tout » ou sur « automatismes seulement » lui convient.
   - Parmi celles qui restent, il prend l'unité qui a le **moins de coprocesseurs** (la plus lente), puis la plus petite mémoire, pour laisser les cœurs rapides aux joueurs. Le réglage « automatismes seulement » ne sert qu'à écarter les joueurs : il ne fait pas passer le cœur devant un cœur réglé sur « tout » qui a moins de coprocesseurs. Un processeur compte pour 0 coprocesseur.
   - « Aucune unité libre » veut dire qu'aucune unité ne passe ce tri (toutes occupées, trop petites, sans énergie, hors service ou réservées aux joueurs), ou qu'il n'y en a aucune sur le réseau. Il réessaie tout seul, de plus en plus espacé (jusqu'à une minute).
6. Une tâche lancée continue seule si tu casses le mainteneur. Il s'allume, avec des étincelles et un bourdonnement, tant qu'une ligne est en cours.

**La carte de fabrication** : l'exportateur qui fait fabriquer ce qu'il envoie. Elle se fabrique à l'établi d'ingénieur (recette dans JEI) et se pose dans la **seconde case** de l'exportateur, à droite de son filtre (Maj + clic depuis l'inventaire l'y range).
1. **Quand elle travaille** : quand le réseau n'a **plus du tout** l'objet du filtre et que la cible en prend encore. Tant que le réseau en a, l'exportateur envoie le stock, sans rien fabriquer.
2. **Combien** : une pile à la fois, ou ce que la cible peut encore prendre si c'est moins ; pour un liquide, 16 000 mB (ou la place qui reste dans le réservoir). S'il manque des ingrédients pour une pile, elle ne lance qu'**une seule fabrication**.
3. **Une à la fois** : tant que sa fabrication tourne (jusqu'au retour des produits au réseau), elle n'en lance pas d'autre. Les produits arrivent dans le réseau, et l'exportateur les envoie aussitôt : l'export continue, pile après pile.
4. **Quelle unité** : elle prend une unité de calcul libre comme le mainteneur de stock (un automatisme, voir plus haut). Unité occupée, ingrédients manquants, pas de motif : rien n'est lancé, et elle **réessaie 5 secondes plus tard**.
5. **Lire l'état** : sous le filtre, l'écran de l'exportateur dit « Carte prête », « Fabrication de n en cours », « Ingrédients manquants », « Aucune unité libre », « Pas de motif pour ce filtre », « Réseau hors ligne » ou « Plan trop complexe ».
6. **Retirer la carte** : la fabrication en cours se termine, ses produits restent dans le réseau, et plus rien n'est lancé. Les objets chimiques ne se fabriquent pas ainsi.
7. **Avec un filtre Piko** : la carte ne fait fabriquer que les cases **nommées** (un objet, ou le liquide d'un seau plein), **à tour de rôle**, une fabrication à la fois ; pas les étiquettes (on ne sait pas lequel de leurs objets fabriquer). Une case passe quand le réseau en a encore ou que la cible n'en prend plus.

**Le terminal d'accès aux motifs** : les motifs de tous les porteurs du réseau (fournisseurs et processeurs), sans courir de l'un à l'autre. Il se fabrique à l'établi d'ingénieur (recette dans JEI). C'est un bloc du réseau, relié par un câble de données ; clic droit pour l'ouvrir.
1. **Les groupes** : les porteurs sont groupés par la machine devant le fournisseur (son icône et le nom du bloc) ou, sinon, par leur nom. Les groupes sont triés par nom, et « (n) » dit combien de porteurs partagent un groupe. Chaque case montre le produit du motif ; un motif illisible est voilé de rouge.
2. **Recherche** : par le nom du groupe ou par le nom d'une sortie des motifs. Le bouton de **filtre** passe de « Visibles » à « Pas pleins » (les porteurs qui ont une case libre) puis « Tous ».
3. **Cacher un porteur** : dans l'écran d'un fournisseur ou d'un processeur, le bouton « Terminal d'accès : visible » passe à « caché ». Un porteur caché n'apparaît plus qu'avec le filtre « Tous ».
4. **Prendre et poser** : un clic sur un motif le prend au curseur, un clic sur une case libre le pose. Seuls des motifs entrent, et un processeur refuse un motif de traitement.
5. **Maj + clic** sur un motif de ton inventaire le range dans le premier porteur libre, mais **seulement** si tous les porteurs affichés sont dans un même groupe (le filtre et la recherche comptent : cherche « broy » pour n'en garder qu'un). Quand le groupe affiché est celui d'un assembleur moléculaire, seuls les motifs d'établi sont rangés ainsi.
6. Il montre 256 porteurs au plus : au-delà, la liste dit « Liste incomplète ».

**Dans le terminal** :
- **Liquides fabricables** : dans la grille, un liquide que le réseau sait fabriquer porte le coin violet des objets fabricables, même à 0. **Ctrl + clic**, ou **clic à main vide**, ouvre l'écran de plan à 1 000 mB. Les pas sont de ±100 et ±1 000 mB, et les raccourcis « 1B », « 16B » et « 64B » valent 1 000, 16 000 et 64 000 mB. Ctrl + Maj + clic fait comme Ctrl + clic (pas de ×16 pour un liquide). Avec un seau ou une bonbonne en main, le clic remplit ou vide comme avant.
- **Tâches** : le bouton **Tâches** porte un nombre quand des unités de calcul travaillent (rien à 0), et son infobulle dit combien.
- **Ligne des tâches** (terminal de fabrication, posé ou sans fil) : les tâches en cours, une case chacune, les tiennes ou toutes celles du réseau ; un clic ouvre l'écran des tâches sur la tâche (voir le terminal de fabrication plus haut).

**Ce qu'il faut pour chaque pièce** : les pièces de l'autocraft montent avec les circuits. Le tableau donne ce qu'il faut et l'établi qui la fait ; la grille exacte est dans JEI (touche `R` sur la pièce).

| Pièce | Ce qu'il faut | Palier | Établi |
|---|---|---|---|
| Motif vierge (4 d'un coup) | 4 poudres de nébuleuse, 4 plaques d'acier, 1 circuit basique | circuit basique | établi |
| Encodeur de motifs | 4 plaques d'acier, 1 motif vierge, 2 établis, 1 châssis de machine, 1 circuit avancé | circuit avancé | établi d'ingénieur |
| Fournisseur de motifs | 4 plaques d'acier, 1 motif vierge, 2 circuits avancés, 1 châssis de machine, 1 câble de données | circuit avancé | établi d'ingénieur |
| Écran de fabrication | 4 plaques d'acier, 1 panneau de verre (au choix), 2 circuits avancés, 1 châssis de machine, 1 câble de données | circuit avancé | établi d'ingénieur |
| Terminal de fabrication | 4 plaques d'acier, 1 établi, 2 circuits avancés, 1 terminal, 1 câble de données | circuit avancé | établi d'ingénieur |
| Terminal de fabrication sans fil | 1 terminal sans fil, 1 établi, 1 circuit avancé, sans forme : il garde la liaison, l'énergie et le nom | circuit avancé | établi (celui d'ingénieur aussi) |
| Mainteneur de stock | 4 plaques d'acier, 1 comparateur, 2 circuits avancés, 1 châssis de machine, 1 câble de données | circuit avancé | établi d'ingénieur |
| Terminal d'accès aux motifs | 4 plaques d'acier, 1 motif vierge, 2 circuits avancés, 1 terminal, 1 câble de données | circuit avancé | établi d'ingénieur |
| Carte de fabrication | 1 motif vierge, 2 circuits avancés, 1 établi, 1 plaque d'acier | circuit avancé | établi d'ingénieur |
| Processeur de fabrication | 4 câbles de données, 2 circuits élite, 2 Fabricateurs, 1 châssis de machine | circuit élite | établi d'ingénieur |
| Assembleur moléculaire | 4 plaques d'acier, 1 bloc de verre (au choix), 2 circuits élite, 1 Fabricateur, 1 châssis de machine | circuit élite | établi d'ingénieur |
| Cœur de fabrication | 4 câbles de données, 2 circuits élite, 2 cristaux de Nébuleuse, 1 châssis de machine | circuit élite, cristal de Nébuleuse | établi d'ingénieur |
| Mémoire de fabrication 1k | 4 plaques d'acier, 4 cristaux de Nébuleuse, 1 circuit élite | circuit élite, cristal de Nébuleuse | établi d'ingénieur |
| Mémoire de fabrication 4k | 2 plaques d'acier, 5 cristaux de Nébuleuse, 2 circuits élite | circuit élite, cristal de Nébuleuse | établi d'ingénieur |
| Mémoire de fabrication 16k | 1 plaque d'acier, 4 cristaux de Nébuleuse, 2 lingots de nébulite, 2 circuits élite | lingot de nébulite (Forge Stellaire) | établi d'ingénieur |
| Mémoire de fabrication 64k | 4 cristaux de Nébuleuse, 4 lingots de nébulite, 1 circuit cosmique | circuit cosmique | établi d'ingénieur |
| Coprocesseur de fabrication | 4 plaques d'acier, 2 circuits cosmiques, 2 câbles de données, 1 châssis de machine | circuit cosmique | établi d'ingénieur |

Aucune mémoire ne se fait d'une autre : chacune a sa recette.

**Côté énergie** (les prix du processeur, de l'assembleur, du cœur et du terminal de fabrication sans fil sont dits plus haut ; le voici en un coup d'œil, avec les pièces qui n'en ont aucun). Le processeur, l'assembleur et le cœur paient chacun sur leur propre batterie, que le réseau remplit sans câble (ses disques d'énergie, puis la réserve de l'ordinateur central au-delà d'une minute).
- processeur : 20 FE par fabrication, sur sa propre batterie (20 000 FE) ;
- assembleur : 20 FE par fabrication de base, sur sa propre batterie (10 000 FE) ;
- cœur : 10 FE/t pendant une tâche, + 2 FE/t par coprocesseur, + 20 FE par opération, sur sa propre batterie (100 000 FE) ;
- terminal de fabrication sans fil : 10 FE/t tant qu'il est ouvert et relié (20 FE/t loin de toute source avec la carte de portée illimitée, 50 FE/t depuis une autre dimension), sur sa batterie, qui se recharge au chargeur ;
- point d'accès sans fil : 25 FE/t, + 25 FE/t par amplificateur, pris au réseau ;
- fournisseur : aucune, la machine qu'il sert paie sur sa propre batterie, que le réseau remplit par le fournisseur ; terminal de fabrication posé : aucune ;
- mainteneur et terminal d'accès : aucune en propre ; ce sont des blocs du réseau, en ligne tant que l'ordinateur central est alimenté (20 FE/t, avec son propre câble d'énergie). L'unité qu'emploie le mainteneur, processeur ou cœur, paie sur sa propre batterie.
- carte de fabrication : aucune ; comme pour le mainteneur, l'unité qu'elle emploie paie sur sa propre batterie.

Pour aller plus loin, le **Codex** a deux chapitres, « Fabrication automatique » et « Cœur de fabrication », et les **tutos 3D** montrent le fournisseur, la grappe du cœur, l'assembleur, le mainteneur et la carte de fabrication en action (touche **Ponder**, voir plus haut).

## 8. Réacteur Stellaire (fin de jeu)

Le réacteur est un **cube creux**, de **3×3×3 à 9×9×9** (les tailles paires comptent aussi) :
- l'intérieur est la **chambre de plasma** : il doit rester **vide** (de l'air) ;
- la coque se compose de **carcasses** et de **vitres** du réacteur, arêtes et coins compris ;
- le **contrôleur** se place n'importe où sur une face (pas sur une arête), la façade vers l'extérieur ;
- les **ports** (énergie, plasma, thermique) se placent n'importe où dans la coque, **arêtes comprises**.

Le contrôleur vérifie la structure toutes les 5 secondes, et dans la seconde quand un bloc de la coque change. Un bloc cassé arrête le réacteur ; l'écran dit lequel et où (« Bloc manquant en x y z »). Deux contrôleurs sur une même coque : un seul dirige. Une vitre se fait avec 1 carcasse et 4 verres teintés (4 vitres).

Avec **n** le côté de la chambre (côté du cube − 2), le réacteur produit **100 000 × n² FE/t**, et une cellule brûle plus vite dans un grand cube :

| Cube | Production | Durée d'une cellule | Énergie par cellule | Vapeur |
|---|---|---|---|---|
| 3×3×3 | 100 000 FE/t | 30 s | 60 MFE | 40 mB/t |
| 5×5×5 | 900 000 FE/t | 20 s | 360 MFE | 360 mB/t |
| 7×7×7 | 2 500 000 FE/t | 15 s | 750 MFE | 1 000 mB/t |
| 9×9×9 | 4 900 000 FE/t | 12 s | 1,18 GFE | 1 960 mB/t |

La durée vaut 2 400 / (n + 3) ticks. Le réacteur garde **10 secondes de production** en réserve et l'envoie sans limite par sa façade et par ses ports : pour un grand réacteur, prends des **câbles stellaires**. L'écran du contrôleur montre la taille, la production et l'énergie d'une cellule. Le plasma se voit à travers les vitres, et il emplit toute la chambre. Le rendement de base se règle dans la configuration du serveur (`reactorBaseFePerTick`).

Une cellule ne s'use que de **ce qu'on prend** : si tes machines ne tirent que la moitié de la production, elle dure deux fois plus longtemps. Quand la réserve est pleine et que rien ne la vide, le réacteur se met **en veille** (le contrôleur s'éteint) et garde sa cellule ; il repart dès qu'on reprend de l'énergie, ou qu'un port thermique ou à plasma en demande. Une cellule de fusion d'un 9×9×9 vaut ainsi 1,18 GFE quel que soit le rythme.

Le **port à plasma** (recette d'ingénieur) se place dans la coque comme un port d'énergie. Tant qu'une cellule est chargée (même réserve pleine : il réveille le réacteur), il produit 5 mB/t de **plasma stellaire**, pour 200 FE/t pris sur la production, dans une petite réserve de 100 mB. Il pousse ce plasma vers le bloc qu'il touche (drain de forge, réservoir, tuyau d'un autre mod). Un **tuyau Piko** se raccorde au port et le tire par un côté mis en **extraction** avec la clé.

## Objets utiles

- **Analyseur** : clic droit sur un bloc. Il affiche dans le chat l'énergie stockée, les réservoirs (liquides et gaz), les objets, la progression d'une machine, et selon le bloc : la taille et le débit d'un réseau de câbles, le contenu d'un réseau de tuyaux, l'état du réacteur, la chaleur et les couches de la forge, le remplissage du stockage.
- **Batteries portables** : 250 000, 2 000 000 ou 16 000 000 FE (1 000, 4 000 ou 16 000 FE/t). Accroupi + clic droit pour l'allumer (elle brille) : dans l'inventaire, elle recharge l'armure Nova portée, puis les objets en main et le reste de l'inventaire (outils en Surcharge, terminal sans fil...). Elle se recharge au Chargeur.
- **Améliorations de machine** : une colonne d'emplacements à droite de l'interface. Les tuyaux et les entonnoirs n'y touchent jamais : c'est toi qui poses les cartes (Maj + clic les range à leur place).
  - Vitesse (8 max) et efficacité (8 max), comme avant ;
  - **Éjection** (1) : deux fois par seconde, la machine pousse ses produits dans les coffres, tuyaux et machines voisins ;
  - **Capacité** (4 max) : réserve d'énergie ×2 par amélioration (jusqu'à ×16), et elle se remplit d'autant plus vite.

  | Machine | Cartes | Palier (kit) |
  |---|---|---|
  | Broyeur, purificateur, four électrique, presse électrique | les 4 | 3, 5 ou 7 traitements, une colonne chacun, case Trier |
  | Fonderie d'alliage, transmutateur | les 4 | 3, 5 ou 7 traitements, deux entrées par colonne |
  | Assembleur de circuits | les 4 | 3, 5 ou 7 lots par opération, dans les mêmes cases |
  | Chargeur | vitesse (débit de charge : 5 000 FE/t, jusqu'à 50 000 avec 8), capacité | — |
  | Distillateur | vitesse, efficacité, capacité | — |
  | Autel d'imprégnation | vitesse, efficacité | — |
  | Assembleur moléculaire | vitesse | — |
  | Fournisseur de motifs | capacité (+9 motifs par carte, 3 max) | — |

  Les autres machines (générateurs, batteries, panneaux solaires, pompe, électrolyseur, chambres chimiques...) n'en prennent pas encore. Les batteries et les panneaux solaires ont leurs paliers sous forme de blocs séparés.

## Téléporteurs

- **Téléporteur** (établi d'ingénieur) : il garde jusqu'à 4 000 000 FE.
- **Carte de téléportation** : clique un premier téléporteur (il est enregistré), puis un second. Les deux sont reliés dans les deux sens. Accroupi + clic : enregistre de nouveau.
- Reste debout **1,5 seconde** sur un téléporteur relié : tu arrives sur l'autre. Les animaux et les créatures voyagent aussi, pratique pour déplacer un troupeau. À l'arrivée, il faut descendre avant de repartir.
- **Coût** : 20 000 FE + 100 FE par bloc de distance.
- La **carte de navigation stellaire** (noyau du Gardien + carte + 2 lingots de célestium) relie aussi deux dimensions, pour 500 000 FE par voyage.
- L'écran du téléporteur dit à quoi il est relié et combien coûte un voyage.

## Stellaria (fin de jeu)

### Le portail stellaire
- Un **anneau vertical de 5 × 5** : 15 **cadres de portail stellaire** et le **contrôleur** au milieu de la rangée du bas. Les cadres se font à l'établi : 4 obsidiennes, 4 éclats d'astralite et 1 lingot d'acier stellaire en donnent 4. L'ouverture de 3 × 3 doit rester vide. L'anneau peut regarder dans les deux sens.
- Le contrôleur (établi d'ingénieur : nébulite, circuits cosmiques, astralium, Noyau Stellaire, une cellule d'énergie et deux cadres) garde 2 000 000 FE. Il **s'ouvre seul** quand sa réserve atteint **1 000 000 FE**, puis consomme **200 FE/t** et **25 000 FE par passage**. Un signal de redstone le ferme.
- Au premier passage, une **plateforme d'arrivée** se construit dans Stellaria, au-dessus des mêmes coordonnées, posée sur le dessus des îles (jamais sous Y 100), avec son propre portail. **Le retour est gratuit** : on ne reste jamais coincé.

### La dimension
- Des **îles flottantes pastel** sous un ciel d'étoiles, de nébuleuses et de planètes, sans nuit.
- **Gravité faible** : on saute deux fois plus haut et les chutes font moins mal (10 blocs sans dégâts).
- **Le vide ne tue pas** : en tombant sous les îles, les étoiles te rattrapent et te reposent à ton point d'arrivée, en chute ralentie.
- Dix biomes (voir **Les biomes de Stellaria**) : la **prairie stellaire** (herbe rose, fleurs de comète, méduses), les **champs de cristal** (pierre nue, cristaux célestes, météorites), le **bosquet d'aurore** (arbres d'astre aux feuilles lumineuses) et sept autres, avec chacun son sol, son arbre, ses plantes, la teinte de son ciel et de sa brume.
- Ressources : **pierre astrale** et **briques astrales**, **bois d'astre**, **célestium** (minerai dans la pierre astrale, se fond en lingot ; sert au cristal d'appel, à la carte de navigation, à la batterie portable cosmique et aux balises), **éclats célestes** (cristaux célestes cassés), **aurorite** (petits filons de 4 blocs juste sous la surface des îles, dans la pierre astrale ; elle ne se récolte qu'avec un outil Piko de niveau 6 ou plus, la brute cuit en lingot et fond à la forge), **abyssite** (voir **L'Abîme** : elle se prend au plafond des îles, avec un outil de niveau 7 ou plus).

### Les biomes de Stellaria
Dix biomes se partagent les îles. Sept biomes sont doux et paisibles ; trois sont plus sombres : le taillis du vide, les friches de givre d'étoile et la lande cendrée. La forme des îles ne change pas : seuls changent le sol, les arbres, les plantes, les reliefs, et la teinte du ciel et de la brume, qui fond doucement d'un biome à l'autre.

| Biome | Sol | Arbre | Plantes et reliefs |
|---|---|---|---|
| **Prairie stellaire** | herbe stellaire, rose | bois d'astre | fleurs de comète, herbe d'étoiles, fleurs de lune |
| **Champs de cristal** | pierre astrale nue | aucun | cristaux célestes |
| **Bosquet d'aurore** | herbe stellaire | bois d'astre, aux feuilles d'aurore | fleurs, vignes d'aurore |
| **Jardins lunaires** | herbe lunaire, gris argenté | saule lunaire (tronc pâle, branches qui retombent, feuilles lilas) | **lunebaies** (lianes lumineuses sous les feuilles), fleurs de lune, herbe argentée |
| **Bois de la nébuleuse** | herbe de nébuleuse, violette | nébulier (très grand, tronc de 2 × 2, couronne rose et violette) | lianes nébuleuses lumineuses, fougère nébuleuse |
| **Vergers solaires** | herbe solaire, dorée | arbre solaire (petit et rond, feuilles dorées) | **fruits solaires** sur les feuilles, pétale-soleil |
| **Récifs du ciel** | sable d'étoile (il ne tombe pas) | aucun : coraux géants roses, sarcelle et lilas | anémone céleste lumineuse |
| **Taillis du vide** | herbe et terre du néant | bois d'ombre (tronc noir veiné de cyan, silhouette tordue) | champignon d'ombre, qui luit faiblement |
| **Friches de givre d'étoile** | neige et glace d'étoile (la glace glisse et ne fond jamais) | pin givré | fougère de givre, pics de glace d'étoile |
| **Lande cendrée** | cendre d'étoile (elle ne tombe pas), scorie | bois calciné (arbres morts, sans feuilles, qu'on ne replante pas) | brindilles calcinées, cratères de météorite tapissés de cendre ardente |

- Le **fruit solaire** se cueille d'un clic droit sur une feuille qui en porte un, sans casser l'arbre : faim 5, Régénération I pendant 5 s. Seul un fruit cueilli repousse, au bout d'un moment ; une feuille qui n'en a jamais porté n'en portera jamais. Les **lunebaies** se mangent vite et donnent 10 s de vision nocturne ; posées sous un bloc, elles repoussent en liane.
- La **cendre ardente** luit et brûle qui marche dessus, comme le bloc de magma.
- Les six bois (saule lunaire, nébulier, arbre solaire, bois d'ombre, pin givré, bois calciné) donnent chacun bûche, planches, escalier et dalle ; les cinq premiers ont aussi des feuilles et une pousse.
- Le progrès **Explorateur des étoiles** demande d'avoir visité les dix biomes ; il donne 100 points d'expérience. Le Codex, chapitre Stellaria, décrit chaque biome ; JEI explique le fruit solaire et les lunebaies.
- Les captures de chaque biome sont sur le site, au chapitre Stellaria.

### Les animaux de Stellaria
Quatre animaux paisibles peuplent les îles. Ils apparaissent en groupes (2 à 4 pour les moutons, les vaches et les poules, 3 à 6 pour les poissons) et se rencontrent surtout là où poussent leurs nourritures.

| Animal | Biomes | Ce qu'il donne | Nourriture pour la reproduction |
|---|---|---|---|
| **Mouton nébuleux** | prairie stellaire, jardins lunaires (groupes de 2 à 4) | tonte : 1 à 3 laines rose, magenta, violette, bleu clair ou cyan (jamais blanche, la teinture n'y change rien) ; mort : 1 ou 2 gigots nébuleux (cuits s'il brûle), et 1 laine s'il n'est pas tondu | lunebaies |
| **Vache-comète** | bois de la nébuleuse, bosquet d'aurore (groupes de 2 à 4) | seau sur un adulte : lait d'étoile ; mort : 0 à 2 cuirs et 1 à 3 steaks de comète | fougère nébuleuse |
| **Poule astrale** | vergers solaires, prairie stellaire (groupes de 2 à 4) | œufs d'étoile (jamais d'œufs ordinaires) ; mort : 0 à 2 plumes et 1 aile astrale | pétale-soleil |
| **Poisson des nues** | récifs du ciel (bancs de 3 à 6, à moins de 6 blocs au-dessus d'une île) | mort : 1 poisson des nues (cuit s'il brûle) et, 1 fois sur 20, de la poudre d'os | aucune : il ne se reproduit pas |

- Le **mouton nébuleux** se tond à la main ou au distributeur. Il broute sans changer l'herbe en terre.
- Le **lait d'étoile** se boit comme le lait (il efface les effets), puis donne Chute lente pendant 30 s ; le seau revient.
- L'**œuf d'étoile** se lance à la main ou au distributeur et éclôt en poussin astral avec les chances de l'œuf ordinaire : 1 sur 8, dont 1 sur 32 en donne quatre.
- Le **poisson des nues** nage dans l'air, ne tombe jamais, suit son meneur et fuit quand on le frappe.
- Les aliments se cuisent au four, au fumoir ou au feu de camp : gigot nébuleux (faim 2, cuit 7), steak de comète (3, cuit 9), aile astrale (2, cuite 7), poisson des nues (2 ; cuit : 6 et Chute lente 10 s).
- Le Codex, chapitre Stellaria, décrit chaque animal ; JEI explique le lait d'étoile, l'œuf d'étoile et la tonte du mouton nébuleux (sur chacune des cinq laines qu'elle donne).
- Les captures des animaux sont sur le site, au chapitre Stellaria.

### Les monstres de Stellaria
Trois monstres, chacun dans son biome et nulle part ailleurs : le rôdeur dans le **taillis du vide**, le spectre dans les **friches de givre d'étoile**, le golem dans la **lande cendrée**. Ils apparaissent seuls ou par deux (le golem toujours seul), jamais sur les plateformes d'arrivée ni en mode Paisible.

| Monstre | Biome | Comportement | Butin | Usage |
|---|---|---|---|---|
| **Rôdeur du néant** (30 points de vie, 7 dégâts) | taillis du vide | au-delà de 8 blocs on n'en voit que les yeux ; de près il se révèle, puis il bondit sur sa proie | 0 à 2 éclats d'ombre | 1 éclat entouré de 8 pépites de fer : une **lanterne du néant** (lumière 13), posée ou suspendue |
| **Spectre de givre** (20 points de vie) | friches de givre d'étoile | il vole sans jamais tomber et reste au-dessus des îles ; toutes les 2 s, à 16 blocs ou moins, il lance un **éclat de givre** : 3 dégâts et Lenteur II pendant 3 s (un autre spectre n'est pas touché) | 1 à 2 éclats de givre, plus 1 par niveau de Butin | 4 éclats font un bloc de **glace d'étoile** ; 1 éclat, un fruit solaire et un bol font un **sorbet stellaire** |
| **Golem de scorie** (50 points de vie, 9 dégâts, vitesse 0,2) | lande cendrée | lent, lourd et sans aucun recul ; ses coups projettent en l'air ; le feu, la lave et la cendre ardente ne lui font rien | 1 à 3 **braises d'astre**, plus 1 par niveau de Butin, et un bloc de scorie une fois sur 5 | la braise d'astre est un combustible : 3 200 ticks, le double du charbon ; le sorbet stellaire donne Résistance au feu pendant 60 s |

- Aucun de ces monstres ne disparaît à 32 blocs ou moins d'un joueur ; la nature n'en fait pas apparaître un troisième quand deux de la même espèce sont déjà à 32 blocs ou moins.
- L'éclat de givre lancé ne casse aucun bloc et ne se ramasse pas.
- Le sorbet stellaire se mange (faim 4, Résistance au feu pendant 60 s) ; il ne se range que par un, et le bol revient.
- La lanterne du néant est une lanterne ordinaire : elle se pose, se suspend, et fonctionne dans l'eau. Elle n'a rien à voir avec la lanterne stellaire.
- **Musique** : chacun des sept nouveaux biomes alterne son propre morceau et la musique de Minecraft qu'il jouait jusque-là, à chances égales (jardins lunaires, bois de la nébuleuse, vergers solaires, récifs du ciel, taillis du vide, friches de givre d'étoile, lande cendrée) ; la prairie stellaire, les champs de cristal et le bosquet d'aurore gardent celle de Stellaria.
- Le Codex, chapitre Stellaria, décrit les trois monstres ; JEI explique l'éclat d'ombre, l'éclat de givre et la braise d'astre.
- Les captures des monstres et de la lanterne sont sur le site, au chapitre Stellaria.

### Créatures
- **Méduse stellaire** (paisible) : elle flotte en tintant. **Gelée stellaire** : chute lente et vision nocturne.
- **Météorite vagabonde** (hostile) : elle rebondit et se divise ; les plus petites laissent du célestium brut.
- **Gardien stellaire** (boss, 500 points de vie) : dans les **observatoires** (esplanades en ruine entourées de piliers), pose un **cristal d'appel** sur l'**autel stellaire**. Il tourne autour de toi en lançant des **tirs d'étoile** (qu'on peut renvoyer d'un coup d'épée, comme les boules de feu d'un Ghast). Sous la moitié de sa vie, il s'enrage : tirs en éventail et météorites en renfort. Il laisse son **noyau** (il fond en essence du gardien : voir **La suite des boss**), son **trophée**, du célestium et des éclats.
- Le coffre d'un observatoire contient souvent du célestium, de la gelée, des pousses d'astre, et parfois un cristal d'appel.
- **Baleine céleste** (paisible) : immense, elle nage lentement dans le ciel au-dessus des îles en chantant.
- **Lapin lunaire** (paisible) : il bondit dans les prairies et se reproduit avec les fleurs de comète.

### Sanctuaires stellaires (donjons)
- Des forteresses qui flottent haut dans le ciel (Y 150 à 190), avec leurs tours et leur flèche : on les voit de loin. Elles sont rares (près de 800 blocs entre deux), comme les observatoires, les épaves et les haltes. L'**astrolabe** (or, éclats célestes, célestium et une boussole) donne la direction et la distance du plus proche.
- Neuf salles reliées au hasard : chaque sanctuaire est différent. Hall d'entrée avec son balcon, salles de garde où des générateurs font apparaître des **sentinelles stellaires** (cristaux volants qui tirent de petites étoiles), jardin suspendu avec ses lapins, bibliothèque, salle de la clé.
- La **chambre forte** est scellée : ses murs sont indestructibles et sa porte ne s'ouvre qu'avec la **clé du sanctuaire**, dans le coffre de la salle de la clé (gardée par deux générateurs).
- Dedans : le **sceptre stellaire** (un tir d'étoile de 8 dégâts pour 2 000 FE, 200 000 FE de réserve, il se recharge au chargeur), des blocs et des lingots de célestium, des cristaux d'appel, de l'astralium, des circuits cosmiques, et deux **statues de la prêtresse** qui se font face : voir **L'Archonte**.
- Les sanctuaires ne se génèrent que si le monde a été créé avec les structures (l'option par défaut).

### L'Archonte, prêtresse des astres
- **Où** : dans la chambre forte d'un sanctuaire (une fois ouverte), deux statues de la prêtresse se font face. Elles reposent sur des briques scellées et regardent le centre de la chambre : c'est ce qui les distingue d'une statue posée ailleurs (même sur le toit de la chambre ou à côté d'elles), qui n'entend rien.
- **Comment l'éveiller** : clic droit avec une **prière des astres** (à l'établi : 1 cristal d'appel + 4 lingots de célestium ardent) sur l'une des deux statues. La pierre se fend et l'Archonte se lève ; la prière n'est consommée que si elle apparaît. C'est refusé hors de Stellaria, ailleurs que dans une chambre forte de sanctuaire, si une Archonte vit déjà à 48 blocs, et pour une machine.
- **Sa force** : 800 points de vie, plus 50 % par joueur de plus (huit joueurs comptés au plus), armure 10, aucune attaque au contact. Les dégâts de chaque joueur s'additionnent (un délai de 10 ticks par joueur, son animal compris), mais aucun coup n'enlève plus de 5 % de sa vie, ni plus de 10 % en une seconde : le combat dure au moins 10 secondes, avec ou sans équipement hors norme.
- **Ses attaques** :
  - **Lances de lumière** : un cercle doré apparaît sous 1 à 3 joueurs ; 1,5 s plus tard la lance tombe (10 dégâts). On l'évite en sortant du cercle.
  - **Orbes de prière** : une orbe lente qui suit sa cible pendant 6 s (6 dégâts). Un coup d'arme la renvoie sur l'Archonte, comme une boule de feu de Ghast : chaque orbe renvoyée lui coûte 4 % de sa vie, au nom du joueur qui l'a renvoyée.
  - **Sous la moitié de sa vie** : elle s'agenouille dans une bulle de lumière où rien ne l'atteint. Les cristaux des coins font naître quatre **sentinelles stellaires** (30 points de vie chacune, multipliés comme sa vie) ; quand elles sont mortes, la bulle éclate. Libérée, elle se téléporte dans la chambre entre deux attaques et ses lances tombent deux à la fois.
- **Si tu pars** : sans joueur à 48 blocs pendant 30 s, elle se repose : elle revient chez elle, se soigne de 2 % de sa vie par seconde et reprend la première phase. Elle reste là, sans prière à racheter.
- **Sa récompense** : à sa mort, chaque joueur qui l'a combattue (à 48 blocs ou moins) reçoit dans son inventaire le **halo de l'Archonte** et son **trophée**, 300 points d'expérience et le progrès « Prière exaucée ». Si l'inventaire est plein, le reste tombe sur l'estrade de la chambre. La statue revient à sa mort : une autre prière l'éveille de nouveau.
- **Le trophée** est un bloc décoratif : une petite prêtresse sur un socle de briques astrales, au halo lumineux.

### L'Abîme
- **Où** : dans le vide de Stellaria, vers Y 55, sous les îles. Un Abîme au plus par zone d'environ 1 000 blocs de côté, et seulement là où le vide est assez large autour du centre. L'**astrolabe** le trouve : accroupi + clic droit change sa cible, du sanctuaire à l'Abîme.
- **La forme** : une plateforme ronde de 17 blocs au centre, en pierre astrale polie bordée de briques de l'abîme, avec l'**autel du néant** ; quatre plateformes de 9 blocs aux points cardinaux, à 22 blocs du centre, reliées à elle par des ponts de 2 blocs de large, chacune avec le **socle d'un cristal** ; au-dessus, un rocher renversé d'où pendent des chaînes. Partout ailleurs, le vide. L'autel et les socles sont incassables, le reste se casse.
- **L'abyssite** ne se trouve pas dans l'Abîme : elle se prend au plafond des îles qui donnent sur le vide, en grappes de 2 à 4 blocs de pierre astrale (au plus quatre par chunk). Seul un outil Piko de niveau 7 ou plus (aurorium, abyssium) la récolte, et la brute cuit en lingot et fond à la forge.

### Le Léviathan du néant
- **Comment l'appeler** : clic droit avec un **appât du néant** (à l'établi, sans forme : 4 lingots d'aurorium, 1 halo de l'Archonte et 4 abyssites brutes) sur l'autel du néant d'un Abîme. Le Léviathan monte du vide, sous la plateforme. C'est refusé hors de Stellaria, ailleurs que sur l'autel d'un Abîme, si un Léviathan rôde déjà à 48 blocs, et pour une machine ; l'appât n'est consommé que si le Léviathan apparaît.
- **Sa force** : 1 200 points de vie, plus 50 % par joueur de plus (huit joueurs comptés au plus), armure 12. Un serpent d'une tête et de dix anneaux, long de 17 blocs, qui tourne autour de l'autel sans jamais s'en éloigner de plus de 40 blocs ; un coup sur un anneau le blesse. Mêmes plafonds que l'Archonte : un délai de 10 ticks par joueur, aucun coup n'enlève plus de 5 % de sa vie, ni plus de 10 % en une seconde. Aucune de ses attaques ne casse de bloc, et chacune se prépare au moins une seconde avant de toucher, avec un son et des particules.
- **Ses attaques** :
  - **Plongée** (environ toutes les 8 s) : il rugit, ses yeux s'allument et une ligne de particules violettes marque son trajet, d'un bout à l'autre de l'arène. 1,5 s plus tard il la suit à grande vitesse : 14 dégâts et un fort recul à qui est à moins de 2 blocs de sa tête. On l'évite en sortant de la ligne.
  - **Souffle** (environ toutes les 10 s) : un cône de quatre nuages d'ombre, de la tête vers un joueur, qui restent 8 s. Dedans : 2 dégâts par seconde, et l'Obscurité, qui arrive avec le premier coup, une seconde après le souffle. Les joueurs en créatif sont épargnés.
  - **Passe et morsure** (environ toutes les 6 s) : un rugissement aigu et des particules sombres annoncent qu'il quitte son cercle et fonce sur un joueur éloigné (15 blocs ou plus de sa tête). Il ne mord que pendant cette passe, une fois l'annonce passée (une seconde) et si sa tête passe à moins de 3 blocs : 12 dégâts. Sans cette passe, même collé à lui, personne n'est mordu.
  - **Sous la moitié de sa vie** : **quatre cristaux de l'abîme** naissent sur les socles. Chacun le soigne de 0,5 % de sa vie par seconde par un **rayon** visible jusqu'à sa tête ; il n'a que 20 points de vie et ne craint que les vrais joueurs. En plus, toutes les 20 s, un **tourbillon** : annoncé 1,5 s avant (des spirales de particules sur chaque plateforme et un son), il tire pendant 4 s les joueurs vers le bord de leur plateforme. Le vide n'est jamais loin : qui tombe à plus de 16 blocs sous le sol est ramené sur la plateforme centrale, trois blocs au sud de l'autel, avec 4 dégâts, Chute lente et Cécité.
- **Si tu pars** : sans joueur à 48 blocs pendant 30 s, il se repose : il revient chez lui, se soigne de 2 % de sa vie par seconde, reprend la première phase et ses cristaux disparaissent.
- **Sa récompense** : à sa mort, chaque joueur qui l'a combattu (à 48 blocs ou moins) reçoit dans son inventaire un **cœur du néant**, 2 **écailles du néant** (elles servent au voile du néant, contre l'Étoile mourante) et son **trophée**, 400 points d'expérience et le progrès « Seigneur de l'abîme ». Si l'inventaire est plein, le reste tombe au point de retour. Son corps s'éteint de la queue à la tête, puis se défait en étoiles noires.
- **Le trophée** est un bloc décoratif : une tête de serpent, crête et mâchoires ouvertes, sur un socle de briques de l'abîme.

### La Couronne céleste
- **Où** : tout en haut du ciel de Stellaria, vers Y 232, là où le ciel est libre. L'**astrolabe** la trouve (accroupi + clic droit change sa cible).
- **La forme** : un anneau de pierre astrale polie flottant, de 9 à 16 blocs du centre, sur deux couches ; le vide au milieu ; **quatre piliers** de 3 × 3 blocs et 8 de haut aux quatre points cardinaux, incassables, qui servent d'abris ; et, au sud, le **socle de la couronne**. Pas d'ascenseur : il faut monter par ses propres moyens.
- **Les piliers s'usent** : chaque pilier a un état de fêlure (0, 1 ou 2). À deux fêlures, il est **fondu** : il rougeoie et ne protège plus, mais reste un bloc solide. Ils reviennent intacts à la mort de l'Étoile et à son repos.

### L'Étoile mourante
- **Comment l'allumer** : clic droit avec une **clé des astres** (à l'établi, sans forme : 4 lingots d'abyssium, 1 noyau du gardien, 1 halo de l'Archonte et 1 cœur du néant) sur le socle. L'Étoile s'allume au-dessus du centre de l'anneau. C'est refusé hors de Stellaria, ailleurs que sur le socle d'une Couronne, si une Étoile brûle déjà à 48 blocs, et pour une machine ; la clé n'est consommée que si l'Étoile apparaît.
- **Sa force** : 3 000 points de vie, plus 50 % par joueur de plus (huit joueurs comptés au plus), armure 16, insensible au feu. Une sphère d'environ 4,5 blocs qui dérive de 3 à 6 blocs au-dessus de l'anneau, sans s'éloigner de plus de 16 blocs du centre : elle passe à portée d'épée. Mêmes plafonds que les autres boss : un délai par joueur, et aucun coup n'enlève plus de 5 % de sa vie, ni plus de 10 % en une seconde.
- **La chaleur** : chaque joueur visé a une **jauge de chaleur** de 0 à 100, affichée au-dessus de ses cœurs avec un petit soleil (elle rougit à partir de 80).
  - Elle monte quand l'Étoile te voit, c'est-à-dire quand aucun bloc ne coupe la ligne entre elle et tes yeux : +3 par seconde, +6 à 8 blocs d'elle ou moins. Une éruption qui touche donne +15, une tache de plasma ou le contact +10, et pendant la charge de la supernova la montée double.
  - Elle descend à l'ombre d'un pilier : −8 par seconde. Un mur de pierre ne fait pas d'ombre, seuls les piliers de la Couronne comptent.
  - Une naine abattue retire 40 de chaleur aux joueurs à 8 blocs ou moins.
  - À 100, tu t'**embrases** : 35 % de tes points de vie max (des dégâts d'astre, que ni l'armure ni la résistance n'arrêtent), 5 s de feu, puis la jauge retombe à 50. La Résistance au feu éteint le feu, pas la chaleur.
  - Le **voile du néant** divise toute montée par deux : sans lui on brûle après 17 à 33 s à découvert, avec lui après 33 à 66 s. Il marche depuis n'importe quelle case de l'inventaire. Il se fait à l'établi, sans forme, avec 4 **écailles du néant** (le Léviathan en laisse 2 à chaque joueur qui l'a combattu) et 4 lingots d'abyssium.
  - La jauge repart à 0 à ta mort, au repos de l'Étoile et à sa mort. Créatifs et spectateurs n'en prennent jamais.
  - Il faut donc alterner : frapper à découvert, puis se mettre à l'ombre d'un pilier.
- **Première phase (de 100 à 60 %)** :
  - **Anneaux d'éruption** (toutes les 8 s environ) : elle gonfle une seconde, puis une onde de feu court sur le sol depuis elle. On la saute : 10 dégâts, du feu et +15 de chaleur.
  - **Taches solaires** (toutes les 6 s environ) : 3 ombres rondes marquent le sol (une de plus par joueur au-delà du premier, 6 au plus) ; 1,5 s plus tard du plasma y tombe : 12 dégâts, une explosion sans casse et +10 de chaleur.
  - **Contact** : toucher l'Étoile brûle (6 dégâts, du feu, +10 de chaleur).
- **Seconde phase (de 60 à 25 %)** : la première, plus deux mécaniques.
  - **Naines blanches** : toutes les 40 s, de une à trois (une par joueur) petites étoiles de 40 points de vie sont lancées. Elles tournent 20 s à 12 blocs du centre, à portée d'épée, et ne craignent que les vrais joueurs (coups, projectiles, éclat de Nova). Abattue, une naine retire 40 de chaleur aux joueurs à 8 blocs. Si elle vit encore au bout des 20 s, elle retombe dans l'Étoile : elle la soigne de 5 % de sa vie max et déclenche un anneau d'éruption.
  - **Gravité** (toutes les 15 s) : les anneaux de l'Étoile accélèrent 1,5 s pour l'annoncer, puis elle t'attire vers elle pendant 3 s. Tes sauts et tes chutes restent possibles ; être près d'elle fait monter la chaleur plus vite.
- **Dernière phase (sous 25 %), la supernova** (toutes les 40 s) :
  - **La charge** : l'Étoile revient au centre et se charge pendant 8 s : elle rétrécit, blanchit, un compte à rebours sonne, et la chaleur monte deux fois plus vite. Plus de naines ni de gravité.
  - **L'éclat** : tout joueur qu'elle voit perd **90 % de ses points de vie max**. Cache-toi derrière un pilier avant la fin du compte.
  - **L'usure** : chaque pilier derrière lequel quelqu'un s'est caché prend une fêlure (une seule, quel que soit le nombre d'abrités) ; à deux, il est fondu. Seul, on peut s'abriter deux fois derrière chacun des quatre piliers, donc huit supernovas : c'est le chrono de l'Étoile. En groupe, mieux vaut se cacher ensemble derrière le même pilier.
  - **L'épuisement** : après chaque éclat, l'Étoile s'épuise 10 s : elle subit le double des dégâts. Entre deux supernovas, les éruptions et les taches continuent.
- **Si tu pars** : sans joueur à 48 blocs pendant 30 s, elle se repose : elle revient chez elle, se soigne, reprend la première phase, et les piliers redeviennent intacts.
- **Sa récompense** : à sa mort, chaque joueur qui l'a combattu (à 48 blocs ou moins) reçoit son **trophée de l'Étoile**, 2 **cendres de naine blanche** (elles font le sablier de cendre et le remontoir des astres, pour le Chronarque), 1 000 points d'expérience, le progrès « La dernière lumière » et la **relique Nova** : sûre à la première victoire de chaque joueur, puis une fois sur cinq. Si l'inventaire est plein, le reste tombe au point de retour de la Couronne. Qui tombe de l'anneau y est ramené.
- **Le trophée** est un bloc décoratif : une petite sphère lumineuse et ses anneaux sur un socle de pierre astrale.

### Le Cadran des astres
- **Où** : il flotte vers Y 190, sous la Couronne, là où le ciel est libre de Y 170 à Y 215. L'**astrolabe** le trouve (accroupi + clic droit change sa cible : sanctuaire, Abîme, Couronne, Cadran, Puits).
- **La forme** : un disque de pierre astrale polie de 20 blocs de rayon, rayé de célestium et cerclé d'or, et le vide partout autour. Sur le bord, **douze marques d'heure** (midi au nord, puis dans le sens des aiguilles d'une montre) découpent le disque en douze secteurs : elles s'allument quand une heure va frapper. **Trois socles de sablier** à 14 blocs du centre, et au nord, sur le bord, le **socle du cadran**. Les marques et les socles sont incassables, le reste se casse hors combat. Pas d'ascenseur : il faut monter par ses propres moyens.

### Le Chronarque
- **Comment l'appeler** : clic droit avec un **remontoir des astres** (à l'établi, sans forme : 2 cendres de naine blanche, 4 lingots d'abyssium et 1 horloge) sur le socle du cadran. Le Chronarque, l'automate qui garde le temps des astres, descend au centre du disque et son aiguille se met en marche. C'est refusé hors de Stellaria, ailleurs que sur le socle d'un Cadran, si un Chronarque compte déjà les heures à 48 blocs, et pour une machine ; le remontoir n'est consommé que s'il apparaît.
- **Sa force** : 4 500 points de vie, plus 50 % par joueur de plus (huit joueurs comptés au plus), armure 18, insensible au feu. Il marche sur le disque vers le joueur le plus proche, à 18 blocs du centre au plus : on l'atteint à l'épée. Mêmes plafonds que les autres boss : un délai par joueur, et aucun coup n'enlève plus de 5 % de sa vie, ni plus de 10 % en une seconde. Aucune de ses attaques ne casse de bloc.
- **Sa barre** compte le temps avant minuit : « Le Chronarque — 15:00 », puis « Le Chronarque — minuit ».
- **Tout le combat** :
  - **L'aiguille** : une longue aiguille balaie le disque, du centre au bord, avec un tic-tac. Elle fait 10 dégâts et un fort recul : **saute-la**. Un tour dure 20 s en première phase, 14 s en seconde, 10 s en dernière.
  - **Le balancier** : à 3,5 blocs de lui, il lève son balancier 1 s, puis frappe : 12 dégâts.
  - **La sonnerie des heures** (toutes les 15 s) : une cloche sonne et les marques de 3 secteurs s'allument (5 en seconde phase, 7 en dernière) ; 1,5 s plus tard, des colonnes de lumière frappent ces secteurs : 25 % des PV max à qui s'y trouve. Au moins 5 secteurs restent toujours sûrs.
  - **La stase** (toutes les 25 s, puis toutes les 20 s dès la seconde phase), sur chaque joueur du Cadran à son tour : un cercle de lumière tictaque 1,5 s au-dessus de sa tête, puis il est **figé** 4 s (il ne marche ni ne saute, mais il peut frapper, viser et utiliser ses objets). 1 s après le gel, la marque de son secteur s'allume ; 1,5 s plus tard, elle frappe : 40 % des PV max au figé, 25 % aux autres joueurs du secteur. L'aiguille qui passe sur un joueur figé lui coûte 30 % de ses PV max au lieu de 10 dégâts.
  - Le **sablier de cendre** (à l'établi, sans forme : 4 cendres de naine blanche, 2 lingots d'abyssium et 1 verre) réduit la stase à 1 s, depuis n'importe quelle case de l'inventaire : il reste alors 1,5 s pour sortir du secteur avant la frappe.
  - La sonnerie et la stase ne partent jamais ensemble : celle qui est due attend que l'autre ait frappé.
- **Le rembobinage**, à 50 % puis à 20 % de sa vie :
  - il revient au centre dans une bulle de lumière et canalise 10 s, **invulnérable** : une seule marque reste allumée et recule d'heure en heure ; l'aiguille continue, mais ni balancier, ni sonnerie, ni stase ;
  - des **sabliers** se posent sur des socles tirés au hasard : un par joueur, de 1 à 3. Chacun se brise en 3 coups de vrais joueurs. Le premier brisé ouvre une fenêtre de 2 s : si tous sont brisés avant qu'elle se ferme, le rembobinage rate ; sinon, les sabliers brisés se reforment. Seul, il n'y en a qu'un : le briser suffit ;
  - **s'il rate**, le Chronarque est **déréglé** 8 s : c'est son épuisement, il subit le double des dégâts et n'attaque plus (l'aiguille continue) ;
  - **s'il réussit**, il regagne les dégâts reçus dans les 20 dernières secondes, 15 % de sa vie max au plus ;
  - dans les deux cas, la phase suivante commence.
- **Seconde phase (après le premier rembobinage)** : tout s'accélère, et les **échos** arrivent. Le Cadran garde le trajet de chaque joueur sur les 5 dernières secondes ; toutes les 20 s, un écho pâle de chacun des 4 joueurs les plus proches du Chronarque apparaît là où il était 5 s plus tôt, attend 1 s, puis refait le même trajet à la même vitesse. Le toucher coûte 6 dégâts et Lenteur II pendant 3 s, une fois par écho et par joueur : méfie-toi de là où tu viens de passer.
- **Dernière phase (après le second rembobinage)** : une **petite aiguille** de 12 blocs tourne aussi, un tour en 7 s, en plus de la grande (un tour en 10 s) : on saute chacune. La sonnerie frappe 7 secteurs ; les échos et la stase continuent.
- **Minuit** : après 15 minutes de combat, comptées depuis l'invocation ou depuis la fin du dernier repos, minuit sonne. Les douze marques s'allument et, toutes les 3 s, les douze heures frappent tout le Cadran : 25 % des PV max. Le combat est alors presque perdu.
- **Si tu pars** : sans joueur à 48 blocs pendant 30 s, il se repose : il revient au centre, se soigne de 2 % de sa vie par seconde, reprend la phase de ses PV, et son horloge repart de zéro.
- **Qui tombe du disque** est ramené trois blocs à l'est du socle du cadran.
- **Sa récompense** : à sa mort, chaque joueur qui l'a combattu (à 48 blocs ou moins) reçoit son **trophée du Chronarque**, 2 **rouages d'éternité** (ils font l'étoile captive et l'ancre d'éternité, pour le Dévoreur d'étoiles), 1 500 points d'expérience, le progrès « Maître des heures » et la **relique Contretemps** : sûre à la première victoire de chaque joueur, puis une fois sur cinq. Si l'inventaire est plein, le reste tombe au point de retour du Cadran.
- **Le trophée** est un bloc décoratif : une petite araignée horlogère de bronze, tapie sur six pattes de laiton sur un socle de pierre astrale polie ; son cadran s'anime et luit dans le noir.

### Le Puits
- **Où** : tout au fond de Stellaria, sous les îles, vers Y 24, là où le vide est libre de Y 5 à Y 70. C'est l'arène la plus rare : un Puits au plus par zone d'environ 2 000 blocs de côté, et jamais près d'un Abîme. L'**astrolabe** le trouve (accroupi + clic droit change sa cible : sanctuaire, Abîme, Couronne, Cadran, Puits) et montre son autel.
- **La forme** : une plateforme ronde de **pierre d'horizon** (une pierre sombre veinée de violet) de 18 blocs de rayon, au-dessus du vide. Au centre, l'**horizon**, un disque noir de 3 blocs de rayon. **Quatre pylônes d'ancrage** de 2 × 2 blocs et 4 de haut, à 6,5 blocs du centre, et au sud, sur le bord, l'**autel du puits**. Les pylônes et l'autel sont incassables. Des débris tournent dans le vide autour : ce sont des particules, pas des blocs.

### Le Dévoreur d'étoiles
- **Comment l'appeler** : clic droit avec une **étoile captive** (à l'établi, sans forme : 2 rouages d'éternité, 4 lingots d'abyssium et 1 étoile du Nether) sur l'autel du puits. Le Dévoreur d'étoiles monte du vide et se pose au-dessus de l'horizon. C'est refusé hors de Stellaria, ailleurs que sur l'autel d'un Puits, si un Dévoreur vit déjà à 48 blocs, et pour une machine ; l'étoile n'est consommée que s'il apparaît.
- **Sa force** : 6 000 points de vie, plus 50 % par joueur de plus (huit joueurs comptés au plus), armure 20, insensible au feu. Une gueule d'ombre d'environ 6 blocs, cerclée d'un disque d'accrétion qui tourne, avec quatre bras : elle flotte 2 blocs au-dessus de l'horizon et ne bouge pas. On la frappe à l'épée depuis le bord de l'horizon. Mêmes plafonds que les autres boss : un délai par joueur, et aucun coup n'enlève plus de 5 % de sa vie, ni plus de 10 % en une seconde. Aucune de ses attaques ne casse de bloc.
- **Tout le combat** :
  - **L'attraction** : il tire sans cesse chaque participant vers le centre. On marche contre ; en l'air, on n'en sent que le quart. L'**ancre d'éternité** (à l'établi, sans forme : 4 rouages d'éternité, 4 lingots d'abyssium et 1 enclume) la divise par deux, depuis n'importe quelle case de l'inventaire.
  - **L'horizon** : sur le disque noir ou au-dessus, tu perds 40 % de tes PV max par seconde (des dégâts d'astre, que ni l'armure ni la résistance n'arrêtent).
  - **Le bord rongé**, son chrono : toutes les 40 s, l'anneau extérieur de la plateforme craque 3 s, puis il est rongé (noir et éteint, mais toujours solide). Le rayon sûr passe de 18 à 8 blocs en moins de 7 minutes ; au-delà, avec ou sans bloc sous les pieds, tu perds 10 % de tes PV max par seconde. Bâtir au bord ne sert donc à rien. Tout redevient intact à sa mort et à son repos.
  - **La dévoration** (toutes les 6 s, toutes les 4 s en dernière phase) : il vise chaque joueur à son tour. Une ligne sombre le relie à la gueule pendant 1 s, avec un son de succion, puis un rayon part sur cette ligne ; seul un pylône entre vous l'arrête. Touché, tu perds 35 % de tes PV max, et l'objet que tu tiens en main a ses imprégnations **dévorées** pendant 10 s : elles sont grisées dans l'infobulle et ne font plus rien, Coupe-Monde compris. Les imprégnations elles-mêmes ne changent pas, et la relique reste. La parade : **change d'arme pendant la ligne**, au prix d'une arme moins bonne pendant 10 s.
  - **Le contact** : le toucher fait 14 dégâts, toutes les 0,5 s.
- **Dès la seconde phase (sous 66 %), les souvenirs** : toutes les 5 s, il recrache un astre qu'il a mangé et rejoue en plus dur l'attaque d'un boss d'avant, chacun son tour ; une lumière de la couleur de ce boss l'annonce.
  1. **Les lances de l'Archonte** : deux vagues de cercles dorés sous chaque joueur ; 1,5 s plus tard, chaque cercle frappe : 25 % des PV max. Sors des cercles.
  2. **La plongée du Léviathan** : une ligne de particules traverse le Puits ; 1,5 s plus tard, un serpent fantôme la suit : 40 % des PV max et un recul. Écarte-toi de la ligne.
  3. **La supernova de l'Étoile mourante** : il blanchit pendant 5 s, puis 90 % des PV max à qui il voit. Cache-toi derrière un pylône.
  4. **L'aiguille du Chronarque** : une aiguille fantôme fait un tour du Puits en 4,5 s. Saute-la : 25 % des PV max.
- **Dernière phase (sous 33 %)** : les souvenirs continuent, toutes les 7 s, et l'attraction monte de 40 %.
  - **Les mangeurs du vide** (toutes les 15 s) : un par joueur, de 1 à 4, petites ombres volantes de 30 points de vie. Chacun vole vers sa proie et s'accroche à elle : tant qu'il vit, ton attraction double encore. Un ou deux coups le tuent.
  - **La singularité** (toutes les 25 s) : le ciel s'assombrit, un grondement monte et **un des quatre pylônes s'allume**. 4 s plus tard, l'attraction devient écrasante pendant 4 s (elle amène du bord à l'horizon en environ 2 s ; avec l'ancre, en environ 3,5 s au lieu de 2, en marchant contre : l'ancre ne tient pas tout l'écrasement, et le pylône allumé reste le seul refuge sûr), sauf à 2,5 blocs ou moins du pylône allumé : **cours-y**. De l'autre bout de la plateforme, on y arrive à temps.
  - **L'épuisement** : après chaque singularité, il est épuisé 3 s : la gueule pend, le disque ralentit, il subit le double des dégâts et rien ne commence. C'est la seule vraie fenêtre pour le frapper.
- **Une attaque à la fois, enchaînées** : une dévoration, un souvenir, une vague de mangeurs ou une singularité qui est due attend que l'autre ait fini, puis part 1 s plus tard ; si plusieurs sont dues, elles passent chacune à son tour. Il n'y a presque pas de temps mort entre deux attaques.
- **Si tu pars** : sans joueur à 48 blocs pendant 30 s, il se repose : il se soigne de 2 % de sa vie par seconde, reprend la phase de ses PV, ses mangeurs disparaissent, le bord redevient intact et son chrono repart de zéro.
- **Qui tombe du Puits** est ramené sur la plateforme, à quelques blocs au sud du centre.
- **Sa récompense** : à sa mort, il implose puis rend les étoiles qu'il avait mangées en une gerbe de lumière. Chaque joueur qui l'a combattu (à 48 blocs ou moins) reçoit son **trophée du Dévoreur**, 2 500 points d'expérience, le défi « Au-delà des étoiles » et la **relique Horizon** : sûre à la première victoire de chaque joueur, puis une fois sur cinq. Si l'inventaire est plein, le reste tombe au point de retour du Puits.
- **Le trophée** est un bloc décoratif : une sphère noire et son disque d'accrétion, sur un socle de pierre astrale polie ; le disque tourne et luit dans le noir.

### La suite des boss (niveaux 6 à 8)
Les trois premiers boss ouvrent chacun le niveau d'équipement suivant ; les trois derniers donnent des reliques :
1. **Gardien stellaire** (observatoire, cristal d'appel) → son **noyau** fond en essence du gardien → à la forge, 3 célestium + 1 essence = **célestium ardent** : niveau 6 des outils et de l'armure.
2. **Prière des astres** (4 lingots de célestium ardent + 1 cristal d'appel) → **Archonte** (chambre forte d'un sanctuaire) → son **halo** fond en essence de l'Archonte → à la forge, 3 **aurorite** + 1 essence = **aurorium** : niveau 7.
3. **Appât du néant** (4 lingots d'aurorium + 1 halo de l'Archonte + 4 abyssites brutes) → **Léviathan du néant** (autel d'un Abîme) → son **cœur du néant** fond en essence du Léviathan → à la forge, avec du plasma **et de l'oxygène**, 3 **abyssite** + 1 essence = **abyssium** : niveau 8.
4. **Clé des astres** (4 lingots d'abyssium + 1 noyau du gardien + 1 halo de l'Archonte + 1 cœur du néant) → **Étoile mourante** (socle de la Couronne céleste) → son trophée, et la **relique Nova** pour l'épée en abyssium. Pas de niveau d'équipement de plus : le niveau 8 est le dernier. Les **écailles du néant** du Léviathan, elles, font le **voile du néant**, la parade contre la chaleur de l'Étoile.
5. **Remontoir des astres** (2 cendres de naine blanche + 4 lingots d'abyssium + 1 horloge) → **Chronarque** (socle du Cadran des astres) → son trophée, et la **relique Contretemps** pour l'épée en abyssium. Les cendres viennent de l'Étoile mourante : 2 par participant. Elles font aussi le **sablier de cendre**, la parade contre la stase.
6. **Étoile captive** (2 rouages d'éternité + 4 lingots d'abyssium + 1 étoile du Nether) → **Dévoreur d'étoiles** (autel du Puits) → son trophée, et la **relique Horizon** pour l'épée en abyssium. Les rouages viennent du Chronarque : 2 par participant. Ils font aussi l'**ancre d'éternité**, la parade contre l'attraction.
7. L'aurorite, en surface des îles, ne se récolte qu'avec un outil Piko de niveau 6 ou plus : on bat donc le Gardien avant de pouvoir forger l'aurorium. L'abyssite, au plafond des îles, demande le niveau 7, et l'appât demande le halo de l'Archonte : on bat l'Archonte avant d'appeler le Léviathan.

L'Étoile mourante, le Chronarque et le Dévoreur d'étoiles, les trois boss de la fin de Stellaria, n'ouvrent aucun palier d'équipement : le niveau 8 (l'abyssium) reste le dernier. Ils donnent leurs reliques et leurs trophées ; l'Étoile mourante et le Chronarque donnent aussi les pièces des parades du boss suivant.

### Autres rencontres
- **Halte du marchand** : une plateforme, une tente violette et le **marchand stellaire**. Il échange éclats célestes et célestium contre de la gelée, des fleurs, des pousses, des lanternes, des perles de l'Ender, un astrolabe ou un cristal d'appel, et rachète la gelée stellaire.
- **Épave de vaisseau** : une coque d'acier écrasée sur une île, avec son moteur éventré et un coffre de pièces (circuits, cellules d'énergie, câbles cosmiques, parfois une cellule de fusion ou une carte de téléportation).
- Nouveaux blocs de construction : **briques du sanctuaire** (8 briques astrales autour d'un éclat céleste) et **lanterne stellaire** (éclats, verre et célestium).

### Bâtir et décorer
- **Familles de construction** : escaliers, dalles et murets en **pierre astrale**, en **briques astrales** et en **briques du sanctuaire** (6 blocs donnent 4 escaliers, 3 donnent 6 dalles, 6 donnent 6 murets ; le tailleur de pierre marche aussi).
- **Pierre astrale polie** (pierre astrale au four), briques du sanctuaire **fissurées** (au four), **ciselées** (deux dalles l'une sur l'autre) et **pilier du sanctuaire** (deux briques l'une sur l'autre).
- **Bois d'astre** : escalier, dalle, **barrière**, **portillon**, **porte** et **trappe**, comme les autres bois.
- **Décoration** : **statue de la prêtresse des astres** (deux blocs de haut : un éclat céleste sur de la pierre astrale polie), **télescope** (or, longue-vue, planches d'astre) et **planétaire** (or, célestium, éclats célestes). Ils se tournent vers toi quand tu les poses.
- **Plantes** : **herbe d'étoiles** (prairies ; à la cisaille), **fleur de lune** (lumineuse, donne de la teinture bleu clair) et **vignes d'aurore**, qui pendent sous les îles : **on y grimpe** comme à une échelle, de quoi descendre d'une île en douceur.
- Les bâtiments en profitent : statues, piliers, corniches, lustres et rosaces dans les **sanctuaires** ; télescopes et planétaire dans les **observatoires** ; barrière, feu de camp d'âme et comptoir à la **halte** ; fumée et débris autour des **épaves** ; rebord de murets et vignes sous la **plateforme d'arrivée**.

### Ciel, ambiance et sons
- Le ciel vit : **rubans d'aurore**, **étoiles qui scintillent**, une **étoile filante** toutes les quelques secondes, et de la **poussière d'étoiles** qui flotte dans l'air.
- Entre les îles flottent des **astéroïdes** (pierre astrale veinée de célestium, cristaux sur les flancs).
- Bande-son : nappe d'ambiance, scintillements, **deux musiques**, chant des baleines, méduses, sentinelles, Gardien, portail, téléporteur, porte de la chambre forte et sauvetage par les étoiles (tous sous-titrés).

## 9. Chimie stellaire

Quatre **gaz** : hydrogène, oxygène, vapeur et gaz nébulaire. Ils n'ont pas de seau et ne se posent pas dans le monde.

**Transport et stockage** :
- **tuyaux à gaz** (boîtier de jonction aux coins verts) : cuivre 250, acier 1 000, cosmique 8 000 mB/t. Ils ne se relient qu'entre eux, et un réseau ne porte qu'un gaz à la fois. Comme les autres tuyaux, mets une face en extraction avec la clé ;
- les tuyaux de liquide refusent les gaz, et les réservoirs aussi ;
- **bonbonne** : 64 000 mB d'un gaz. Cassée, elle garde son gaz et se range dans l'inventaire.

**La chaîne de base** :
1. **Pompe** (10 FE/t) posée sur une source d'eau : 50 mB/t d'eau, sans jamais vider la source. Elle pousse l'eau dans le bloc au-dessus.
2. **Électrolyseur** (200 FE/t, 10 mB/t d'eau) : 10 mB/t d'**hydrogène** sortent par les côtés et 5 mB/t d'**oxygène** par le dessus.
3. **Générateur à hydrogène** : 5 mB/t d'hydrogène donnent 75 FE/t. C'est moins que ce que coûte l'électrolyse : l'hydrogène sert à **transporter** l'énergie en bonbonne, pas à en créer.

**Minerais multipliés** (stellarite, fer, or, cuivre, orichalque) :
| Machine | Gaz | Résultat |
|---|---|---|
| Broyeur | — | 1 minerai → 2 poudres |
| **Injecteur chimique** (120 FE/t) | 100 mB d'oxygène | 1 minerai → **4 poudres** |
| **Dissolveur nébulaire** (300 FE/t) | 100 mB de gaz nébulaire | 1 minerai → **5 poudres** |

Le **gaz nébulaire** se fait au distillateur : 250 mB d'eau + 1 cristal de nébuleuse → 500 mB.

**Vapeur** : le **port thermique** se place dans la coque du réacteur, comme un port d'énergie. Donne-lui de l'eau (tuyau ou pompe) : tant qu'une cellule est chargée, il change l'eau en vapeur et la pousse vers le bloc qu'il touche hors du cube (turbine, tuyau d'un autre mod). Un **tuyau à gaz** Piko la tire par un côté mis en **extraction** avec la clé. Un réacteur chauffe 40 mB/t × n² en tout (40 pour un 3×3×3, 1 960 pour un 9×9×9) : plusieurs ports se partagent cette vapeur, ils ne la multiplient pas. La vapeur use la cellule comme l'énergie (des deux, la plus demandée compte) : un réacteur qui ne sert qu'à la vapeur tourne aussi réserve pleine. Une **turbine à vapeur** tire **400 FE/t** de 40 mB/t, en plus de la production du réacteur. Sur une arête de la coque, le port a deux faces dehors : l'eau entre par l'une, la vapeur sort par l'autre.

**Deutérium (fin de jeu)** :
1. Distillateur : 1 000 mB d'eau + 1 éclat d'astralite → 1 000 mB d'**eau lourde**.
2. Électrolyseur : l'eau lourde donne du **deutérium** (par les côtés) et de l'oxygène (par le dessus), au même rythme que l'eau.
3. Injecteur chimique : 1 cellule de fusion + 500 mB de deutérium → 1 **cellule de fusion au deutérium**.
4. Réacteur : elle brûle deux fois plus longtemps et donne 50 % de plus, en énergie comme en vapeur (150 000 FE/t et 60 mB/t dans un 3×3×3) : trois fois l'énergie d'une cellule normale.

**Avec le reste du mod** :
- **Forge Stellaire** : de l'oxygène versé par un drain ajoute 300 °C (2 mB/t) ; de l'hydrogène compte comme un chauffage de plus (4 mB/t), sans courant ;
- **Armure Nova** : le module **Propulseur** (plastron, avec le Vol) double la vitesse de vol tant qu'une bonbonne d'hydrogène est dans ton inventaire (1 mB par tick de vol).

## 10. Avec Create

- **Dynamo cinétique** : rotation → FE. **Moteur électrique** : FE → 128 tr/min (256 su).
- Recettes Create alternatives :
  - plaques d'acier à la presse mécanique ;
  - circuit avancé en assemblage séquentiel ;
  - minerais Piko aux roues de broyage ;
  - acier au mixeur chauffé.
- **Les recettes de Create dans les machines Piko** : elles n'existent qu'avec Create, et JEI les montre dans la catégorie de chaque machine. Une machine Piko n'a qu'un résultat : elle donne la moyenne de Create, arrondie vers le bas, sans hasard.

  | Machine | Recettes |
  |---|---|
  | Fonderie d'alliage | 1 cuivre + 1 zinc → 2 lingots de laiton ; andésite + pépite de fer (ou de zinc) → alliage d'andésite |
  | Presse électrique | lingot de fer, d'or, de cuivre ou de laiton → la plaque du même métal ; pulpe → carton ; canne à sucre → papier |
  | Broyeur | minerai de zinc → 2 zinc brut concassé ; 3 zincs bruts → 4 ; 3 asurines → 1 zinc concassé ; 5 crimsites → 2 fers concassés ; 5 ochrums → 1 or concassé ; 5 veridiums → 4 cuivres concassés ; 2 netherracks → 3 farines de braise ; 1 obsidienne → 4 poudres d'obsidienne ; 2 blés → 3 farines de blé |
  | Purificateur | minerai de zinc → 3 lingots de zinc ; 2 zincs bruts → 3 lingots ; quartz rose → quartz rose poli |
  | Assembleur de circuits | 1 plaque d'or + 5 roues dentées + 5 grandes roues dentées → mécanisme de précision |
  | Four électrique | déjà toutes les cuissons de Create : zinc, minerais concassés, pâte |
  | Broyeur, minerais vanilla | 4 minerais de charbon, de diamant ou d'émeraude → 7 (des abîmes : 9) ; 2 minerais de lapis → 21 lapis (abîmes : 25) ; 2 minerais de redstone → 13 (abîmes : 15) ; 4 minerais de quartz du Nether → 9 quartz ; 1 blackstone dorée → 18 pépites d'or |
  | Broyeur, poudres | 4 bâtons de blaze → 15 poudres ; 2 glowstones → 7 poudres ; 2 blocs d'améthyste → 7 éclats ; 2 amas d'améthyste → 15 éclats ; 2 laines → 5 ficelles ; 4 os → 15 poudres d'os |
  | Broyeur, colorants (moulin de Create) | 1 fleur → 2 colorants (plante carnivore : 4 cyans) ; 2 rosiers → 7 rouges ; 4 lilas, pivoines ou tournesols → 13 ; betterave, cactus, cacao, cornichon de mer, poche d'encre, poudre d'os → 2 ; fougère → 1 vert, 2 grandes fougères → 5 |

  Les pierres à minerai comptent toutes leurs formes taillées, comme le recyclage de Create. Les minerais concassés n'entrent pas au purificateur : ils cuisent au four électrique (1 lingot chacun).

  Les recettes qui prennent 2 ou 4 objets attendent d'en avoir assez dans l'entrée. Le minerai d'or du Nether reste à la recette de Piko (2 poudres d'or, ou 3 lingots au purificateur). Le charbon et le lapis ne deviennent pas des colorants au broyeur, pour ne pas les perdre dans une chaîne de trémies.
- **Avec Create Crafts & Additions** : lingot de zinc → plaque de zinc et lingot d'électrum → plaque d'électrum à la presse ; 1 or + 1 argent → 2 lingots d'électrum à la fonderie.
- Maintiens la touche Ponder (`W` par défaut, modifiable dans les commandes) en survolant la dynamo ou le moteur pour leur scène **Ponder**.

## 11. Avec Mystical Agriculture

Piko ajoute neuf graines pour ses ressources. Elles se font à l'**autel d'infusion**, comme les graines de Mystical Agriculture : la graine de base au centre, 4 ressources et 4 essences du palier autour.

| Graine | Palier | À l'établi |
|---|---|---|
| Stellarite | 3 (tertium) | 8 essences → 4 lingots de Stellarite |
| Nébuleuse | 4 (imperium) | 8 essences → 2 cristaux de Nébuleuse |
| Orichalque | 4 (imperium) | 8 essences → 3 lingots d'orichalque |
| Astralite | 4 (imperium) | 8 essences → 2 éclats d'astralite |
| Acier stellaire | 4 (imperium) | 8 essences → 2 lingots d'acier stellaire |
| Nébulite | 5 (supremium) | 8 essences → 2 lingots de nébulite |
| Astralium | 5 (supremium) | 9 essences → 1 lingot d'astralium |
| Célestium | 5 (supremium) | 8 essences → 2 lingots de célestium |
| Éclat céleste | 5 (supremium) | 8 essences → 2 éclats célestes |

- Les essences se posent en anneau à l'établi (les 9 cases pour l'astralium).
- **Graine d'astralium** : au centre de l'autel, la **graine stellaire de fabrication** remplace la graine de prospérité. Elle se fait à l'établi : la graine de prospérité entre 2 lingots d'astralium (côtés) et 2 noyaux stellaires (haut et bas).
- Les graines poussent sur la terre labourée, mieux sur la terre d'essence de leur palier, et donnent 1 essence (parfois 2) avec leur graine.
- Dans JEI, `R` sur une graine montre sa recette d'infusion, et sa fiche résume palier et rendement. L'infobulle d'une essence dit ce qu'elle donne.
- Le célestium et l'éclat céleste viennent de Stellaria : il faut un lingot ou un éclat déjà rapporté pour faire leur graine (4 autour de la graine de prospérité).
- Pas de graine pour le célestium ardent, l'aurorium ni l'abyssium : ils demandent toujours l'objet de leur boss à la forge.
- Selon la configuration de Mystical Agriculture, les graines du palier 5 peuvent demander l'essence de supremium, donc l'âge III.

## 12. Avec Mekanism

Les machines Piko font aussi les recettes de Mekanism. Elles n'existent qu'avec Mekanism, et JEI les montre dans la catégorie de chaque machine. Une machine Piko n'a qu'un résultat, sans hasard ; les métaux gardent les rapports de Piko, qui sont aussi ceux de Mekanism.

| Machine Piko | Machine de Mekanism | Recettes |
|---|---|---|
| Broyeur, métaux | concasseur et chambre d'enrichissement | osmium, étain, plomb, uranium : minerai → 2 poudres, 3 bruts → 4 poudres, lingot → 1 poudre |
| Broyeur, lingots et gemmes | concasseur | bronze, acier, obsidienne raffinée, netherite → 1 poudre ; glowstone raffinée → 1 poudre de glowstone ; diamant, émeraude, lapis, quartz, fluorite, charbon, charbon de bois → 1 poudre |
| Broyeur, minerais | chambre d'enrichissement | charbon, diamant, émeraude, quartz : 1 minerai → 2 ; lapis et redstone : 1 → 12 ; fluorite : 1 → 6 ; débris antiques → 2 fragments de netherite |
| Broyeur, divers | concasseur et chambre d'enrichissement | bâton de blaze → 4 poudres ; os → 6 poudres d'os ; bloc d'os → 9 ; laine → 4 ficelles ; toile d'araignée → 9 ; glowstone → 4 poudres ; bloc d'argile → 4 boules ; bloc de rayons de miel → 4 ; bloc de spéléothème → 4 stalactites ; grès → 2 sable (rouge : 2 sable rouge) ; silex ou poudre de soufre → poudre à canon ; bâton de breeze → 6 charges de vent ; prismarine → 4 éclats (briques : 9) ; blocs de quartz → 4 quartz ; sol des âmes → sable des âmes ; bloc de sel → 4 sels ; obsidienne → 4 poudres |
| Broyeur, colorants | chambre d'enrichissement | 1 fleur → 2 colorants ; lilas, pivoine, rosier, tournesol, plante carnivore → 4 ; betterave, cactus, cacao, cornichon de mer, poche d'encre, poudre d'os → 2 |
| Purificateur | chambre de purification (×3) | osmium, étain, plomb, uranium : minerai → 3 lingots, 2 bruts → 3 lingots ; débris antiques → 3 fragments de netherite |
| Presse électrique | chambre d'enrichissement | poudre de charbon, de charbon de bois, de diamant, d'émeraude, de lapis, de quartz ou de fluorite → la gemme ; 3 granulés de PEHD → 1 feuille ; 8 sciures → 1 poudre de charbon de bois |
| Fonderie d'alliage | infuseur métallurgique et compresseur à osmium | cuivre + redstone → alliage infusé ; alliage infusé + 2 poudres de diamant → alliage renforcé ; alliage renforcé + 4 poudres d'obsidienne raffinée → alliage atomique ; poudre d'obsidienne + poudre de diamant → poudre d'obsidienne raffinée ; 3 cuivres + 1 poudre d'étain → 4 bronzes (lingots ou poudres) ; poudre d'obsidienne raffinée ou de glowstone + lingot d'osmium → le lingot raffiné ; 4 fragments de netherite + 4 poudres d'or → 1 poudre de netherite |
| Four électrique | fonderie énergisée | déjà toutes les cuissons de Mekanism : poudres, bruts et minerais d'osmium, d'étain, de plomb et d'uranium |

- À la fonderie, 1 poudre (ou 1 redstone) vaut les 10 mB d'infusion de Mekanism, et 1 lingot d'osmium les 200 mB du compresseur.
- Le plomb et l'uranium d'Immersive Engineering passent aussi : les recettes prennent les tags communs (`c:ores/lead`…).
- **Avec Create aussi** chaque entrée garde la recette qui rend le plus, et Create à égalité :
  - Mekanism : minerais de charbon, de diamant, d'émeraude et de lapis en pierre (1 → 2, lapis 1 → 12), les deux minerais de redstone (1 → 12), blaze, os, laine, glowstone et grandes fleurs ;
  - Create : minerais des abîmes (4 → 9, lapis 2 → 25), quartz du Nether (4 → 9), obsidienne (ses 4 poudres ont le même tag, que l'infuseur de Mekanism accepte) et les autres colorants.
- Pas de biocarburant au broyeur : il tomberait sur les mêmes entrées que les colorants et la farine. Pas de fer enrichi ni d'acier de Mekanism à la fonderie : celle de Piko fait déjà l'acier pour un quart de charbon par lingot.
