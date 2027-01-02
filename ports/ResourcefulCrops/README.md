# Resourceful Crops for 1.8.9

A port of [Resourceful Crops](https://github.com/TehNut/ResourcefulCrops) by TehNut, from its branch for 1.12, which is
under the MIT licence (`LICENSE`). Nothing comes from the older branch for 1.8.9: its licence is another one. A mod of
its own, not part of modern189, because it adds blocks.

- Seeds are files in `config/resourcefulcrops/seeds`, in the format of the 1.12 version. Ids may also be written
  `"minecraft:coal"`, and `{"ore": "ingotTin"}` stands for whichever mod has it.
- Not carried over: models of their own for single seeds (`blockState`, `seed`, `shard` and `pouch` under `overrides`).
- Worlds from the old 1.8.9 version are not converted: its blocks and items have other names.
- Settings use modern189's `@Config`. On another Forge the mod is meant to run with the defaults (not tested).

## Different from the 1.12 source

| | 1.12 | Here |
|---|---|---|
| Light a seed needs | Compared with "and" where "or" is meant: never applied | Applied; light never breaks a crop |
| First start | The default seeds count as equal until they have names, so one file is written | All 53, and those for other mods' metals start working when such a mod is added |
| `growthRequirement` without `maxLight` | Becomes 0 | 15 |
| Shapes `2x2` and `3x3` as the default | Not understood | A choice in the settings screen |
| A broken seed file | Java's error, without the file's name | The file and the reason in the log; the others load |
| A seed whose file was deleted | Becomes the "null" seed | Keeps its name, drops as itself, and works again if the file returns |
| Ore | Tried in every dimension, with stone and netherrack | Overworld and Nether, each with its own stone |
| A random tick | Looks at the 20 blocks around first | Rolls first; the odds are the same |
| Right click on a grown crop | Nothing | Harvests and replants (a setting) |

Build and test: `tools/build-port.ps1 -Name ResourcefulCrops -Test`. It runs the checks in `CropsChecks` in a world
without a game, and builds `CropsTest` for a game, which adds the colours, the pictures and the settings screen.
