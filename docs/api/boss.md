# Les récompenses des boss

[← Sommaire de l'API](README.md)

Depuis le lot A7e (API 0.16.0), les récompenses des boss de Stellaria sont des **tables de butin** (l'Étoile mourante les a
rejointes en 0.18.0, le Chronarque en 0.20.0, le Dévoreur d'étoiles en 0.21.0). Un addon ou un datapack peut les compléter ou les remplacer, sans toucher au code de Piko.

Les clés sont dans `fr.piko.api.boss.PikoBossRewards`.

## 1. Les tables

| Boss | Clé | Table | Ce que Piko y met |
|---|---|---|---|
| L'Archonte | `PikoBossRewards.ARCHON` | `piko:boss_rewards/archon` | un halo de l'Archonte et un trophée de l'Archonte |
| Le Léviathan du néant | `PikoBossRewards.VOID_LEVIATHAN` | `piko:boss_rewards/void_leviathan` | un cœur du néant et un trophée du Léviathan |
| L'Étoile mourante | `PikoBossRewards.DYING_STAR` | `piko:boss_rewards/dying_star` | un trophée de l'Étoile et 2 cendres de naine blanche (la relique Nova s'y ajoute par le code, voir plus bas) |
| Le Chronarque | `PikoBossRewards.CHRONARCH` | `piko:boss_rewards/chronarch` | un trophée du Chronarque et 2 rouages d'éternité (la relique Contretemps s'y ajoute par le code, voir plus bas) |
| Le Dévoreur d'étoiles | `PikoBossRewards.STAR_DEVOURER` | `piko:boss_rewards/star_devourer` | un trophée du Dévoreur (la relique Horizon s'y ajoute par le code, voir plus bas) |

Ce sont des tables de type `minecraft:entity`, à un tirage par objet, sans condition. La **relique Nova** de l'Étoile mourante,
la **relique Contretemps** du Chronarque et la **relique Horizon** du Dévoreur d'étoiles ne viennent pas de la table : Piko les
ajoute à la part de chaque participant par le code, toujours à sa première victoire contre ce boss (tant qu'il n'a pas le progrès
`piko:dying_star`, `piko:chronarch` ou `piko:star_devourer`), puis une fois sur cinq. Vider la table ne les retire donc pas.

## 2. Ce que reçoit chaque participant

À la victoire, **chaque participant** à 48 blocs ou moins du boss reçoit sa propre part :

- **un tirage de la table** du boss, rien que pour lui ;
- l'**XP** du boss (300 pour l'Archonte, 400 pour le Léviathan, 1 000 pour l'Étoile mourante, 1 500 pour le
  Chronarque, 2 500 pour le Dévoreur d'étoiles) ;
- le **progrès** du boss (`piko:archon`, `piko:void_leviathan`, `piko:dying_star`, `piko:chronarch` ou `piko:star_devourer`).

L'XP et le progrès ne viennent pas de la table : un datapack qui vide la table les laisse en place.

La part arrive dans l'inventaire du joueur. Ce qui ne tient pas tombe au **point de retour** de l'arène. Il y tombe sans élan et
ne disparaît jamais, et seul ce joueur peut le ramasser. Un participant **mort** pendant le combat retrouve toute sa part au point
de retour, et son XP en orbes.

Chaque tirage se fait dans ce contexte :

| Paramètre | Valeur |
|---|---|
| `this_entity` | le boss |
| `origin` | la position du boss |
| `damage_source` | une attaque du joueur |
| `attacking_entity` | le joueur |
| `direct_attacking_entity` | le joueur |
| `last_damage_player` | le joueur |
| chance | la Chance du joueur (attribut `minecraft:generic.luck`) |

Les conditions et fonctions de butin d'entité marchent donc comme sur un monstre tué de la main de ce joueur :
`minecraft:killed_by_player`, `minecraft:random_chance_with_enchanted_bonus` ou `minecraft:enchanted_count_increase` avec le
butin (*looting*) de son arme, `minecraft:entity_properties` sur `this` (le boss), `attacker`, `direct_attacker` ou
`attacking_player` (le joueur), les `bonus_rolls` et la `quality` des entrées selon sa chance. Seule différence : le tireur direct
est toujours le joueur, même s'il a frappé à l'arc.

## 3. Compléter une table : un modificateur de butin global

C'est la bonne façon pour un addon : ce qu'il ajoute s'additionne à ce que Piko donne, et à ce que d'autres addons ajoutent.
NeoForge fournit le modificateur `neoforge:add_table`, qui tire une autre table en plus.

`data/neoforge/loot_modifiers/global_loot_modifiers.json` :

```json
{
  "replace": false,
  "entries": ["monaddon:archon_bonus"]
}
```

`data/monaddon/loot_modifiers/archon_bonus.json` :

```json
{
  "type": "neoforge:add_table",
  "conditions": [
    { "condition": "neoforge:loot_table_id", "loot_table_id": "piko:boss_rewards/archon" }
  ],
  "table": "monaddon:boss/archon_bonus"
}
```

`data/monaddon/loot_table/boss/archon_bonus.json` est une table ordinaire, par exemple un éclat de votre addon pour chaque
participant :

```json
{
  "type": "minecraft:entity",
  "pools": [
    { "rolls": 1, "entries": [ { "type": "minecraft:item", "name": "monaddon:archon_shard" } ] }
  ]
}
```

En datagen, `GlobalLootModifierProvider` de NeoForge écrit les deux premiers fichiers avec
`add("archon_bonus", new AddTableLootModifier(new LootItemCondition[] {LootTableIdCondition.builder(PikoBossRewards.ARCHON.location()).build()}, MA_TABLE))`.

## 4. Remplacer une table : un datapack

Un datapack qui écrit `data/piko/loot_table/boss_rewards/archon.json` remplace la table de Piko. Il change alors ce que **tous**
les joueurs reçoivent, et Piko ne peut plus ajouter d'objet à cette table dans une version suivante. Gardez cela pour un serveur
qui règle ses récompenses, pas pour un addon.

## 5. Les pièges

- **`"replace": true`** dans `global_loot_modifiers.json` efface les modificateurs des autres mods. Laissez toujours `false`.
- **Une table vidée ou retirée** ne fait pas planter le combat : le participant ne reçoit aucun objet, mais garde son XP et son
  progrès.
- **Le butin du boss lui-même** (`piko:entities/archon`, ce que le boss lâche en mourant) n'est pas la récompense. Un modificateur
  qui vise cette table ne donne rien à chaque participant : il ne touche que le dernier coup, comme pour un monstre.
- **Un tirage par participant.** Un objet que vous ajoutez est donné à chacun. Pour une récompense unique au groupe, il faut votre
  propre code (par exemple sur `LivingDeathEvent`).
- **Un modificateur qui lève une exception** ne fait pas planter le combat : ce participant ne reçoit rien de la table, mais garde son XP et son progrès, et les autres reçoivent leur part ([les erreurs d'un addon](erreurs.md)).
