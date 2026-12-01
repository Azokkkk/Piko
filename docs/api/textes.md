# Les textes en deux langues : `PikoLanguageProvider`

[← Sommaire de l'API](README.md)

Chez Piko, chaque texte visible existe en **français** (`fr_fr`) et en **anglais** (`en_us`). Les deux versions sont écrites
côte à côte, dans un seul fournisseur de datagen, pour qu'aucune ne soit oubliée. `PikoLanguageProvider` donne cette façon de
faire aux addons. Piko l'utilise lui-même (`PikoLang` en hérite).

## Principe

On écrit **une** classe, et on l'inscrit **deux** fois, une par langue. Chaque méthode reçoit le texte dans les deux langues et
écrit celui de la langue en cours.

```java
public class MonAddonLang extends PikoLanguageProvider {
    public MonAddonLang(PackOutput output, String locale) {
        super(output, MonAddon.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        item(MonAddonItems.BRIN_ADN, "Brin d'ADN", "DNA Strand");
        block(MonAddonBlocks.SEQUENCEUR, "Séquenceur", "Sequencer");
        key("gui.monaddon.stabilite", "Stabilité : %s %%", "Stability: %s %%");
        codexChapter(ResourceLocation.fromNamespaceAndPath(MonAddon.MOD_ID, "adn"),
                "L'ADN des ressources", "Resource DNA",
                "Le texte du chapitre…", "The chapter text…");
        if (french()) {
            // un cas qui n'existe qu'en francais (rare)
        }
    }
}

public final class MonAddonDataGen {
    public static void gather(GatherDataEvent event) {
        PackOutput output = event.getGenerator().getPackOutput();
        event.getGenerator().addProvider(event.includeClient(), new MonAddonLang(output, "fr_fr"));
        event.getGenerator().addProvider(event.includeClient(), new MonAddonLang(output, "en_us"));
    }
}
```

On lance ensuite `./gradlew runData`. Les fichiers `assets/monaddon/lang/fr_fr.json` et `en_us.json` sont générés.

## Méthodes

| Méthode | Clé écrite | Remarque |
|---|---|---|
| `key(key, fr, en)` | `key` | Pour n'importe quel texte : écran, infobulle, message. |
| `item(item, fr, en)` | `item.<espace>.<nom>` | Prend un `Supplier<? extends Item>`, par exemple un `DeferredItem`. |
| `block(block, fr, en)` | `block.<espace>.<nom>` | Prend un `Supplier<? extends Block>`. L'objet du bloc utilise la même clé. |
| `codexChapter(id, titreFr, titreEn, texteFr, texteEn)` | `codex.<espace>.<chemin>.title` et `.text` | Voir [le Codex](codex.md). |
| `frenchOnly(key, fr)` | `key`, dans `fr_fr` seulement | Pour traduire la clé d'un autre mod qui n'a que son anglais. Rien n'est écrit dans `en_us.json`. |
| `french()` | — | Vaut vrai quand le fournisseur écrit `fr_fr.json`. |
| `add(…)` | — | Les méthodes de `LanguageProvider` restent disponibles pour un cas à une seule langue. |

## Règles de Piko pour les textes

- **Toujours les deux langues.** Une clé sans anglais (ou sans français) s'affiche brute pour la moitié des joueurs.
- **Le français d'abord**, et un français naturel, pas une traduction mot à mot de l'anglais.
- **Les espaces insécables du français.** On met ` ` avant `:`, `;`, `?` et `!`, et à l'intérieur de `« »`, quand la
  coupure de ligne gênerait.
- **Les nombres.** Le français s'écrit `1 000 mB`, l'anglais `1,000 mB`. Une valeur calculée passe par un `%s` et non par le
  texte.
- **`%%` pour un signe pour cent** dans un texte qui contient des `%s`.

## Pièges

- **Un fournisseur inscrit une seule fois.** Une des deux langues manque, sans aucune erreur. Il faut l'inscrire pour `fr_fr`
  et pour `en_us`.
- **Deux fois la même clé.** `LanguageProvider` lève une erreur au datagen : chaque clé ne s'écrit qu'une fois.
- **Un nom d'objet écrit avec `key`.** Ça fonctionne, mais `item(…)` calcule la bonne clé à partir de l'objet et suit un
  changement de nom.
