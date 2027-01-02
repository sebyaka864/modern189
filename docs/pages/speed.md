title: What is faster
group: Fixes
about: Where modern189 takes work out of Minecraft and Forge, with what we measured.

Numbers are from our test PC, each part measured by itself. How much you notice depends on your computer and your mods.

## Starting

| What | Before | Now |
|---|---|---|
| Looking for mods, with ten big ones | 2.7 s | 1.2 s |
| Loading 11,500 classes, with many big mods | 5.1 s | 4.5 s |
| Finding the game's own files | | About half the time |

Forge no longer unpacks its changes to Minecraft from a slow format, nor reads every class of the game, at every start.

## In menus and worlds

| What | Before | Now |
|---|---|---|
| Crafting the same thing again | 24 µs | 0.13 µs |
| Looking up what an item smelts into | 459 ns | 67 ns |
| Leaving 500 of 3000 chests, signs and skulls behind | 2.1 ms | 0.2 ms |
| F3 open, in the test world | 2244 FPS | 2443 FPS |
| Sending a 256x256 picture to the graphics card, without OptiFine | 1.8 ms | 0.2 ms |

- Changing the language reloads only the language, in about 10 ms, not every texture, model and sound.
- A world loads without a forced cleanup of the whole memory.
- The sky's color is worked out once for each place. Forge meant to do that, but a mistake made it start over twice a frame.
- An item model's place in the hand is worked out once, not for every item in every frame.

## Memory

| What | Before | Now |
|---|---|---|
| The states of all blocks, and the rest of the game's lists | 29 MB | 9 MB |
| The models of 225 flat items | 14.8 MB | 0.8 MB |
| Files of classes already loaded, with 30 mods | 33 MB | Let go after the start |
| What OptiFine keeps for sending pictures | 16 MB | Nothing |

FoamFix is not needed: modern189 does the same for memory in its own way.

## When you are not playing

The game runs at up to 60 FPS while another window is in front, and at 10 while minimized. [Change it](settings/)
