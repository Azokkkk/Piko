# Les machines de traitement

[← Sommaire de l'API](README.md)

Le lot A2a ouvre aux addons ce qui définit une machine de traitement de Piko, comme le broyeur, le purificateur ou le four à
alliage. Ces définitions vivent dans quatre registres synchronisés :

| Registre | Clé (`PikoRegistries`) | Registre (`PikoRegistries`) | Valeur | Rôle |
|---|---|---|---|---|
| `piko:machine_recipe_kind` | `MACHINE_RECIPE_KIND_KEY` | `MACHINE_RECIPE_KINDS` | `MachineRecipeKind` | Un genre de recette : un type de recette vanilla et son sérialiseur. |
| `piko:machine_type` | `MACHINE_TYPE_KEY` | `MACHINE_TYPES` | `MachineType` | Une machine : ses entrées, sa recette, son énergie, sa durée, ses paliers et sa famille. |
| `piko:upgrade_type` | `UPGRADE_TYPE_KEY` | `UPGRADE_TYPES` | `UpgradeType` | Un type de carte d'amélioration, avec son plafond par case. |
| `piko:gui_value` | `GUI_VALUE_KEY` | `GUI_VALUES` | `GuiValueType` | Une valeur entière que l'écran d'une machine lit chez son bloc. |

Tout se trouve dans `fr.piko.api.machine` et `fr.piko.api.menu`.

> **Les lots.** A2a a ouvert les **définitions** des machines. A2b ajoute les **classes de base** : le bloc, le bloc-entité alimenté,
> la boucle à traitements parallèles, les paliers et la machine simple posée par Piko, présentés plus bas sur cette page ; puis les
> [modules](modules.md) et le [datagen](datagen.md). Les bases de menu et d'écran, avec les outils de dessin animés, arrivent avec
> le lot A2c. D'ici là, une machine d'addon ouvre un menu vanilla (son bloc-entité est un `MenuProvider`).

## Les genres de recettes : `piko:machine_recipe_kind`

Chaque machine de Piko travaille un genre de recette. Les six genres de Piko sont les suivants :

| Genre | Machine de Piko | Durée par défaut (ticks) |
|---|---|---|
| `piko:crushing` | broyeur | 200 |
| `piko:purifying` | purificateur | 300 |
| `piko:pressing` | presse électrique | 150 |
| `piko:alloying` | four à alliage | 200 |
| `piko:circuit_assembly` | assembleur de circuits | 300 |
| `piko:transmuting` | transmutateur | 400 |

Le four électrique n'a pas de genre de recette : il cuit avec les recettes de cuisson vanilla.

### La page JEI d'un genre

Le plugin JEI de Piko fait une page par genre de recette, celles des addons comprises. Quand une machine de traitement travaille
le genre, la page porte son nom, son icône et sa durée par défaut. Sinon, la page se décrit à l'enregistrement du genre, sans
dépendre de JEI :

```java
public static final DeferredHolder<MachineRecipeKind, MachineRecipeKind> SEQUENCING = MachineRecipeKind.register(KINDS, TYPES,
        SERIALIZERS, "sequencing", new RecipePage(() -> PikoFarmBlocks.SEQUENCER.get(), 160));
```

| Ce que le genre a | Titre de la page | Icône | Durée d'une recette sans `time` |
|---|---|---|---|
| Une machine de traitement | Le nom de la machine | La machine | Celle de la machine |
| Une `RecipePage` | Le texte `recipe_kind.<espace>.<nom>` | Celle de la page | Celle de la page |
| Rien | Le texte `recipe_kind.<espace>.<nom>` | La barrière | 200 ticks |

L'addon donne le texte `recipe_kind.pikofarm.sequencing` dans ses deux langues. Une page spéciale (des mutations masquées, par
exemple) reste possible avec un plugin JEI propre à l'addon.

### Le JSON d'une recette

Le format n'a pas changé depuis les premières versions de Piko. Les datapacks existants restent donc valides.

```json
{
  "type": "piko:crushing",
  "ingredients": [{ "tag": "c:ores/iron", "count": 1 }],
  "result": { "id": "piko:iron_dust", "count": 2 },
  "time": 200
}
```

- **`ingredients`** : de 1 à 3 ingrédients avec leur quantité (`SizedIngredient`). Chaque ingrédient occupe une case d'entrée
  différente, et une case d'entrée qui contient un objet en trop fait échouer la recette.
- **`result`** : la pile produite.
- **`time`** (facultatif) : la durée en ticks. Avec `0`, ou sans ce champ, la machine prend sa durée par défaut.

Un addon ajoute des recettes aux machines de Piko par un simple datapack, sous
`data/<espace>/recipe/<nom>.json`, avec `"type": "piko:crushing"` ou l'un des autres genres.

### Les classes

| Classe | Rôle |
|---|---|
| `MachineRecipeKind` | `type()` renvoie le `RecipeType<MachineRecipe>`, et `serializer()` le `MachineRecipeSerializer`. |
| `MachineRecipe` | `record MachineRecipe(Holder<MachineRecipeKind> kind, List<SizedIngredient> ingredients, ItemStack result, int time)`. `match(input)` renvoie la case qui fournit chaque ingrédient. |
| `MachineRecipeInput` | Les piles des cases d'entrée d'un traitement. |
| `MachineRecipeSerializer` | Le codec JSON et réseau ci-dessus. Le genre vient du sérialiseur et ne figure pas dans le JSON. |

### Déclarer un genre

`MachineRecipeKind.register` enregistre d'un seul appel le type de recette, le sérialiseur et le genre, tous trois sous
`<espace>:<nom>` :

```java
public static final DeferredRegister<MachineRecipeKind> KINDS =
        DeferredRegister.create(PikoRegistries.MACHINE_RECIPE_KIND_KEY, "pikofarm");
public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, "pikofarm");
public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, "pikofarm");

/** pikofarm:synthesis : l'ADN et une matrice donnent la ressource. */
public static final DeferredHolder<MachineRecipeKind, MachineRecipeKind> SYNTHESIS =
        MachineRecipeKind.register(KINDS, TYPES, SERIALIZERS, "synthesis");

// constructeur du mod
KINDS.register(modBus);
TYPES.register(modBus);
SERIALIZERS.register(modBus);
```

Une recette de l'addon s'écrit alors `{"type": "pikofarm:synthesis", "ingredients": [...], "result": {...}}`.

Si JEI est installé, il affiche une catégorie par genre. L'icône et les catalyseurs sont les blocs de machine qui travaillent ce
genre, et la durée par défaut est celle de la première de ces machines. Un genre qu'aucune machine ne travaille encore apparaît avec
l'icône de la barrière et une durée de 200 ticks.

## Les types de machine : `piko:machine_type`

```java
public record MachineType(int inputs, Optional<ResourceKey<MachineRecipeKind>> recipeKind, int baseEnergy, int baseTicks,
        TierMode tiers, ResourceKey<MachineFamily> family)
```

| Champ | Sens | Contrainte |
|---|---|---|
| `inputs` | Le nombre d'entrées par traitement. | De 1 à 3. |
| `recipeKind` | Le genre de recette travaillé. Vide pour la cuisson vanilla. | Une clé, résolue à l'usage. |
| `baseEnergy` | Les FE par tick au palier de base, sans carte. | Au moins 1. |
| `baseTicks` | La durée d'une opération au palier de base, sans carte. | Au moins 1. |
| `tiers` | Ce que donnent les paliers : `COLUMNS` ou `BATCH`. | |
| `family` | La [famille](familles-machines.md), qui donne les couleurs de l'écran. | |

Avec `TierMode.COLUMNS`, chaque palier ajoute des traitements (×3, ×5, ×7), chacun avec ses entrées et sa sortie, rangés en
colonnes dans l'écran. Avec `TierMode.BATCH`, la machine garde ses cases, et une opération fait autant de lots que le palier a de
traitements. C'est le cas de l'assembleur de circuits, dont les trois entrées ne tiennent pas en colonnes.

Les sept machines de Piko sont les suivantes :

| id | entrées | recette | énergie | ticks | paliers | famille |
|---|---|---|---|---|---|---|
| `piko:crusher` | 1 | `piko:crushing` | 20 | 200 | `COLUMNS` | `piko:transformation` |
| `piko:purifier` | 1 | `piko:purifying` | 40 | 300 | `COLUMNS` | `piko:transformation` |
| `piko:electric_furnace` | 1 | (cuisson vanilla) | 20 | 100 | `COLUMNS` | `piko:heat` |
| `piko:alloy_smelter` | 2 | `piko:alloying` | 30 | 200 | `COLUMNS` | `piko:heat` |
| `piko:electric_press` | 1 | `piko:pressing` | 20 | 150 | `COLUMNS` | `piko:transformation` |
| `piko:circuit_assembler` | 3 | `piko:circuit_assembly` | 40 | 300 | `BATCH` | `piko:transformation` |
| `piko:transmuter` | 2 | `piko:transmuting` | 200 | 400 | `COLUMNS` | `piko:transformation` |

Le type d'une machine porte le même identifiant que son bloc. Le nom de la machine affiché dans les messages des kits de palier
est donc la clé de traduction de ce bloc, `block.<espace>.<chemin>`.

Un addon peut déjà enregistrer son type :

```java
public static final DeferredRegister<MachineType> MACHINE_TYPES =
        DeferredRegister.create(PikoRegistries.MACHINE_TYPE_KEY, "pikofarm");

public static final DeferredHolder<MachineType, MachineType> SYNTHESIZER = MACHINE_TYPES.register("synthesizer",
        () -> new MachineType(2, Optional.of(SYNTHESIS.getKey()), 80, 400, TierMode.COLUMNS,
                ResourceKey.create(PikoRegistries.MACHINE_FAMILY_KEY, PikoApi.id("transformation"))));
```

Son bloc se crée avec `PikoMachines.processingMachine` (voir [La machine simple d'addon](#la-machine-simple-daddon--pikomachines)).

## Les cartes d'amélioration : `piko:upgrade_type`, `UpgradeCard`, `UpgradeMath`

```java
public record UpgradeType(int maxPerSlot, OptionalInt slotY)   // au moins 1 ; slotY >= 0, ou vide
public UpgradeType(int maxPerSlot)                               // sans place dans la colonne des cartes

public interface UpgradeCard {
    ResourceKey<UpgradeType> upgradeType();
    static Optional<ResourceKey<UpgradeType>> typeOf(ItemStack stack);
}
```

Les quatre cartes de Piko sont les suivantes :

| Type | Objet | Par case | Hauteur (`slotY`) | Effet |
|---|---|---|---|---|
| `piko:speed` | `piko:speed_upgrade` | 8 | 26 | Durée ÷ jusqu'à 10, énergie par tick × la même valeur. |
| `piko:efficiency` | `piko:efficiency_upgrade` | 8 | 46 | Énergie × 0,85 par carte (au moins × 0,1). |
| `piko:eject` | `piko:eject_upgrade` | 1 | 6 | Les sorties partent seules dans les inventaires voisins. |
| `piko:capacity` | `piko:capacity_upgrade` | 4 | 66 | Réserve et entrée d'énergie × 2 par carte. |

**La place à l'écran.** `slotY` est la hauteur de la case de la carte dans la colonne de droite des écrans (x 152).
`SlotSpec.upgrade(index, type)` s'en sert : voir [Les écrans de machine](ecrans.md).

Un objet d'addon devient une carte en implémentant `UpgradeCard`. Il est alors accepté dans les cases des cartes de son type, sur
toutes les machines qui en ont :

```java
public class StabilityCard extends Item implements UpgradeCard {
    @Override
    public ResourceKey<UpgradeType> upgradeType() {
        return ResourceKey.create(PikoRegistries.UPGRADE_TYPE_KEY, ResourceLocation.fromNamespaceAndPath("pikofarm", "stability"));
    }
}
```

`UpgradeMath` regroupe les calculs des cartes de Piko, avec les mêmes valeurs que dans le jeu :

| Méthode | Résultat |
|---|---|
| `MAX_UPGRADES` | 8 cartes de vitesse ou d'efficacité au plus. |
| `MAX_CAPACITY_UPGRADES` | 4 cartes de capacité au plus. |
| `speedMultiplier(n)` | 1 ; 1,5 ; 2 ; 2,75 ; 3,5 ; 4,5 ; 5,75 ; 7,5 ; 10. |
| `energyMultiplier(speed, efficiency)` | `speedMultiplier(speed) × 0,85^efficiency`, au moins 0,1. |
| `ticks(base, speed)` | La durée arrondie, au moins 1. |
| `energyPerTick(base, speed, efficiency)` | Les FE par tick arrondis, au moins 1. |
| `capacity(base, n)` | `base × 2^n`, avec `n` plafonné à 4. |

## Les valeurs d'écran : `piko:gui_value`, `GuiValueSource`

L'écran d'une machine affiche des entiers lus chez son bloc, côté serveur : l'énergie, la progression, les jauges… Chaque valeur
est un **jeton** `GuiValueType`, une classe vide dont l'identité est son entrée de registre. Les 55 valeurs de Piko s'appellent
`piko:energy`, `piko:max_energy`, `piko:progress`, `piko:max_progress`, etc.

```java
@FunctionalInterface
public interface GuiValueSource {
    int guiValue(Holder<GuiValueType> value);   // 0 pour une valeur que l'écran n'affiche pas
}
```

**Le transport.** Les valeurs voyagent dans l'ordre de leur identifiant numérique synchronisé, que NeoForge rend identique chez le
client et le serveur. Chaque entier complet, négatif ou au-delà de 16 bits, occupe deux emplacements de 16 bits. Une valeur
d'addon voyage avec celles de Piko, sans aucun réglage.

**Déclarer une valeur.** Un écran d'addon les lit par `PikoMenu.value` (voir [Les écrans de machine](ecrans.md)). L'énergie et la
progression de Piko sont dans `PikoGuiValueIds`. Un addon déclare ses propres valeurs ainsi :

```java
public static final DeferredRegister<GuiValueType> GUI_VALUES = DeferredRegister.create(PikoRegistries.GUI_VALUE_KEY, "pikofarm");
public static final DeferredHolder<GuiValueType, GuiValueType> PURITY = GUI_VALUES.register("purity", GuiValueType::new);
```

## La machine simple d'addon : `PikoMachines`

Une machine de traitement simple, comme le broyeur, prend des objets en entrée et rend un objet en sortie, selon une recette d'un
genre `MachineRecipeKind`, avec les cartes d'amélioration et les paliers. Pour une telle machine, l'addon n'écrit aucune classe :
il enregistre son `MachineType`, puis demande son bloc à Piko.

```java
public static final DeferredBlock<Block> CENTRIFUGE = BLOCKS.register("centrifuge",
        () -> PikoMachines.processingMachine(MonAddonMachineTypes.CENTRIFUGE.getKey(), PikoMachines.properties()));
public static final DeferredItem<BlockItem> CENTRIFUGE_ITEM = ITEMS.registerSimpleBlockItem(CENTRIFUGE);
```

```java
public final class PikoMachines {
    public static Block processingMachine(ResourceKey<MachineType> type, BlockBehaviour.Properties properties);
    public static BlockBehaviour.Properties properties();   // celles des machines de Piko
    public static boolean isInstalled();
    public static void install(Factory factory);            // reserve a Piko
}
```

- Le bloc porte le **même identifiant** que son type : `monaddon:centrifuge` pour le type `monaddon:centrifuge`.
- Le bloc rendu est celui des machines de Piko. Son bloc-entité `piko:processing_machine` le prend tout seul, parce que la liste
  de ses blocs est construite à partir du registre des blocs. L'écran, le kit de palier et le tri des entrées viennent aussi tout
  seuls.
- Une machine de la fabrique **n'accepte pas de modules** : c'est une machine de Piko, qui garde ses cartes d'amélioration. Une
  machine à modules s'écrit sur les classes de base (ci-dessous) et implémente `ModuleHost`.
- Le type n'est lu qu'au premier usage. Il peut donc être enregistré dans le même mod, après le bloc.
- La page JEI de son genre de recette vient aussi toute seule, avec le bloc pour catalyseur ; sa description détaillée (cases,
  jauges) arrive avec A2c.
- L'addon écrit ses modèles avec `PikoMachineModels.machine` et `tierBands`, et son butin avec
  `PikoMachineLoot.withEnergyAndTier` (voir [Le datagen des machines](datagen.md)).

## Écrire sa propre machine : les classes de base

Une machine qui fait autre chose s'écrit sur les mêmes classes que celles de Piko. Elles sont toutes dans `fr.piko.api.machine`,
sauf `EnergyBuffer`, qui est dans `fr.piko.api.energy` :

| Classe | Rôle |
|---|---|
| `PikoBlockEntity` | Le bloc-entité de base : `serverTick()` à chaque tick serveur, `dropContents(level, pos)` à la casse. |
| `PoweredBlockEntity` | Un bloc-entité qui stocke des FE (`EnergyBuffer energy`). L'énergie est sauvegardée sous la clé `energy` et suit l'objet à la casse (composant `piko:energy`, référencé par `PikoComponents.ENERGY`). Le voyant `POWERED` est tenu à jour. |
| `EnergyBuffer` | La réserve d'énergie : capacité, entrée et sortie maximales, `forceInsert`/`forceExtract`, et des vues par face. |
| `PikoEntityBlock` | Le bloc d'un `PikoBlockEntity` : il le fait tourner, ouvre son menu (`menuProvider`), lâche son contenu, laisse passer la clé à molette et recalcule ses [modules](modules.md). |
| `OrientedMachineBlock` | Un `PikoEntityBlock` à façade : `FACING` (vers le joueur à la pose), `LIT` et `POWERED`. |
| `ProcessingLogic` | La progression d'un traitement, sans le monde : il avance d'un tick s'il a l'énergie, et repart de zéro s'il ne peut plus travailler. |
| `ParallelProcesses<O>` | La boucle de plusieurs traitements qui puisent dans la même réserve, dans l'ordre. |
| `MachineTier`, `Tierable` | Les paliers et le kit de palier (voir plus bas). |

**La boucle à traitements parallèles.** On lui donne un `Handler`, qui dit, traitement par traitement :
- quelle opération faire avec les entrées (`find`), seulement quand elles ont changé ;
- si le travail continue d'une opération à l'autre (`keepsProgress`) ;
- si l'opération peut avancer (`canRun`) ;
- sa durée (`ticks`) et son coût par tick (`cost`) ;
- quoi faire quand elle se termine (`complete`).

```java
public class SpectrometerBlockEntity extends PoweredBlockEntity implements MenuProvider {
    private final ParallelProcesses<Analysis> processes = new ParallelProcesses<>(MachineTier.MAX_PROCESSES, 200);
    private final Work work = new Work();

    public SpectrometerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.SPECTROMETER.get(), pos, state, 40_000, 400, 0);
    }

    @Override
    public void serverTick() {
        int active = Tierable.tierOf(getBlockState()).orElse(MachineTier.BASE).processes();
        if (processes.tick(active, energy, work)) {
            setChanged();
        }
    }

    // Quand une entree change : processes.markChanged(index). Au chargement : processes.markAllChanged().
    private final class Work implements ParallelProcesses.Handler<Analysis> {
        @Override public Analysis find(int index) { return Analysis.of(items.getStackInSlot(index)); }
        @Override public boolean keepsProgress(Analysis previous, Analysis current) { return previous.sample().equals(current.sample()); }
        @Override public boolean canRun(int index, Analysis analysis) { return output(index).isEmpty(); }
        @Override public int ticks(int index, Analysis analysis) { return analysis == null ? 200 : analysis.time(); }
        @Override public int cost(int index, Analysis analysis) { return 40; }
        @Override public void complete(int index, Analysis analysis) { /* consommer l'entree, poser la sortie */ }
    }
    // ...
}
```

Le bloc est un `OrientedMachineBlock`, construit avec le type du bloc-entité :

```java
public static final DeferredBlock<OrientedMachineBlock> SPECTROMETER = BLOCKS.register("spectrometer",
        () -> new OrientedMachineBlock(PikoMachines.properties(), FarmBlockEntities.SPECTROMETER));
```

**Les paliers.** Une machine à paliers porte la propriété d'état `MachineTier.PROPERTY` et implémente `Tierable`. Le kit de palier
de Piko la fait alors monter d'un palier, sans la casser.

```java
public enum MachineTier {           // BASE, ADVANCED, ELITE, ULTIMATE
    public static final int MAX_PROCESSES = 7;
    public static final EnumProperty<MachineTier> PROPERTY;
    public int processes();          // 1, 3, 5, 7
    public int quality();            // 1, 2, 3, 4 : le nombre de modules
    public MachineTier next();       // null au dernier
    public int scale(int perProcess);
}

public interface Tierable {
    boolean tiered(BlockState state);
    static Optional<MachineTier> tierOf(BlockState state);
    static boolean canUpgrade(BlockState state, MachineTier kit);
}
```

```java
public class SpectrometerBlock extends OrientedMachineBlock implements Tierable {
    public SpectrometerBlock(Properties properties) {
        super(properties, FarmBlockEntities.SPECTROMETER);
        registerDefaultState(defaultBlockState().setValue(MachineTier.PROPERTY, MachineTier.BASE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MachineTier.PROPERTY);
    }

    @Override
    public boolean tiered(BlockState state) {
        return true;
    }
}
```

Le kit change l'état du bloc. Le bloc-entité suit ce changement dans son `setBlockState`, par exemple pour agrandir sa réserve
avec `tier.scale(...)`. La liste des machines qu'affichent le kit et son infobulle comprend toutes les machines `Tierable` : celles
de Piko d'abord, puis celles des addons.

## Les sauvegardes des machines

Depuis ce lot, les cases d'une machine de traitement sont sauvegardées par **section nommée**, et non plus par rang :

```
items: {v:1, inputs:[{Slot:0, …}], output:{…}, upgrades:{"piko:speed":{…}}, processes:[{p:1, inputs:[…], output:{…}}], unknown:{…}}
```

- Une pile vide n'est pas écrite.
- Une carte est rangée sous l'identifiant du type de sa case.
- `processes` contient les traitements 2 à 7.
- `unknown` garde, en NBT brut, ce que la machine ne sait pas placer : la carte ou la section d'un addon retiré, ou une pile hors
  de ses cases. Cette section est réécrite telle quelle :
  - une carte gardée là parce que son type manquait retrouve sa case à la relecture, dès que l'addon est réinstallé ;
  - une section inconnue (des modules d'addon, par exemple) est rendue intacte à l'addon qui revient ;
  - quand on casse la machine, les piles gardées dans `unknown` tombent au sol avec le reste. Seule exception : une pile dont l'objet
    lui-même n'existe plus (mod retiré) ne peut pas être lue, et se perd à la casse, comme dans un coffre vanilla.
- Un monde d'avant ce lot, sans `v`, est relu par la table positionnelle d'aujourd'hui, figée dans le code. Chaque objet retrouve sa
  case.

## Pièges

- **Ne pas sauvegarder un rang.** Ni l'identifiant numérique d'un registre, ni l'ordinal d'une énumération : ils changent quand un
  addon est ajouté ou retiré. On sauvegarde l'identifiant (`ResourceLocation`). Le réseau peut, lui, utiliser l'identifiant
  numérique d'un registre synchronisé.
- **Résoudre à l'usage.** `MachineType` désigne son genre et sa famille par des `ResourceKey`. Les registres de Piko se
  remplissent après celui des blocs, si bien qu'un bloc ne peut pas lire `MACHINE_TYPES` dans son constructeur. On garde la clé,
  et on la résout au premier usage.
- **Trois registres, un espace de noms.** `MachineRecipeKind.register` refuse des `DeferredRegister` d'espaces de noms différents :
  le type, le sérialiseur et le genre partagent le même identifiant.
- **Une carte d'addon dans une machine de Piko.** Les machines de Piko n'ont que les quatre cases de leurs cartes. Une carte
  `pikofarm:stability` n'y entre pas : elle est faite pour les machines de l'addon.
- **La version des paquets.** Ajouter une entrée à un registre ne change rien pour Piko. En revanche, un client sans l'addon ne
  peut pas rejoindre un serveur qui l'a : NeoForge refuse la connexion avec un message.
- **`super` dans un bloc d'addon.** `PikoEntityBlock` fait tourner le bloc-entité, lâche son contenu et relie ses modules. Une
  redéfinition de `getTicker`, `onRemove`, `neighborChanged` ou `tick` doit appeler `super`.
- **La fabrique avant Piko.** `PikoMachines.processingMachine` lève `IllegalStateException` si Piko n'est pas chargé. On ne
  l'appelle que dans le fournisseur d'un `DeferredRegister` de blocs, jamais dans un initialiseur statique.
- **Un type inconnu.** Un bloc dont le `MachineType` n'est pas enregistré plante dès que Piko lit son type : à la création de son
  bloc-entité, mais aussi à l'affichage de l'infobulle du kit de palier ou à la construction de JEI. L'erreur est une
  `IllegalStateException` qui porte la clé du type.
