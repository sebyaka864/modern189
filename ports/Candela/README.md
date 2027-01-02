# Candela

A new engine for the light of blocks and the sky in 1.8.9. A mod of its own, not part of modern189.

The idea comes from Phosphor, Hesperus and Alfheim. Those descend from LGPL code, so none of it is here: this one is written
from the game's own rule, which is that a place has its own light, or its brightest neighbour's less the block's opacity.

- `LightEngine`: takes old light away first, then spreads what is left. A whole column is worked out together. It is done
  at once, so what reads light (the game, OptiFine, Corvid) never sees a place half done.
- `Edges`: light that came to a chunk that is not loaded is remembered, in the world's files too (`candela` in the chunk's
  data), and goes on when that chunk comes. Without the mod the game ignores that data.
- `LightTransformer`: asks the engine first in `World.checkLightFor`, `Chunk.relightBlock`, `updateSkylightNeighborHeight`,
  `setBlockState` and `fillChunk`. Corvid carries it too, without the mod itself, and leaves the work to the mod when both are there.
  A mod's own kind of world is left to the game.

Not done: light in chunks as they are first made is still the game's, and a section without blocks is not sent to the client.

Build and test: `tools/build-port.ps1 -Name Candela -Test`. Without a game, every place of random worlds is compared with the
rule, with chunks that leave and come back, and a client that gets whole sections. `LightTest` is for a game.
