# FindMe for 1.8.9

A port of [FindMe](https://github.com/Buuz135/FindMe) by Buuz135, from its branch for 1.12 (MIT, `LICENSE`), with the
item in hand and the marked slots of newer versions. A mod of its own, not part of modern189.

- Point at an item, in a container or in JEI, and press Y. The chests near you that hold it are outlined, also behind
  walls, and so are its slots when you open one. With no screen open, Y looks for the item in hand.
- The server needs the mod. One without it is never sent anything.
- Anyone with the mod learns which containers near them hold an item, also those of other players. A server sets how
  far with "Radius" in `config/findme.cfg`, and 0 turns it off.
- JEI's list needs `RenderTooltipEvent` from modern189 1.0.43, and the settings its `@Config`.

## Different from the source

| | 1.12 | Here |
|---|---|---|
| JEI | Needed | Optional |
| Where the server looks | At every block in range, 4,913 of them | At the containers the chunks list. It loads no chunks |
| Locked containers | Searched | Only with the right key in hand |
| Ender chests | No | Yours |
| Nothing found, or no mod on the server | Nothing happens | It says so |
| Typing Y in an anvil or a search | Searches the chests | Only types |
| Marks | Particles for 5 seconds | Outlines, for as long as you set |
| Worn tools | Only as worn as the one you point at | However worn |
| Potions, books and others with data | Any of the same item | The same one |
| Questions from a player | Any number | Four a second |

Build and test: `tools/build-port.ps1 -Name FindMe -Test`. Without a game, it compares what is found among 300 chests
with looking at every block. `FindTest` is for a game.
