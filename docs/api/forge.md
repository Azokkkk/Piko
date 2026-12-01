# La forge, la table de moulage et le distillateur : leurs recettes en datapack

[← Sommaire de l'API](README.md)

Depuis le lot A4b (API 0.9.0), la forge, la table de moulage et le distillateur de Piko lisent leurs recettes dans les datapacks,
avec quatre types de recettes. Un addon y ajoute les siennes sans une ligne de Java : un minerai qui fond, un alliage, un lingot
coulé dans la table ou un gaz distillé.

| Type | Machine | Classe |
|---|---|---|
| `piko:melting` | La forge : un objet fond en un liquide. | `fr.piko.api.forge.MeltingRecipe` |
| `piko:forge_alloying` | La forge : des liquides en parts donnent un alliage. | `fr.piko.api.forge.AlloyRecipe` |
| `piko:casting` | La table de moulage : un moule et un liquide donnent un objet. | `fr.piko.api.forge.CastingRecipe` |
| `piko:distilling` | Le distillateur : un objet et de l'eau donnent un liquide. | `fr.piko.api.forge.DistillingRecipe` |

Les types et les sérialiseurs sont dans `fr.piko.api.forge.ForgeRecipeTypes` (`MELTING`, `FORGE_ALLOYING`, `CASTING`,
`DISTILLING`, et les `*_SERIALIZER`). Les recettes de Piko sont dans `data/piko/recipe/melting/`, `forge_alloying/`, `casting/` et
`distilling/` : un datapack peut les remplacer, une par une, sous le même identifiant.

Les quatre types s'affichent dans JEI, ceux des addons compris, sur les pages de Piko.

## 1. La fonte : `piko:melting`

```json
{
  "type": "piko:melting",
  "input": { "tag": "c:ingots/chlorophyte" },
  "result": { "id": "pikofarm:molten_chlorophyte", "amount": 144 }
}
```

| Champ | Rôle |
|---|---|
| `input` | L'ingrédient : un objet (`"item"`) ou une étiquette (`"tag"`). La forge en fond un à la fois par case. |
| `result` | Le liquide produit et sa quantité en mB. |

**La température de fonte n'est pas dans la recette** : c'est le `celsius` du liquide produit, dans la carte `piko:fluid_traits`
(voir [Les liquides et les gaz](liquides.md)). La forge fond l'objet dès qu'elle atteint cette température, et d'autant plus vite
qu'elle la dépasse. Un liquide sans caractéristiques fond à 0 °C, donc toujours.

Les quantités de Piko servent de repère : pépite 16 mB, lingot, poudre ou éclat 144 mB, brut 216 mB, minerai 288 mB, bloc
1 296 mB.

## 2. L'alliage : `piko:forge_alloying`

```json
{
  "type": "piko:forge_alloying",
  "inputs": [
    { "id": "pikofarm:molten_chlorophyte", "amount": 3 },
    { "id": "piko:molten_steel", "amount": 1 }
  ],
  "result": { "id": "pikofarm:molten_verdant_steel", "amount": 4 },
  "celsius": 1600,
  "plasma": 0
}
```

| Champ | Rôle |
|---|---|
| `inputs` | De 1 à 9 liquides. **Les quantités sont des parts**, pas des mB : 3 parts de chlorophyte et 1 d'acier. |
| `result` | L'alliage et sa part : 4 parts d'alliage pour les 4 parts d'entrée. |
| `celsius` | La température à partir de laquelle l'alliage se forme. |
| `plasma` | Facultatif, 0 par défaut. Les mB de plasma stellaire consommés par 144 mB d'alliage produits. Avec `plasma` > 0, l'alliage ne se forme pas sans plasma dans la forge. |

La forge prend ses liquides dans les proportions de la recette, et seulement dans ces proportions : avec 300 mB de chlorophyte et
50 mB d'acier, elle forme 200 mB d'alliage et garde 150 mB de chlorophyte.

## 3. Le moulage : `piko:casting`

```json
{
  "type": "piko:casting",
  "mold": { "item": "piko:ingot_mold" },
  "fluid": { "id": "pikofarm:molten_chlorophyte", "amount": 144 },
  "result": { "id": "pikofarm:chlorophyte_ingot" }
}
```

| Champ | Rôle |
|---|---|
| `mold` | Le moule posé dans la table. Seuls les moules de Piko y entrent : `piko:ingot_mold` et `piko:block_mold`. Le moule est gardé. |
| `fluid` | Le liquide versé. **Sa quantité est le coût du moulage**, 1 296 mB au plus (`CastingRecipe.MAX_COST`, la contenance de la table). |
| `result` | L'objet coulé, après 3 secondes de refroidissement. |

La table ne prend que ce que le moule coule : elle refuse un liquide sans moulage, et n'en prend pas plus que le coût.

**Sans recette**, la table coule encore le `ingot` (144 mB, moule à lingot) ou le `block` (1 296 mB, moule à bloc) de la carte
`piko:fluid_traits`. Une recette ne sert donc que pour un autre coût, ou un autre objet, que ceux de la carte.

## 4. La distillation : `piko:distilling`

```json
{
  "type": "piko:distilling",
  "input": { "item": "pikofarm:nutrient_pellet" },
  "water": 250,
  "result": { "id": "pikofarm:nutrient_gas", "amount": 500 }
}
```

| Champ | Rôle |
|---|---|
| `input` | L'objet consommé, un par distillation. La case d'entrée n'accepte que les objets qui ont une recette. |
| `water` | Les mB d'eau consommés (réservoir de 4 000 mB). |
| `result` | Le liquide ou le gaz produit (réservoir de sortie de 4 000 mB). |

Une distillation dure 100 ticks à 40 FE/t, raccourcie par les cartes de vitesse comme pour les autres machines.

## 5. Par la datagen

Les quatre classes sont des `Recipe` ordinaires : la datagen d'un addon les écrit avec son `RecipeOutput`.

```java
@Override
protected void buildRecipes(RecipeOutput out) {
    // la chlorophyte fond en 144 mB ; sa temperature vient de piko:fluid_traits
    out.accept(PikoFarm.id("melting/chlorophyte_ingot"), new MeltingRecipe(Ingredient.of(PikoFarmTags.INGOTS_CHLOROPHYTE),
            new FluidStack(PikoFarmFluids.MOLTEN_CHLOROPHYTE.get(), 144)), null);
    // 3 parts de chlorophyte et 1 d'acier donnent 4 parts d'acier verdoyant, a 1 600 degres, sans plasma
    out.accept(PikoFarm.id("forge_alloying/verdant_steel"), new AlloyRecipe(
            List.of(new FluidStack(PikoFarmFluids.MOLTEN_CHLOROPHYTE.get(), 3), new FluidStack(steel, 1)),
            new FluidStack(PikoFarmFluids.MOLTEN_VERDANT_STEEL.get(), 4), 1600, 0), null);
    // le gaz nutritif : une pastille et 250 mB d'eau
    out.accept(PikoFarm.id("distilling/nutrient_gas"), new DistillingRecipe(Ingredient.of(PikoFarmItems.NUTRIENT_PELLET.get()), 250,
            new FluidStack(PikoFarmFluids.NUTRIENT_GAS.get(), 500)), null);
}
```

L'acier fondu de Piko se lit par son identifiant : `BuiltInRegistries.FLUID.get(PikoApi.id("molten_steel"))`.

## 6. Lire les recettes

Les recettes sont dans le `RecipeManager` du niveau, comme toutes les recettes :

```java
List<RecipeHolder<AlloyRecipe>> alloys = level.getRecipeManager().getAllRecipesFor(ForgeRecipeTypes.FORGE_ALLOYING.get());
```

`AlloyRecipe.matches` rend toujours `false` : aucun objet ne déclenche un alliage, la forge les parcourt elle-même.
`CastingRecipe.matches(ItemStack mold, Fluid fluid)` dit si la recette coule ce liquide avec ce moule.

## 7. Les sources de chaleur : `piko:forge_heat_source`

Depuis le lot A5 (API 0.10.0), ce qui chauffe la forge est un registre Java, `piko:forge_heat_source`
(`fr.piko.api.forge.ForgeHeatSource`). Il a deux formes :

```java
// un bloc du sol de la forge, sous l'interieur
record Block(Supplier<? extends Block> block, BlockHeater heater)
// un liquide ou un gaz dans la forge, brule perTick mB par tick
record Fluid(Supplier<? extends Fluid> fluid, int perTick, int heaters, int celsius)
```

**Le calcul.** À chaque tick, la forge compte ses **chauffages**.

- Sans chauffage, elle refroidit.
- Avec au moins un chauffage, elle vise `min(2400, 600 + 400 × chauffages)` degrés, plus les degrés des liquides qui attisent.

**L'ordre de lecture.** La forge lit les sources en deux passes, chacune dans l'ordre des identifiants :

1. D'abord les blocs du sol. Ensuite, les liquides qui chauffent seuls (`heaters > 0`) : chacun brûle `perTick` mB s'il en reste
   assez, et compte pour `heaters` chauffages.
2. Puis, s'il y a au moins un chauffage, les liquides qui attisent (`heaters == 0`) : chacun brûle `perTick` mB et ajoute
   `celsius` degrés. Sans chauffage, ils ne brûlent pas et restent dans la forge.

**Le sol.** Il accepte tout bloc qui a une source de bloc. Il en faut au moins un pour que la forge se forme. Les autres cases
restent en briques réfractaires.

**Le bloc chauffant.** Son `BlockHeater` rend le nombre de chauffages que le bloc vaut ce tick, 0 s'il est éteint. Il est
appelé une fois par tick de la forge : c'est à lui de payer son énergie et de montrer s'il est allumé.

Les sources de Piko sont sous les clés de `PikoForgeHeatSources` :

| Clé | Forme | Valeur |
|---|---|---|
| `INDUCTION_HEATER` | bloc | 1 chauffage s'il a 100 FE ce tick |
| `HYDROGEN` | liquide | 4 mB/t, 1 chauffage |
| `STELLAR_PLASMA` | liquide | 1 mB/t, +800 degrés |
| `OXYGEN` | liquide | 2 mB/t, +300 degrés |

```java
public static final DeferredRegister<ForgeHeatSource> HEAT = DeferredRegister.create(PikoRegistries.FORGE_HEAT_SOURCE_KEY, MODID);
// un bloc de magma enrichi : deux chauffages, sans energie
public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> MAGMA_CORE = HEAT.register("magma_core",
        () -> new ForgeHeatSource.Block(MyBlocks.MAGMA_CORE, (level, pos) -> 2));
// un gaz qui attise : 1 mB/t, +150 degres, seulement dans une forge deja chauffee
public static final DeferredHolder<ForgeHeatSource, ForgeHeatSource> FLUORINE = HEAT.register("fluorine",
        () -> new ForgeHeatSource.Fluid(MyFluids.FLUORINE, 1, 0, 150));
```

Un liquide `Fluid` doit valoir des chauffages ou des degrés, et brûler au moins 1 mB par tick : sinon le registre refuse la source.
Pour qu'un gaz reste dans la forge sans sortir par les drains, déclarez-le gaz dans `piko:fluid_traits` (voir
[Les liquides et les gaz](liquides.md)).

## Pièges

- **Deux recettes pour le même objet** : quand plusieurs fontes, moulages ou distillations conviennent, **la première par
  identifiant** gagne, partout : dans la machine comme dans JEI, qui ne montre l'objet que sur la page de la recette gagnante.
  L'identifiant est comparé en entier, espace de noms compris. Un espace de noms qui vient après `piko` (`pikofarm`, `zoo`) perd
  donc contre Piko : une recette `pikofarm:melting/iron` pour le lingot de fer, déjà couvert par `piko:melting/ingots_iron`, ne
  servira jamais. Un espace de noms qui vient avant (`create`, `kubejs`, `mekanism`) gagne au contraire, sans prévenir. Pour
  changer une recette de Piko, réécrivez-la sous **son** identifiant (`data/piko/recipe/melting/ingots_iron.json`).
- **Des mB au lieu de parts dans un alliage** : avec `"amount": 144` sur chaque entrée, la proportion reste juste, mais l'alliage ne
  se forme que par paquets de 144 mB de chaque liquide : un reste plus petit ne s'allie jamais. Et la forge allie jusqu'à 8 paquets
  par tick, donc près de 144 fois plus vite que prévu. Écrivez les plus petites proportions entières.
- **Le même liquide deux fois dans un alliage** : la recette est refusée au chargement. Additionnez ses parts en une seule entrée.
- **Un autre moule que ceux de Piko** : la case de la table le refuse, la recette ne sert jamais.
- **Un moulage de plus de 1 296 mB** : la recette est refusée au chargement, avec une erreur au journal.
- **Oublier la température** : sans entrée `piko:fluid_traits` pour le liquide produit, la fonte se fait à 0 °C, donc dans une forge
  froide. Posez le `celsius` du liquide.
- **Une source de chaleur qui ne paie rien** : un `BlockHeater` qui rend toujours 2 chauffe sans énergie. Faites-lui payer son
  tick (énergie, combustible), comme le chauffage à induction.
- **Deux sources pour le même bloc** : la première par identifiant gagne, l'autre ne sert jamais.
- **Une recette d'un mod absent** : ajoutez la condition `neoforge:conditions` (`neoforge:mod_loaded`) à la recette, sinon elle est
  refusée au chargement.
- **Un rappel qui lève une exception** ne fait pas planter le serveur : Piko l'écrit une fois au journal et compte 0 chauffage pour ce bloc ([les erreurs d'un addon](erreurs.md)).
