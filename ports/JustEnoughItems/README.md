# Just Enough Items for 1.8.9

mezz's item list and recipe viewer, continued from its last 1.8.9 version (2.28.18, commit `c5e81c5e`) as 2.29.
MIT, like the original: see `LICENSE`. A mod of its own, not part of modern189.

It keeps the mod id, the plugin API, the settings and the packets of 2.28.18, so add-ons, old servers and old clients
go on working with it.

## Faster

- **Start:** the items are sorted and read, and the recipes matched, in about a third of the time: 154 ms against
  427 ms with 15,000 items and 6,000 recipes (six alternated pairs, `test/mezz/jei/StartBench.java`, without the game).
  Tooltips, ore names, tabs and colours are read over the following ticks. A search that comes before that reads them
  at once, in about 90 ms.
- **Item list:** ordinary items are drawn together, in one call for the blocks and one for the flat items, and no longer
  one call for each. In 2.29.0 hardly any item took that way and the time was the same (417 against 410 microseconds for
  299 items); 2.29.1 lets Forge's usual item models in, and is still to be timed in the game.
- **Resource packs:** changing one in the main menu no longer starts JEI there. The next world does.

## Fixed

- **Pages:** no empty page after the last one when it is full, and no page that starts in the middle after the window
  changes its size. A new search starts at page one.
- **Search:** an item found by both sides of `|` is shown once, and an empty side is ignored.
- **Recipes:** a recipe that takes an item both by itself and as "any kind of" is listed once. Going back to a category
  with more recipes on a page returns to the right page. A mod's own kind of recipe gets the handler closest to it.
- **Keys:** Ctrl+F and Ctrl+O no longer act in the chat and other screens after an inventory was open, and JEI no longer
  keeps the last inventory, and its world, in memory.
- **Language:** two tooltips stayed in the language the game started with.
- **Broken items and recipes of other mods:** a crash in a tooltip, a block's list of kinds or a recipe is written to the
  log, and the rest still works. An item that crashes while it is drawn is hidden from the list.
- **Removed:** the message to the Version Checker mod, which offered versions that are not for 1.8.9.

## Servers

A server believed what the client said about a recipe transfer. It now moves the player's own items only, and only as the
player could by hand:

- No made up amounts or tags, nothing out of an output slot, no slots that do not exist.
- What does not fit back in the inventory is dropped at the player's feet, not lost.
- The long "give" message, for items with much data, runs `/give` and no other command.

## Build and test

`tools/build-port.ps1 -Name JustEnoughItems -Test` writes `build/ports/JustEnoughItems-1.8.9-<version>.jar` and runs
`test/mezz/jei/HeadlessTest.java`. `test/mezz/jei/JeiTest.java` is a test mod for the game itself: it compares the batched
list with the one drawn item by item, pixel by pixel.

## Tested

2.29.0 ran in the game with modern189: the list, its pages, search, recipes and uses, a restart of JEI, and an item that
crashes on purpose. Not tested yet: 2.29.1 in the game, other mods' add-ons, a dedicated server and the official Forge.
