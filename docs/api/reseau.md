# Le réseau de stockage

[← Sommaire de l'API](README.md)

Depuis le lot A3a (API 0.5.0), un addon peut :

- poser des blocs qui **rejoignent le réseau de stockage** de Piko par les câbles de données ;
- leur donner un **rôle** (`piko:network_role`) et retrouver ses blocs sur le réseau par ce rôle ;
- **atteindre le réseau** depuis n'importe lequel de ses blocs par la capacité `piko:storage_network`, pour y ranger ou y prendre
  des objets, des liquides, des produits chimiques, de l'énergie ou de l'expérience ;
- être prévenu quand un bloc du réseau est **posé ou retiré** (`NetworkNodeEvent`).

Tout est dans `fr.piko.api.storage`. Les exemples viennent de PikoFarmAddon : son Serveur ADN est un bloc du réseau, et son
synthétiseur, posé contre un câble, tire ses ingrédients du réseau et y verse ce qu'il produit.

Les ressources propres à un addon (l'ADN, par exemple) ont leur page : [Les ressources d'addon](ressources.md) (A3b, API 0.6.0).
Elle explique aussi les disques d'addon du lecteur (`piko:disk_type`). Les adaptateurs de machine (`piko:machine_adapter`) et les
motifs d'addon (`piko:pattern_type`) sont dans [L'autocraft](autocraft.md) (A3c, API 0.7.0).

## Rejoindre le réseau

Un bloc fait partie du réseau s'il implémente le marqueur `NetworkBlock`. Le réseau se parcourt de bloc en bloc par les six
faces : un bloc du réseau posé contre un câble, un lecteur ou un autre bloc du réseau en fait partie.

Le réseau garde son graphe en cache. Le bloc doit donc dire à Piko quand il est posé ou retiré, par `PikoNetworks` :

```java
public class DnaServerBlock extends OrientedMachineBlock implements NetworkBlock {
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        PikoNetworks.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        PikoNetworks.onRemove(state, level, pos, newState);
    }
}
```

`PikoNetworks.onPlace` n'agit que si le bloc change. Un bloc qui change seulement d'état (une machine qui s'allume, un câble qui
se relie à un voisin) ne recalcule rien. Appelez `onRemove` **après** `super.onRemove`, qui retire le bloc-entité.

Sans ces deux appels, le bloc rejoint le réseau quand même, mais seulement au prochain changement du réseau (la pose ou la casse
d'un autre bloc).

Les blocs de Piko passent par le même chemin.

## Les rôles

Un bloc du réseau peut y tenir un ou plusieurs **rôles**. Le bloc-entité les rend par `NetworkMember`. Un bloc sans rôle (un câble,
un terminal) est un simple membre.

Les rôles de Piko sont dans `PikoNetworkRoles` :

| Rôle | Clé | Blocs de Piko |
|---|---|---|
| `CONTROLLER` | `piko:controller` | L'ordinateur central |
| `DRIVE` | `piko:drive` | Le lecteur de disques |
| `CRAFTING_CPU` | `piko:crafting_cpu` | Le processeur de fabrication et le cœur de fabrication |
| `PATTERN_HOLDER` | `piko:pattern_holder` | Le processeur de fabrication et le fournisseur de motifs |
| `INVENTORY_INTERFACE` | `piko:inventory_interface` | L'interface d'inventaire |
| `ACCESS_POINT` | `piko:access_point` | Le point d'accès sans fil |
| `RESOURCE_STORAGE` | `piko:resource_storage` | Aucun : il est fait pour les addons (voir [Les ressources d'addon](ressources.md)) |

Piko lit les blocs-entités de ces rôles comme les siens (un lecteur est un `DiskDriveBlockEntity`). Sur un bloc-entité d'addon, le
graphe les ignore : **un addon enregistre ses propres rôles**. Seul `RESOURCE_STORAGE` est fait pour un bloc d'addon : il exige un
bloc-entité `ResourceStorageHost`.

### Enregistrer un rôle

Une entrée du registre `piko:network_role` n'est qu'une identité (`new NetworkRole()`).

```java
public static final DeferredRegister<NetworkRole> ROLES =
        DeferredRegister.create(PikoRegistries.NETWORK_ROLE_KEY, "pikofarm");

static {
    ROLES.register("dna_server", NetworkRole::new);
}

public static final ResourceKey<NetworkRole> DNA_SERVER =
        PikoNetworkRoles.key(ResourceLocation.fromNamespaceAndPath("pikofarm", "dna_server"));

// constructeur du mod
ROLES.register(modBus);
```

Le graphe **ignore un rôle qu'aucun mod n'a enregistré**. Si vous oubliez `ROLES.register(modBus)`, vos blocs restent des membres
mais `members(DNA_SERVER)` est vide.

### Tenir un rôle

```java
public class DnaServerBlockEntity extends PoweredBlockEntity implements NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> ROLES = Set.of(PikoFarmRoles.DNA_SERVER);

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return ROLES;
    }
}
```

Les rôles sont lus à chaque calcul du graphe, c'est-à-dire après la pose ou la casse d'un bloc du réseau. Ils ne sont jamais gardés
d'un calcul à l'autre. Rendez toujours le même ensemble : un rôle qui change ne compte qu'au prochain changement du réseau.

## Atteindre le réseau : la capacité `piko:storage_network`

Piko pose la capacité de bloc `NetworkStorage.BLOCK` sur **chaque bloc `NetworkBlock`**, ceux des addons compris. Il suffit d'avoir
un bloc du réseau sous la main, par exemple le câble contre lequel le synthétiseur est posé :

```java
for (Direction side : Direction.values()) {
    NetworkStorage network = level.getCapability(NetworkStorage.BLOCK, worldPosition.relative(side));
    if (network != null && network.isActive()) {
        ItemStack rest = network.insert(output, false);   // ce qui n'est pas entré
        break;
    }
}
```

La capacité rend `null` dans trois cas :
- le bloc n'est pas du réseau ;
- le réseau n'a pas d'ordinateur central ;
- on est **côté client**. Le contenu des disques ne vit que sur le serveur : un réseau vide côté client tromperait un écran.
  Un écran d'addon reçoit ce qu'il affiche par son menu.

Un réseau sans énergie est rendu, avec `isActive()` faux. Il refuse alors les objets, mais son énergie se lit et se déplace encore :
c'est elle qui rallume l'ordinateur central.

**L'objet rendu est une photo du réseau.** Ne le gardez pas d'un tick à l'autre, et ne le mettez pas dans un
`BlockCapabilityCache`. Redemandez la capacité à chaque usage : c'est peu coûteux, car le graphe est en cache.

### Ce que donne `NetworkStorage`

Toutes les méthodes qui déplacent quelque chose prennent `simulate` : à `true`, rien ne bouge, mais la réponse est la même.

| Ressource | Méthodes |
|---|---|
| Objets | `insert(stack, simulate)` rend ce qui n'est pas entré ; `extract(template, amount, simulate)` ; `list()` (des `StoredItem`, du plus abondant au plus rare) ; `counts()` (une `Map<StackKey, Long>`, sans ordre, la plus rapide) ; `used()`, `capacity()` |
| Liquides et gaz (mB) | `insertFluid(stack, simulate)` rend les mB acceptés ; `extractFluid(template, amount, simulate)` ; `fluids()` ; `fluidAmount(template)` ; `fluidUsed()`, `fluidCapacity()` |
| Produits chimiques de Mekanism (mB) | `insertChemical(id, amount, simulate)`, `extractChemical(id, amount, simulate)`, `chemicals()`, `chemicalUsed()`, `chemicalCapacity()`. Sans Mekanism, rien n'entre |
| Énergie (FE) | `energy()`, `energyCapacity()`, `insertEnergy(amount, simulate)`, `extractEnergy(amount, simulate)` |
| Expérience (points) | `experience()`, `experienceCapacity()`, `insertExperience(points, simulate)`, `extractExperience(points, simulate)` |
| Ressources d'addon | `insertResource`, `extractResource`, `resources(kind)`, `resourceAmount`, `resourceUsed`, `resourceCapacity` : voir [Les ressources d'addon](ressources.md) |
| Blocs | `members(role)` : les blocs qui tiennent ce rôle, dans l'ordre du réseau |

Un objet qui entre par `insert` sert d'abord aux tâches de l'autocraft qui l'attendent, puis il va aux disques. Un addon qui verse
sa production dans le réseau nourrit donc les fabrications en cours, comme une machine de Piko.

`StackKey` compare des objets sans tenir compte de leur nombre : même objet et mêmes composants. `StoredItem` est un type d'objet
(un modèle à l'unité) et sa quantité, en `long`.

### Retrouver ses blocs

```java
NetworkStorage network = level.getCapability(NetworkStorage.BLOCK, pos);
if (network != null) {
    for (BlockPos server : network.members(PikoFarmRoles.DNA_SERVER)) {
        if (level.getBlockEntity(server) instanceof DnaServerBlockEntity dna) {
            // ...
        }
    }
}
```

Vérifiez toujours le type du bloc-entité : une position peut être dans un chunk qui ne tourne pas.

## Être prévenu : `NetworkNodeEvent`

`NetworkNodeEvent.Joined` part quand un bloc du réseau est posé, et `NetworkNodeEvent.Left` quand il est retiré. Les deux sont
postés sur `NeoForge.EVENT_BUS`, **côté serveur seulement**, une fois par bloc, et portent `level()`, `pos()` et `state()`. Une
pose qu'un autre mod annule (une zone protégée) n'envoie rien.

```java
@SubscribeEvent
public static void joined(NetworkNodeEvent.Joined event) {
    if (event.state().is(PikoFarmBlocks.DNA_SERVER.get())) {
        // un Serveur ADN vient d'etre pose
    }
}
```

Quand l'événement part, le cache du réseau est déjà effacé : un écouteur qui lit le réseau voit le nouveau. Pour `Joined`, le
bloc-entité du bloc posé existe déjà, et ses rôles comptent.

Le réseau ne prévient pas quand il est coupé en deux par un câble retiré : écoutez `Left` et redemandez la capacité.

## Pièges

- **Oublier `PikoNetworks.onPlace`/`onRemove`** : le bloc rejoint le réseau en retard.
- **Garder le `NetworkStorage`** d'un tick à l'autre : c'est une photo, les disques et les blocs ont pu changer.
- **Lire la capacité côté client** : elle rend `null`.
- **Poser un rôle de Piko** sur un bloc d'addon : le graphe l'ignore. Enregistrez votre rôle.
- **Un rôle non enregistré** est ignoré sans erreur.
