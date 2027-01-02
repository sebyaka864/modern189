title: Minecraft fixes
group: Fixes
about: Bugs of Minecraft 1.8.9 itself that modern189 puts right.

They are always on, unless there is a switch in [Settings](settings/).

## Worlds

- **Chunks saved twice:** a chunk saved again while its older save was still being written lost the newer one. What was built or taken in between came back wrong.
- **Chunks loaded during a save:** a chunk loaded at that moment came back as before the save, which could double or lose items.
- **/save-all flush:** ends on a Forge server. It used to stand still for good.
- **Broken health:** health or damage that is not a number, usually from a mod, is ignored and no longer ruins the player or mob.
- **Mobs at a fence:** they no longer walk through the fence or wall they stood at when the world was saved.
- **Slimes:** slimes and magma cubes keep their health when a world loads.
- **Damaged worlds:** a new world is never made over one whose `level.dat` cannot be read.
- **Customized worlds:** the number fields can be changed on systems that write numbers with a comma.

- **Red sand:** sand that falls while a world is being made keeps its colour.
- **Light:** in a saved chunk, a change is checked from the lowest ground nearby, not from the bottom of the world.
- **Hardcore:** the button on the death screen leaves the world. It went on behind the main menu.
- **Leaving a world:** packets still waiting are dropped. Each could fail and write an error in the log.

## Inventory and items

- **Enchanting table:** Shift + click on a stack of named items moves one with its name. It lost the name and everything else it had.
- **Book and quill:** one you named before writing in it can be written in.
- **Potion effects:** the inventory stays in the middle while you have effects.
- **Levels above X:** enchantments show as Sharpness XV, not `enchantment.level.15`. Potions above IV show their level too.
- **Experience orbs:** orbs near each other merge, with the same total. In your own worlds only.

## On the screen

- **Hunger bar:** it stays while you sit in a boat or minecart.
- **Action bar:** the text above the hotbar no longer flashes at the end of its fade.
- **Third person:** the camera no longer stops for blocks beside it that are not in its way.
- **Haste V and above:** your arm swings. It stood still.
- **Night vision:** no flashing in the last 10 seconds.
- **Soul sand:** the sky and the fog no longer go dark while you stand on it. Without OptiFine.
- **Fog with night vision:** no wrong colour where the fog is black. Without OptiFine.
- **Beacons:** each is drawn once, not twice. Without OptiFine.
- **Riding mobs:** the head of a spider jockey's skeleton looks where it should. Without OptiFine.
- **Spectator:** the teleport menu shows the players' own skins, not Steve for everyone. Going into a creeper, spider or enderman in third person no longer changes the colours of the screen.

## Chat, names and menus

- **Sent messages:** the arrow up key still has them after you change worlds.
- **Ping:** the player list shows it in milliseconds instead of bars.
- **Narrow text:** text with almost no room for it no longer crashes the game.
- **Controls:** the screen opens when two mods name their group of keys the same.
- **Early clicks:** clicks made while the game loads no longer press a button in the main menu.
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
