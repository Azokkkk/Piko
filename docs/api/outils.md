# Le palier des outils et de l'armure stellaire

[← Sommaire de l'API](README.md)

Depuis le lot A7a (API 0.12.0), le palier d'un outil de Piko ou d'une pièce d'armure stellaire est sauvegardé par son
**identifiant** (`piko:astralium`), et non plus par son rang. Un addon peut lire et écrire ce palier, et s'en servir dans ses
progrès, ses recettes ou ses conditions.

Piko ne prévoit **pas** de palier d'addon : la liste ci-dessous est complète. Il n'y a donc pas de registre `piko:tool_tier`, seulement
des identifiants.

## 1. Les identifiants

Ils sont dans `fr.piko.api.tool.PikoToolTiers`, du plus faible au plus fort :

| Constante | Identifiant | Ancien rang |
|---|---|---|
| `STELLARITE` | `piko:stellarite` | 0 |
| `STELLAR_STEEL` | `piko:stellar_steel` | 1 |
| `NEBULITE` | `piko:nebulite` | 2 |
| `ORICHALCUM` | `piko:orichalcum` | 3 |
| `ASTRALIUM` | `piko:astralium` | 4 |
| `ARDENT_CELESTIUM` | `piko:ardent_celestium` | 5 |
| `AURORIUM` | `piko:aurorium` | 6 |
| `ABYSSIUM` | `piko:abyssium` | 7 |

`PikoToolTiers.LEGACY_ORDER` est cette liste, dans cet ordre. C'est la table figée des anciennes sauvegardes : elle ne changera
jamais.

## 2. Le composant `piko:tool_tier`

```java
PikoComponents.TOOL_TIER   // DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>>
```

- **Lire** : `stack.get(PikoComponents.TOOL_TIER.get())` rend l'identifiant, ou `null` pour un objet sans palier. Un outil de Piko
  sans palier est en stellarite.
- **Écrire** : réservé à Piko. Changer le composant seul ne refait ni la durabilité, ni les dégâts, ni la défense de l'objet. Pour
  donner un outil d'un palier, faites-le fabriquer ou monter à l'autel d'imprégnation.
- **Le codec** (`PikoToolTiers.CODEC`) lit un ancien rang (un nombre, par la table figée, borné à 0..7) ou un identifiant, et écrit
  toujours l'identifiant. Un objet d'avant 0.12.0 se lit donc sans conversion à faire.

## 3. Exemple : un progrès d'addon

Un progrès « posséder un outil d'aurorium ». Il passe par `DataComponentPredicate`, qui compare l'identifiant :

```java
ItemPredicate aurorium = ItemPredicate.Builder.item()
        .of(BuiltInRegistries.ITEM.get(PikoApi.id("pickaxe")))
        .hasComponents(DataComponentPredicate.builder()
                .expect(PikoComponents.TOOL_TIER.get(), PikoToolTiers.AURORIUM)
                .build())
        .build();

Advancement.Builder.advancement()
        .addCriterion("aurorium", InventoryChangeTrigger.TriggerInstance.hasItems(aurorium))
        // ...
```

En JSON :

```json
"components": { "piko:tool_tier": "piko:aurorium" }
```

## 4. Les pièges

- **Pas de nouveau palier.** Un identifiant que Piko ne connaît pas n'ajoute pas de palier.
- **Un identifiant inconnu est gardé.** Un objet qui porte un identifiant inconnu (par exemple après un retour à une version
  plus ancienne de Piko) le garde tel quel et le réécrit sans changement. En attendant, il se comporte comme un outil de stellarite.
  L'autel refuse de le faire monter et de l'imprégner, et une pièce d'armure stellaire n'est pas remise à son palier : les deux
  réécriraient l'identifiant.
- **Toujours l'espace de noms.** `"astralium"` seul se lit `minecraft:astralium`, un palier inconnu : écrivez `"piko:astralium"`.
- **Les anciens fichiers de données.** Un progrès ou une recette d'addon qui écrivait le rang (`"piko:tool_tier": 4`) se lit
  toujours, grâce à la table figée. Écrivez quand même l'identifiant dans les nouveaux fichiers.
