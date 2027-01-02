# AppleSkin for 1.8.9

A port of [AppleSkin](https://github.com/squeek502/AppleSkin) by squeek502, from its branches for 1.10.2 and 1.12, which
are in the public domain (Unlicense, `LICENSE`). There was none for 1.8.9. A mod of its own, not part of modern189.

- Saturation, exhaustion and the food in hand on the hunger bar, food values under tooltips, and a line in F3.
- The game sends saturation now and then and exhaustion never. With the mod on the server too, both are exact.
- The box under tooltips needs `RenderTooltipEvent` from modern189 1.0.43 (`forge/patches/0038`). Without it, the rest is
  meant to work (not tested). The same goes for settings, which use modern189's `@Config`.
- With AppleCore only the server part runs: AppleCore draws all of this itself.
- When saturation is 0 the game shakes the hunger bar. The blinking food does not shake with it, as in the source.

## Different from the source

| | 1.10.2 and 1.12 | Here |
|---|---|---|
| Food you cannot eat now | Its saturation blinks on a full bar | Nothing blinks |
| Blinking | 20 steps a second, and it starts anywhere | Every frame, and it starts when you take the food in hand |
| Messages from the server | Two kinds, one for each 0.01 of exhaustion, to every player | One, when the bar moves by a pixel, to players with the mod |
| After a respawn or another dimension | Old exhaustion until it changes | Sent again |
| Where the server looks | At every living thing, every tick | At players |
| A tooltip at the left edge | The box leaves the screen | It stays on it |
| The box | Grey | As dark as the tooltip |
| Tooltip settings | Two switches | Always, with shift, never |

Build and test: `tools/build-port.ps1 -Name AppleSkin -Test`. Without a game, it compares every food at every level of
hunger with what the game comes to. `SkinTest` is for a game: what reaches the client, pictures and the settings screen.
