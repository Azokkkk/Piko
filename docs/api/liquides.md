# Les liquides et les gaz : la carte `piko:fluid_traits`

[← Sommaire de l'API](README.md)

Depuis le lot A4a (API 0.8.0), Piko lit les propriétés d'un liquide dans une **carte de données** NeoForge, `piko:fluid_traits`.
Elle se pose sur n'importe quel liquide : celui de Piko, celui d'un addon ou celui d'un autre mod. Un addon qui y pose son liquide
obtient, sans une ligne de code de plus :

- **un gaz** qui passe dans les tuyaux à gaz, les bonbonnes à gaz et la bonbonne portable, et que les réservoirs de liquide refusent ;
- **un métal** que la table de moulage coule en lingot ou en bloc ;
- **une jauge** à sa couleur et à son nom dans tous les écrans de Piko.

La classe est `fr.piko.api.fluid.FluidTraits`.

## 1. Les champs

| Champ | Type | Par défaut | Rôle |
|---|---|---|---|
| `color` | `"#RRGGBB"` ou `"#AARRGGBB"` | obligatoire | La couleur de la jauge. Sans alpha, le liquide est opaque. |
| `celsius` | entier | `0` | La température de fonte, en degrés Celsius. |
| `molten` | booléen | `false` | Un métal en fusion. |
| `gas` | booléen | `false` | Un gaz : tuyaux et bonbonnes à gaz seulement. |
| `ingot` | identifiant d'objet | aucun | Ce que la table de moulage coule avec le moule à lingot (144 mB), sans recette `piko:casting`. |
| `block` | identifiant d'objet | aucun | Ce qu'elle coule avec le moule à bloc (1 296 mB). |

La forge lit `celsius` comme température de fonte du liquide (voir [La forge, le moulage et le distillateur](forge.md)). `molten`
n'est pas encore lu par Piko : posez-le, il servira.

## 2. Poser la carte

### En JSON, dans le datapack de l'addon

Le fichier porte le nom de la carte, quel que soit l'espace de noms des liquides : `data/piko/data_maps/fluid/fluid_traits.json`.
NeoForge fusionne les fichiers de tous les mods, donc celui de l'addon ne remplace pas celui de Piko.

```json
{
  "values": {
    "pikofarm:nutrient_gas": {
      "color": "#FF7FE08A",
      "gas": true
    },
    "pikofarm:molten_chlorophyte": {
      "color": "#FF3FBF5A",
      "celsius": 1300,
      "molten": true,
      "ingot": "pikofarm:chlorophyte_ingot",
      "block": "pikofarm:chlorophyte_block"
    }
  }
}
```

### Par la datagen

```java
public class PikoFarmFluidTraits extends DataMapProvider {
    public PikoFarmFluidTraits(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        builder(FluidTraits.FLUID_TRAITS)
                // le gaz nutritif : il passe dans les tuyaux a gaz de Piko
                .add(PikoFarmFluids.NUTRIENT_GAS.getId(), new FluidTraits(0xFF7FE08A, 0, false, true, Optional.empty(), Optional.empty()), false)
                // la chlorophyte en fusion : la table de moulage de Piko en coule des lingots
                .add(PikoFarmFluids.MOLTEN_CHLOROPHYTE.getId(), new FluidTraits(0xFF3FBF5A, 1300, true, false,
                        Optional.of(PikoFarmItems.CHLOROPHYTE_INGOT.get()), Optional.of(PikoFarmItems.CHLOROPHYTE_BLOCK.get())), false);
    }
}
```

Ajoutez-le côté serveur dans `GatherDataEvent` : `generator.addProvider(event.includeServer(), new PikoFarmFluidTraits(output, lookup));`.

## 3. Lire la carte

| Méthode | Rôle |
|---|---|
| `FluidTraits.of(Fluid)` | Les caractéristiques du liquide, ou `null` s'il n'en a pas. Un liquide qui coule est lu comme sa source. |
| `FluidTraits.source(Fluid)` | La source d'un liquide qui coule, ou le liquide lui-même. |
| `FluidTraits.FLUID_TRAITS` | La carte elle-même, pour `DataMapProvider` ou `holder.getData(...)`. |
| `FluidTraits.CODEC`, `COLOR_CODEC` | Le format JSON, et celui de la couleur seule. |

La carte est synchronisée avec les clients : un écran peut lire `FluidTraits.of` côté client, une fois le joueur connecté.

## 4. Les jauges

Les valeurs d'écran d'un liquide (`FLUID_KIND`, `FLUID2_KIND`, `FLUID3_KIND`) transmettent maintenant **le numéro du liquide dans
le registre `minecraft:fluid`, plus 1**, et 0 pour le vide. Avant A4a, c'était le rang dans l'énumération de Piko. Le registre est
synchronisé, donc le client relit le même liquide, même celui d'un addon.

Dans les écrans de Piko, la couleur vient de `color`, sinon de la teinte du liquide côté client, et le nom vient de la description
du type de liquide (`FluidType#getDescription`).

Un écran d'addon (voir [Les écrans de machine](ecrans.md)) code son liquide de la même façon, avec `fr.piko.api.menu.FluidKind` :

```java
// cote serveur, dans GuiValueSource#guiValue du bloc-entite
if (value.is(PikoFarmGuiValues.NUTRIENT_KIND.getKey())) return FluidKind.encode(nutrients.getFluid().getFluid());

// cote client, dans l'ecran
Fluid fluid = FluidKind.decode(menu.value(PikoFarmGuiValues.NUTRIENT_KIND));
PikoGui.fluidGauge(g, leftPos + 140, topPos + 17, 16, 52, new FluidStack(fluid, 1), amount, capacity);
```


## 5. Les liquides de Piko

Les 29 liquides de Piko ont leur entrée, écrite par la datagen de Piko. Si un datapack retire l'une d'elles, Piko garde les
caractéristiques d'origine du liquide : une bonbonne d'hydrogène reste une bonbonne d'hydrogène.

Pour changer une entrée, une couleur par exemple, un datapack placé **au-dessus** de Piko la réécrit simplement dans son propre
`fluid_traits.json` : le pack le plus haut gagne, entrée par entrée.

Attention : `FluidTraits.of` ne lit que la carte. Sans entrée, il rend `null`, même pour un liquide de Piko que Piko continue de
traiter avec ses caractéristiques d'origine.

## Pièges

- **Poser la carte sur le liquide qui coule** (`flowing_…`) : l'entrée est ignorée. Piko lit toujours la source.
- **Une seule entrée fausse fait tomber tout le fichier.** NeoForge lit `fluid_traits.json` d'un bloc : si une entrée n'a pas de
  `color`, ou une couleur mal écrite (`"#12345"`, `"vert"`), **tout le fichier de votre pack** est refusé, avec une erreur au
  journal. Tous vos liquides perdent alors leurs caractéristiques : vos gaz ne passent plus dans les bonbonnes, vos métaux ne se
  moulent plus. Et comme le chemin du fichier est imposé, vous ne pouvez pas répartir vos entrées dans plusieurs fichiers. Relisez
  la datagen, ou testez le pack, avant de publier.
- **Un `ingot` ou un `block` inconnu** (l'objet d'un mod absent) **ou `minecraft:air`** : le champ est ignoré, sans faire tomber
  l'entrée. Le liquide garde ses autres caractéristiques, mais ne se moule pas avec ce moule. Pour un objet d'un autre mod, ajoutez
  à l'entrée une condition `neoforge:conditions` (`neoforge:mod_loaded`).
- **Un `"replace": true` en tête du fichier** : il efface les entrées de tous les packs en dessous, celles des autres addons
  comprises. Leurs gaz cessent alors d'être des gaz. Ne l'employez pas pour changer une seule entrée.
- **Un gaz avec un seau ou un bloc** : Piko ne l'empêche pas, mais le seau videra un gaz dans le monde. Les gaz de Piko n'ont ni
  l'un ni l'autre.
- **Compter sur la carte pour fondre** : la carte dit à quelle température un liquide se forme, pas quels objets fondent en lui. La
  fonte d'un métal d'addon demande une recette `piko:melting` (voir [La forge](forge.md)).
