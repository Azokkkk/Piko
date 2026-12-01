# PikoFarm

Addon de Piko (Minecraft 1.21.1, NeoForge 21.1) : analyser une matière, en garder l'ADN, puis la copier avec de la matière
brute. Il ne parle à Piko que par son API publique (`fr.piko.api.*`) : le test `ApiOnlyImportsTest` le vérifie.


## Le laboratoire

| Bloc | Rôle |
|---|---|
| Désintégrateur | réduit la pierre commune (8 par 8) en matière brute |
| Spectromètre de matière | analyse une matière (8 objets au rang I) et en tire une fiole d'ADN (qualité 40 à 65 %) |
| Synthétiseur de matière | fiole + matière brute + catalyseur → la matière copiée ; la fiole n'est jamais consommée |
| Serveur ADN | quatre baies de disques ADN, partagées avec le réseau de Piko une fois l'extraction d'ADN recherchée ; sa liste montre l'icône de chaque matière et se cherche par nom, identifiant ou « @mod » (0.5.1) |
| Ordinateur de recherche | l'arbre des recherches (analyse, extraction d'ADN, synthèse de base, recherche énergétique), payé en données |
| Baie à modules | se colle à une machine (dessus ou flanc, une baie par machine) et fusionne avec elle ; son écran prend 4 modules : vitesse, efficacité, condensateur, précision (au plus 3, 3, 1 et 1). Chaque module se voit sur sa face |

Les matières copiables sont un registre de datapack (`data/<espace>/pikofarm/resource/<nom>.json`), complété tout seul par les
étiquettes `c:ingots/…`, `c:gems/…` et `c:dusts/…`. L'étiquette `pikofarm:not_replicable` exclut des objets.

Depuis la 0.5.0, tout ce que font **Mystical Agriculture** et **Productive Bees** sur le serveur est copiable aussi, lu dans
leurs recettes au démarrage (`pikofarm:<espace>/<chemin>` de l'objet, qui s'analyse lui-même) :
- Mystical : chaque recette d'atelier qui prend une essence de culture et aucune essence de palier. Paliers 1 et 2 → rang I,
  3 et 4 → rang II, 5 (supremium) → rang III au catalyseur du Nether. Une recette qui donne plusieurs objets en donne autant
  par cycle, divisés par ses essences, jusqu'à 16 (4 pour un bloc du désintégrateur).
- Productive Bees : les sorties de la centrifugeuse et de la ruche avancée, sauf les rayons ; rang II, 1 par cycle. Un rayon
  s'analyse comme la sortie principale de sa centrifugeuse.
- Jamais : les essences, les graines, les rayons, les seaux, les outils et armures, les objets de boss. Le célestium est
  copiable au rang III ; le célestium ardent, l'aurorium et l'abyssium non.

## L'industrie

| Bloc ou objet | Rôle |
|---|---|
| Séquenceur d'ADN | améliore une fiole contre des données de recherche du réseau : purification (+10 de qualité), optimisation (0,8 fois l'énergie de synthèse), stabilisation (+10 de stabilité), copie d'une fiole ou d'un disque de recherche. Peut rater (10 %, moins avec la stabilité) : la fiole reste, un déchet d'ADN sort |
| Générateur de catalyseurs | fait le catalyseur de carbone et le catalyseur cristallin, recharge un catalyseur usé |
| Recycleur | 2 déchets de matière → 1 matière brute ; matière instable → déchet de matière ; déchet d'ADN → 25 données (sur un réseau) |
| Modules de pression, de stabilité, redstone | pression (diamant et émeraude au synthétiseur), stabilité (-40 % de déchets et de ratés par module), redstone (marche, arrêt ou impulsion ; clic droit en l'air pour changer de mode) |

- **Rang II** : la recherche Synthèse de la matière (1 500 données, 8 quartz, 8 éclats d'améthyste) ouvre quartz, diamant,
  émeraude, obsidienne… au spectromètre et au synthétiseur reliés au réseau ; seuls, ils restent au rang I.
- **Paliers** : les kits de palier de Piko (avancé, élite, ultime) se posent sur les six machines de travail ; une bande de
  couleur les montre. 3, 5 ou 7 traitements à la fois, ou autant de fois plus vite, et des plafonds de qualité plus hauts.
- **Déchets** : une synthèse peut rater en déchet de matière (risque (1 - qualité) × (1 - stabilité) × 2, au plus 50 %), ou en
  matière instable pour une matière très instable.
- **Productive Bees** (facultatif) : les rayons configurables s'analysent au spectromètre comme la ressource de leur abeille,
  avec +10 de qualité. Mode de test : `-Ppiko.productivebees=true`.

## L'avancé

| Bloc ou objet | Rôle |
|---|---|
| Chambre de fusion | multibloc 3×3×3 : 20 cœurs de machine aux coins et aux arêtes, le contrôleur au centre d'une face (tourné vers l'extérieur), 5 vitres de confinement aux autres faces, de l'air au centre. Toute la coque se branche (énergie, réseau de Piko, trémies) et un clic droit ouvre le contrôleur. Deux hélices d'ADN tournent au centre et se rejoignent avec le cycle |
| Cœurs de machine | cuivre, acier, cosmique, stellaire : le plus faible fixe la puissance de la chambre (2 000, 4 000, 8 000, 16 000 FE/t) |
| Vitre de confinement | les faces libres du cube ; on y voit les hélices |
| Module quantique | dans la baie du spectromètre : analyse du rang III |
| Module de rendement | dans la baie du synthétiseur : +1 ressource tous les 8 cycles, énergie ×2 |

- **Fusions** (recherche Matière avancée : 3 000 données, 4 obsidiennes) : deux fioles modèles et un flacon de verre par cycle
  donnent l'ADN d'un alliage, à la qualité de la plus basse ; la chambre garde les modèles. Acier (fer + charbon), laiton,
  bronze, électrum, acier stellaire, nébulite, astralium. Recettes de datapack `pikofarm:dna_fusion`, actives seulement si toutes
  leurs matières sont au pack.
- **Mutations** (Recherche moléculaire : 5 000 données, 4 yeux d'araignée fermentés, 4 poudres de glowstone) : recettes
  `pikofarm:dna_mutation` avec une chance, une puissance, des modules (baie devant le contrôleur) et un catalyseur. Chaque module
  de stabilité multiplie le risque par 0,6. Un raté prend le flacon et sort une matière instable dans la case des déchets. Fer
  renforcé (fer parfait, 8 000 FE/t) et diamant synthétique (charbon + diamant, 2 modules de pression, catalyseur cristallin).
  JEI les montre en « ? ? ? » jusqu'à la première réussite, inscrite sur le disque de recherche du réseau et apprise aux joueurs à
  16 blocs.
- **Rang III** (Recherche quantique : 5 000 données, 8 perles de l'Ender, 4 poudres de blaze) : perle de l'Ender, débris antiques,
  netherite, astralite, éclat céleste, astralium ; une analyse prend 1 objet et demande le module quantique.

## La technologie Piko

| Bloc ou objet | Rôle |
|---|---|
| Fabricateur Piko | multibloc 3×3×3 bâti comme la chambre de fusion, mais aux 20 cœurs stellaires. Lui seul synthétise le rang IV (une fiole, la matière brute, un catalyseur quantique : 20 s à 50 000 FE/t) et fait l'ADN de Pikoium (fioles d'alliage quantique, de netherite et de cristal synthétique, plus un flacon : 1 000 000 FE en 20 ticks). Réserve de 400 000 FE prise par la coque ; une sphère dorée tourne au centre |
| Usine universelle de matière | multibloc 5×5×5 : 44 cœurs stellaires aux coins et aux arêtes, le contrôleur au centre d'une face, des boîtiers d'usine ou des vitres sur les 54 places de face, de l'air dedans. 16 consignes (une fiole filtre et une quantité de 0 à 1 000 000) : tant que le réseau de Piko en a moins, 12 objets par minute et par consigne, matière et catalyseur pris au réseau. 100 000 FE/t + 5 000 par consigne qui produit, réserve de 2 000 000 FE |
| Cellule de Pikoium | combustible du Réacteur Stellaire de Piko : production ×4, mais instabilité |
| Stabilisateur de réacteur, stabilisateur refroidi | blocs de coque du réacteur : +4 et +8 à la stabilité visée (le refroidi tant que son réservoir de 4 000 mB a du liquide de refroidissement de Piko, 10 mB/s) |
| Catalyseurs cryogénique et quantique | le supraconducteur ; le rang IV au fabricateur |
| Cristal synthétique, nanocarbone, supraconducteur, alliage quantique, Pikoium | les matériaux du rang IV : ils ne s'analysent pas ; leur ADN vient de mutations (le Pikoium, du fabricateur) |

- **Technologie Piko** (après les trois recherches du laboratoire avancé : 20 000 données, une étoile du Nether, 16 yeux de
  l'Ender) : ouvre le rang IV, le fabricateur et l'usine.
- **Mutations du rang IV** : nanocarbone (charbon Q 80+, 2 modules de pression, 16 000 FE/t), cristal synthétique (quartz +
  améthyste + diamant), supraconducteur (cuivre + nanocarbone, catalyseur cryogénique), alliage quantique (astralite +
  supraconducteur, catalyseur stellaire : l'amorce, puisque le catalyseur quantique demande un lingot d'alliage quantique).
- **Instabilité** : pendant qu'une cellule de Pikoium brûle, la stabilité du réacteur (0 à 100) va d'un point par seconde vers
  sa cible, 100 − (côté − 2) × 15 × puissance / 100, plus 4 par stabilisateur et 8 par stabilisateur refroidi alimenté (à pleine
  puissance et sans stabilisateur : 85 pour un 3×3×3, 25 pour un 7×7×7, 0 pour un 9×9×9, qui demande 4 stabilisateurs ou
  2 refroidis pour rester au-dessus de 10). Une cellule qui attend seulement ne change rien. Le panneau d'instabilité de l'écran du réacteur montre la jauge
  et règle la puissance (25 à 100 %, la production suit). Sous 30 : avertissement aux joueurs à 32 blocs. Sous 10 : arrêt
  d'urgence, la cellule est perdue et le réacteur s'arrête 5 minutes, sans explosion ni dégât. Sans cellule de Pikoium, le
  réacteur ne change en rien.
- **Un monde sans l'addon** : la cellule de Pikoium qui brûlait dans un réacteur dont PikoFarm a été retiré finit de brûler à
  ×1, comme tout combustible que Piko ne connaît pas (règle de Piko) ; plus d'instabilité ni de panneau. Les cellules qui
  attendaient dans le réacteur disparaissent avec l'objet, comme tout objet d'un mod retiré.

## Le tuto 3D (Ponder)

Huit scènes animées, en français et en anglais : la touche de Ponder (W par défaut) en survolant un bloc ou un objet de l'addon,
ou la catégorie « PikoFarm » de l'index Ponder. Ponder vient avec Piko, l'addon n'en dépend donc pas à part.

| Scène | Ouverte depuis |
|---|---|
| Le laboratoire | désintégrateur, spectromètre, synthétiseur, matière brute, fiole d'ADN, catalyseur et poudre de carbone |
| La recherche | Serveur ADN, ordinateur de recherche, disques |
| Modules et paliers | baie à modules et les neuf modules |
| L'industrie | séquenceur, générateur de catalyseurs, recycleur, déchets, catalyseurs du rang II |
| La chambre de fusion | chambre, quatre cœurs de machine, vitre de confinement |
| Le fabricateur Piko | fabricateur, cœur stellaire, matériaux et catalyseurs du rang IV |
| Le Pikoium au réacteur | cellule de Pikoium, deux stabilisateurs |
| L'usine universelle | usine, boîtier d'usine, cœur stellaire, vitre |

Les textes sont dans `ponder/FarmPonderTexts.java` (écrits par runData, un % s'y écrit %% pour Ponder), les scènes dans
`client/ponder/FarmPonderScenes.java`, les schémas dans `assets/pikofarm/ponder/*.nbt`.

## Commandes

Depuis la racine du dépôt :

```bash
./gradlew :addons:pikofarm:test :addons:pikofarm:runGameTestServer    # JUnit + GameTests
./gradlew :addons:pikofarm:runData                                     # textes, modèles, recettes, progrès
./gradlew :addons:pikofarm:runClient                                   # client de développement
```

## Structure

- `dna/` : l'ADN (`Dna`), la fiole, les disques ADN et leur contenu.
- `resource/` : le catalogue des matières copiables.
- `logic/` : les calculs purs (analyse, synthèse, modules), testés en JUnit.
- `research/` : l'arbre des recherches et l'état d'un disque de recherche.
- `machine/` : les huit machines, leur base commune (`FarmMachineBlockEntity`, et `FarmModularBlockEntity` pour celles qui prennent des modules) et les modules.
- `client/` : les écrans, l'onglet Modules en 3D, les rendus de bloc, le réglage `reducedAnimations`.
- `compat/jei/` : les pages JEI (analyse, synthèse, et les catalyseurs du générateur et du recycleur), chargées seulement avec JEI.
- `compat/productivebees/` : le pont des rayons de Productive Bees, lu par le registre (aucune dépendance de compilation).
- `datagen/` : tout ce qui est généré dans `src/generated`.
- `test/` : les GameTests (gabarit `empty` 3×3×3).
