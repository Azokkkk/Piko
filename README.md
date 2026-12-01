# Piko

*[English version](README.en.md)*

Piko est un mod Minecraft **NeoForge 1.21.1** d'industrie et d'exploration spatiale : machines électriques, stockage informatique et fabrication automatique, armure à modules, réacteur de fin de jeu, boss, et **Stellaria**, une dimension d'îles flottantes sous les étoiles.

![Stellaria](docs/images/403_recifs_celestes.webp)

## Contenu

- **Énergie** : générateurs à combustion et géothermique, panneaux solaires, batteries, câbles et chargeur sans fil.
- **Machines** : broyeur, purificateur, four électrique, fonderie d'alliage, presse, assembleur de circuits, transmutateur, distillateur, avec jusqu'à 8 améliorations ; tuyaux d'objets et de liquides.
- **Forge Stellaire** : outils, imprégnations et matériaux stellaires.
- **Armure Nova** : une armure en 3D qui reçoit des modules.
- **Stockage informatique** : disques, terminal, terminal sans fil, fabrication automatique avec motifs et assembleur moléculaire.
- **Réacteur Stellaire** : la source d'énergie de fin de jeu.
- **Téléporteurs** et **Stellaria** : biomes, créatures, donjons et boss.
- **PikoCat** : une mascotte qui t'accompagne.
- **Codex** en jeu et **tutos 3D animés** (Ponder) pour chaque système.
- Textes en **français** et en **anglais**.

Le [guide du joueur](docs/GUIDE.md) (en français) décrit tout en détail.

## Galerie

| | | |
|---|---|---|
| <img src="docs/images/147_parcours_usine.webp" alt="Machines" width="280"> | <img src="docs/images/6b_centrale_cablee.webp" alt="Centrale câblée" width="280"> | <img src="docs/images/13_terminal.webp" alt="Terminal de stockage" width="280"> |
| Machines | Centrale câblée | Terminal de stockage |
| <img src="docs/images/9_modules.webp" alt="Modules de l'armure Nova" width="280"> | <img src="docs/images/70_armure_face.webp" alt="Armure Nova" width="280"> | <img src="docs/images/28_forge_interface.webp" alt="Forge Stellaire" width="280"> |
| Modules de l'armure Nova | Armure Nova | Forge Stellaire |
| <img src="docs/images/75_reacteur_tailles.webp" alt="Réacteur Stellaire" width="280"> | <img src="docs/images/77_reacteur_ecran.webp" alt="Contrôleur du réacteur" width="280"> | <img src="docs/images/400_jardins_lunaires.webp" alt="Stellaria : jardins lunaires" width="280"> |
| Réacteur Stellaire | Contrôleur du réacteur | Stellaria : jardins lunaires |
| <img src="docs/images/432_spectre_de_givre.webp" alt="Spectre de givre" width="280"> | <img src="docs/images/121_baleines.webp" alt="Baleines du ciel" width="280"> | <img src="docs/images/160_archonte_eveil.webp" alt="Boss : l'Archonte" width="280"> |
| Spectre de givre | Baleines du ciel | Boss : l'Archonte |

## Installation

| | |
|---|---|
| Minecraft | 1.21.1 |
| Chargeur | NeoForge 21.1.265 ou plus récent |
| Java | 21 |
| Côté | client **et** serveur (les deux doivent avoir le mod) |

Ponder et Flywheel, qui font les tutos 3D, sont **inclus** dans le jar de Piko.

### Compatibilités (toutes optionnelles)

| Mod | Ce que Piko ajoute |
|---|---|
| [JEI](https://modrinth.com/mod/jei) | toutes les recettes des machines Piko |
| [Create](https://modrinth.com/mod/create) 6.0.10+ | dynamo cinétique et moteur électrique, recettes de Create dans les machines Piko et l'inverse |
| [Mekanism](https://modrinth.com/mod/mekanism) 10.7+ | disque chimique, recettes de Mekanism dans les machines Piko |
| [Mystical Agriculture](https://modrinth.com/mod/mystical-agriculture) 8.0.29+ | graines des ressources de Piko |
| [Curios](https://modrinth.com/mod/curios) 9+ | terminal sans fil porté en accessoire |

## PikoFarm, l'addon

Le dossier [`addons/pikofarm`](addons/pikofarm) contient **PikoFarm**, un addon qui reproduit les matières par leur ADN. Il ne s'appuie que sur l'[API publique de Piko](docs/api/README.md), ce qui en fait aussi un exemple complet d'addon. Il se publie en jar à part et demande Piko.

## Compiler

Il faut un JDK 21 (le fichier `mise.toml` en installe un avec [mise](https://mise.jdx.dev/)).

```bash
./gradlew build                          # compile Piko et PikoFarm, lance les tests JUnit
./gradlew runGameTestServer              # GameTests en monde (avec Create)
./gradlew runGameTestServer -Ppiko.noCreate=true   # GameTests sans Create
./gradlew runClient                      # jeu de développement (avec Create et JEI)
./gradlew runData                        # régénère modèles, recettes, traductions et tags
```

Les jars se trouvent dans `build/libs/` (Piko, et `piko-<version>-api.jar` pour les addons) et `addons/pikofarm/build/libs/`.

Options de lancement : `-Ppiko.noCreate=true`, `-Ppiko.mekanism=true`, `-Ppiko.mystical=true`, `-Ppiko.curios=true`.

## Écrire un addon

L'API publique (`fr.piko.api`) est documentée dans [`docs/api`](docs/api/README.md) : machines, énergie, réseau de stockage, fabrication automatique, réacteur, modules de l'armure, Codex, boss, et plus.

## Ressources

Les textures, modèles et sons sont déjà dans les sources du mod (`src/main/resources`, `src/generated/resources`).

Le style des machines, tuyaux et câbles s'inspire d'Oritech (Rearth, CC0 1.0), avec un peu de Mekanism et d'AE2 : rien n'est copié, tout est redessiné. Voir [ASSETS-LICENSE.md](ASSETS-LICENSE.md) pour l'origine des ressources.

## Licence

- Code : [MIT](LICENSE).
- Ressources (textures, modèles, sons, musiques) : tous droits réservés, voir [ASSETS-LICENSE.md](ASSETS-LICENSE.md).

Les modpacks peuvent inclure Piko sans demander.

## Signaler un problème

Ouvre un ticket dans [Issues](https://github.com/Azokkkk/Piko/issues) avec la version de Piko, de NeoForge, la liste des mods et le fichier `logs/latest.log` (ou le rapport de plantage).
