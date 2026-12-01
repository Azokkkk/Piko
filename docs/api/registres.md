# Les registres de Piko

[← Sommaire de l'API](README.md)

Piko ouvre certaines de ses listes aux addons sous forme de **registres NeoForge**. Ces listes sont les chapitres du Codex et les
familles de machines, puis, depuis le lot A2a, les genres de recettes, les types de machine, les cartes d'amélioration et les
valeurs d'écran, depuis le lot A2b, les modules de machine, depuis le lot A3a, les rôles du réseau de stockage, et depuis le lot A3b, les types de ressources
d'addon, et depuis le lot A3c, les types de disques, les adaptateurs de machine et les types de motifs. Les lots suivants en
ajouteront d'autres : réacteur, paliers…

Les liquides ne sont pas un registre de Piko : leurs caractéristiques passent par une **carte de données** NeoForge,
`piko:fluid_traits`, posée sur le registre `minecraft:fluid` (voir [Les liquides et les gaz](liquides.md)).

## Liste des registres

| Registre | Clé (`PikoRegistries`) | Registre (`PikoRegistries`) | Valeur | Page |
|---|---|---|---|---|
| `piko:codex_chapter` | `CODEX_CHAPTER_KEY` | `CODEX_CHAPTERS` | `CodexChapter` | [Le Codex](codex.md) |
| `piko:machine_family` | `MACHINE_FAMILY_KEY` | `MACHINE_FAMILIES` | `MachineFamily` | [Les familles de machines](familles-machines.md) |
| `piko:machine_recipe_kind` | `MACHINE_RECIPE_KIND_KEY` | `MACHINE_RECIPE_KINDS` | `MachineRecipeKind` | [Les machines](machines.md) |
| `piko:machine_type` | `MACHINE_TYPE_KEY` | `MACHINE_TYPES` | `MachineType` | [Les machines](machines.md) |
| `piko:upgrade_type` | `UPGRADE_TYPE_KEY` | `UPGRADE_TYPES` | `UpgradeType` | [Les machines](machines.md) |
| `piko:gui_value` | `GUI_VALUE_KEY` | `GUI_VALUES` | `GuiValueType` | [Les machines](machines.md) |
| `piko:machine_module` | `MACHINE_MODULE_KEY` | `MACHINE_MODULES` | `MachineModule` | [Les modules](modules.md) |
| `piko:network_role` | `NETWORK_ROLE_KEY` | `NETWORK_ROLES` | `NetworkRole` | [Le réseau de stockage](reseau.md) |
| `piko:resource_kind` | `RESOURCE_KIND_KEY` | `RESOURCE_KINDS` | `ResourceKind<?>` | [Les ressources d'addon](ressources.md) |
| `piko:disk_type` | `DISK_TYPE_KEY` | `DISK_TYPES` | `DiskType<?>` | [Les ressources d'addon](ressources.md) |
| `piko:machine_adapter` | `MACHINE_ADAPTER_KEY` | `MACHINE_ADAPTERS` | `MachineAdapter` | [L'autocraft](autocraft.md) |
| `piko:pattern_type` | `PATTERN_TYPE_KEY` | `PATTERN_TYPES` | `PatternType` | [L'autocraft](autocraft.md) |

## Inscrire son contenu

On passe toujours par un `DeferredRegister` sur la clé du registre, créé dans le constructeur du mod :

```java
public static final DeferredRegister<CodexChapter> CHAPTERS =
        DeferredRegister.create(PikoRegistries.CODEX_CHAPTER_KEY, "monaddon");

public static final DeferredHolder<CodexChapter, CodexChapter> ADN =
        CHAPTERS.register("adn", () -> new CodexChapter(3, 105, MonAddonItems.ADN));

// constructeur du mod
CHAPTERS.register(modBus);
```

NeoForge appelle les fournisseurs (`() -> new …`) au bon moment, après la création des registres de Piko. Les valeurs ne se
lisent (`ADN.get()`) qu'après l'enregistrement : jamais dans un initialiseur statique ni dans le constructeur du mod.

## Lire un registre

```java
// une valeur de Piko ou d'un autre addon, par son identifiant
MachineFamily chaleur = PikoRegistries.MACHINE_FAMILIES.get(PikoApi.id("heat"));

// une reference paresseuse, utilisable dans un champ statique
public static final DeferredHolder<MachineFamily, MachineFamily> CHALEUR =
        DeferredHolder.create(PikoRegistries.MACHINE_FAMILY_KEY, PikoApi.id("heat"));

// tout le contenu, Piko et addons confondus
for (var entry : PikoRegistries.CODEX_CHAPTERS.entrySet()) {
    ResourceLocation id = entry.getKey().location();
    CodexChapter chapitre = entry.getValue();
}
```

Les constantes `PikoMachineFamilies`, `PikoCodexChapters` et les autres sont dans le code interne de Piko, et non dans l'API. Un
addon ne doit pas les importer. Il passe par l'identifiant, comme ci-dessus.

## Synchronisation avec les clients

Tous les registres de Piko sont **synchronisés** : le serveur envoie leur contenu au client qui se connecte. Cela a trois
conséquences :

- un client qui n'a pas l'addon ne peut pas rejoindre un serveur qui l'a, et NeoForge le refuse avec un message ;
- l'addon doit être installé des deux côtés (`side="BOTH"`) ;
- ajouter un registre ou changer son format fait monter la version des paquets de Piko (`PikoNetwork.VERSION`), ce qui oblige
  les joueurs à mettre leur pack à jour.

## Pièges

- **Valeur invalide.** Les records de l'API vérifient leurs valeurs dès leur construction : un acte hors de 1 à 5 ou une couleur
  sur plus de 24 bits lèvent `IllegalArgumentException`. Comme ils sont construits pendant l'enregistrement, l'erreur bloque le
  démarrage du jeu, avec le nom de l'addon fautif.
- **Identifiant hors de son espace de noms.** On enregistre sous `monaddon:…`. Un `DeferredRegister.create(…, "piko")` dans un
  addon entrerait en conflit avec Piko.
- **Pas de sauvegarde par rang.** L'ordre d'un registre change quand un addon est ajouté ou retiré. Ce qui est sauvegardé ou
  envoyé sur le réseau doit l'être par identifiant.
