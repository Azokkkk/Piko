# Les cibles de l'astrolabe

[← Sommaire de l'API](README.md)

Depuis le lot A7d (API 0.15.0), un addon ajoute ses propres cibles à l'astrolabe : une structure que l'astrolabe cherche, et dont il
donne la direction et la distance. Le joueur fait tourner les cibles d'un clic droit accroupi.

Tout est dans le paquet `fr.piko.api.stellaria`.

## 1. Le registre

| Registre | Entrée | Piko y range |
|---|---|---|
| `piko:astrolabe_target` (`PikoRegistries.ASTROLABE_TARGETS`) | `AstrolabeTarget` | `piko:sanctuary` (le sanctuaire stellaire), puis `piko:abyss` (l'Abîme) |

Le registre est synchronisé avec les clients. Le clic accroupi suit l'ordre du registre : les cibles de Piko d'abord, puis celles
des addons dans leur ordre d'enregistrement, et après la dernière on revient au sanctuaire.

## 2. Une cible

Une `AstrolabeTarget` porte :

- sa **structure** (`ResourceKey<Structure>`), celle de votre datapack ou de Minecraft ;
- son **rayon de recherche**, en cases de placement de sa structure (au moins 1). La portée en blocs vaut ce rayon fois l'écart
  (`spacing`) du `structure_set` de la structure ;
- sa **dimension** (`ResourceKey<Level>`), ou `null` pour toutes les dimensions ;
- son **point** (`AstrolabeAim`) : à partir de la position que donne la recherche, le point que l'astrolabe montre.

```java
public static final ResourceKey<Level> STELLARIA = ResourceKey.create(Registries.DIMENSION, PikoApi.id("stellaria"));

public static final DeferredRegister<AstrolabeTarget> TARGETS =
        DeferredRegister.create(PikoRegistries.ASTROLABE_TARGET_KEY, MonAddon.MOD_ID);

public static final DeferredHolder<AstrolabeTarget, AstrolabeTarget> TOUR = TARGETS.register("tour",
        () -> new AstrolabeTarget(MesStructures.TOUR, 16, STELLARIA));

// dans le constructeur du mod
TARGETS.register(modBus);
```

Le constructeur à trois arguments prend `AstrolabeAim.NONE` : l'astrolabe montre la position trouvée telle quelle. Cette tour est
dans Stellaria, comme les cibles de Piko.

### Le point montré

La recherche de structure de Minecraft rend souvent un coin de la case, pas le cœur de la structure. `AstrolabeAim` corrige cela,
côté serveur, après une recherche réussie :

```java
new AstrolabeTarget(MesStructures.TOUR, 16, null, (level, located) -> located.offset(8, 0, 8));
```

L'Abîme de Piko s'en sert pour montrer son autel, qui peut s'écarter de 48 blocs du milieu de sa case.

### Le nom

La clé de texte est `astrolabe.<espace>.target.<chemin>` (`AstrolabeTarget.translationKey(id)`), ici `astrolabe.monaddon.target.tour`.
Elle entre dans des phrases comme « Cible : %s » ou « %s à 240 blocs, au nord ». Écrivez-la avec son article (« la tour »,
« the tower ») en français et en anglais avec votre `PikoLanguageProvider` ([les textes](textes.md)).

## 3. Ce que voit le joueur

- **Accroupi + clic droit** : la cible suivante du registre, sans délai de recharge.
- **Clic droit** : l'astrolabe cherche la cible la plus proche. Il attend ensuite deux secondes avant une nouvelle recherche.
- **Hors de la dimension de la cible**, il le dit (« Le ciel d'ici ne montre pas la tour ») et ne cherche pas. Pour une cible de
  Stellaria, le message reste celui de Piko : « L'astrolabe ne lit que le ciel de Stellaria ».
- **Sans structure à portée** (ou dans un monde créé sans structures), il le dit aussi.

## 4. La sauvegarde

Le composant `piko:astrolabe_target` est une chaîne. Celles de Piko s'écrivent sans espace de noms (`"abyss"`), comme avant le lot :
un monde peut revenir à un jar plus ancien sans rien perdre. Celles des addons s'écrivent en entier (`"monaddon:tour"`). Un
astrolabe sans composant vise le sanctuaire.

**Un addon retiré ne fait rien perdre.** L'astrolabe garde sa cible, et la réécrit sans changement. En attendant, son infobulle
dit « cible inconnue (monaddon) », un clic droit ne cherche rien, et un clic accroupi le remet sur le sanctuaire. Sa cible revient
quand l'addon revient, tant que le joueur ne l'a pas changée.

## 5. Les pièges

- **Une structure absente du monde.** Si la structure n'est pas dans le registre des structures du monde (datapack retiré), la
  recherche ne trouve rien, sans erreur.
- **Un grand rayon coûte cher.** La recherche parcourt les cases de placement une à une : gardez une portée de l'ordre de celle de
  Piko (environ 18 000 blocs). Le sanctuaire a un rayon de 24 cases de 48 tronçons, l'Abîme de 18 cases de 64.
- **`aim` est appelé côté serveur**, pendant le clic du joueur : gardez-le rapide.
- **Un rappel qui lève une exception** ne fait pas planter le serveur : Piko l'écrit une fois au journal et montre la position trouvée, telle quelle ([les erreurs d'un addon](erreurs.md)).
