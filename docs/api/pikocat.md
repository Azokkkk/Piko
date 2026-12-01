# Les améliorations du PikoCat

[← Sommaire de l'API](README.md)

Depuis le lot A7d (API 0.15.0), un addon ajoute ses propres améliorations au PikoCat. Le joueur les pose d'un clic droit sur son
chat, l'objet en main, comme les griffes ou le collier de Piko. Elles reviennent à la clé à molette, et suivent le chat sur
l'épaule, dans la fiche du registre des chats et à travers les dimensions.

Tout est dans le paquet `fr.piko.api.pikocat`.

## 1. Le registre

| Registre | Entrée | Piko y range |
|---|---|---|
| `piko:pikocat_upgrade` (`PikoRegistries.PIKOCAT_UPGRADES`) | `PikoCatUpgrade` | ses cinq emplacements : `piko:claws` (5 niveaux, de la stellarite à l'astralium), `piko:collar`, `piko:bell`, `piko:goggles`, `piko:pads` |

Le registre est synchronisé avec les clients.

## 2. Une amélioration

Une `PikoCatUpgrade` est un **emplacement** sur le chat. Elle porte :

- ses **objets**, un par niveau : le premier donne le niveau 1, le deuxième le niveau 2, et ainsi de suite ;
- son **effet** (`PikoCatUpgradeEffect`) : deux rappels, sur le chat et sur l'épaule.

```java
public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MonAddon.MOD_ID);
public static final DeferredItem<Item> CAPE_SIMPLE = ITEMS.registerSimpleItem("cape_simple", new Item.Properties().stacksTo(1));
public static final DeferredItem<Item> CAPE_ROYALE = ITEMS.registerSimpleItem("cape_royale", new Item.Properties().stacksTo(1));

public static final DeferredRegister<PikoCatUpgrade> UPGRADES =
        DeferredRegister.create(PikoRegistries.PIKOCAT_UPGRADE_KEY, MonAddon.MOD_ID);

public static final DeferredHolder<PikoCatUpgrade, PikoCatUpgrade> CAPE = UPGRADES.register("cape",
        () -> new PikoCatUpgrade(List.of(CAPE_SIMPLE, CAPE_ROYALE), new CapeEffect()));

// dans le constructeur du mod
ITEMS.register(modBus);
UPGRADES.register(modBus);
```

Les objets sont les vôtres : donnez-leur une recette, un nom et une infobulle qui dit ce que fait l'amélioration. Piko n'ajoute
rien à leur infobulle.

## 3. La pose

- Un clic droit sur son PikoCat, avec un objet de l'amélioration, pose ce niveau. L'objet est consommé.
- Un autre niveau du même emplacement **remplace** le premier : l'objet de l'ancien niveau revient au joueur (à ses pieds si son
  inventaire est plein). Le même niveau ne fait rien.
- La **clé à molette** rend tous les objets posés, ceux de Piko et ceux des addons.
- Le chat tué par `/kill` lâche ses objets.

`PikoCatUpgrade.forItem(stack)` donne l'amélioration et le niveau d'un objet, `levelOf(stack)` et `stackOf(niveau)` passent de
l'un à l'autre.

## 4. Les effets

Les deux rappels sont appelés côté serveur, une fois par seconde, pour **chaque amélioration d'addon du registre**, même absente.
Le niveau vaut 0 quand l'amélioration n'est pas là : c'est avec 0 qu'on retire ce qu'on avait mis.

| Rappel | Appelé pour | Niveau |
|---|---|---|
| `tick(TamableAnimal cat, int level)` | chaque PikoCat dans le monde, même endormi (K.O.) | celui posé sur ce chat, 0 sans elle |
| `shoulderTick(Player owner, int level)` | chaque joueur | celui du chat sur son épaule ; 0 sans chat, chat endormi ou sans elle |

```java
class CapeEffect implements PikoCatUpgradeEffect {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "cape");

    @Override
    public void tick(TamableAnimal cat, int level) {
        AttributeInstance armor = cat.getAttribute(Attributes.ARMOR);
        armor.removeModifier(ID);
        if (level > 0) {
            armor.addTransientModifier(new AttributeModifier(ID, 4 * level, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @Override
    public void shoulderTick(Player owner, int level) {
        if (level > 0) {
            owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
        }
    }
}
```

Sur l'épaule, le chat n'est plus une entité : c'est le maître qu'on modifie. Au sol, `tick` est appelé même pendant le sommeil
du chat (testez `cat.getHealth()` ou votre propre état si besoin) ; sur l'épaule, `shoulderTick` reçoit 0 pendant ce sommeil.

Posez toujours des modificateurs **temporaires** (`addTransientModifier`), reposés à chaque appel, comme ici : ils ne sont pas
sauvegardés, et disparaissent d'eux-mêmes quand le chat monte sur l'épaule ou quand votre addon est retiré. Un modificateur
permanent resterait sur le chat pour toujours si l'addon était retiré, car plus aucun appel avec 0 n'arriverait.

## 5. La sauvegarde

Les améliorations sont rangées dans le tag `upgrades` du chat. Celles de Piko gardent leurs clés de toujours (`claws`, `collar`,
`bell`, `goggles`, `pads`) : un monde peut revenir à un jar plus ancien. Celles des addons y sont écrites sous leur identifiant
entier, avec leur niveau (`"monaddon:cape": 2`).

**Un addon retiré ne fait rien perdre.** Son amélioration reste sur le chat, avec son niveau, et se réécrit sans changement. En
attendant, elle ne fait rien, et la clé à molette la laisse sur le chat (son objet n'existe plus). Elle revient quand l'addon
revient.

## 6. Les pièges

- **Pas de rendu sur le modèle.** Le modèle du PikoCat ne montre que les améliorations de Piko (collier, clochette, lunettes,
  griffes, coussinets). Une amélioration d'addon ne se voit pas sur le chat, et le client ne connaît pas son niveau.
- **`/kill` perd les améliorations inconnues** : le chat lâche les objets qu'il peut, et celles dont l'addon est absent n'en ont pas.
- **Un objet déjà pris.** La pose prend la première amélioration du registre dont un objet est celui tenu. Ne réutilisez pas un
  objet de Piko ou d'un autre addon, ni un objet qui a déjà un rôle sur le chat : un colorant, les croquettes stellaires ou la clé
  à molette ne feraient plus leur travail.
- **Un niveau maximal qui baisse.** Si une nouvelle version de votre addon a moins de niveaux, un chat garde son ancien niveau :
  il est sauvegardé tel quel, mais les rappels reçoivent votre nouveau maximum, et la clé à molette comme un remplacement rendent
  l'objet de ce maximum.
- **Les effets de Piko ne sont pas des rappels.** Les griffes, le collier, la clochette, les lunettes et les coussinets restent dans
  son code : leur entrée du registre a l'effet `PikoCatUpgradeEffect.NONE`, et leurs rappels ne sont pas appelés.
- **Côté serveur seulement.** Ce qui doit se voir chez le client passe par vos paquets, ou par ce que Minecraft synchronise déjà
  (effets, attributs).
- **Un rappel qui lève une exception** ne fait pas planter le serveur : Piko l'écrit une fois au journal et passe à l'amélioration suivante ([les erreurs d'un addon](erreurs.md)).
