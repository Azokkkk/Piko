# Les modules de machine

[← Sommaire de l'API](README.md)

Un module est un bloc posé contre une machine pour la compléter, comme dans Oritech. Le lot A2b fournit la **mécanique** :
- le registre `piko:machine_module` ;
- l'interface `ModuleHost`, côté machine ;
- le bloc `MachineModuleBlock`, côté module ;
- l'algorithme de liaison `ModuleLinks`.

L'addon fournit les blocs et décide de leur effet. Le dessin des modules reliés, teints de la couleur de la famille de la machine,
arrive avec le lot A2c.

Tout se trouve dans `fr.piko.api.machine.module`.

## Les règles

- **N'importe quelle face.** Un module se pose contre la machine, ou contre une rallonge déjà reliée, sur n'importe quelle de ses
  six faces. Aucune position n'est marquée sur le modèle.
- **Jamais de tick.** La liaison se recalcule dans trois cas :
  - un voisin de la machine change ;
  - un voisin d'un module ou d'une rallonge change, et ce bloc prévient les machines qui l'atteignent ;
  - la machine se charge : une mise à jour de bloc est programmée une seule fois.

  Les liaisons ne sont pas sauvegardées.
- **La qualité.** Une machine relie au plus autant de modules que sa **qualité**, de 1 à 4. Pour une machine d'un seul bloc, c'est
  son palier : `MachineTier.quality()` vaut 1 pour la base, 2 pour l'avancé, 3 pour l'élite et 4 pour l'ultime.
- **Les rallonges.** Une rallonge est un module dont `extender` est vrai.
  - Elle porte la liaison plus loin : un module posé contre elle compte pour la machine.
  - Elle ajoute une place, sans en prendre une elle-même.
  - Une machine relie au plus autant de rallonges que sa qualité.
- **Le plafond par type.** Chaque type de module a son `maxPerHost` : par exemple, au plus un module de refroidissement par machine.
- **La compatibilité.** `hosts` est une étiquette de blocs. Un module qui en a une ne se relie qu'aux machines qui la portent. Sans
  étiquette, il se relie à toutes.
- **Les modules ne se chaînent pas.** Un module posé contre un autre module, et non contre la machine ou une rallonge, reste seul.
- **Le support** (depuis 0.19.0). Un bloc de module peut dire à quoi il est fixé : `MachineModuleBlock.support(state)` donne la
  face qui va du module vers le bloc contre lequel on l'a posé. S'il est fixé à une machine, ou à une rallonge fixée qui y mène, il
  ne se relie qu'à elle, même si une autre machine le touche : deux machines empilées avec une baie entre elles gardent chacune la
  leur. Le résultat ne dépend que des blocs et de leur état, jamais de l'ordre de pose. Par défaut, `support` rend `null`.
- **Les disputes.** Sans support, ou fixée à autre chose qu'une machine ou une rallonge, une position que deux machines atteignent
  ne se relie à aucune des deux. La règle est symétrique : le résultat ne dépend pas de l'ordre dans lequel on a posé les blocs.
- **L'ordre.** Quand il y a plus de modules que de places, la recherche se fait en largeur d'abord depuis la machine, faces dans
  l'ordre de `Direction.values()` (bas, haut, nord, sud, ouest, est). Les premiers trouvés sont reliés.
- **La borne.** Chaque recherche s'arrête après avoir visité `ModuleLinks.SEARCH_LIMIT` positions, soit 64, air compris. Une
  chaîne droite de rallonges est donc suivie sur une douzaine de blocs environ, et une ligne de 200 rallonges ne fait pas ramer le
  serveur.

## Référence

```java
// Un module : son plafond par machine, s'il est une rallonge, et les machines qui l'acceptent (vide = toutes)
public record MachineModule(int maxPerHost, boolean extender, Optional<TagKey<Block>> hosts) {
    public boolean accepts(BlockState host);
}

// Le bloc d'un module. LINKED est vrai tant qu'il est relie.
public abstract class MachineModuleBlock extends Block {
    public static final BooleanProperty LINKED;
    public abstract ResourceKey<MachineModule> module();
    public @Nullable Direction support(BlockState state);  // du module vers son support ; null par defaut
}

// Le bloc-entite d'une machine qui accepte des modules
public interface ModuleHost {
    int moduleQuality();                       // de 1 a 4
    ModuleLinks.Links modules();               // les modules relies, Links.NONE au depart
    void setModules(ModuleLinks.Links links);  // appele quand la liaison change
}

public final class ModuleLinks {
    public static final int SEARCH_LIMIT = 64;
    public record Links(List<BlockPos> extenders, List<BlockPos> modules, Map<ResourceKey<MachineModule>, Integer> counts) {
        public static final Links NONE;
        public int count(ResourceKey<MachineModule> type);
        public List<BlockPos> all();
    }
    public static Links scan(ModuleView view, BlockPos host);
    public static Set<BlockPos> hostsReaching(ModuleView view, BlockPos pos);  // toutes celles qui l'atteignent (a prevenir)
    public static Set<BlockPos> claimants(ModuleView view, BlockPos pos);      // celles qui peuvent le relier (support, sinon toutes)
    public static void refresh(Level level, BlockPos host);
    public static void unlinkAll(Level level, Links links);
}
```

`ModuleView` est la vue du monde que lit l'algorithme. `ModuleView.of(level)` lit le vrai monde. Un test peut lui donner une
simple `Map<BlockPos, ModuleView.Node>`, comme le font les tests de Piko.

## Exemple complet

Voici un module de refroidissement et une rallonge pour le synthétiseur de PikoFarmAddon.

```java
// 1. Les definitions
public static final DeferredRegister<MachineModule> MODULES = DeferredRegister.create(PikoRegistries.MACHINE_MODULE_KEY, "pikofarm");
public static final DeferredHolder<MachineModule, MachineModule> COOLING = MODULES.register("cooling",
        () -> new MachineModule(1, false, Optional.of(PikoFarmTags.Blocks.SYNTHESIZERS)));
public static final DeferredHolder<MachineModule, MachineModule> EXTENDER = MODULES.register("extender",
        () -> new MachineModule(4, true, Optional.empty()));

// 2. Les blocs
public class ModuleBlock extends MachineModuleBlock {
    private final ResourceKey<MachineModule> module;

    public ModuleBlock(ResourceKey<MachineModule> module, Properties properties) {
        super(properties);
        this.module = module;
    }

    @Override
    public ResourceKey<MachineModule> module() {
        return module;
    }
}

public static final DeferredBlock<ModuleBlock> COOLING_MODULE = BLOCKS.register("cooling_module",
        () -> new ModuleBlock(COOLING.getKey(), PikoMachines.properties()));

// 3. La machine : son bloc est un PikoEntityBlock (ou un OrientedMachineBlock), son bloc-entite un ModuleHost
public class SynthesizerBlockEntity extends PoweredBlockEntity implements ModuleHost {
    private ModuleLinks.Links modules = ModuleLinks.Links.NONE;

    @Override
    public int moduleQuality() {
        return Tierable.tierOf(getBlockState()).orElse(MachineTier.BASE).quality();
    }

    @Override
    public ModuleLinks.Links modules() {
        return modules;
    }

    @Override
    public void setModules(ModuleLinks.Links links) {
        modules = links;
        cooled = links.count(PikoFarmModules.COOLING.getKey()) > 0; // l'effet est celui que la machine lui donne
        setChanged();
    }
    // ...
}
```

La machine n'a rien d'autre à faire. Le `PikoEntityBlock` de l'API recalcule la liaison quand un voisin change, et le
`PikoBlockEntity` de l'API programme le premier calcul au chargement.

**L'aspect.** L'état `linked` du bloc de module vaut `true` tant qu'il est relié. Le modèle de l'addon s'en sert : un modèle
allumé pour `linked=true`, éteint pour `linked=false`.

**La couleur de la famille.** Les faces du modèle qui s'allument portent `"tintindex": 0`, et l'addon enregistre la teinte commune
côté client :

```java
@SubscribeEvent
static void blockColors(RegisterColorHandlersEvent.Block event) {
    ModuleColors.register(event, PikoFarmBlocks.COOLING_MODULE.get(), PikoFarmBlocks.EXTENDER.get());
}

@SubscribeEvent
static void itemColors(RegisterColorHandlersEvent.Item event) {
    ModuleColors.register(event, PikoFarmBlocks.COOLING_MODULE.get(), PikoFarmBlocks.EXTENDER.get());
}
```

La machine dit sa famille par `ModuleHost.moduleFamily()` :

```java
@Override
public Optional<ResourceKey<MachineFamily>> moduleFamily() {
    return Optional.of(PikoFarmFamilies.GENETICS.getKey());
}
```

| État du module | Teinte 0 (`ModuleTint`) |
|---|---|
| Seul (`linked=false`), ou en objet | Gris, `ModuleTint.UNLINKED` (`0x5A5F66`). |
| Relié à une machine qui a une famille | L'accent de la famille. |
| Relié à une machine sans famille | Le cyan de Piko, `ModuleTint.FALLBACK` (`0x3EC9D5`). |

La couleur se recalcule quand le tronçon du module se redessine, c'est-à-dire quand son état `linked` change.

## Pièges

- **Le bloc de la machine.** Les crochets de liaison sont dans `fr.piko.api.machine.PikoEntityBlock`. Une machine qui utilise
  son propre `BaseEntityBlock` doit appeler elle-même `ModuleLinks.refresh(level, pos)` dans `neighborChanged`, et
  `ModuleLinks.unlinkAll` dans `onRemove`.
- **Redéfinir `neighborChanged`, `tick` ou `onRemove`.** Il faut appeler `super`, sinon la liaison ne se fait plus.
- **Le palier change.** Le kit de palier pose le nouvel état avec une mise à jour des voisins : les modules et les rallonges qui
  touchent la machine le voient, et la liaison se refait avec la nouvelle qualité. Une machine qui change de palier autrement, sans
  prévenir ses voisins, programme une mise à jour de son bloc : `level.scheduleTick(worldPosition, state.getBlock(), 1)`.
- **Une machine de la fabrique.** `PikoMachines.processingMachine` donne une machine de Piko, qui n'accepte pas de modules.
- **Le côté client.** `refresh` ne fait rien chez le client. L'état `linked` lui parvient avec le bloc.
- **La teinte sans `tintindex`.** Une face sans `"tintindex": 0` n'est pas teinte : `ModuleColors` ne change que la teinte 0.
- **Changer de famille.** La couleur d'un module relié ne se redessine que si son état change. Une machine qui change de famille
  sans changer de bloc doit relancer `ModuleLinks.refresh`, ou faire redessiner ses modules.
- **Une machine de Piko.** Les machines de Piko gardent leurs cartes d'amélioration et n'acceptent pas de modules.
