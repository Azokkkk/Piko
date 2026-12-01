# Les modules de l'armure Nova

[← Sommaire de l'API](README.md)

Depuis le lot A7c (API 0.14.0), un addon ajoute ses propres modules à l'armure Nova. Le joueur les installe à la Station de
Modification comme ceux de Piko. Ils paient leur énergie sur la pièce qui les porte, s'allument et s'éteignent dans le menu des
modules (touche M), et s'affichent dans le HUD du casque.

Tout est dans le paquet `fr.piko.api.nova`.

## 1. Le registre

| Registre | Entrée | Piko y range |
|---|---|---|
| `piko:nova_module` (`PikoRegistries.NOVA_MODULES`) | `NovaModule` | ses 15 modules, de `piko:night_vision` à `piko:thruster` |

Le registre est synchronisé avec les clients. Les écrans et le HUD montrent les modules d'une pièce dans l'ordre du registre :
ceux de Piko d'abord, puis ceux des addons dans leur ordre d'enregistrement.

## 2. Un module

Un `NovaModule` porte :

- sa **pièce** (`EquipmentSlot.HEAD`, `CHEST`, `LEGS`, `FEET`), ou `null` pour toutes les pièces ;
- son **niveau maximal** (au moins 1). Chaque objet posé à la station ajoute un niveau ;
- son **coût** en FE par tick (0 ou plus), et s'il est **multiplié par le niveau** ;
- sa **couleur** (ARGB), celle de son liseré dans les écrans ;
- son **objet** : celui qu'on pose à la station, qui sert aussi d'icône ;
- son **effet** (`NovaModuleEffect`) : la condition de son coût et un rappel à chaque tour de l'armure.

### Un module complet

```java
public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MonAddon.MOD_ID);
public static final DeferredItem<Item> PLANEUR_ITEM = ITEMS.registerSimpleItem("module_planeur", new Item.Properties().stacksTo(16));

public static final DeferredRegister<NovaModule> MODULES =
        DeferredRegister.create(PikoRegistries.NOVA_MODULE_KEY, MonAddon.MOD_ID);

public static final DeferredHolder<NovaModule, NovaModule> PLANEUR = MODULES.register("planeur",
        () -> new NovaModule(EquipmentSlot.CHEST, 2, 4, true, 0xFF7FD4FF, PLANEUR_ITEM, new PlaneurEffect()));

// dans le constructeur du mod
ITEMS.register(modBus);
MODULES.register(modBus);
```

Ce planeur va sur le plastron, monte jusqu'au niveau 2 et coûte 4 FE/t par niveau. Son objet se fabrique avec une recette
ordinaire de votre datagen ; Piko n'en fournit pas.

### Les textes

| Clé | Pour |
|---|---|
| `module.<espace>.<chemin>` (`NovaModule.translationKey(id)`) | le nom, dans les écrans, le HUD et l'infobulle de l'armure |
| la même suivie de `.desc` | la description, dans l'infobulle de l'objet du module |

Ici `module.monaddon.planeur` et `module.monaddon.planeur.desc`. Écrivez-les en français et en anglais avec votre
`PikoLanguageProvider` ([les textes](textes.md)). Piko ajoute lui-même à l'infobulle de l'objet la pièce où il s'installe et son
niveau maximal. Donnez aussi un nom à l'objet lui-même.

## 3. Le coût et sa condition

L'armure fait un tour toutes les 5 ticks, côté serveur. À chaque tour, chaque module installé, allumé et sur la bonne pièce paie
`coût × 5` FE sur sa pièce :

- le coût est `energyPerTick`, multiplié par le niveau si `costPerLevel` ;
- il n'est payé que si `drawing(player)` est vrai (vrai par défaut). Le Vol de Piko ne paie qu'en vol, la Vitesse qu'en sprint ;
- un module à 0 FE/t, ou qui ne tire pas en ce moment, tourne tant que sa pièce a de l'énergie.

Un module qui ne peut pas payer ne tourne pas à ce tour.

```java
class PlaneurEffect implements NovaModuleEffect {
    @Override
    public boolean drawing(Player player) {
        return player.isFallFlying();
    }
}
```

`NovaModule.displayCost(niveau)` donne le coût affiché dans les écrans (sans la condition), `costPerTick(player, niveau)` celui
qui est payé.

## 4. Le rappel `tick`

Après les effets de Piko, à chaque tour de l'armure, Piko appelle `tick(player, niveau)` pour **chaque module d'addon du
registre**, même absent de l'armure portée. Le niveau est le total de ce module qui tourne sur les quatre pièces portées : 0 s'il
n'est pas installé, éteint, sur une pièce retirée ou sans énergie.

C'est avec 0 qu'on retire ce que le module avait mis : un modificateur d'attribut, un effet, une capacité.

```java
class PlaneurEffect implements NovaModuleEffect {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "planeur");

    @Override
    public void tick(Player player, int level) {
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        gravity.removeModifier(ID);
        if (level > 0) {
            gravity.addTransientModifier(new AttributeModifier(ID, -0.02 * level, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
```

`tick` n'est appelé que côté serveur, et seulement pour les joueurs. Il est appelé souvent : gardez-le léger.

## 5. Ce qu'un module fait de son niveau

L'API ne donne pas de lecture des modules d'une pièce : le niveau qui compte est celui que reçoit `tick`, car il tient compte de
l'énergie, de l'interrupteur et de la pièce. Si un autre événement de votre addon en a besoin (des dégâts, un clic), gardez ce
niveau par joueur dans `tick`, et oubliez-le à la déconnexion.

```java
private static final Map<UUID, Integer> PLANEURS = new HashMap<>();

@Override
public void tick(Player player, int level) {
    if (level > 0) {
        PLANEURS.put(player.getUUID(), level);
    } else {
        PLANEURS.remove(player.getUUID());
    }
}
```

## 6. La sauvegarde

Le composant `piko:modules` d'une pièce garde le niveau et l'interrupteur de chaque module. Ceux de Piko s'écrivent sans
espace de noms (`"flight"`), comme avant le lot : un monde peut revenir à un jar plus ancien sans rien perdre. Ceux des addons
s'écrivent en entier (`"monaddon:planeur"`).

**Un addon retiré ne fait rien perdre.** Son module reste sur la pièce, garde son niveau, et se réécrit sans changement. En
attendant, l'infobulle de l'armure le montre comme « Module inconnu (monaddon) », il ne coûte rien, ne tourne pas, et la
station ne peut pas le retirer. Il revient quand l'addon revient.

## 7. Les pièges

- **Un objet déjà pris.** La station prend le premier module du registre dont l'objet est celui posé. Ne réutilisez pas l'objet
  d'un module de Piko ou d'un autre addon : donnez à chaque module son propre objet.
- **Côté serveur seulement.** `drawing` et `tick` ne sont appelés que sur le serveur. Ce qui doit se voir chez le client (des
  particules, un son) passe par vos paquets ou par ce que Minecraft synchronise déjà (attributs, effets).
- **Les effets de Piko ne sont pas des rappels.** La Vision nocturne, le Vol, le Bouclier énergétique et les autres effets de Piko
  restent dans son code. Leur entrée du registre ne porte que leur condition de coût (le Vol ne paie qu'en vol, la Respiration
  aquatique sous l'eau, la Vitesse et le Sprint sans faim en sprint) ; les autres ont `NovaModuleEffect.NONE`. On ne retire pas
  ces effets et on ne les remplace pas, et leur `tick` n'est pas appelé.
- **Le retrait à la station** se fait par l'identifiant numérique du registre synchronisé : il est le même des deux côtés tant que
  le client et le serveur ont les mêmes addons, ce que NeoForge vérifie à la connexion.
- **Un rappel qui lève une exception** ne fait pas planter le serveur : Piko l'écrit une fois au journal et passe au module suivant ; un `drawing` qui lève vaut vrai ([les erreurs d'un addon](erreurs.md)).
