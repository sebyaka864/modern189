title: Minecraft fixes
group: Fixes
about: Bugs of Minecraft 1.8.9 itself that modern189 puts right.

They are always on, unless there is a switch in [Settings](settings/).

## Worlds

- **Chunks saved twice:** a chunk saved again while its older save was still being written lost the newer one. What was built or taken in between came back wrong.
- **Chunks loaded during a save:** a chunk loaded at that moment came back as before the save, which could double or lose items.
- **/save-all flush:** ends on a Forge server. It used to stand still for good.
- **Broken health:** health or damage that is not a number, usually from a mod, is ignored and no longer ruins the player or mob.
- **Customized worlds:** the number fields can be changed on systems that write numbers with a comma.

## Inventory and items

- **Potion effects:** the inventory stays in the middle while you have effects.
- **Levels above X:** enchantments show as Sharpness XV, not `enchantment.level.15`. Potions above IV show their level too.
- **Experience orbs:** orbs near each other merge, with the same total. In your own worlds only.

## Chat, names and menus

- **Sent messages:** the arrow up key still has them after you change worlds.
- **Ping:** the player list shows it in milliseconds instead of bars.
- **Night vision:** no flashing in the last 10 seconds.
- **Main menu:** the panorama is clear, without the white and dark layers over it.
- **Dead buttons:** Realms, Twitch, the snooper and 3D Anaglyph are gone.

## Keys and mouse

- **Fast mice:** a 4000 Hz mouse no longer fills the game's queue, which lost clicks.
- **Raw mouse input:** movement comes from the mouse itself, without Windows' acceleration.
- **Keys held in a menu:** they work at once when it closes, as in 1.12 and later.
- **Keys without a name:** / on Brazilian keyboards and the yen key on Japanese ones no longer stay pressed.
- **Emoji:** one typed with Win + . is no longer another character.
- **Cursor:** opening a screen puts it in the middle, and the view does not jump when it closes.

## Window and screenshots

- **Borderless fullscreen:** F11 at the desktop's resolution, so Alt + Tab is instant.
- **Window place:** it opens where you closed it, as large as it was.
- **F11 twice:** brings the window back as it was.
- **F2:** the picture is saved in the background, so the game does not freeze.

## Other languages and systems

- **Turkish and Azerbaijani:** mods no longer break on the dotless i.
- **Arabic, Persian, Bengali and others:** worn armor has its texture.
- **Accents and §:** settings saved by Java 8 are read as they were.
- **Resource packs:** one file name with an accent, or a zip packed in an unusual way, no longer hides the whole pack.
- **Server names:** names that lead to another address or port (SRV records) can be joined.
- **macOS and Wayland:** on scaled screens the mouse points where you see it.
