# Piko

*[Version française](README.md)*

Piko is a **NeoForge 1.21.1** Minecraft mod about industry and space exploration: electric machines, digital storage and autocrafting, modular armor, an endgame reactor, bosses, and **Stellaria**, a dimension of floating islands under the stars.

![Stellaria](docs/images/403_recifs_celestes.webp)

## Features

- **Energy**: combustion and geothermal generators, solar panels, batteries, cables and a wireless charger.
- **Machines**: crusher, purifier, electric furnace, alloy smelter, press, circuit assembler, transmuter, distiller, with up to 8 upgrades each; item and fluid pipes.
- **Stellar Forge**: tools, imbuements and stellar materials.
- **Nova Armor**: a 3D armor that takes modules.
- **Digital storage**: disks, terminal, wireless terminal, autocrafting with patterns and a molecular assembler.
- **Stellar Reactor**: the endgame power source.
- **Teleporters** and **Stellaria**: biomes, creatures, dungeons and bosses.
- **PikoCat**: a pet that follows you around.
- In-game **Codex** and **animated 3D tutorials** (Ponder) for every system.
- **French** and **English** translations.

The [player guide](docs/GUIDE.md) (in French) covers everything in detail.

## Gallery

| | | |
|---|---|---|
| <img src="docs/images/147_parcours_usine.webp" alt="Machines" width="280"> | <img src="docs/images/6b_centrale_cablee.webp" alt="Wired power plant" width="280"> | <img src="docs/images/13_terminal.webp" alt="Storage terminal" width="280"> |
| Machines | Wired power plant | Storage terminal |
| <img src="docs/images/9_modules.webp" alt="Nova Armor modules" width="280"> | <img src="docs/images/70_armure_face.webp" alt="Nova Armor" width="280"> | <img src="docs/images/28_forge_interface.webp" alt="Stellar Forge" width="280"> |
| Nova Armor modules | Nova Armor | Stellar Forge |
| <img src="docs/images/75_reacteur_tailles.webp" alt="Stellar Reactor" width="280"> | <img src="docs/images/77_reacteur_ecran.webp" alt="Reactor controller" width="280"> | <img src="docs/images/400_jardins_lunaires.webp" alt="Stellaria: lunar gardens" width="280"> |
| Stellar Reactor | Reactor controller | Stellaria: lunar gardens |
| <img src="docs/images/432_spectre_de_givre.webp" alt="Frost wraith" width="280"> | <img src="docs/images/121_baleines.webp" alt="Sky whales" width="280"> | <img src="docs/images/160_archonte_eveil.webp" alt="Boss: the Archon" width="280"> |
| Frost wraith | Sky whales | Boss: the Archon |

## Installation

| | |
|---|---|
| Minecraft | 1.21.1 |
| Loader | NeoForge 21.1.265 or newer |
| Java | 21 |
| Side | client **and** server (both need the mod) |

Ponder and Flywheel, which power the 3D tutorials, are **bundled** in the Piko jar.

### Integrations (all optional)

| Mod | What Piko adds |
|---|---|
| [JEI](https://modrinth.com/mod/jei) | every Piko machine recipe |
| [Create](https://modrinth.com/mod/create) 6.0.10+ | kinetic dynamo and electric motor, Create recipes in Piko machines and the other way round |
| [Mekanism](https://modrinth.com/mod/mekanism) 10.7+ | chemical disk, Mekanism recipes in Piko machines |
| [Mystical Agriculture](https://modrinth.com/mod/mystical-agriculture) 8.0.29+ | seeds for Piko's resources |
| [Curios](https://modrinth.com/mod/curios) 9+ | wireless terminal worn as an accessory |

## PikoFarm, the addon

The [`addons/pikofarm`](addons/pikofarm) folder holds **PikoFarm**, an addon that replicates materials from their DNA. It only uses [Piko's public API](docs/api/README.md), so it doubles as a full addon example. It ships as a separate jar and requires Piko.

## Building

You need JDK 21 (`mise.toml` installs one with [mise](https://mise.jdx.dev/)).

```bash
./gradlew build                          # builds Piko and PikoFarm, runs JUnit tests
./gradlew runGameTestServer              # in-world GameTests (with Create)
./gradlew runGameTestServer -Ppiko.noCreate=true   # GameTests without Create
./gradlew runClient                      # development client (with Create and JEI)
./gradlew runData                        # regenerates models, recipes, translations and tags
```

Jars land in `build/libs/` (Piko, plus `piko-<version>-api.jar` for addons) and `addons/pikofarm/build/libs/`.

Launch flags: `-Ppiko.noCreate=true`, `-Ppiko.mekanism=true`, `-Ppiko.mystical=true`, `-Ppiko.curios=true`.

## Writing an addon

The public API (`fr.piko.api`) is documented (in French) in [`docs/api`](docs/api/README.md): machines, energy, storage network, autocrafting, reactor, armor modules, Codex, bosses and more.

## Assets

Textures, models and sounds ship with the mod sources (`src/main/resources`, `src/generated/resources`). Machine, pipe and cable style is inspired by Oritech (Rearth, CC0 1.0), with a touch of Mekanism and AE2: nothing is copied, everything is redrawn. See [ASSETS-LICENSE.md](ASSETS-LICENSE.md) for where assets come from.

## License

- Code: [MIT](LICENSE).
- Assets (textures, models, sounds, music): all rights reserved, see [ASSETS-LICENSE.md](ASSETS-LICENSE.md).

Modpacks may include Piko without asking.

## Reporting a bug

Open an [issue](https://github.com/Azokkkk/Piko/issues) with your Piko and NeoForge versions, your mod list and `logs/latest.log` (or the crash report).
