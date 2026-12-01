# API publique de Piko : documentation pour les développeurs

Version de l'API : **0.21.0**, correspondant aux lots A1 (les fondations), A2a (les registres des machines), A2b (les classes de
base des machines et leurs modules), A2c (les écrans), A3a (le réseau de stockage), A3b (les ressources d'addon dans le réseau) et
A3c (l'autocraft et les disques d'addon), puis A4a (les caractéristiques des liquides), A4b (les recettes de la forge), A5 (le réacteur et la chaleur de la forge), A6 (l'énergie et les tuyaux), A7a (le palier des outils par identifiant), A7b (les imprégnations), A7c (les modules Nova), A7d (le PikoCat et l'astrolabe), A7e (les récompenses des boss et les progrès) A8 (les erreurs d'un addon isolées) la table de butin de l'Étoile mourante (0.18.0), le support des modules (0.19.0), la table du Chronarque (0.20.0) et celle du Dévoreur d'étoiles (0.21.0) : toute l'API prévue est là. L'API sera publiée avec le mod, une fois
tous les lots terminés. D'ici là, elle peut encore changer.

L'API permet d'écrire un addon pour Piko sans toucher à son code. Un addon peut, par exemple :

- ajouter un chapitre au Codex ;
- déclarer une famille de machines avec ses couleurs ;
- écrire ses textes en français et en anglais de la même façon que Piko ;
- ajouter des recettes aux machines de Piko, déclarer ses genres de recettes, ses cartes d'amélioration et ses valeurs d'écran ;
- ajouter une machine de traitement simple que Piko fait tourner, ou écrire sa propre machine sur les classes de base de Piko ;
- compléter ses machines avec des modules qui se branchent sur n'importe quelle face, à la façon d'Oritech ;
- générer les modèles et le butin de ses machines comme Piko ;
- écrire des écrans de machine aussi beaux que ceux de Piko, avec des onglets et des animations fluides ;
- brancher ses blocs sur le réseau de stockage, y tenir un rôle, et y ranger ou y prendre des ressources ;
- ranger dans le réseau ses propres ressources (l'ADN, par exemple), que le terminal montre dans leur onglet ;
- faire fondre, allier, mouler et distiller ses métaux et ses gaz dans les machines de Piko, par des recettes en datapack ;
- ajouter ses combustibles et ses pièces au réacteur, ses paliers de câbles, de batteries et de tuyaux ;
- ajouter ses imprégnations à l'autel, ses modules à l'armure Nova, ses améliorations au PikoCat et ses cibles à l'astrolabe ;
- compléter les récompenses des boss de Stellaria, et accrocher ses progrès à l'arbre de Piko.

Tout se trouve dans le paquet `fr.piko.api`, sous `src/api/java`. Ce code ne dépend que de Minecraft et de NeoForge.

> **Règle d'or.** Un addon n'importe que `fr.piko.api.*`. Le reste de Piko (`fr.piko.machine`, `fr.piko.client`, …) peut
> changer sans prévenir d'une version à l'autre.

## Les pages

| Page | Contenu |
|---|---|
| [Démarrer un addon](demarrer.md) | Les jars, la dépendance Gradle, le `neoforge.mods.toml`, la version de l'API et un squelette d'addon complet. |
| [Les registres de Piko](registres.md) | Comment fonctionnent les registres ouverts aux addons, la synchronisation avec les clients et les pièges à éviter. |
| [Le Codex](codex.md) | Le registre `piko:codex_chapter`, les actes et les rangs, les textes, les valeurs dynamiques (`CodexTextArgs`) et le défilement de la liste. |
| [Les machines de traitement](machines.md) | Les registres `piko:machine_recipe_kind`, `piko:machine_type`, `piko:upgrade_type` et `piko:gui_value`, le JSON des recettes, les cartes, `UpgradeMath`, les valeurs d'écran, la machine simple d'addon (`PikoMachines`), les classes de base, les paliers (`Tierable`) et la sauvegarde des machines. |
| [Les modules de machine](modules.md) | Le registre `piko:machine_module`, `ModuleHost`, `MachineModuleBlock`, les règles de liaison (faces, qualité, rallonges, disputes) et un exemple complet. |
| [Les écrans de machine](ecrans.md) | `PikoMenu`, `PikoScreen` et ses onglets, les outils de dessin `PikoGui`, les animations (`SmoothValue`, `PikoAnimations`), les jauges de liquide, les bandes de palier, la place des cartes et un écran complet. |
| [Le réseau de stockage](reseau.md) | `NetworkBlock` et `PikoNetworks` pour rejoindre le réseau, le registre `piko:network_role` et `NetworkMember`, la capacité `piko:storage_network` (`NetworkStorage`), `NetworkNodeEvent`. |
| [Les ressources d'addon](ressources.md) | Le registre `piko:resource_kind`, `ResourceStore`, l'hôte `ResourceStorageHost` et le rôle `piko:resource_storage`, les méthodes de `NetworkStorage`, l'onglet du terminal et les disques d'addon du lecteur (`piko:disk_type`). |
| [L'autocraft](autocraft.md) | Les adaptateurs de machine (`piko:machine_adapter`, `MachineAccess`, `ChemicalPort`) et les motifs d'addon (`piko:pattern_type`, `PikoPattern`, `PatternStack`, `PatternItem`). |
| [Les liquides et les gaz](liquides.md) | La carte de données `piko:fluid_traits` (`FluidTraits`) : gaz d'addon dans les tuyaux et bonbonnes, métaux moulés, jauges par identifiant (`FluidKind`). |
| [La forge, le moulage et le distillateur](forge.md) | Les recettes en datapack `piko:melting`, `piko:forge_alloying`, `piko:casting` et `piko:distilling` (`ForgeRecipeTypes`), la température prise dans `fluid_traits`, l'ordre par identifiant, et les sources de chaleur de la forge (`piko:forge_heat_source`). |
| [Le Réacteur Stellaire](reacteur.md) | Les combustibles (`piko:reactor_fuel`), les pièces de coque (`piko:reactor_modifier`, `PikoReactors`), `ReactorTickEvent`, les boutons (`ReactorButtonEvent`), le panneau d'écran d'addon (`PikoReactorScreens`) et un exemple complet. |
| [L'énergie et les tuyaux](energie.md) | Les paliers de câbles, de batteries, de panneaux solaires et de tuyaux (`piko:cable_tier`, `piko:battery_tier`, `piko:solar_tier`, `piko:pipe_tier`), la fabrique `PikoEnergyBlocks`, l'interface `EnergyCable`, et leur datagen (`PikoEnergyModels`, `PikoEnergyLoot`). |
| [Le palier des outils](outils.md) | Les identifiants des paliers des outils et de l'armure stellaire (`PikoToolTiers`), le composant `piko:tool_tier` et sa table figée des anciens rangs. |
| [Les imprégnations](impregnations.md) | Les registres `piko:infusion` (`InfusionType`) et `piko:infusion_combo` (`InfusionCombo`), à catalyseur ou au liquide, les enchantements, les effets par rappels (`InfusionEffect`), la lecture par `PikoInfusions` et les imprégnations inconnues gardées. |
| [Les modules Nova](modules-nova.md) | Le registre `piko:nova_module` (`NovaModule`), le coût et sa condition, le rappel `tick` (`NovaModuleEffect`), les textes, la sauvegarde et les modules inconnus gardés. |
| [Les améliorations du PikoCat](pikocat.md) | Le registre `piko:pikocat_upgrade` (`PikoCatUpgrade`), ses objets par niveau, la pose et la clé à molette, les rappels sur le chat et sur l'épaule (`PikoCatUpgradeEffect`), la sauvegarde et les améliorations inconnues gardées. |
| [Les cibles de l'astrolabe](astrolabe.md) | Le registre `piko:astrolabe_target` (`AstrolabeTarget`), la structure, le rayon et la dimension, le point montré (`AstrolabeAim`), l'ordre du cycle et les cibles inconnues gardées. |
| [Les récompenses des boss](boss.md) | Les tables de butin `piko:boss_rewards/…` (`PikoBossRewards`), ce que reçoit chaque participant, le contexte du tirage, les compléter par un modificateur de butin global ou les remplacer par un datapack. |
| [Les progrès](progres.md) | `PikoAdvancements` : la racine de l'arbre de Piko, le critère accordé par le code (`byCode`), `has` et `award`, les textes. |
| [Les erreurs d'un addon](erreurs.md) | Les rappels que Piko protège, leurs replis, le journal écrit une fois, et ce qui reste sous la responsabilité de l'addon. |
| [Le datagen des machines](datagen.md) | `PikoMachineModels` (états, modèles et bandes de palier) et `PikoMachineLoot` (énergie et palier gardés à la casse). |
| [Les familles de machines](familles-machines.md) | Le registre `piko:machine_family`, les cinq familles de Piko et leurs couleurs, et l'ajout d'une famille. |
| [Les textes en deux langues](textes.md) | `PikoLanguageProvider` : toutes ses méthodes, les clés produites et les règles de Piko pour le français et l'anglais. |

## Référence rapide

| Classe | Rôle |
|---|---|
| `fr.piko.api.PikoApi` | `MOD_ID`, `VERSION` et `id(path)` pour fabriquer un identifiant `piko:…`. |
| `fr.piko.api.PikoRegistries` | Les clés et les registres ouverts aux addons. |
| `fr.piko.api.codex.CodexChapter` | Un chapitre du Codex : son acte, son rang et son icône. |
| `fr.piko.api.client.CodexTextArgs` | Les valeurs des `%s` du texte d'un chapitre. Côté client uniquement. |
| `fr.piko.api.machine.MachineFamily` | Une famille de machines et ses trois couleurs. |
| `fr.piko.api.machine.MachineRecipeKind` | Un genre de recette de machine : son type de recette et son sérialiseur. |
| `fr.piko.api.machine.MachineRecipe` | Une recette de machine : ses ingrédients avec leur quantité, son résultat et sa durée. |
| `fr.piko.api.machine.MachineType` | Une machine de traitement : entrées, recette, énergie, durée, paliers (`TierMode`) et famille. |
| `fr.piko.api.machine.UpgradeType` | Un type de carte d'amélioration et son plafond par case. |
| `fr.piko.api.machine.UpgradeCard` | L'interface d'un objet qui est une carte d'amélioration. |
| `fr.piko.api.machine.UpgradeMath` | Les calculs des cartes : vitesse, énergie, durée et réserve. |
| `fr.piko.api.menu.GuiValueType` | Le jeton d'une valeur d'écran synchronisée. |
| `fr.piko.api.menu.GuiValueSource` | Ce qui fournit les valeurs d'écran côté serveur. |
| `fr.piko.api.datagen.PikoLanguageProvider` | Le fournisseur de textes FR et EN, pour le datagen. |
| `fr.piko.api.datagen.PikoMachineModels` | Les états et modèles d'une machine orientée, et la bande de son palier. |
| `fr.piko.api.datagen.PikoMachineLoot` | Le butin d'une machine qui garde son énergie et son palier. |
| `fr.piko.api.PikoComponents` | Les composants d'objet de Piko (`ENERGY`). |
| `fr.piko.api.PikoTagKeys` | Les étiquettes lues par les blocs de l'API (`WRENCHES`). |
| `fr.piko.api.energy.EnergyBuffer` | La réserve d'énergie d'un bloc. |
| `fr.piko.api.machine.PikoBlockEntity` | Le bloc-entité de base : tick serveur et contenu lâché à la casse. |
| `fr.piko.api.machine.PoweredBlockEntity` | Un bloc-entité qui stocke des FE, gardés à la casse. |
| `fr.piko.api.machine.PikoEntityBlock` | Le bloc d'un `PikoBlockEntity` : tick, menu, casse, clé à molette, modules. |
| `fr.piko.api.machine.OrientedMachineBlock` | Une machine à façade : `FACING`, `LIT`, `POWERED`. |
| `fr.piko.api.machine.ProcessingLogic` | La progression d'un traitement. |
| `fr.piko.api.machine.ParallelProcesses` | La boucle à traitements parallèles sur une même réserve. |
| `fr.piko.api.machine.MachineTier` | Les quatre paliers, leurs traitements et leur qualité. |
| `fr.piko.api.machine.Tierable` | Un bloc que le kit de palier fait monter. |
| `fr.piko.api.machine.PikoMachines` | La machine de traitement simple d'un addon, que Piko fait tourner. |
| `fr.piko.api.machine.module.MachineModule` | Un module de machine : plafond, rallonge, machines acceptées. |
| `fr.piko.api.machine.module.MachineModuleBlock` | Le bloc d'un module, allumé quand il est relié (`LINKED`). |
| `fr.piko.api.machine.module.ModuleHost` | Le bloc-entité d'une machine qui accepte des modules. |
| `fr.piko.api.machine.module.ModuleLinks` | L'algorithme de liaison et le recalcul. |
| `fr.piko.api.machine.module.ModuleTint` | La couleur d'un module : gris seul, accent de la famille relié. |
| `fr.piko.api.machine.RecipePage` | L'icône et la durée de la page JEI d'un genre sans machine. |
| `fr.piko.api.menu.PikoMenu` | La base du menu d'une machine : cases, inventaire, valeurs, Maj-clic, pages, boutons. |
| `fr.piko.api.menu.PikoSlot` | Une case de machine, sa page, et sa variante de sortie. |
| `fr.piko.api.menu.SlotSpec` | La place et le rôle d'une case ; la colonne des cartes. |
| `fr.piko.api.menu.GuiValueData` | Les valeurs d'écran synchronisées d'un menu. |
| `fr.piko.api.menu.PikoGuiValueIds` | L'énergie et la progression de Piko, à lire dans un écran d'addon. |
| `fr.piko.api.menu.MenuButtonHost` | Un bloc-entité qui reçoit les boutons de son écran. |
| `fr.piko.api.menu.SlotChangeListener` | Un inventaire prévenu quand une case du menu change sa pile en place. |
| `fr.piko.api.client.PikoScreen` | La base de l'écran d'une machine : panneau, cases, onglets, valeurs lissées, jauge d'énergie. Client. |
| `fr.piko.api.client.PikoGui` | Les outils de dessin « ardoise ». Client. |
| `fr.piko.api.client.SmoothValue` | Une valeur d'écran lissée et interpolée par image. Client. |
| `fr.piko.api.client.PikoAnimations` | Pulsation, adoucissement, mélange de couleurs, remplissage au bord doux. Client. |
| `fr.piko.api.client.ScreenTab`, `TabStrip` | Un onglet et la rangée d'onglets. Client. |
| `fr.piko.api.client.TierBands` | Les couleurs des bandes de palier. Client. |
| `fr.piko.api.client.ModuleColors` | La teinte commune des blocs de modules. Client. |
| `fr.piko.api.text.Grouping`, `EnergyText` | L'écriture des milliers et de l'énergie. |
| `fr.piko.api.storage.NetworkBlock` | Le marqueur des blocs du réseau de stockage. |
| `fr.piko.api.storage.PikoNetworks` | Ce qu'un bloc du réseau dit à Piko à sa pose et à sa casse. |
| `fr.piko.api.storage.NetworkRole` | Un rôle d'un bloc du réseau (`piko:network_role`). |
| `fr.piko.api.storage.NetworkMember` | Les rôles que tient un bloc-entité du réseau. |
| `fr.piko.api.storage.PikoNetworkRoles` | Les rôles de Piko et `key(id)`. |
| `fr.piko.api.storage.NetworkStorage` | Le réseau vu par un addon, et sa capacité `BLOCK`. |
| `fr.piko.api.storage.NetworkNodeEvent` | Un bloc du réseau posé (`Joined`) ou retiré (`Left`). |
| `fr.piko.api.storage.DiskType` | Un type de disque d'addon (`piko:disk_type`) : le type de ressource rangée et son filtre. |
| `fr.piko.api.storage.PikoDiskItem` | L'objet d'un disque d'addon pour le lecteur de Piko : son type et sa capacité. |
| `fr.piko.api.storage.ResourceKind` | Un type de ressource d'addon (`piko:resource_kind`) : codecs, nom, icône. |
| `fr.piko.api.storage.ResourceStore` | Un stockage de ressources d'un seul type. |
| `fr.piko.api.storage.ResourceStorageHost` | Le bloc-entité qui tient des stockages de ressources. |
| `fr.piko.api.storage.StackKey` | Une clé d'objet sans quantité. |
| `fr.piko.api.storage.StoredItem` | Un type d'objet stocké et sa quantité. |
| `fr.piko.api.autocraft.MachineAdapter` | Un adaptateur de machine (`piko:machine_adapter`) : les cases d'un bloc pour l'autocraft. |
| `fr.piko.api.autocraft.MachineAccess` | Les cases d'objets, de liquides et de produits chimiques qu'un adaptateur rend. |
| `fr.piko.api.autocraft.ChemicalPort` | Les produits chimiques de Mekanism d'une machine, par identifiant. |
| `fr.piko.api.autocraft.PatternType` | Un type de motif d'addon (`piko:pattern_type`). |
| `fr.piko.api.autocraft.PikoPattern` | Un motif d'addon, lu comme un motif de traitement. |
| `fr.piko.api.autocraft.PatternStack` | Une case d'un motif d'addon : objet, liquide ou produit chimique, avec sa quantité. |
| `fr.piko.api.autocraft.PatternItem` | L'objet qui porte un motif d'addon. |
| `fr.piko.api.fluid.FluidTraits` | Les caractéristiques d'un liquide (`piko:fluid_traits`) : couleur, température, fusion, gaz, lingot et bloc. |
| `fr.piko.api.menu.FluidKind` | Le code d'un liquide dans une valeur d'écran : `encode` et `decode`. |
| `fr.piko.api.forge.ForgeRecipeTypes` | Les types et sérialiseurs des recettes de la forge, du moulage et du distillateur. |
| `fr.piko.api.forge.MeltingRecipe` | Une fonte de la forge : un objet donne un liquide. |
| `fr.piko.api.forge.AlloyRecipe` | Un alliage de la forge : des liquides en parts, une température, du plasma. |
| `fr.piko.api.forge.CastingRecipe` | Un moulage : un moule de Piko et un liquide donnent un objet. |
| `fr.piko.api.forge.DistillingRecipe` | Une distillation : un objet et de l'eau donnent un liquide. |
| `fr.piko.api.forge.ForgeHeatSource` | Une source de chaleur de la forge (`piko:forge_heat_source`) : un bloc du sol ou un liquide. |
| `fr.piko.api.forge.PikoForgeHeatSources` | Les clés des sources de chaleur de Piko. |
| `fr.piko.api.reactor.ReactorFuel` | Un combustible du réacteur (`piko:reactor_fuel`) : énergie, vapeur, durée. |
| `fr.piko.api.reactor.ReactorModifier` | Une pièce de coque d'addon du réacteur (`piko:reactor_modifier`). |
| `fr.piko.api.reactor.PikoReactors` | Ce qu'une pièce de coque dit à Piko à sa pose et à sa casse. |
| `fr.piko.api.reactor.ReactorTickEvent` | Un tick d'un réacteur formé : production, valeurs d'écran, perte de cellule, pause. |
| `fr.piko.api.reactor.ReactorButtonEvent` | Un bouton d'addon de l'écran du réacteur (identifiants à partir de 1000). |
| `fr.piko.api.reactor.ReactorView` | Le réacteur vu par un addon, côté serveur. |
| `fr.piko.api.client.PikoReactorScreens` | L'enregistrement des morceaux d'écran d'addon du réacteur. Côté client uniquement. |
| `fr.piko.api.client.ReactorScreenExtension` | Un morceau d'écran du panneau latéral du réacteur. Côté client uniquement. |
| `fr.piko.api.client.ReactorScreenView` | Ce que l'écran du réacteur montre à une extension. Côté client uniquement. |
| `fr.piko.api.energy.CableTier` | Un palier de câble d'énergie (`piko:cable_tier`) : son débit. |
| `fr.piko.api.energy.BatteryTier` | Un palier de batterie (`piko:battery_tier`) : capacité et débit. |
| `fr.piko.api.energy.SolarTier` | Un palier de panneau solaire (`piko:solar_tier`) : réserve et production. |
| `fr.piko.api.pipe.PipeTier` | Un palier de tuyau (`piko:pipe_tier`) : objets, vitesse, débit et contenance en liquide. |
| `fr.piko.api.energy.PikoEnergyTiers` | Les clés des paliers de Piko. |
| `fr.piko.api.energy.PikoEnergyBlocks` | La fabrique des câbles, batteries, panneaux et tuyaux d'addon. |
| `fr.piko.api.energy.EnergyCable` | L'interface d'un câble d'énergie écrit à la main, et `networkChanged`. |
| `fr.piko.api.datagen.PikoEnergyModels` | Les modèles des câbles, batteries, panneaux et tuyaux d'addon. |
| `fr.piko.api.datagen.PikoEnergyLoot` | Le butin d'une batterie d'addon (énergie et faces gardées). |
| `fr.piko.api.tool.PikoToolTiers` | Les identifiants des paliers d'outil, la table figée des anciens rangs et le codec du composant. |
| `fr.piko.api.infusion.InfusionType` | Une imprégnation de l'autel : couleur, cible, liquide ou catalyseur, enchantements et effet. |
| `fr.piko.api.infusion.InfusionCombo` | Une combinaison de deux imprégnations et son effet. |
| `fr.piko.api.infusion.InfusionEffect` | Les rappels d'une imprégnation ou d'une combinaison d'addon. |
| `fr.piko.api.infusion.PikoInfusions` | Lire les imprégnations d'un objet, inconnues comprises. |
| `fr.piko.api.nova.NovaModule` | Un module de l'armure Nova : pièce, niveau maximal, coût, couleur, objet et effet. |
| `fr.piko.api.nova.NovaModuleEffect` | La condition de coût (`drawing`) et le rappel à chaque tour de l'armure (`tick`) d'un module. |
| `fr.piko.api.pikocat.PikoCatUpgrade` | Un emplacement d'amélioration du PikoCat : ses objets par niveau et son effet. |
| `fr.piko.api.pikocat.PikoCatUpgradeEffect` | Les rappels d'une amélioration : sur le chat (`tick`) et sur l'épaule de son maître (`shoulderTick`). |
| `fr.piko.api.stellaria.AstrolabeTarget` | Une cible de l'astrolabe : structure, rayon de recherche, dimension et point montré. |
| `fr.piko.api.stellaria.AstrolabeAim` | Le point que l'astrolabe montre, d'après la case trouvée. |
| `fr.piko.api.boss.PikoBossRewards` | Les clés des tables de récompenses de l'Archonte et du Léviathan. |
| `fr.piko.api.advancement.PikoAdvancements` | La racine de l'arbre de Piko, et les progrès accordés par le code dans tout espace de noms. |

## Les lots

Chaque lot de l'API a ajouté ses pages ici, avec la même structure : à quoi ça sert, la référence des classes, un exemple complet,
puis les pièges. Voici les lots :

- **A2a** (fait) : les registres des machines, de leurs recettes, de leurs cartes et de leurs valeurs d'écran.
- **A2b** (fait) : les classes de base des machines d'addon, la machine simple posée par Piko, les paliers, le datagen et les
  modules qui se branchent sur les faces.
- **A2c** (fait) : les bases de menu et d'écran avec onglets, les outils de dessin animés, les jauges de liquide, les bandes de
  palier, la teinte des modules reliés, la description des pages JEI des genres d'addon et la place des cartes d'addon.
- **A3a** (fait) : le réseau de stockage, ses rôles, sa capacité et ses événements.
- **A3b** (fait) : les ressources d'addon dans le réseau et leurs onglets dans le terminal.
- **A3c** (fait) : les types de disques, les types de motifs et les adaptateurs de machine de l'autocraft.
- **A4a** (fait) : la carte `piko:fluid_traits`, les gaz et les métaux d'addon, les jauges par identifiant.
- **A4b** (fait) : les recettes de la forge, du moulage et du distillateur en datapack.
- **A5** (fait) : le réacteur (combustibles, pièces de coque, événements, panneau d'écran) et les sources de chaleur de la forge.
- **A6** (fait) : les paliers de câbles, de batteries, de panneaux solaires et de tuyaux, leur fabrique et leur datagen.
- **A7** (fait) : le reste, en cinq sous-lots :
  - **A7a** (fait) : le palier des outils sauvegardé par identifiant ;
  - **A7b** (fait) : les imprégnations et leurs combinaisons (`piko:infusion`, `piko:infusion_combo`) ;
  - **A7c** (fait) : les modules Nova (`piko:nova_module`) ;
  - **A7d** (fait) : les améliorations du PikoCat et les cibles de l'astrolabe (`piko:pikocat_upgrade`, `piko:astrolabe_target`) ;
  - **A7e** (fait) : les récompenses de boss en tables de butin et les progrès dans l'espace de noms d'un addon.
- **A8** (fait) : les rappels d'addon isolés ; une exception d'un addon est journalisée une fois et ne fait plus planter le serveur.

Tous les lots prévus sont faits. L'API passera en 1.0.0 à sa publication avec le mod ; d'ici là, un retour d'addon peut encore
la faire changer.


