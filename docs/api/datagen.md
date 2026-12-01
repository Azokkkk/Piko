# Le datagen des machines

[← Sommaire de l'API](README.md)

Piko génère ses modèles, ses états de bloc et ses tables de butin avec le datagen de NeoForge. L'API donne aux addons les mêmes
aides, pour que leurs machines aient l'aspect de celles de Piko et gardent leur énergie à la casse :

| Classe | Rôle |
|---|---|
| `fr.piko.api.datagen.PikoLanguageProvider` | Les textes en français et en anglais (voir [Les textes en deux langues](textes.md)). |
| `fr.piko.api.datagen.PikoMachineModels` | L'état et les modèles d'une machine orientée, et la bande de son palier. |
| `fr.piko.api.datagen.PikoMachineLoot` | La table de butin d'une machine qui garde son énergie, et son palier. |

Piko passe lui-même par ces aides pour ses machines : ce que l'addon obtient est exactement ce que Piko écrit.

## `PikoMachineModels`

```java
// Une machine au chassis de Piko, avec les facades de l'addon
public static void machine(BlockStateProvider provider, Block block);

// L'etat d'une machine orientee a partir de ses quatre modeles
public static void machineStates(BlockStateProvider provider, Block block,
                                 ModelFile off, ModelFile on, ModelFile screen, ModelFile led);

// La bande de metal du palier, au-dessus de la base
public static void tierBands(BlockStateProvider provider, Block block);
```

Le bloc doit être un `OrientedMachineBlock`, qui porte `FACING`, `LIT` et `POWERED`. Pour `tierBands`, il doit aussi porter
`MachineTier.PROPERTY`.

**`machine(provider, block)`** écrit les modèles à partir de l'identifiant du bloc, par exemple `pikofarm:synthesizer` :

| Modèle | Parent | Textures |
|---|---|---|
| `synthesizer` (éteint, et l'objet) | `piko:block/template/machine` | `frame`, `side`, `top` et `bottom` de Piko ; `front` = `pikofarm:block/synthesizer_front` |
| `synthesizer_on` (allumé) | `piko:block/template/machine` | les mêmes, avec `front` = `pikofarm:block/synthesizer_front_on` |
| `synthesizer_screen` (écran lumineux) | `piko:block/machine_screen` | `front` = `pikofarm:block/synthesizer_front_on` |
| voyant | `piko:block/machine_led` | le voyant vert de Piko |

L'addon fournit donc deux textures de 16 × 16 : `<nom>_front.png` et `<nom>_front_on.png`. Les modèles tournent avec la façade.
L'écran et le voyant sont émissifs : ils brillent dans le noir.

**`machineStates(...)`** sert à une machine qui a son propre modèle, par exemple sculpté dans Blockbench. On lui donne les quatre
modèles. Il pose les conditions sur `FACING`, `LIT` et `POWERED`, et donne à l'objet le modèle éteint.

**`tierBands(...)`** ajoute, pour les paliers avancé, élite et ultime, la bande de métal qui ceint le socle : acier stellaire,
nébulite, astralium. Ce sont les modèles de Piko (`piko:block/machine_tier_band_<palier>`). On l'appelle après `machine` ou
`machineStates`, sur le même bloc.

```java
public class FarmBlockStates extends BlockStateProvider {
    public FarmBlockStates(PackOutput output, ExistingFileHelper files) {
        super(output, "pikofarm", files);
    }

    @Override
    protected void registerStatesAndModels() {
        PikoMachineModels.machine(this, FarmBlocks.SYNTHESIZER.get());
        PikoMachineModels.tierBands(this, FarmBlocks.SYNTHESIZER.get());
    }
}
```

## `PikoMachineLoot`

```java
public static LootTable.Builder withEnergy(Block block);         // l'energie part avec l'objet
public static LootTable.Builder withEnergyAndTier(Block block);  // l'energie et le palier
```

La machine se lâche elle-même, sauf si une explosion la détruit. Le composant `piko:energy` est copié du bloc-entité vers l'objet,
et `PoweredBlockEntity` le reprend à la pose. Avec `withEnergyAndTier`, l'état de bloc l'est aussi. Le bloc-entité ne le donne
qu'au-dessus du palier de base, si bien qu'une machine de base reste empilable avec une neuve.

```java
public class FarmBlockLoot extends BlockLootSubProvider {
    @Override
    protected void generate() {
        add(FarmBlocks.SYNTHESIZER.get(), PikoMachineLoot.withEnergyAndTier(FarmBlocks.SYNTHESIZER.get()));
    }
    // ...
}
```

### L'étiquette pioche

Les propriétés de `PikoMachines.properties()` demandent le bon outil (`requiresCorrectToolForDrops`) : sans lui, le bloc ne lâche
rien, et sa table de butin n'est même pas lue. Ajoutez donc chaque machine à `minecraft:mineable/pickaxe`, comme Piko le fait pour
les siennes :

```java
public class FarmBlockTags extends BlockTagsProvider {
    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FarmBlocks.SYNTHESIZER.get());
    }
    // ...
}
```

## Pièges

- **Pas d'étiquette pioche, pas d'objet.** Une machine absente de `minecraft:mineable/pickaxe` se casse à la main comme à la
  pioche sans rien lâcher : le joueur perd la machine et son énergie.

- **Les fichiers de Piko au datagen.** Les modèles parents (`piko:block/template/machine`, `piko:block/machine_screen`) sont
  vérifiés par l'`ExistingFileHelper`, qui ne voit pas d'office les ressources des mods chargés. Ajoutez `--existing-mod piko`
  aux arguments du `runData` de l'addon, Piko étant une dépendance du projet (voir [Démarrer un addon](demarrer.md)).
- **Le palier sans la propriété.** `tierBands` sur un bloc sans `MachineTier.PROPERTY` fait échouer le datagen.
- **Le palier dans l'objet.** Pour garder le palier à la casse, le bloc-entité doit écrire l'état de bloc dans ses composants
  implicites, comme le fait Piko : `components.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(MachineTier.PROPERTY, tier))`
  au-dessus de la base.

Les câbles, batteries, panneaux solaires et tuyaux ont leurs propres aides, `PikoEnergyModels` et `PikoEnergyLoot` : voir
[l'énergie et les tuyaux](energie.md#4-la-datagen).
