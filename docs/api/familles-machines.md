# Les familles de machines

[← Sommaire de l'API](README.md)

Chaque machine de Piko appartient à une **famille**, qui lui donne sa couleur. Cette couleur se retrouve sur le liseré du bloc,
l'anneau du hublot, les lumières du dessus, la bande de palier, ainsi que le cadre et les jauges de son interface. Le registre
`piko:machine_family` contient ces familles et leurs couleurs.

En A1, le registre existe mais ne sert encore à rien en jeu. À partir du lot A2, une machine d'addon y choisit sa famille pour
s'habiller comme celles de Piko.

## `MachineFamily`

```java
public record MachineFamily(int accent, int light, int dark)
```

| Champ | Rôle |
|---|---|
| `accent` | La couleur principale : liseré, hublot, bande de palier, cadre et jauges. |
| `light` | Le ton clair, pour les reflets et les arêtes du haut. |
| `dark` | Le ton sombre, pour les ombres et les arêtes du bas. |

Les couleurs sont en **RGB sur 24 bits, sans alpha**, sous la forme `0xRRGGBB`. Une valeur négative ou au-delà de `0xFFFFFF`
lève `IllegalArgumentException`. Pour dessiner une couleur opaque, on ajoute soi-même l'alpha : `0xFF000000 | famille.accent()`.

## Les cinq familles de Piko

| Identifiant | Machines | accent | light | dark |
|---|---|---|---|---|
| `piko:transformation` | broyeur, purificateur, presse, assembleur de circuits, transmutateur, distillateur, station de modification, importateur | `0x3EC9D5` | `0x9CFFF5` | `0x1F5F6E` |
| `piko:heat` | four, fonderie, générateurs, turbine, chargeur, forge, table de moulage, exportateur | `0xF18716` | `0xFFB45A` | `0xA8400C` |
| `piko:chemistry` | pompe, électrolyseur, générateur à hydrogène, injecteur, dissolveur | `0x43C86D` | `0x8FE6A8` | `0x1F6E3A` |
| `piko:storage` | ordinateur central, lecteur, terminaux, postes de motifs, grappe, assembleur, mainteneur, interface d'inventaire | `0xA35CFF` | `0xD0A8FF` | `0x5A2AA0` |
| `piko:stellaria` | téléporteur, contrôleur de portail, autel d'imprégnation, accès d'énergie | `0xF8D04A` | `0xFFE99A` | `0x9C7A12` |

La palette vient de la refonte graphique de Piko.

## Utiliser une famille de Piko

```java
public static final DeferredHolder<MachineFamily, MachineFamily> CHIMIE =
        DeferredHolder.create(PikoRegistries.MACHINE_FAMILY_KEY, PikoApi.id("chemistry"));

// plus tard, une fois les registres remplis
int liseré = 0xFF000000 | CHIMIE.get().accent();
```

## Déclarer sa propre famille

Il vaut mieux reprendre une famille de Piko quand la machine en relève : une machine de chimie d'addon reste verte. Pour une
famille vraiment nouvelle :

```java
public static final DeferredRegister<MachineFamily> FAMILIES =
        DeferredRegister.create(PikoRegistries.MACHINE_FAMILY_KEY, MonAddon.MOD_ID);

// le magenta de PikoFarmAddon : clair et sombre derives de l'accent
public static final DeferredHolder<MachineFamily, MachineFamily> GENETIQUE =
        FAMILIES.register("genetics", () -> new MachineFamily(0xE24FA6, 0xF59BD0, 0x8A2462));
```

Pour qu'une famille d'addon reste lisible à côté de celles de Piko :

- un accent assez saturé, qui ressorte sur le corps gris-bleu des machines ;
- le ton clair environ 30 % plus lumineux que l'accent ;
- le ton sombre environ 40 % plus sombre que l'accent ;
- une teinte éloignée des cinq familles existantes.

## Pièges

- **Alpha dans la valeur.** Écrire `0xFFE24FA6` lève `IllegalArgumentException` : l'alpha s'ajoute au moment du dessin, pas
  dans la famille.
- **Lire trop tôt.** `GENETIQUE.get()` dans un initialiseur statique lève une erreur, parce que le registre n'est pas encore
  rempli.
