# Les imprégnations et les combinaisons

[← Sommaire de l'API](README.md)

Depuis le lot A7b (API 0.13.0), un addon ajoute ses propres imprégnations à l'autel d'imprégnation de Piko, et ses combinaisons
(deux imprégnations précises sur un même objet débloquent un effet en plus). Elles vont sur les outils de Piko et sur l'armure
stellaire, comme celles de Piko.

Tout est dans le paquet `fr.piko.api.infusion`.

## 1. Les deux registres

| Registre | Entrée | Piko y range |
|---|---|---|
| `piko:infusion` (`PikoRegistries.INFUSIONS`) | `InfusionType` | ses 18 imprégnations, de `piko:celerity` à `piko:landslide` |
| `piko:infusion_combo` (`PikoRegistries.INFUSION_COMBOS`) | `InfusionCombo` | ses 5 combinaisons, de `piko:star_forge` à `piko:star_treasure` |

Les deux sont synchronisés avec les clients. Les pages de l'autel dans JEI suivent l'ordre du registre : celles de Piko d'abord,
puis celles des addons dans leur ordre d'enregistrement.

## 2. Une imprégnation

Une `InfusionType` porte :

- une **couleur** (ARGB), celle de sa ligne dans l'infobulle ;
- une **cible** (`InfusionTarget`) : `TOOL` (les outils), `ALL` (outils et armure stellaire), `HEAD`, `CHEST`, `LEGS`, `FEET`
  (une pièce d'armure stellaire), ou `SWORD`, `AXE`, `PICKAXE`, `SHOVEL` (une seule sorte d'outil ; le marteau n'est pas une
  pioche, l'excavatrice pas une pelle) ;
- **un liquide** avec sa quantité en mB, **ou un catalyseur** (un objet), jamais les deux ;
- des **enchantements** donnés à l'objet, avec leur niveau ;
- un **effet** (`InfusionEffect`), des rappels Java.

### Avec un catalyseur

```java
public static final DeferredRegister<InfusionType> INFUSIONS =
        DeferredRegister.create(PikoRegistries.INFUSION_KEY, MonAddon.MOD_ID);

public static final DeferredHolder<InfusionType, InfusionType> LUEUR = INFUSIONS.register("lueur",
        () -> InfusionType.withCatalyst(0xFF7FFFD4, InfusionTarget.TOOL, () -> Items.GLOW_INK_SAC)
                .enchant(Enchantments.LOOTING, 1)
                .effect(new LueurEffect()));

// dans le constructeur du mod
INFUSIONS.register(modBus);
```

Le joueur pose l'outil et un sac d'encre luisante dans l'autel alimenté : l'outil reçoit `monaddon:lueur`, et le sac est consommé.
Le catalyseur entre aussi par un tuyau ou un entonnoir.

### Avec un liquide

```java
INFUSIONS.register("ruissellement",
        () -> InfusionType.withFluid(0xFF3F76E4, InfusionTarget.ALL, () -> Fluids.WATER, 100));
```

L'autel prend ce liquide dans son réservoir, et en consomme 100 mB par imprégnation.

### Le nom

La clé de texte est `infusion.<espace>.<chemin>` (`InfusionType.translationKey(id)`), ici `infusion.monaddon.lueur`. Écrivez-la en
français et en anglais avec votre `PikoLanguageProvider` ([les textes](textes.md)).

## 3. Une combinaison

```java
public static final DeferredRegister<InfusionCombo> COMBOS =
        DeferredRegister.create(PikoRegistries.INFUSION_COMBO_KEY, MonAddon.MOD_ID);

COMBOS.register("lueur_eternelle",
        () -> new InfusionCombo(LUEUR.getId(), PikoApi.id("echo"), new LueurEternelleEffect()));
```

Les deux moitiés sont des identifiants : une combinaison peut marier une imprégnation de Piko et une d'addon, ou deux d'addons
différents. Elle s'affiche en or dans l'infobulle (« ★ »), et JEI lui donne une page sur les objets qui ont au moins deux cases.
Sa clé de texte est `combo.<espace>.<chemin>`.

## 4. Les effets

`InfusionEffect` a quatre rappels, qui ne font rien par défaut. Piko les appelle pour chaque imprégnation connue de l'objet,
dans l'ordre où elles ont été appliquées, puis pour chaque combinaison active, dans l'ordre du registre.

| Rappel | Appelé quand | Pour |
|---|---|---|
| `onDrops(BlockDropsEvent, ItemStack tool)` | un bloc cassé par l'outil va lâcher ses objets | outils |
| `breakSpeed(PlayerEvent.BreakSpeed, ItemStack tool)` | la vitesse de minage est calculée, outil en main principale | outils |
| `attributes(ItemAttributeModifierEvent)` | les attributs de l'objet sont lus | outils et armure stellaire |
| `inventoryTick(stack, level, holder, slot, selected)` | chaque tick, objet dans un inventaire | outils et armure stellaire |

```java
class LueurEffect implements InfusionEffect {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "lueur");

    @Override
    public void attributes(ItemAttributeModifierEvent event) {
        event.addModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(ID, 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }
}
```

`inventoryTick` est appelé des deux côtés : testez `level.isClientSide` avant de changer l'objet. `attributes` est appelé très
souvent (à chaque lecture des attributs) : gardez-le léger, et sans effet de bord.

## 5. Les enchantements

`enchant(enchantement, niveau)` rend une copie de l'imprégnation qui donne cet enchantement. Comme pour celles de Piko :

- le plus haut niveau gagne, entre les imprégnations de l'objet et ses vrais enchantements ;
- l'enchantement compte partout où Minecraft le lit (Butin, Fortune, Solidité…), et il est dans la liste des enchantements de
  l'objet ;
- il ne s'affiche pas dans la liste des enchantements de l'infobulle : seule la ligne de l'imprégnation s'affiche.

Les imprégnations « enchantement » de Piko sont écrites de la même façon : Célérité donne Efficacité III, Fortune nébulaire
Fortune II, Toucher délicat Toucher de soie, Trempe Solidité III, Moisson Butin II, Bulle Respiration III et Affinité aquatique,
Braise Protection contre le feu IV, Plume Chute amortie IV.

## 6. Lire les imprégnations d'un objet

```java
List<ResourceLocation> ids = PikoInfusions.on(stack);              // dans l'ordre, inconnues comprises
boolean lueur = PikoInfusions.has(stack, LUEUR.getId());
boolean eternelle = PikoInfusions.comboActive(stack, MonAddon.id("lueur_eternelle"));
boolean possible = LUEUR.get().fits(stack);                        // la cible accepte-t-elle cet objet ?
```

`InfusionType.forCatalyst(stack)` et `InfusionType.forFluid(fluidStack)` rendent l'imprégnation de ce catalyseur ou de ce liquide.

**Pendant une dévoration.** Le rayon du Dévoreur d'étoiles éteint pour 10 s les imprégnations de l'objet en main. Pendant ce temps,
`PikoInfusions.on`, `has` et `comboActive` rendent toujours la liste gardée sur l'objet, comme l'autel : ils disent ce que porte
l'objet, pas ce qui joue. Ce qui s'éteint, ce sont les rappels d'`InfusionEffect`, ceux des combinaisons compris, et les
enchantements des imprégnations. Un effet qu'un addon fait jouer dans ses propres événements, gardé par `PikoInfusions.has`,
ne s'éteint donc pas : pour qu'il s'éteigne avec les autres, écrivez-le dans un rappel d'`InfusionEffect`.

## 7. La sauvegarde

Le composant `piko:infusions` est une liste de chaînes. Celles de Piko s'écrivent sans espace de noms (`"celerity"`), comme avant
le lot : un monde peut revenir à un jar plus ancien sans rien perdre. Celles des addons s'écrivent en entier
(`"monaddon:lueur"`).

**Un addon retiré ne fait rien perdre.** Son imprégnation reste sur l'objet, occupe toujours sa case, et se réécrit sans
changement. En attendant, l'infobulle la montre comme « Imprégnation inconnue (monaddon) », et elle ne fait rien. Elle revient
quand l'addon revient.

## 8. Les pièges

- **Un catalyseur ou un liquide déjà pris.** Si deux imprégnations ont le même catalyseur ou le même liquide, seule la première du
  registre est jamais appliquée. Évitez aussi les lingots de palier (stellarite, acier stellaire, nébulite…) et les métaux fondus
  de palier : la montée de palier passe avant l'imprégnation.
- **Une case par imprégnation.** Le nombre de cases dépend du palier de l'objet (une en stellarite). Une imprégnation inconnue
  compte. L'autel refuse une imprégnation que l'objet a déjà.
- **Seuls les objets de Piko.** Les cibles visent les outils de Piko et l'armure stellaire. L'armure Nova et les objets d'addon ne
  passent pas à l'autel.
- **Les effets de Piko ne sont pas des rappels.** L'Autofonte, l'Aimant, la casse en chaîne, la Surcharge, Incassable et les
  autres effets de Piko restent dans son code : leur entrée du registre a l'effet `InfusionEffect.NONE`. On ne les retire pas
  et on ne les remplace pas.
- **Une combinaison dont une moitié manque** (son addon est absent) ne s'active pas, même si l'objet garde les deux identifiants, et n'a pas de page JEI.
- **Un rappel qui lève une exception** ne fait pas planter le serveur : Piko l'écrit une fois au journal et passe à l'effet suivant ([les erreurs d'un addon](erreurs.md)).
