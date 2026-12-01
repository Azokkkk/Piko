# Les progrès

[← Sommaire de l'API](README.md)

Depuis le lot A7e (API 0.16.0), un addon accroche ses progrès à l'arbre « Piko » et les accorde **par le code**, comme Piko le fait
pour la victoire sur un boss ou le coffre stellaire. Ses progrès restent dans son propre espace de noms.

Tout est dans `fr.piko.api.advancement.PikoAdvancements`.

## 1. La référence

| Membre | Rôle |
|---|---|
| `ROOT` | `piko:piko`, la racine de l'arbre de Piko, intitulée « Piko » (« Mine ta première stellarite »). |
| `CRITERION` | `"done"`, le nom du critère que `award` remplit. |
| `byCode()` | Le critère à mettre sous ce nom, en datagen : un déclencheur `minecraft:impossible`, que seul le code remplit. |
| `has(ServerPlayer, ResourceLocation)` | Le joueur a-t-il ce progrès ? Faux pour un progrès inconnu du serveur. |
| `award(ServerPlayer, ResourceLocation)` | Accorde le progrès. Un progrès inconnu, ou sans critère `"done"`, est ignoré sans bruit. |

`has` et `award` sont côté serveur. `has` marche pour tout progrès, de Piko, de Minecraft ou d'un addon ; `award`, pour ceux
qui ont le critère `"done"` (ceux de Minecraft ne l'ont pas).

## 2. Un progrès accordé par le code

En datagen, avec l'`AdvancementProvider` de NeoForge :

```java
public final class MesProgres implements AdvancementProvider.AdvancementGenerator {
    public static final ResourceLocation PREMIER_ADN = ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "premier_adn");

    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        Advancement.Builder.advancement()
                .parent(AdvancementSubProvider.createPlaceholder(PikoAdvancements.ROOT.toString()))
                .display(new ItemStack(MesObjets.ECHANTILLON.get()),
                        Component.translatable("advancements.monaddon.premier_adn.title"),
                        Component.translatable("advancements.monaddon.premier_adn.description"),
                        null, AdvancementType.TASK, true, true, false)
                .addCriterion(PikoAdvancements.CRITERION, PikoAdvancements.byCode())
                .save(saver, PREMIER_ADN, files);
    }
}
```

`createPlaceholder` nomme le parent sans le générer : `piko:piko` vient du jar de Piko. Le progrès apparaît alors dans l'onglet
« Piko », sous sa racine.

Ce `save` de NeoForge vérifie que le parent existe, par l'`ExistingFileHelper`. Ajoutez `--existing-mod piko` aux arguments du
`runData` de l'addon : sans lui, le datagen échoue avec « The parent: 'piko:piko' … has not been saved yet! ».

Puis, dans votre code, au bon moment :

```java
if (!PikoAdvancements.has(player, MesProgres.PREMIER_ADN)) {
    // un calcul cher qui ne sert qu'a savoir s'il faut l'accorder
    PikoAdvancements.award(player, MesProgres.PREMIER_ADN);
}
```

`award` d'un progrès déjà obtenu ne fait rien : `has` ne sert qu'à éviter un calcul inutile.

## 3. Un progrès à déclencheur

Un progrès qui se débloque seul (obtenir un objet, entrer dans une dimension…) n'a pas besoin de cette classe : donnez-lui un
déclencheur de Minecraft, comme `InventoryChangeTrigger.TriggerInstance.hasItems(...)`, et le même parent `ROOT`. C'est ainsi que
Piko fait la plupart des siens.

## 4. Les textes

Écrivez le titre et la description en français et en anglais avec votre `PikoLanguageProvider` ([les textes](textes.md)) :

```java
key("advancements.monaddon.premier_adn.title", "Premier ADN", "First DNA");
key("advancements.monaddon.premier_adn.description", "Extrais un échantillon d'ADN", "Extract a DNA sample");
```

Comme chez Piko, la description dit au joueur ce qu'il doit faire.

## 5. Les pièges

- **Sans critère `"done"`**, `award` ne fait rien. Un progrès écrit à la main avec un autre nom de critère ne s'accorde pas par
  cette classe : appelez alors `player.getAdvancements().award(holder, "votre_critere")` vous-même.
- **Un identifiant mal écrit** ne lève aucune erreur : `award` l'ignore. Gardez l'identifiant dans une constante, comme
  `PREMIER_ADN`, et testez qu'il est bien accordé (un GameTest qui appelle `has` après `award`).
- **Un addon retiré fait perdre ses progrès.** Minecraft ignore au chargement les progrès qu'il ne connaît plus, et ne les
  réécrit pas à la sauvegarde du joueur : quand l'addon revient, ses progrès sont à refaire. Un progrès accordé par le code
  s'accorde de nouveau au prochain passage dans votre code ; n'y rangez pas une récompense qu'on ne pourrait pas regagner.
- **Le parent doit exister.** Un progrès au parent mal nommé n'apparaît dans aucun onglet (« Couldn't load advancements » dans le
  journal), mais il reste accordable : le joueur l'obtient sans jamais le voir. `PikoAdvancements.ROOT` évite la faute de frappe.
