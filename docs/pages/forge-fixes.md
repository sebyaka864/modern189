title: Forge fixes
group: Fixes
about: Bugs in Forge 11.15.1.2318, the last Forge for 1.8.9, fixed in its own code.

modern189's Forge is built from the official source, with our changes on top. Mods see the same Forge. The changes are public, under the LGPL: [see them on GitHub](https://github.com/sebyaka864/corvid-client/tree/main/lgpl/forge).

## Playing

- **Eating with ping:** the game waits for the server to finish your food. It finished it by itself, began the next piece, and then that one was ended too.
- **Head above water:** you no longer count as under water while your head is above a low stream.
- **Block data from servers:** data for a block that is not there no longer causes an error.
- **Joining from the launcher:** the game does not stand still for 30 seconds when the server hides its status.

## Worlds

- **Caves and ravines:** the same as without Forge again. Lava was one block low and dirt stayed bare at openings.
- **Fire:** spreads at its normal speed, not up to four times faster.
- **Spawn:** players appear all around the spawn point, not only north-west of it.
- **Mobs:** they come in groups of the right size.
- **Furnace minecarts:** push other carts as they should.
- **Memory:** the last world is freed after you leave it, and so are the maps you looked at in it.

## Mods

- **Events:** a handler registered late is no longer missed by child events, and handlers can be added while another thread posts.
- **Large packets:** a mod's packet over 1 MB arrives.
- **mcmod.info:** a slightly wrong one no longer makes Forge skip the mod.
- **OBJ models:** no more half models or crashes when several chunks are built at once. More ways of writing them are read.
- **B3D models:** they keep their smooth lighting.
- **Missing mods:** the screen that names them is shown, instead of a crash.
- **Messages with %:** a mod writing one to the log no longer crashes the game.
- **Settings screens:** a list you edit keeps its text when the window changes size, and a setting made with `DummyConfigElement` is saved.
- **Mixins on Display:** they work.

## Logs

- **Startup log:** `fml-junk-earlystartup.log` starts over each time. It only ever grew.
