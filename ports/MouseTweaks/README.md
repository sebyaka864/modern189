# Mouse Tweaks for 1.8.9

[Mouse Tweaks](https://github.com/CleanroomMC/MouseTweaks) by YaLTeR, from CleanroomMC's version for 1.12 (3.2.1, BSD,
`LICENSE`). A mod of its own, not part of modern189. Its name for other mods is `MouseTweaks`, as it was in 1.8.9, and
screens that use its old interface (`IMTModGuiContainer`) work.

- Right button held with an item: one goes in every slot you pass, and again when you pass a second time.
- Left button held with an item: the same items join it. With shift, they move to the other inventory.
- Shift and the left button: every item you pass moves to the other inventory. modern189 does this one by itself, and
  leaves it to this mod when it is installed.
- Wheel over an item: down moves it to the other inventory one by one, up brings it back.

## Different from the source

| | 3.2.1 for 1.12 | Here |
|---|---|---|
| Another mod | Needs MixinBooter | Needs none |
| A click or a turn of the wheel another mod took, such as JEI over its list | Used here too | Left alone. "Scroll handling", which chose between the two, did nothing and is gone |
| The wheel on a slot that gives nothing | The item it would go to is taken, and the clicks repeat up to 100 times | It stops after one click |
| The wheel on a result, with another item in hand | That item is put down | Nothing happens |
| Settings of the old mod for 1.8.9 | | `config/MouseTweaks.cfg` is read for where they start, and not changed |
| Who turns it off for a screen | A list other mods can add to | The old interface, and ProjectE's condenser |

Settings are in the mod list, under Config. They need the `@Config` of modern189; with another Forge, the old file is the
place to change them.

Build and test: `tools/build-port.ps1 -Name MouseTweaks -Test`. Without a game, it clicks through the game's own chest,
furnace and crafting grid, and checks in 40,000 random steps that nothing is lost or made. `TweaksTest` is for a game.
