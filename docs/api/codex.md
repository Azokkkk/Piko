# Le Codex

[← Sommaire de l'API](README.md)

Le Codex est le livre en jeu de Piko. Il affiche à gauche la liste des chapitres, rangés par acte, et à droite le texte du
chapitre choisi. Le bouton « Voir le tuto 3D » ouvre la scène Ponder de l'icône du chapitre. Un addon y ajoute ses chapitres par
le registre `piko:codex_chapter`.

## `CodexChapter`

```java
public record CodexChapter(int act, int order, Supplier<? extends ItemLike> icon)
```

| Champ | Rôle |
|---|---|
| `act` | L'acte du chapitre, de 1 à `CodexChapter.ACTS` (5). Une autre valeur lève `IllegalArgumentException`. |
| `order` | Le rang dans l'acte. Plus petit, plus haut. N'importe quel `int`. |
| `icon` | L'objet affiché à côté du titre. C'est aussi lui qui choisit le tuto 3D. |

| Méthode statique | Résultat |
|---|---|
| `CodexChapter.titleKey(id)` | `codex.<espace>.<chemin>.title` |
| `CodexChapter.textKey(id)` | `codex.<espace>.<chemin>.text` |

## Les actes et les chapitres de Piko

Les chapitres sont rangés par acte, puis par `order`, puis par identifiant. Piko prend les dizaines, ce qui laisse de la place
pour intercaler un chapitre d'addon entre deux chapitres de Piko.

| Acte | Titre (FR / EN) | Chapitres de Piko (`order`) |
|---|---|---|
| 1 | Les débuts / First steps | `start` 0, `energy` 10, `pikocat` 20 |
| 2 | L'usine / The factory | `pipes` 30, `machines` 40, `storage` 50, `autocraft` 60, `gadgets` 70 |
| 3 | La forge des étoiles / Star forge | `forge` 80, `tools` 90, `altar` 100, `armor` 110, `chemistry` 120, `crafting_cpu` 130 |
| 4 | Fin de jeu / Endgame | `reactor` 140, `teleporters` 150, `stellaria` 160, `sanctuary` 170 |
| 5 | Annexe / Appendix | `compat` 180 |

Par exemple, un chapitre placé en acte 3 avec `order` 105 apparaît entre l'autel et les armures. Avec `order` 135, il apparaît
après le cœur de fabrication.

Quand deux chapitres ont le même acte et le même `order`, leur identifiant les départage, avec `ResourceLocation.compareTo` : le
chemin d'abord, puis l'espace de noms. L'ordre ne change donc pas d'un lancement à l'autre. Il vaut tout de même mieux choisir
un `order` libre.

## Exemple complet

```java
public final class MonAddonCodex {
    public static final DeferredRegister<CodexChapter> CHAPTERS =
            DeferredRegister.create(PikoRegistries.CODEX_CHAPTER_KEY, MonAddon.MOD_ID);

    // acte 3, entre l'autel (100) et les armures (110)
    public static final DeferredHolder<CodexChapter, CodexChapter> ADN =
            CHAPTERS.register("adn", () -> new CodexChapter(3, 105, MonAddonItems.SEQUENCEUR));

    private MonAddonCodex() {}
}
```

Le titre et le texte s'écrivent dans le fournisseur de langues (voir [les textes](textes.md)) :

```java
codexChapter(ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "adn"),
        "L'ADN des ressources", "Resource DNA",
        "Le séquenceur lit l'ADN d'un minerai…\nDeuxième paragraphe…",
        "The sequencer reads the DNA of an ore…\nSecond paragraph…");
```

Mise en forme du texte :

- un `\n` sépare deux paragraphes, et le Codex laisse lui-même une ligne vide entre eux (pas besoin de `\n\n`) ;
- le Codex coupe les lignes lui-même à la largeur de la colonne ;
- le texte défile à la molette quand il est plus long que la page.

## Valeurs dynamiques : `CodexTextArgs`

Le texte d'un chapitre peut contenir des `%s`. Leurs valeurs sont calculées **à chaque ouverture du chapitre**, côté client :

```java
// dans le constructeur @Mod(dist = Dist.CLIENT) de l'addon
CodexTextArgs.register(ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "adn"),
        () -> new Object[] {
                MonAddonKeys.SCAN.getTranslatedKeyMessage(),               // la touche telle que le joueur l'a reglee
                Component.translatable(ModList.get().isLoaded("mekanism")
                        ? "codex.monaddon.adn.mekanism" : "codex.monaddon.adn.seul")
        });
```

| Méthode | Rôle |
|---|---|
| `CodexTextArgs.register(id, supplier)` | Associe les valeurs au chapitre `id`. Un second enregistrement pour le même `id` remplace le premier. |
| `CodexTextArgs.get(id)` | Les valeurs du chapitre, ou un tableau vide s'il n'en a pas. Piko l'appelle lui-même. |

S'il y a plus de `%s` que de valeurs, Minecraft affiche le texte brut, `%s` compris.

## La liste des chapitres

- Avec les 19 chapitres de Piko, la liste tient dans le cadre, au pixel près.
- Dès qu'un addon ajoute un chapitre, elle défile à la molette, et une barre fine apparaît à droite de la liste.
- Les flèches du clavier passent d'un chapitre à l'autre, et la liste suit pour garder le chapitre choisi visible.
- Le titre d'un chapitre doit tenir dans la colonne : environ 145 pixels de police, soit une vingtaine de caractères. Un titre plus long est coupé net au bord de la liste.

## Pièges

- **`act` hors de 1 à 5.** Le jeu refuse de démarrer, avec `acte 6 hors de 1..5`.
- **Titre ou texte manquant.** Le Codex affiche la clé brute (`codex.monaddon.adn.title`). Il faut écrire les deux langues.
- **`CodexTextArgs` côté serveur.** La classe se trouve dans `fr.piko.api.client` : on l'appelle uniquement depuis le code
  client.
- **Un fournisseur d'arguments qui lève une exception** ne fait pas planter le Codex : Piko l'écrit une fois au journal et affiche le texte sans arguments, avec ses `%s`. Gardez-le simple et ne lisez pas l'état du monde sans vérifier qu'il existe ([les erreurs d'un addon](erreurs.md)).
