# Les ressources d'addon dans le réseau

[← Sommaire de l'API](README.md)

Depuis le lot A3b (API 0.6.0), un addon peut ranger dans le réseau de stockage de Piko **ses propres ressources**, qui ne sont ni des
objets, ni des liquides, ni des produits chimiques. Par exemple l'ADN de PikoFarmAddon, ou ses données de recherche.

Un addon peut :

- déclarer un **type de ressource** (`piko:resource_kind`) : ce qu'est une valeur, comment elle se sauvegarde, s'envoie et s'affiche ;
- poser des blocs qui **stockent** ces ressources (`ResourceStore`), reliés au réseau par le rôle `piko:resource_storage` ;
- **ranger, prendre et compter** ces ressources depuis n'importe quel bloc du réseau, par `NetworkStorage` ;
- les montrer au joueur dans un **onglet du terminal**, sans écrire d'écran.

Tout est dans `fr.piko.api.storage`. Cette page suppose que vous avez lu [Le réseau de stockage](reseau.md).

## Comment ça marche

```
Type de ressource (pikofarm:dna)          ← registre piko:resource_kind
   │
Serveur ADN (bloc du réseau)              ← rôle piko:resource_storage, ResourceStorageHost
   ├── disque ADN 1 ─ ResourceStore<Dna>   ← garde son contenu, le sauvegarde
   └── disque ADN 2 ─ ResourceStore<Dna>
   │
NetworkStorage (capacité du réseau)       ← met en commun tous les stockages d'un type
   │
Terminal de Piko                          ← un onglet « ADN », une case par valeur
```

**Piko ne sauvegarde rien.** Chaque stockage garde son contenu dans le bloc-entité de l'addon. Le réseau ne fait que mettre en
commun, à chaque usage, les stockages de ses hôtes.

## 1. Le type de ressource

Une valeur est un **record** : le réseau compare les valeurs par `equals` et `hashCode`, et compte chaque valeur en `long`. Le type
donne :

- un `Codec<T>`, pour que l'addon sauvegarde ses stockages ;
- un `StreamCodec`, pour que Piko envoie les valeurs au terminal du joueur ;
- `name(value)` : le nom dans l'infobulle et la recherche du terminal ;
- `icon(value)` : l'objet dessiné dans la case ;
- en option, `amountText(value, amount)` : la quantité dans l'infobulle. Par défaut, le nombre avec ses milliers groupés.

```java
/** Une signature d'ADN : la ressource copiée et sa qualité (0 à 100 %). */
public record Dna(ResourceLocation species, int quality) {
    public static final Codec<Dna> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("species").forGetter(Dna::species),
            Codec.INT.fieldOf("quality").forGetter(Dna::quality)).apply(i, Dna::new));
    public static final StreamCodec<ByteBuf, Dna> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Dna::species, ByteBufCodecs.VAR_INT, Dna::quality, Dna::new);
}

public final class DnaKind extends ResourceKind<Dna> {
    public DnaKind() {
        super(Dna.CODEC, Dna.STREAM_CODEC);
    }

    @Override
    public Component name(Dna dna) {
        return Component.translatable("resource.pikofarm.dna", speciesName(dna.species()), dna.quality());
    }

    @Override
    public ItemStack icon(Dna dna) {
        return new ItemStack(PikoFarmItems.DNA_SAMPLE.get());
    }
}
```

On l'inscrit comme tout registre de Piko :

```java
public static final DeferredRegister<ResourceKind<?>> KINDS =
        DeferredRegister.create(PikoRegistries.RESOURCE_KIND_KEY, "pikofarm");

public static final DeferredHolder<ResourceKind<?>, DnaKind> DNA = KINDS.register("dna", DnaKind::new);

// constructeur du mod
KINDS.register(modBus);
```

Une ressource qui n'a qu'une seule valeur, comme les données de recherche `pikofarm:research_data`, prend un record vide ou un
`Unit` : le réseau ne compte alors qu'un nombre.

```java
public static final DeferredHolder<ResourceKind<?>, ResearchKind> RESEARCH = KINDS.register("research_data", ResearchKind::new);

public final class ResearchKind extends ResourceKind<Unit> {
    public ResearchKind() {
        super(Unit.CODEC, StreamCodec.unit(Unit.INSTANCE));
    }
    // name : « Données de recherche », icon : le cristal de données
}
```

Le registre est **synchronisé** : un joueur doit avoir l'addon pour rejoindre un serveur qui l'a.

## 2. Le stockage : `ResourceStore`

Un `ResourceStore<T>` tient des valeurs d'**un seul type**. C'est lui qui décide de ce qu'il accepte : le réseau lui propose une
quantité, il rend ce qu'il a vraiment pris.

| Méthode | Rôle |
|---|---|
| `kind()` | Le type de ses valeurs. |
| `insert(value, amount, simulate)` | Fait entrer jusqu'à `amount` ; rend ce qui est entré. Rien ne change si `simulate`. |
| `extract(value, amount, simulate)` | Fait sortir jusqu'à `amount` ; rend ce qui est sorti. Rien ne change si `simulate`. |
| `contents()` | Le contenu, valeur par valeur. Le réseau ne le modifie pas. |
| `used()`, `capacity()` | Ce qu'il tient et ce qu'il peut tenir : la jauge du terminal. |
| `priority()` | Les stockages de plus haute priorité se remplissent et se vident les premiers. 0 par défaut. |

Le disque ADN de PikoFarmAddon garde **une seule entrée par ressource**, en un exemplaire. Une fiole de meilleure qualité remplace
l'ancienne entrée, et la moins bonne ressort en fiole, pour que rien ne se perde. Une fiole qui n'est pas meilleure est refusée.

```java
public final class DnaDiskStore implements ResourceStore<Dna> {
    private final Map<ResourceLocation, Dna> entries = new LinkedHashMap<>(); // une entrée par ressource
    private final int slots;
    private final Consumer<Dna> eject;   // l'hôte : rend l'ancienne entrée en fiole
    private final Runnable changed;      // l'hôte : setChanged()

    @Override
    public ResourceKind<Dna> kind() {
        return PikoFarmKinds.DNA.get();
    }

    @Override
    public long insert(Dna dna, long amount, boolean simulate) {
        Dna held = entries.get(dna.species());
        if (amount <= 0 || held != null && held.quality() >= dna.quality() || held == null && entries.size() >= slots) {
            return 0; // pas meilleure, ou plus de place
        }
        if (!simulate) {
            entries.put(dna.species(), dna);
            if (held != null) {
                eject.accept(held); // la moins bonne ressort en fiole
            }
            changed.run();
        }
        return 1; // un exemplaire, quelle que soit la quantité proposée
    }

    @Override
    public Map<Dna, Long> contents() {
        Map<Dna, Long> out = new LinkedHashMap<>();
        entries.values().forEach(dna -> out.put(dna, 1L));
        return out;
    }

    @Override
    public long used() {
        return entries.size();
    }

    @Override
    public long capacity() {
        return slots;
    }

    // extract : retire l'entrée si elle est égale à la valeur demandée, rend 1 ; sinon 0
}
```

Le stockage **sauvegarde lui-même** son contenu, avec le codec du type, dans le bloc-entité de son hôte. Une map dont la clé est
un record s'écrit en liste de paires `(valeur, quantité)` :

```java
record Entry(Dna dna, long amount) {
    static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Dna.CODEC.fieldOf("dna").forGetter(Entry::dna),
            Codec.LONG.fieldOf("amount").forGetter(Entry::amount)).apply(i, Entry::new));
}

// saveAdditional / loadAdditional du Serveur ADN, disque par disque
Entry.CODEC.listOf().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), entries);
```

## 3. L'hôte : le Serveur ADN

Le bloc qui tient les stockages est un bloc du réseau ([Rejoindre le réseau](reseau.md#rejoindre-le-réseau)). Son bloc-entité :

- tient le rôle `PikoNetworkRoles.RESOURCE_STORAGE` par `NetworkMember` ;
- implémente `ResourceStorageHost` et rend ses stockages.

```java
public class DnaServerBlockEntity extends PoweredBlockEntity implements NetworkMember, ResourceStorageHost {
    private static final Set<ResourceKey<NetworkRole>> ROLES = Set.of(PikoFarmRoles.DNA_SERVER, PikoNetworkRoles.RESOURCE_STORAGE);

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return ROLES;
    }

    @Override
    public List<ResourceStore<?>> resourceStores() {
        return disks.stream().map(DnaDisk::store).collect(Collectors.toList()); // un stockage par disque
    }
}
```

`RESOURCE_STORAGE` est le seul rôle de Piko fait pour les blocs d'addon. Le graphe l'ignore sur un bloc-entité qui n'est pas un
`ResourceStorageHost`.

Le réseau relit `resourceStores()` à **chaque usage** : un disque qu'on retire disparaît aussitôt du réseau. Un hôte dans un chunk non
chargé est sauté. Un hôte ou un stockage qui lève une exception est sauté aussi, avec un avertissement dans le journal : il ne fait
pas tomber le réseau. Les valeurs et les quantités `null` de `contents()` sont ignorées.

## 4. Utiliser le réseau

Depuis n'importe quel bloc du réseau, par la capacité `NetworkStorage.BLOCK` :

| Méthode | Rôle |
|---|---|
| `insertResource(kind, value, amount, simulate)` | Range dans les stockages du type, par priorité décroissante ; rend ce qui est entré. |
| `extractResource(kind, value, amount, simulate)` | Prend dans les stockages du type ; rend ce qui est sorti. |
| `resources(kind)` | Le contenu de tous les stockages du type, valeur par valeur. |
| `resourceAmount(kind, value)` | La quantité d'une valeur. |
| `resourceUsed(kind)`, `resourceCapacity(kind)` | Ce que les stockages du type tiennent et peuvent tenir. |

Un réseau **hors ligne** (sans énergie) ne range ni ne rend rien, et `resources(kind)` y est vide. Les sommes s'arrêtent à
`Long.MAX_VALUE` : des stockages énormes ne repassent jamais en négatif.

Le synthétiseur de PikoFarmAddon ne fait que **lire** l'ADN : un ADN sert de modèle, la synthèse ne le consomme jamais. Il cherche
la meilleure copie de la ressource voulue :

```java
NetworkStorage network = level.getCapability(NetworkStorage.BLOCK, worldPosition.relative(side));
if (network != null && network.isActive()) {
    Optional<Dna> best = network.resources(PikoFarmKinds.DNA.get()).keySet().stream()
            .filter(dna -> dna.species().equals(target))
            .max(Comparator.comparingInt(Dna::quality));
    // ... la synthèse suit la qualité de best ; seuls la matière, le catalyseur et l'énergie se consomment
}
```

Pour une valeur connue, `resourceAmount(kind, value)` suffit. Pour prendre quelque chose (les données de recherche qu'un atelier
dépense), simulez d'abord, puis agissez : entre deux stockages, une sortie peut n'être que partielle.

```java
long taken = network.extractResource(PikoFarmKinds.RESEARCH.get(), Unit.INSTANCE, cost, true);
if (taken == cost) {
    network.extractResource(PikoFarmKinds.RESEARCH.get(), Unit.INSTANCE, cost, false);
}
```

## 5. L'onglet du terminal

Rien à écrire : dès qu'un réseau a au moins un stockage d'un type (une capacité non nulle), le bouton de sortes du terminal gagne un
onglet pour ce type, après Tout, Objets, Liquides et Chimie. Son symbole est `◆`. Les onglets des types d'addon suivent l'ordre de
leurs identifiants.

- La case montre `icon(value)` et la quantité. L'infobulle donne `name(value)` et `amountText(value, amount)`.
- La recherche lit le nom ; `@pikofarm` trouve toutes les ressources de l'addon.
- Avec l'onglet Tout, les ressources d'addon se mêlent aux objets, après eux à égalité de tri.
- La jauge et l'étiquette sous la grille disent `resourceUsed` / `resourceCapacity` du type.
- Un clic sur une ressource ne la sort pas : une ressource d'addon n'est pas un objet. Un objet tenu se range dans le réseau, comme
  ailleurs sur la grille.

L'addon traduit le nom de l'onglet, par la clé `resource_kind.<espace>.<nom>` (`ResourceKind.tabName(id)`) :

```java
// dans son PikoLanguageProvider
key("resource_kind.pikofarm.dna", "ADN", "DNA");
key("resource_kind.pikofarm.research_data", "Données de recherche", "Research data");
```

Le terminal reçoit au plus 2 048 valeurs par type, les plus abondantes d'abord, et 256 types.

## 6. Ranger sur un disque du lecteur de Piko

Depuis le lot A3c (API 0.7.0), un addon peut aussi ranger ses ressources **sur un disque qu'on glisse dans le lecteur de disques de
Piko**, au lieu d'un bloc à lui. Piko garde alors le contenu, comme pour ses propres disques : un identifiant dans l'objet, et le
contenu dans les données du monde.

| Classe | Rôle |
|---|---|
| `DiskType<T>` | L'entrée du registre `piko:disk_type` : le type de ressource rangée (`kind()`) et, si besoin, un filtre (`accepts(value)`, tout par défaut). |
| `PikoDiskItem` | Posé sur l'`Item` du disque : `diskType()` et `capacity(stack)`. |

```java
public final class PikoFarmDisks {
    public static final DeferredRegister<DiskType<?>> TYPES = DeferredRegister.create(PikoRegistries.DISK_TYPE_KEY, PikoFarm.MOD_ID);
    // un disque de donnees de recherche : il range le type de ressource RESEARCH (voir la section 1)
    public static final DeferredHolder<DiskType<?>, DiskType<Unit>> RESEARCH_DISK = TYPES.register("research_disk",
            () -> new DiskType<>(PikoFarmKinds.RESEARCH));
}

public class ResearchDiskItem extends Item implements PikoDiskItem {
    private final long capacity;

    public ResearchDiskItem(long capacity, Properties properties) {
        super(properties.stacksTo(1));
        this.capacity = capacity;
    }

    @Override
    public DiskType<?> diskType() {
        return PikoFarmDisks.RESEARCH_DISK.get();
    }

    @Override
    public long capacity(ItemStack stack) {
        return capacity;
    }
}
```

**Ce que fait Piko :**
- le lecteur accepte le disque, et le réseau le voit comme un stockage de plus, à la priorité du lecteur ;
- il range jusqu'à la capacité et refuse ce que `accepts` rejette ;
- le terminal montre son contenu dans l'onglet du type de ressource ;
- l'info-bulle de l'objet gagne la ligne d'usage (« Données : 30 / 100 ») et le nombre de valeurs différentes.

**Ce qui se sauvegarde :**
- le contenu s'écrit dans une section `addon` des données du disque, avec le codec du type de ressource ;
- si le type de disque n'est plus enregistré, ou si une valeur ne se relit pas, la section entière est gardée telle quelle,
  réécrite sans changement. Le disque ne prend plus rien de ce type tant qu'elle n'est pas relue ;
- elle revient quand l'addon revient. Cela protège un disque dont l'objet existe toujours mais dont le type a disparu (un type
  renommé, un retour en arrière). Si tout l'addon est retiré, c'est Minecraft qui retire l'objet disque d'un mod absent ;
- une valeur que le codec du type ne sait pas écrire est refusée à l'entrée : elle serait perdue au redémarrage ;
- un type de disque ou un codec qui lève une exception au chargement laisse la section brute, sans rien perdre.

**Disque du lecteur ou bloc à soi ?**
- Le disque du lecteur, c'est le plus simple : Piko sauvegarde tout, et le disque se déplace d'un lecteur à l'autre. Mais il ne
  range que des comptes, avec un filtre.
- Le disque ADN de PikoFarmAddon garde **une entrée par ressource**, et remplace l'ancienne par une meilleure. C'est une règle à lui,
  qui demande son propre `ResourceStore` : il vit donc dans le Serveur ADN (section 3).

## Pièges

- **Une valeur sans `equals`** (une classe ordinaire) : deux signatures identiques comptent comme deux valeurs, et rien ne se
  retrouve. Prenez un record.
- **Oublier de sauvegarder** : Piko ne garde rien. Un stockage qui n'écrit pas son contenu dans son bloc-entité le perd au
  redémarrage.
- **Oublier `setChanged()`** après un `insert` ou un `extract` réel : le chunk n'est pas sauvegardé.
- **Changer le contenu quand `simulate` est vrai** : le réseau simule avant d'agir, la ressource serait comptée deux fois.
- **Oublier le rôle `RESOURCE_STORAGE`**, ou `ResourceStorageHost` : le bloc est du réseau, mais ses stockages n'y sont pas.
- **Lire le réseau côté client** : la capacité y rend `null`. Le terminal reçoit les ressources par son menu ; un écran d'addon
  aussi.
- **Un type non inscrit** (`KINDS.register(modBus)` oublié) : le terminal ne peut pas l'envoyer, et il n'a pas d'onglet.
- **Un disque dont le type de disque n'est pas inscrit** (`TYPES.register(modBus)` oublié) : le lecteur l'accepte, mais le réseau ne
  le sert pas.
- **Une capacité qui change selon la pile** sans raison : elle est relue à chaque reconstruction du réseau. Gardez-la stable pour un
  même disque.
