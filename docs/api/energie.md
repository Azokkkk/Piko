# L'énergie et les tuyaux : câbles, batteries, panneaux solaires et tuyaux d'addon

[← Sommaire de l'API](README.md)

Depuis le lot A6 (API 0.11.0), un addon peut ajouter ses propres paliers de câbles, de batteries, de panneaux solaires et de tuyaux.
Ses blocs sont ceux de Piko : ils rejoignent les mêmes réseaux, ont le même écran, et la batterie garde son énergie une fois cassée.

| Quoi | Comment | Classe |
|---|---|---|
| Un palier de câble | Le registre `piko:cable_tier` | `fr.piko.api.energy.CableTier` |
| Un palier de batterie | Le registre `piko:battery_tier` | `fr.piko.api.energy.BatteryTier` |
| Un palier de panneau solaire | Le registre `piko:solar_tier` | `fr.piko.api.energy.SolarTier` |
| Un palier de tuyau (objets, liquides, gaz) | Le registre `piko:pipe_tier` | `fr.piko.api.pipe.PipeTier` |
| Le bloc qui porte un palier | La fabrique `PikoEnergyBlocks` | `fr.piko.api.energy.PikoEnergyBlocks` |
| Un câble écrit à la main | L'interface `EnergyCable` | `fr.piko.api.energy.EnergyCable` |
| Les modèles et le butin | `PikoEnergyModels` et `PikoEnergyLoot` | `fr.piko.api.datagen` |

Rien ne change pour les joueurs : les blocs de Piko lisent leur palier dans ces registres, avec les mêmes nombres qu'avant, et
passent par la même fabrique que ceux des addons.

## 1. Les quatre registres

Les quatre registres sont synchronisés avec les clients. Un palier est un record ; ses nombres sont vérifiés à la construction (une
valeur nulle ou négative lève une `IllegalArgumentException`).

```java
public record CableTier(int rate)                                   // FE par tick
public record BatteryTier(int capacity, int rate)                   // FE, FE par tick ; BatteryTier.of(capacity) : rate = capacity / 500
public record SolarTier(int capacity, IntSupplier generation)       // réserve en FE, production en plein soleil ; rate() = max(0, generation)
public record PipeTier(int itemBatch, float itemSpeed, int fluidRate, int fluidCapacity)
```

Pour un tuyau :

- `itemBatch` : les objets aspirés d'un coup, toutes les 10 ticks, par un tuyau d'objets en extraction ;
- `itemSpeed` : la vitesse des objets dans le tuyau, en blocs par tick (finie et strictement positive) ;
- `fluidRate` : le débit de sortie d'un tuyau de liquide ou de gaz, en mB par tick ;
- `fluidCapacity` : ce que contient un tuyau de liquide ou de gaz, en mB.

### Les paliers de Piko

Leurs clés sont dans `fr.piko.api.energy.PikoEnergyTiers`.

| Clé | Registre | Nombres |
|---|---|---|
| `COPPER_CABLE` (`piko:copper`) | `cable_tier` | 1 000 FE/t |
| `STEEL_CABLE` (`piko:steel`) | `cable_tier` | 8 000 FE/t |
| `COSMIC_CABLE` (`piko:cosmic`) | `cable_tier` | 64 000 FE/t |
| `STELLAR_CABLE` (`piko:stellar`) | `cable_tier` | 5 000 000 FE/t |
| `BASIC_BATTERY` (`piko:basic`) | `battery_tier` | 4 M FE, 8 000 FE/t |
| `ADVANCED_BATTERY` (`piko:advanced`) | `battery_tier` | 32 M FE, 64 000 FE/t |
| `COSMIC_BATTERY` (`piko:cosmic`) | `battery_tier` | 256 M FE, 512 000 FE/t |
| `BASIC_SOLAR` (`piko:basic`) | `solar_tier` | réserve de 10 000 FE, production de la configuration (8 FE/t par défaut) |
| `ADVANCED_SOLAR` (`piko:advanced`) | `solar_tier` | réserve de 50 000 FE, production de la configuration (40 FE/t par défaut) |
| `COPPER_PIPE` (`piko:copper`) | `pipe_tier` | 1 objet, 0,1 bloc/t, 250 mB/t, 1 000 mB |
| `STEEL_PIPE` (`piko:steel`) | `pipe_tier` | 8 objets, 0,2 bloc/t, 1 000 mB/t, 4 000 mB |
| `COSMIC_PIPE` (`piko:cosmic`) | `pipe_tier` | 64 objets, 0,4 bloc/t, 8 000 mB/t, 16 000 mB |

Un palier se lit avec `PikoRegistries.CABLE_TIERS.get(PikoEnergyTiers.STEEL_CABLE)`, une fois les registres remplis.

## 2. La fabrique `PikoEnergyBlocks`

Chaque méthode rend le bloc de Piko pour un palier. Elle s'appelle dans le fournisseur d'un `DeferredRegister` de blocs :

| Méthode | Bloc rendu |
|---|---|
| `cable(tier)` | Un câble d'énergie : il relie les blocs d'énergie ; le câble le plus lent d'un réseau en fixe le débit. |
| `battery(tier)` | Une batterie : l'avant donne, les autres faces reçoivent (réglables à l'écran), et elle garde son énergie une fois cassée. |
| `solarPanel(tier)` | Un panneau solaire : il produit de jour à ciel ouvert (moitié sous la pluie) et pousse son énergie sur les côtés et en dessous. |
| `itemPipe(tier)` | Un tuyau d'objets, qui rejoint les tuyaux d'objets de Piko. |
| `fluidPipe(tier)` | Un tuyau de liquide, qui rejoint les tuyaux de liquide de Piko. |
| `gasPipe(tier)` | Un tuyau à gaz, qui rejoint les tuyaux à gaz de Piko. |

- Chaque méthode a une seconde forme, `cable(tier, properties)` par exemple, qui prend des `BlockBehaviour.Properties` à la place de
  celles de Piko (dureté, son, lumière).
- `tier` est un `Supplier` (en pratique le `DeferredHolder` du palier) : il n'est lu qu'au premier usage. Le registre des paliers est
  rempli après celui des blocs, ce qui interdit de passer le palier lui-même.
- Le bloc-entité, l'écran, les capacités d'énergie et de liquide, et la capacité d'énergie de l'objet d'une batterie viennent avec le
  bloc. Piko les trouve en parcourant le registre des blocs, sans rien d'autre à déclarer.
- Avant la construction de Piko, la fabrique lève une `IllegalStateException` (« Piko n'est pas chargé »). `isInstalled()` dit si
  elle est prête. `install(...)` est réservé à Piko.

## 3. `EnergyCable` : un câble écrit à la main

Un addon qui veut son propre bloc de câble (une autre forme, un autre rendu) peut implémenter `EnergyCable` au lieu de passer par la
fabrique :

```java
public interface EnergyCable {
    CableTier cableTier();
    static void networkChanged(Level level);
}
```

Un bloc qui implémente `EnergyCable` est un câble d'énergie de Piko : il se relie aux câbles voisins, compte dans le débit du
réseau, et Piko lui donne la capacité d'énergie qui alimente le réseau. En échange, le bloc doit :

- avoir les propriétés `PipeBlock.PROPERTY_BY_DIRECTION` (les liaisons, celles de vanilla) et `BlockStateProperties.POWERED` (allumé
  quand du courant passe ; c'est le réseau qui la règle) ;
- appeler `EnergyCable.networkChanged(level)` dans `onPlace` et dans `onRemove`, pour que Piko reconstruise ses réseaux.

```java
public class QuantumCableBlock extends Block implements EnergyCable {
    @Override
    public CableTier cableTier() {
        return MyTiers.QUANTUM_CABLE.get();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            EnergyCable.networkChanged(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!newState.is(this)) {
            EnergyCable.networkChanged(level);
        }
    }

    // createBlockStateDefinition : les six liaisons et POWERED ; getStateForPlacement et updateShape : les liaisons
}
```

Le câble de la fabrique fait déjà tout cela : n'écrivez votre bloc que s'il vous faut autre chose.

## 4. La datagen

### Les modèles : `PikoEnergyModels`

À appeler depuis le `registerStatesAndModels` du `BlockStateProvider` de l'addon :

| Méthode | Modèles produits | Textures |
|---|---|---|
| `cable(provider, block, texture, poweredTexture)` | `<id>_core`, `<id>_arm`, `<id>_core_on`, `<id>_arm_on` et l'objet `<id>` | le câble éteint et allumé |
| `battery(provider, block, name, front, side, sideEmpty)` | `name`, `name_full` (l'objet) et `name_gauge_1` à `name_gauge_5` | l'avant, la fenêtre pleine (et les barres), la fenêtre vide |
| `solarPanel(provider, block, name, top)` | `name` (bloc et objet) | le dessus ; les flancs et le cadre sont ceux de Piko |
| `pipe(provider, block, name, texture, radius)` | `name_core`, `name_arm`, `name_flange` et l'objet `name` | le verre du tuyau ; la bride est celle de Piko |

- `<id>` est le chemin de l'identifiant du bloc.
- `radius` est la demi-épaisseur du tube en pixels : 4 pour un tuyau d'objets, 3 pour un tuyau de liquide ou de gaz.
- Les modèles parents sont ceux de Piko (`piko:block/cable_core`, `piko:block/template/battery`, `piko:block/template/solar_panel`...).
  La datagen de l'addon doit connaître les ressources de Piko : ajoutez `--existing-mod piko` à ses arguments.

### Le butin : `PikoEnergyLoot`

```java
add(MyBlocks.QUANTUM_BATTERY.get(), PikoEnergyLoot.battery(MyBlocks.QUANTUM_BATTERY.get()));
```

La batterie se lâche elle-même et garde son énergie et le réglage de ses faces (`PikoComponents.ENERGY` et
`PikoComponents.ENERGY_FACES`). Sans cette table, une batterie cassée ne donne rien.

### L'étiquette pioche

Les propriétés par défaut des batteries et des panneaux solaires sont celles des machines de Piko (`PikoMachines.properties()`) : il
faut le bon outil pour qu'ils lâchent quelque chose. Sans lui, la table de butin n'est même pas lue. Ajoutez chaque batterie et
chaque panneau à `minecraft:mineable/pickaxe`, comme Piko le fait pour les siens (les câbles et les tuyaux aussi, pour qu'ils se
cassent vite à la pioche) :

```java
// BlockTagsProvider de l'addon
tag(BlockTags.MINEABLE_WITH_PICKAXE).add(MyBlocks.QUANTUM_BATTERY.get(), MyBlocks.QUANTUM_CABLE.get());
```

## 5. Exemple complet : un câble quantique à 20 M FE/t et sa batterie

```java
public final class MyTiers {
    public static final DeferredRegister<CableTier> CABLES = DeferredRegister.create(PikoRegistries.CABLE_TIER_KEY, MODID);
    public static final DeferredHolder<CableTier, CableTier> QUANTUM_CABLE = CABLES.register("quantum", () -> new CableTier(20_000_000));

    public static final DeferredRegister<BatteryTier> BATTERIES = DeferredRegister.create(PikoRegistries.BATTERY_TIER_KEY, MODID);
    // 1 milliard de FE, 2 M FE/t (capacité / 500, comme les batteries de Piko)
    public static final DeferredHolder<BatteryTier, BatteryTier> QUANTUM_BATTERY = BATTERIES.register("quantum",
            () -> BatteryTier.of(1_000_000_000));
}

public final class MyBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredBlock<Block> QUANTUM_CABLE = BLOCKS.register("quantum_cable",
            () -> PikoEnergyBlocks.cable(MyTiers.QUANTUM_CABLE));
    public static final DeferredBlock<Block> QUANTUM_BATTERY = BLOCKS.register("quantum_battery",
            () -> PikoEnergyBlocks.battery(MyTiers.QUANTUM_BATTERY, PikoMachines.properties().lightLevel(state -> 8)));

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredItem<BlockItem> QUANTUM_CABLE_ITEM = ITEMS.registerSimpleBlockItem(QUANTUM_CABLE);
    // une batterie pleine ne s'empile pas avec une vide
    public static final DeferredItem<BlockItem> QUANTUM_BATTERY_ITEM = ITEMS.registerSimpleBlockItem(QUANTUM_BATTERY,
            new Item.Properties().stacksTo(1));
}
```

Dans le constructeur du mod :

```java
MyTiers.CABLES.register(modBus);
MyTiers.BATTERIES.register(modBus);
MyBlocks.BLOCKS.register(modBus);
MyBlocks.ITEMS.register(modBus);
```

Dans la datagen :

```java
// BlockStateProvider
PikoEnergyModels.cable(this, MyBlocks.QUANTUM_CABLE.get(), modLoc("block/quantum_cable"), modLoc("block/quantum_cable_on"));
PikoEnergyModels.battery(this, MyBlocks.QUANTUM_BATTERY.get(), "quantum_battery", modLoc("block/quantum_battery_front"),
        modLoc("block/quantum_battery_side"), modLoc("block/quantum_battery_side_empty"));

// BlockLootSubProvider
add(MyBlocks.QUANTUM_CABLE.get(), createSingleItemTable(MyBlocks.QUANTUM_CABLE.get()));
add(MyBlocks.QUANTUM_BATTERY.get(), PikoEnergyLoot.battery(MyBlocks.QUANTUM_BATTERY.get()));

// BlockTagsProvider : sans la pioche, la batterie minee ne lache rien
tag(BlockTags.MINEABLE_WITH_PICKAXE).add(MyBlocks.QUANTUM_BATTERY.get(), MyBlocks.QUANTUM_CABLE.get());
```

Textures à fournir dans `assets/<modid>/textures/block/` : `quantum_cable.png`, `quantum_cable_on.png`,
`quantum_battery_front.png`, `quantum_battery_side.png` et `quantum_battery_side_empty.png`.

## 6. Les pièges

- **Pas d'étiquette pioche, pas d'objet.** Une batterie ou un panneau absent de `minecraft:mineable/pickaxe` ne lâche rien, même
  miné à la pioche : le joueur perd le bloc et toute son énergie. Voir [l'étiquette pioche](#létiquette-pioche).
- **Le plus lent gagne.** Le débit d'un réseau de câbles est celui de son câble le plus lent. Un seul câble de cuivre au milieu de
  câbles quantiques ramène tout le réseau à 1 000 FE/t.
- **Les tuyaux de gaz et de liquide ne se joignent jamais.** Un tuyau à gaz ne se relie qu'aux tuyaux à gaz, et un tuyau de liquide
  qu'aux tuyaux de liquide, quel que soit leur palier. Un tuyau d'objets ne rejoint que les tuyaux d'objets.
- **La production solaire est relue à chaque tick.** `SolarTier.generation` peut venir d'une configuration ; elle ne doit pas être
  coûteuse. Une valeur négative compte pour 0.
- **Les textures de l'addon sont à fournir.** Seuls les modèles parents, les flancs du panneau, le cadre et la bride des tuyaux
  viennent de Piko. Une texture absente s'affiche en damier violet et noir.
- **Pas de palier sur un câble de données.** Le câble de données du réseau de stockage n'est pas un câble d'énergie : il n'a pas de
  palier, et un câble d'énergie ne s'y relie pas. Pour rejoindre le réseau de stockage, voir [le réseau](reseau.md).
- **Le palier n'existe pas encore à la création du bloc.** Passez le `DeferredHolder`, jamais `QUANTUM_CABLE.get()`.
