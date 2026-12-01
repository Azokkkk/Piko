# L'autocraft : adaptateurs de machine et motifs d'addon

Depuis le lot A3c (API 0.7.0), un addon peut agir de deux façons sur l'autocraft de Piko, c'est-à-dire les fournisseurs de motifs,
les processeurs et les tâches de fabrication :

- **dire quelles cases de sa machine l'autocraft utilise**, avec un adaptateur de machine (`piko:machine_adapter`) ;
- **ajouter ses propres objets motifs**, avec un type de motif (`piko:pattern_type`) et un objet `PatternItem`.

Les deux ensembles sont `fr.piko.api.autocraft` (ce qui est décrit ici) et `fr.piko.api.storage` (le réseau, voir
[Le réseau de stockage](reseau.md)).

## Rappel : comment le fournisseur sert une machine

- Un fournisseur de motifs tient des motifs de traitement : « 2 minerais de fer → 2 fers bruts », par exemple.
- Quand une tâche a besoin de cette sortie, il pousse les entrées dans la machine collée à sa face, et attend que les sorties
  reviennent. Elles reviennent par un tuyau, par un import, ou parce qu'il les tire lui-même.
- Sans rien de plus, il prend les **capacités** de la machine (`Capabilities.ItemHandler.BLOCK` et `FluidHandler.BLOCK`), sur la face
  qui le touche.

Le synthétiseur de PikoFarmAddon n'a donc besoin de rien. Il est servi par ses capacités, comme un four :

```java
// dans l'evenement RegisterCapabilitiesEvent de l'addon
event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoFarmBlockEntities.SYNTHESIZER.get(),
        (synthesizer, side) -> synthesizer.automationItems(side));
```

Un motif de traitement « matière + catalyseur → ressource » le fait alors tourner.

## 1. Les adaptateurs de machine

Un adaptateur sert une machine qui n'ouvre pas les mêmes cases à l'autocraft qu'aux tuyaux. Par exemple :
- une machine dont la case de catalyseur ne doit recevoir que les motifs ;
- un bloc dont les cases vivent dans un autre bloc ;
- les machines de Mekanism, servies par toutes leurs faces selon leurs réglages. Piko les sert par son propre adaptateur,
  `piko:mekanism`.

| Classe | Rôle |
|---|---|
| `MachineAdapter` | L'entrée du registre : `access(level, pos, touched)` rend les cases du bloc, ou `null` s'il ne le sert pas. `priority()` vaut 0 par défaut. |
| `MachineAccess` | Le record des cases : `items` (`IItemHandler`), `fluids` (`IFluidHandler`) et `chemicals` (`ChemicalPort`), chacune pouvant être `null`. |
| `ChemicalPort` | Les produits chimiques de Mekanism d'une machine, par identifiant : `insert`, `extract` et `holds`. Sans Mekanism, personne n'en rend. |

**Comment Piko choisit :**
1. Les adaptateurs sont essayés par `priority()` décroissante, puis par identifiant (`a:x` avant `b:x`).
2. Le premier qui rend un accès non vide gagne.
3. Une case `items` ou `fluids` qu'il laisse à `null` est prise sur les capacités du bloc, comme sans adaptateur. Les produits
   chimiques ne viennent que d'un adaptateur.
4. Si aucun adaptateur ne répond, et que le bloc n'a pas de capacité, ce n'est pas une machine. La tâche dit alors « aucune machine ».

### Exemple : n'ouvrir que la case de matière

```java
public final class PikoFarmAdapters {
    public static final DeferredRegister<MachineAdapter> ADAPTERS =
            DeferredRegister.create(PikoRegistries.MACHINE_ADAPTER_KEY, PikoFarm.MOD_ID);

    // l'autocraft ne voit que la case de matiere et la sortie du synthetiseur : le catalyseur reste au joueur
    public static final DeferredHolder<MachineAdapter, MachineAdapter> SYNTHESIZER = ADAPTERS.register("synthesizer",
            () -> (level, pos, touched) -> level.getBlockEntity(pos) instanceof SynthesizerBlockEntity synthesizer
                    ? new MachineAccess(synthesizer.matterAndOutput(), null, null)
                    : null);
}
```

Inscrivez le registre dans le constructeur du mod : `PikoFarmAdapters.ADAPTERS.register(modBus);`.

## 2. Les motifs d'addon

Un addon peut avoir son propre objet motif : un motif de synthèse dont l'écran choisit l'ADN, par exemple. Piko le lit **comme un
motif de traitement**. Il le sert depuis un fournisseur, le montre dans le terminal d'accès aux motifs et le planifie.

| Classe | Rôle |
|---|---|
| `PatternType` | L'entrée du registre `piko:pattern_type`. Elle donne au type son identité et son nom, avec la clé `pattern_type.<espace>.<chemin>` (`PatternType.name(id)`). |
| `PikoPattern` | Un motif : `type()`, `inputs()` et `outputs()`, des listes de `PatternStack`. La première sortie est la sortie principale. |
| `PatternStack` | Une case : `Item(template, count)`, `Fluid(template, amount)` en mB, ou `Chemical(id, amount)` en mB. La quantité de la pile modèle ne compte pas. |
| `PatternItem` | Posé sur l'`Item` de l'objet motif : `pattern(stack)` rend le motif qu'il porte, ou `null` (un motif vierge). |

**Les limites d'un motif de traitement s'appliquent.** Un motif qui en sort n'est pas lu du tout : Piko ne le coupe pas en silence,
il ferait autre chose que ce que l'addon a dit. Il n'est pas lu dans ces cas :
- plus de 9 entrées, ou plus de 3 sorties ;
- au-delà de 64 piles d'un objet, ou de 64 000 mB d'un liquide ou d'un produit chimique ;
- une quantité de 0 ou moins, ou une pile vide ;
- aucune sortie ;
- un type qui n'est pas enregistré ;
- une liste ou une case `null` ;
- une exception levée par l'addon. Un avertissement est écrit au journal, une fois par classe de motif ou d'objet.

### Exemple : le motif de synthèse

```java
public final class PikoFarmPatterns {
    public static final DeferredRegister<PatternType> TYPES = DeferredRegister.create(PikoRegistries.PATTERN_TYPE_KEY, PikoFarm.MOD_ID);
    public static final DeferredHolder<PatternType, PatternType> SYNTHESIS = TYPES.register("synthesis", PatternType::new);
}

public class SynthesisPatternItem extends Item implements PatternItem {
    public SynthesisPatternItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    @Nullable
    public PikoPattern pattern(ItemStack stack) {
        SynthesisRecipe recipe = stack.get(PikoFarmComponents.SYNTHESIS.get()); // l'addon garde le motif dans ses composants
        if (recipe == null) {
            return null;
        }
        return new PikoPattern() {
            @Override
            public PatternType type() {
                return PikoFarmPatterns.SYNTHESIS.get();
            }

            @Override
            public List<PatternStack> inputs() {
                return List.of(new PatternStack.Item(recipe.matter(), recipe.matterCount()),
                        new PatternStack.Item(recipe.catalyst(), 1));
            }

            @Override
            public List<PatternStack> outputs() {
                return List.of(new PatternStack.Item(recipe.result(), recipe.resultCount()));
            }
        };
    }
}
```

Fournissez le nom du type dans vos textes : `pattern_type.pikofarm.synthesis`, en français et en anglais (voir
[Les textes en deux langues](textes.md)).

### Ce que la sauvegarde garde

Une tâche lancée sur un motif d'addon garde **le motif de traitement** que Piko en a tiré, pas l'objet de l'addon. Si l'addon est
retiré pendant une tâche, la tâche se relit et finit avec ce qu'elle a déjà, et rien ne se perd. L'objet motif, lui, disparaît avec
son mod : c'est Minecraft qui retire les objets d'un mod absent.

## Pièges

- **Un adaptateur avec un état** : il est appelé à chaque envoi, sur le fil du serveur. Ne gardez rien entre deux appels ; relisez
  le bloc-entité.
- **Rendre les cases d'un bloc non chargé** : vérifiez `level.isLoaded(pos)` si l'adaptateur lit un autre bloc que `pos`.
- **Un accès vide pour dire « pas moi »** : c'est permis, l'adaptateur suivant est essayé. Mais ne rendez pas un accès vide pour
  cacher une machine. Rendez `null`, et les capacités du bloc servent.
- **Une priorité trop haute** : elle passe avant Mekanism (`piko:mekanism`, priorité 0). Gardez 0 sauf besoin précis.
- **Un motif qui change selon le monde** : `pattern(stack)` est appelé souvent, des deux côtés. Il ne doit dépendre que de la pile.
- **Compter sur l'identité de l'objet** : le fournisseur compare les motifs par leur contenu. Deux objets qui portent le même motif
  servent la même étape.
- **Attendre une exécution à soi** : un motif d'addon se joue comme un traitement, avec ses entrées poussées et ses sorties
  attendues. Une exécution propre à un type n'existe pas encore.
