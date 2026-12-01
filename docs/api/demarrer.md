# Démarrer un addon pour Piko

[← Sommaire de l'API](README.md)

## Les jars

La construction de Piko (`./gradlew build`) produit deux jars dans `build/libs/` :

| Jar | Contenu | Usage |
|---|---|---|
| `piko-<version>.jar` | Le mod complet, API comprise | À placer dans `mods/`, en développement comme en jeu |
| `piko-<version>-api.jar` | Les classes de `fr.piko.api` uniquement | Pour compiler l'addon |

Le jar `-api` n'est **pas** un mod : il n'a pas de `neoforge.mods.toml`. Il ne faut jamais le mettre dans `mods/`. Le script
d'installation de Piko l'ignore.

## La dépendance Gradle (ModDevGradle)

```groovy
dependencies {
    // compiler contre l'API seule : l'addon ne peut pas importer par erreur le reste de Piko
    compileOnly files("libs/piko-0.1.0-api.jar")
    // lancer le jeu de développement avec Piko complet
    runtimeOnly files("libs/piko-0.1.0.jar")
}
```

Piko embarque Ponder et Flywheel (jarJar). Ils n'ont pas besoin d'être ajoutés à l'addon.

## Le `neoforge.mods.toml` de l'addon

```toml
[[dependencies.monaddon]]
    modId="piko"
    type="required"
    versionRange="[0.21.0,)"
    ordering="AFTER"
    side="BOTH"
```

- **`ordering="AFTER"`** : l'addon se charge après Piko. Les registres de Piko existent alors déjà quand l'addon y inscrit son
  contenu.
- **`side="BOTH"`** : les registres de Piko sont synchronisés avec les clients (voir [les registres](registres.md)). Le joueur
  doit donc avoir l'addon, comme le serveur.

## Vérifier la version de l'API

`versionRange` porte sur la **version du mod** Piko, et non sur celle de l'API : FML ne sait pas comparer une autre valeur. La
version de l'API se lit au chargement, de deux façons :

```java
// 1. la constante, lue a l'execution : elle donne la version de l'API installee, pas celle de la compilation
String api = fr.piko.api.PikoApi.VERSION;

// 2. la propriete declaree par Piko dans son neoforge.mods.toml
String declaree = ModList.get().getModContainerById("piko")
        .map(c -> String.valueOf(c.getModInfo().getModProperties().get("apiVersion")))
        .orElse("absente");
```

Un addon qui exige une version minimale le vérifie dans le constructeur de son mod. S'il ne la trouve pas, il lève une erreur
claire.

> Le choix définitif entre une version d'API distincte de celle du mod et un seul numéro pour les deux sera fait avant la
> publication.

## Squelette d'addon

```java
@Mod("monaddon")
public final class MonAddon {
    public static final String MOD_ID = "monaddon";

    public MonAddon(IEventBus modBus) {
        MonAddonItems.ITEMS.register(modBus);
        MonAddonCodex.CHAPTERS.register(modBus);     // voir codex.md
        MonAddonFamilles.FAMILIES.register(modBus);  // voir familles-machines.md
        modBus.addListener(MonAddonDataGen::gather); // voir textes.md
    }
}

@Mod(value = MonAddon.MOD_ID, dist = Dist.CLIENT)
public final class MonAddonClient {
    public MonAddonClient(IEventBus modBus) {
        // les valeurs dynamiques des textes du Codex (voir codex.md)
        CodexTextArgs.register(ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "adn"),
                () -> new Object[] {MonAddonKeys.SCAN.getTranslatedKeyMessage()});
    }
}
```

## Règles de Piko à respecter

- **Deux langues.** Tout texte visible existe en français et en anglais (voir [les textes](textes.md)).
- **Pas de perte d'objets.** Un monde qui perd l'addon, ou qui le met à jour, garde ses objets et ses blocs. Ce qui est
  sauvegardé l'est par identifiant, jamais par rang.
- **Identifiants dans l'espace de noms de l'addon.** On écrit `monaddon:adn`, jamais `piko:adn`.
