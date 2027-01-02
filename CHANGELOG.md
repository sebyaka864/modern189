# Changelog

## 1.0.49

Blood Magic no longer fills the memory, and keeps each world's will apart.

### Performance
- **mods:** Living Armour of Blood Magic no longer fills the memory. Every tick of walking in it left a copy behind for good, about 3 MB a minute. Bound tools did the same.
- **mods:** The server no longer reads Living Armour from its item twice in every tick for each player who wears it.

### Bug Fix
- **mods:** The demon will of Blood Magic stays in its own world. After leaving one world, the next one opened could start with the will of the first in the same chunks.
- **mods:** The game and its own server no longer write the same list of Living Armour at once.

## 1.0.48

Blocks carved with Chisels & Bits load faster, and mods can write their own private fields again.

### Performance
- **mods:** A block carved with Chisels & Bits is made ready to draw 1.3 to 2.4 times faster: stairs take 185 microseconds instead of 448, a ball 481 instead of 755, measured without the game in five pairs. Only a block of thin stripes takes about as long as before. The faces are the same.

### Bug Fix
- **mods:** A mod that writes its own private fields by reflection can do so again, as on Java 8. One setting of Chisels & Bits always stayed at its default, with an error in the log at every start.
- **mods:** Several threads that prepare the world no longer write the same lists of Chisels & Bits at once, which could lose an answer or crash the game.

### Other
- **licence:** modern189 is open source, under the MIT License. So is Candela.

## 1.0.47

Ping numbers leave modern189, and the page of the ported mods says only what each mod does.

### Other
- **player list:** Ping is shown as bars again, as in Minecraft. Corvid's Tab List still has it as a number. An old `pingNumbers` line in the settings does nothing.
- **ports:** Candela 1.0.1 works the same as 1.0.0. Corvid now has it inside.

## 1.0.46

Less work for the tools and tables of Tinkers' Construct.

### Performance
- **mods:** The model of a tool from Tinkers' Construct is put together once for each look, no longer every time it is drawn. Corvid can then reuse what it has drawn, too.
- **mods:** A table of Tinkers' Construct with nothing on it is baked once for each wood and direction, no longer for every frame as an item and every time its part of the world is made. That takes 0.5 microseconds instead of 23 to 31, measured without the game.

## 1.0.45

Shift-drag leaves modern189, and four more mods can be downloaded beside it.

### Other
- **inventories:** Shift and drag is no longer part of modern189. Mouse Tweaks does it, as a mod of its own. An old `shiftDrag` line in the settings does nothing.
- **ports:** Candela 1.0.0, a new light engine, FindMe 1.2.0, Mouse Tweaks 3.3.0 and Controlling 7.1.0 are on modern189's site. None of them is part of modern189.

## 1.0.44

Many small things cost less, and Storage Drawers draws only what can be seen.

### Performance
- **chunks:** Finding what can be seen through a section takes about 0.002 ms instead of 0.04 in a test without the game. It happens each time one is built.
- **chunks:** Light beside slabs and stairs, biome colours and water make fewer objects for each block.
- **biome colours:** Mods are asked for the colour of grass, leaves and water only when one of them listens.
- **resource packs:** A file that no pack has costs no stack trace, and the names of files in packs are made faster.
- **block models:** Their lists are as long as what is in them.
- **storage drawers:** Items on drawers that face away are not drawn. Adding or taking some no longer rebuilds the blocks around, except when it was the last one.

### Other
- **ideas:** Several of these come from VintageFix for 1.12. The code is written anew for 1.8.9.

## 1.0.43

AppleSkin comes to 1.8.9, and mods can draw next to a tooltip.

### Feature
- **forge:** `RenderTooltipEvent.PostText`, as in Forge 1.12. It tells a mod which item's tooltip was drawn, and where.

### Other
- **ports:** AppleSkin 2.0.0 for 1.8.9 can be downloaded from modern189's site. It is a mod of its own and not part of modern189.

## 1.0.42

Items are whole again in packs with TexFix and FoamFix.

### Bug Fix
- **texfix:** Next to FoamFix, flat items in the hand and on the ground have their sides again. TexFix looks for pictures in "texures", found none and wrote an error for each.

## 1.0.41

Pictures reach the graphics card without 16 MB of memory for each.

### Performance
- **pictures:** One is sent through an array of its own size, not one of 16 MB. Without OptiFine, a picture of 256x256 takes about 0.2 ms instead of 1.8 in a test without the game.
- **OptiFine:** The 16 MB it kept for pictures the whole time are free.

### Bug Fix
- **leaving a world:** Packets that were still waiting are dropped. Each could fail and write an error in the log.

## 1.0.40

What FoamFix does for memory is part of the game, written anew.

### Performance
- **blocks:** The states of a block share one list of their neighbours, where each had its own table. That is 21 MB less without mods. Reading a property of a state takes about a third of the time, changing one about half.
- **items:** The 3D sides of a flat item are made when it is first drawn in the hand or on the ground. They were made for every item at the start: 14 MB for the game's own items.
- **class files:** They leave memory once the mods are loaded. That was 33 MB in a pack of 30 mods.

### Compatibility
- **FoamFix:** It still works next to this, but is no longer needed.

## 1.0.39

Worlds open again with mods that look for LWJGL 2's window, and a closed game always ends.

### Bug Fix
- **mods:** One that looks for the game's window where LWJGL 2 kept it, as Windows Keyboard Fixes does, finds it. It failed at the end of loading, and no world could be opened after that.
- **closing the game:** It always ends. After a world that did not start, it could go on without a window and keep its memory.
- **log:** Forge's messages and errors are written when a mod brings an old Mixin. All of them after the first second were missing.

## 1.0.38

More old bugs of 1.8.9 are gone, most of them fixed by Forge only in later versions.

### Feature
- **ports:** Just Enough Items 2.29.1 and Resourceful Crops 3.0.0 for 1.8.9 can be downloaded from modern189's site. They are mods of their own and not part of modern189.

### Performance
- **start:** Forge looks up the annotations of all mods in one go. With 100 mods that took about 15 ms instead of 160 in a test without the game.
- **light:** In a saved chunk, a change is checked from the lowest ground nearby, not from the bottom of the world.
- **memory:** Maps you looked at, the last two that fought and worlds with redstone torches no longer stay in memory after you leave.

### Bug Fix
- **enchanting table:** Shift + click on a stack of named items moves one with its name. It lost the name and everything else it had.
- **book and quill:** One you named before writing in it can be written in.
- **hardcore:** The button on the death screen leaves the world. It went on behind the main menu.
- **worlds:** Red sand that falls while a world is being made no longer becomes sand.
- **beacons:** Without OptiFine, each is drawn once. It was drawn twice, and the beam looked brighter than it should.
- **riding mobs:** Without OptiFine, the head of a mob that rides another one looks where it should.
- **fog:** Without OptiFine, the sky and the fog no longer go dark while you stand on soul sand.
- **night vision:** Without OptiFine, the fog has no wrong colour where it is black.

## 1.0.37

Mods can describe their settings once, and every mod's settings can be changed in the game.

### Feature
- **mod authors:** Forge 1.12's `@Config` works on 1.8.9. A class with the settings is enough: the file, the limits and the screen come from it. The page For mod authors shows how.
- **mod list:** The Config button works for mods that bring no screen of their own but have a settings file made with Forge. Those read their file when the game starts, so the screen asks for a restart.

### Bug Fix
- **mod settings:** In the `@Config` classes, a wrong value in a file no longer stops the game as it can on 1.12. A number out of range becomes the nearest one allowed, and anything else the default.

### Other
- **ports:** The source has a port of Resourceful Crops from 1.12, the first mod to use the new settings. It is a mod of its own and not part of modern189.

## 1.0.36

A frame limit lets the processor rest, and frames come more evenly.

### Performance
- **frame limit:** From 400 FPS on, the limit kept a whole processor core busy only with waiting. In a test with little to draw it now takes about a quarter of a core at 400 and 500, and half at 1000. This needs Windows 10 version 1803 or newer; elsewhere nothing changes.
- **frame limit:** Frames are more even. At a limit of 240 the slowest frame in a hundred took 4.2 ms instead of 5.0, where 4.17 is exact.

## 1.0.35

Mods that talk to the sound device start.

### Bug Fix
- **sound:** The game no longer stops at the start with ModernSound, which is in the modpack The Cloud Client Experience. LWJGL 2's calls for sound devices, recording and effects are there again.
- **replay mod:** Watching a replay through a player's eyes no longer asks for a mouse call that was missing.
- **replay mod:** Rendering a video works on graphics cards that only offer the old kind of pixel buffers.

## 1.0.34

Twelve old bugs of the game are gone.

### Bug Fix
- **worlds:** Mobs no longer walk through the fence or wall they stood at when the world was saved.
- **worlds:** Slimes and magma cubes keep their health when a world loads. They were healed.
- **worlds:** A new world is never made over one whose level.dat cannot be read.
- **hud:** The hunger bar stays while you sit in a boat or minecart.
- **hud:** Text above the hotbar no longer flashes at the end of its fade.
- **camera:** In third person the camera no longer stops for blocks beside it that are not in its way.
- **hand:** Your arm swings with Haste V and above. It stood still.
- **spectator:** The teleport menu shows the players' own skins. All of them were Steve.
- **spectator:** Going into a creeper, spider or enderman in third person no longer changes the colours of the screen.
- **main menu:** Clicks made while the game loads no longer press a button there.
- **controls:** The screen opens when two mods name their group of keys the same.
- **text:** Text with almost no room for it no longer crashes the game.

## 1.0.33

- The game no longer stops at the start with mods that use OneConfig, such as Hytils Reborn and PolySprint. OneConfig has the game's loader read LWJGL, which fails on the parts LWJGL 3 has for newer Javas: LWJGL now always comes from the one place.

## 1.0.32

- The game no longer stops at the start with mods that can ask for an OpenGL debug context, such as RenderLib: LWJGL 2's ContextAttribs and its debug message callbacks are there again.
- Mixins that use LWJGL's Display work. Forge tried to read the parts of LWJGL 3 made for newer Javas and stopped there.

## 1.0.31

- modern189 comes only with Corvid now, whose launcher installs and updates it. Its own update check and the Update button in the main menu are gone.
- It is no longer open source, except for its changes to Forge and the LWJGL 2 layer, which stay public under the LGPL.

## 1.0.30

- The settings screens of mods (Mods, then Config): a list being edited lost everything typed when the window changed its size, F11 included. The text, the cursor and the place in the list stay now.
- There, a wrong value stayed marked red after Undo, and the question to restart the game came exactly when it was not needed: for a wrong text put back to what it had been, and not for one that changed the setting.
- A tooltip there no longer shows at once when the mouse already is over its button as the screen opens.

## 1.0.29

- The game's own files are found in about half the time, at the start and when you change resource packs. For each of the thousands of files that are not there, such as the animation settings most pictures do not have, Java searched every part of itself and went through the game's files three times.
- With many big mods, classes load about an eighth faster (5.1 to 4.5 seconds for 11,500 classes); with few mods the difference is too small to notice. Forge looked through every file of the game for classes of Java that never have another name, read whole classes only to see what their parent is, and modern189 itself read and wrote classes in which it then had nothing to change.

## 1.0.28

- The game starts faster, by about 0.7 seconds on a fast computer and more on a slow one. At every start Forge unpacked its changes to Minecraft from a slow double compression, read every class of the game only to learn the types of its fields, and read the code of every method of every mod to find the mods in it.
- The more mods there are, the more the last one saves: the name of each of their classes was also put through a slow text search for mods of the time before Forge.

## 1.0.27

- Forge's log of the first seconds of a start (`logs/fml-junk-earlystartup.log`) starts over each time. Every start was added to it since the game was installed, so it only ever grew: 5 to 18 MB after three weeks here.
- A chunk saved again while its older save was still being written to disk lost the newer save: what was built or taken in between came back wrong in the next session.
- A chunk loaded again at that same moment came back as it was before the save, which could double or lose items at chunk borders.
- `/save-all flush` ends on a Forge server. It never did: the server stood still until it was closed.

## 1.0.26

- OptiFine's "Native" line on the F3 screen shows how much memory is in use outside Java's heap. It always said 0.

## 1.0.25

- Servers whose name leads to another address or port (an SRV record, common with server hosts) can be joined and show as online by that name. The game always tried port 25565 of the name itself: the part of newer Java that looks this up was out of its reach.
- The same for mods that use Java's web server (a login in the browser), scripting or SQL: they stopped with an error about a missing class.
- Mods that read Java's own statistics, such as profilers, work. modern189 had changed a part of Java for which that could not work.
- Mods that look for a part of themselves on a background thread find it, as on Java 8.

## 1.0.24

- A mod that switches off a part of the game or of Forge could stop the game with "Invalid index 1 in LocalVariableTable", when modern189 had something to change in the same class.
- Text that Java 8 saved with a § or an accent (the name of a resource pack in options.txt, a shader pack, a mod's coloured text) is read as it was. Newer Java reads such files in another encoding, and the letters were lost for good at the next save.
- An emoji typed with Win + . no longer turns into another character.

## 1.0.23

- A resource pack or shader pack is no longer missing from the list because of one file name with an accent or other special letter in it. Older programs write such names into a zip in a way that newer Java refuses, together with the whole pack.
- Customized worlds: the number fields on the last page can be changed on systems that write 684,412 with a comma, such as Romanian, German and French ones. A mistake of Minecraft: it showed the comma and only read a point.

## 1.0.22

Newer Java writes numbers and dates differently from Java 8:

- On Windows set to Arabic, Persian, Bengali, Marathi, Nepali or Burmese, worn armor had the purple and black of a missing texture: the digit in `iron_layer_1.png` was asked for in that language's own digits. Numbers are written with 0-9 there now, as Java 8 mostly did.
- The list of worlds showed a box before AM and PM, where Java now puts a special narrow space. It is a plain space again, in mods with a clock too.

## 1.0.21

- Resource packs and mods packed in an unusual way open again: some old mods and packs protected against copying have a field in their zip that Java 8 ignored and newer Java refuses ("invalid zip64 extra data field size"). Such a pack was missing from the list.

## 1.0.20

- Some keys have no name of their own, such as / on Brazilian keyboards and the yen key on Japanese ones; Minecraft knows them by their letter. Bound to something, such a key stayed pressed after you let go of it: you kept walking, or sneaking. Mods that ask whether it is down get an answer now, where the game could stop before.

## 1.0.19

- The modern189 Settings screen is gone, with its button in Options and in the mod list. The fixes are always on: there was no reason to switch off something like the Turkish fix. What is a matter of taste (window title colour, borderless fullscreen, raw mouse input and a few more) stays in `config/modern189.properties`, and what you had chosen there still counts.
- Gone because Corvid Client has them: the Reconnect button, hiding your own potion particles, 500 lines of chat.
- A mod can switch raw mouse input off. modern189 switched it back on every time a menu closed.
- Options shows its seven buttons without a gap.

## 1.0.18

Starting straight on a server, tried with a server that does not answer to a ping:

- The game no longer stands still for 30 seconds before it joins such a server.
- Mods see the server's address as you gave it, without `:25565` after it, and also when the first connection failed: Reconnect had no server then.
- A window that F11 had left as large as the monitor before 1.0.17 opens maximized, and can be made smaller again. It kept that size from start to start.

## 1.0.17

modern189's own code was searched for bugs, the window and the mouse first:

- F11 twice brings the window back as it was. It came back as large as the monitor, and was remembered like that for the next start.
- F11 while playing no longer turns the view up or down. The change of the window's height was taken for a mouse movement.
- After F11 in a menu, the pointer is where you see it without moving the mouse first.
- Started with `--fullscreen`, the game uses the monitor's resolution, not 640x480.
- Forge lost launch options: `--fullscreen` as the last one did nothing, and before another one it took that one with it (`--fullscreen --server ...` did not join the server).
- `rawMouseInput=false` switches raw mouse input off. It stayed on.
- On a Mac, the game could grab the mouse again in every frame when it was started with the pointer outside the window.

## 1.0.16

The rest of Forge's code was read. These are fixed in modern189's Forge:

- Mods with OBJ models: when several chunks were built at the same moment, blocks could show only part of their model or stop the game. In a test with three threads it went wrong in two of three builds.
- OBJ models whose faces are written as plain or negative numbers, with an empty group name or with indented lines, are read as they should be.
- B3D models keep the smooth lighting and item lighting their mod asked for.
- A blockstate file may leave a texture empty.
- When a mod is missing that another one asks for as `mod@1.2`, the screen that says so is shown. It crashed the game.
- A `%` in a message a mod writes to the log no longer crashes the game.

## 1.0.15

Forge's own code for 1.8.9 was searched for bugs. These are fixed in modern189's Forge:

- Eating and drinking with some ping: the game finished the food by itself, started the next piece, and the server's answer then finished that one too. It waits for the server now, as Minecraft does without Forge.
- With your head in the same block as low flowing water but above its surface, you no longer count as under water: no overlay, no slow digging, no lost air.
- A server that sends data for a block entity which is not there no longer causes an error.
- Caves and ravines in new chunks are block for block as without Forge again (lava was one block low, dirt stayed bare at openings), and dead bushes as common as they should be.
- In your own worlds: fire spreads at its normal speed, not up to four times faster; players appear all around the spawn point, not only north-west of it; mobs appear in groups of the right size; furnace minecarts push other carts as they should.
- Bone meal particles follow the height of the plant.
- The last world no longer stays in memory after you leave it.
- Mods that use `@ItemStackHolder` no longer stop the game at start on new Java.
- A mod with a slightly wrong `mcmod.info` is loaded, not skipped.
- Mod packets over 1 MB arrive.
- Smaller ones: the Survival Inventory tab's name on later creative pages, no empty last page, mod list logos freed, `/forge track` runs for the time you gave it.

## 1.0.14

- macOS on a Retina screen, and Linux with Wayland on a scaled one: the game is drawn at the size the mouse moves in, as with LWJGL 2. Without it the mouse pointed at the wrong place in menus. Nothing changes on Windows.
- macOS: Java's own fonts, clipboard and links no longer wait for the thread the game runs on. Text is copied and pasted
  through the game's window, links and folders open with macOS's own command.
- Linux without GNOME's libraries: the buttons that open a folder or a link through LWJGL work, with xdg-open.
- Wayland and macOS: no more errors in the log about the window's icon, which those systems take from the program.

## 1.0.13

### NineFix is part of modern189

- Its fixes are in modern189 itself, with their switches in **modern189 Settings** and `config/modern189.properties`. What was chosen in `config/ninefix.properties` is carried over, and an update removes the NineFix jar. Smooth scrolling is gone.
- Fast Workbench gave the recipe it had remembered for a grid that two mods' recipes both match, and could then answer unlike Minecraft. It now remembers the grid, not only the recipe.
- Merged XP orbs could hold more than a save can store in one orb (32767), and came back wrong after a reload.
- Each fix is applied on its own: when another mod had changed the chat, Keep Sent Messages stopped working along with the chat history.

### Fixed

- Mods that use parts of LWJGL 2 which LWJGL 3 dropped crashed with NoClassDefFoundError or NoSuchMethodError. Back again: `Quaternion`, `Matrix3f`, `Sphere`, `Cylinder`, `Color` and the rest of `org.lwjgl.util`, the GLU tessellator and mipmaps, vertex arrays given as a buffer without a type, getters such as `glGetShader(int, int)`, `Sys.getClipboard`, `Sys.is64Bit`.
- `Mouse.getEventDWheel` is 120 for a notch as in LWJGL 2, and slow turns of a free-spinning wheel add up instead of being lost.
- The menu key has LWJGL 2's name and code (APPS, 221).
- The window forgot that it was maximized when the game was closed in fullscreen, and fullscreen offered the main monitor's resolutions on a second monitor.
- Quitting right after F2 could leave a cut-off screenshot.
- An update check without an answer gives up after 15 seconds.

## 1.0.12

### Fixed (Forge)

- A mod that registered an event handler late on a parent event could be missed by that event's children: when the parent event was posted first, its child events kept their old list of handlers for good.
- Drawing with a generic vertex attribute logged "Unimplemented vanilla attribute upload" on every draw, although it worked.

### Faster (Forge)

- Posting an event no longer checks every parent event's list first, and `@SubscribeEvent` handlers read their settings from a field.
- Two OpenGL calls fewer for every textured draw through the Tessellator.
- An item model's transform is worked out once, not for every item drawn on every frame.
- Leaving an area with many tile entities (chests, signs, skulls): dropping 500 of 3000 took 2.1 ms and now takes 0.2 ms, with the same ones left.

## 1.0.11

### Fixed

- The Print Screen key reached the game as Enter: the LWJGL 2 shim gave it Enter's key code (28). Taking a screenshot with Windows could press the focused button, such as Create New World, and keys bound to Enter showed as PRINT_SCREEN. Print Screen is now SYSRQ (183), as in LWJGL 2.

## 1.0.10

### Faster

- Classes load faster at start. FML's SideTransformer, EventSubscriberTransformer and TerminalTransformer read and rewrite every class with ASM, but each only changes classes that name what it looks for (`@SideOnly`, `@SubscribeEvent`, `System.exit`/`Runtime.exit`/`halt`). A class without that name in its constant pool is now handed on as it is, which is what the transformer would have produced. Time spent in class transformers at start dropped by about 30% in a profile.

## 1.0.9

### Fixed

- Opening and closing the inventory fast while moving the mouse turned the view by itself. GLFW starts its cursor where the system cursor is when the cursor is grabbed or released, while the LWJGL 2 layer measured motion from the last position it had been told about. With a fast mouse that spot is a frame behind, and the first motion after closing a screen turned the view by the difference. The cursor is now read back from GLFW after every grab, release and cursor move. `Mouse.setCursorPosition` also takes its y from the bottom of the window, as in LWJGL 2.

## 1.0.8

### Fixed

- Typing E in the creative inventory's search closed the inventory instead of adding the letter. GLFW reports a key press and the character it types in two callbacks, and the LWJGL 2 layer passed them on as two events, so the screen first got the E key with no character: the search field took nothing, and the inventory took it as its own key. A key press is now held until the character that follows it and passed on in one event with it, as LWJGL 2 did; keys that type nothing (Escape, Ctrl+V) still come through on their own.
## 1.0.7

### Fixed

- The agent's patches no longer fail with `Could not resolve class ...` when a patched method mixes game or mod types. Before, the patch on `Minecraft` failed with ReplayMod installed, which lost the background framerate cap, the Twitch removal, the dark Mojang screen and the hit-delay fix. The mod list tweaks also failed on every start. The agent now reads those classes from the game's own files, and loads them only when their files carry other names (Minecraft's own classes).

## 1.0.6

### Install

Prism Launcher: **Update to 1.0.6** in the main menu, or import `modern189-1.0.6-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- ReplayMod no longer crashes the game at start with `IncompatibleClassChangeError: ... is CONSTANT_MethodRef and should be CONSTANT_InterfaceMethodRef`. Java 8 accepted a plain method reference to an interface's static method, and ASM 5, which most 1.8.9 mods transform classes with, writes every lambda that way. Java 9+ refuses it. The agent now marks those references as interface references when the owner is the class itself, a JDK interface (`Stream.of`), or another mod's interface behind a lambda.
- When one of the agent's steps fails on a class, the steps that worked before it are kept instead of all being dropped.

## 1.0.5

### Install

Prism Launcher: **Update to 1.0.5** in the main menu, or import `modern189-1.0.5-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- Mods that shade Mixin 0.7 (3D Skin Layers, for one) no longer stop the game at start with `ClassNotFoundException: java.lang.Thread`. Mixin's ASM reads class files up to Java 8 only, and it looks into the JDK's own Java 25 classes when a mixin uses them. Those bytes now reach it marked Java 8. The Mixin test mod calls `Thread.currentThread()` in its mixin to cover this.

## 1.0.4

### Install

Prism Launcher: **Update to 1.0.4** in the main menu, or import `modern189-1.0.4-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- Mouse and keyboard input is read on every frame again. 1.0.3 read it at most once a millisecond, which made the cursor
  jump and clicks arrive late.

## 1.0.3

### Install

Prism Launcher: **Update to 1.0.3** in the main menu, or import `modern189-1.0.3-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Changed

- Faster at very high frame rates: the game asks Windows for mouse and keyboard input at most once a millisecond
  instead of every frame. A mouse reports at most every millisecond, so no input is lost or delayed; above 1000 FPS this
  was about 6% of each frame.

## 1.0.2

### Install

Prism Launcher: **Update to 1.0.2** in the main menu, or import `modern189-1.0.2-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- The game's window opened white for a moment before the loading screen: its first frame is now black.

## 1.0.1

### Install

Prism Launcher: **Update to 1.0.1** in the main menu, or import `modern189-1.0.1-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- Forge's sky colour cache never matched: it stored the position's height where the Z belongs, so the sky colour was
  blended from the surrounding biomes again on every call (twice a frame). It is now worked out once per position, as
  Forge meant (modern189's Forge build, and the agent for the official Forge jar).

## 1.0.0

The first stable release: modern189 runs Forge 1.8.9 on Java 25, with the fixes and polish of the alphas before it.
From here on it gets fixes; the PvP client built on it is [Corvid](https://github.com/sebyaka864/corvid-client).

### Install

Prism Launcher: **Update to 1.0.0** in the main menu, or import `modern189-1.0.0-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Changed

- The main menu panorama shows clear, without the white wash and dark gradient Minecraft draws over it (NineFix 0.7.0,
  **No panorama overlay**). Switch it off in NineFix Settings (or `noPanoramaOverlay=false` in
  `config/ninefix.properties`) to have Minecraft's look back.

## 0.12.2-alpha

### Install

Prism Launcher: **Update to 0.12.2-alpha** in the main menu, or import `modern189-0.12.2-alpha-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixed

- Controls crashed when its key list was scrolled to the bottom. Removing the Twitch keys left their category behind with
  no keys, which made an empty last row; the category now goes with them.

## 0.12.1-alpha

### Install

Prism Launcher: **Update to 0.12.1-alpha** in the main menu, or import `modern189-0.12.1-alpha-prism.zip`
(**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Changed

- modern189 is the base again, nothing more: the PvP client and its Rust launcher (added in 0.11.0 and 0.12.0) moved to
  their own project, renamed **Corvid** ([corvid-client](https://github.com/sebyaka864/corvid-client)), which is built
  on modern189 and downloads its releases. modern189 releases no longer carry `modern189-launcher.exe` or `m189pvp-*.jar`.
- From here on modern189 gets fixes and polish, not new features.
- Compact chat left NineFix (now 0.6.0): it is a client feature, and Corvid has it (Compact Chat, on by default there). An old
  `compactChat` line in `config/ninefix.properties` is ignored.

### Tests

- Back to 49 in-game checks; the client's checks moved with it.


## 0.12.0-alpha

### Install

**modern189 PvP:** download `modern189-launcher.exe` below, start it, add a name under **Accounts**, press **Play**.
It downloads everything (Java 25 too, if missing), the PvP client included, and keeps them updated. In game,
**Right Shift** opens the menu. See [docs/PVP.md](https://github.com/sebyaka864/modern189/blob/main/docs/PVP.md).

Plain modern189 with Prism Launcher: **Update to 0.12.0-alpha** in the main menu, or import
`modern189-0.12.0-alpha-prism.zip` (**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### New: modern189 PvP 0.1.0

A separate client mod on top of modern189 (`m189pvp-0.1.0.jar`), 28 modules:

- **HUD**: FPS, CPS, keystrokes, armour status, potion effects, coordinates, ping, clock, server address, combo
  counter, reach display, speed, memory, item counter, compass; shared style (colour, background, shadow, brackets).
- **HUD editor**: drag, snap to edges and centre, scroll to resize, right-click for options.
- **Menu** (Right Shift) with every module and its options: switches, choices, colours, sliders.
- **Toggle sprint** (and sneak), **zoom** (scroll to zoom further), **fullbright**, **custom crosshair**, **block
  outline**, **chat timestamps**, **compact chat**, **durability tooltips**, **screenshots to the clipboard**, **time
  changer**, **hit particles**, **nick hider**.
- Visual and client-side only; a module that fails switches itself off instead of crashing the game.

### Launcher

- Tabs: Play, Accounts (several offline names and Microsoft accounts), Settings (memory, Java, JVM arguments,
  Microsoft application ID, close on start), News.
- Installs and updates the PvP client; the **PvP client** box turns it off for plain modern189.
- Microsoft sign-in saves the new refresh token after every start; access tokens are never written to disk.
- Microsoft accounts still need an Azure application approved by Mojang: [docs/LAUNCHER.md](https://github.com/sebyaka864/modern189/blob/main/docs/LAUNCHER.md)
  says how to get one.

### Building

- `tools/build-pvp.ps1` compiles with readable Minecraft names and reobfuscates, like ForgeGradle, without Gradle
  (`tools/McpTools.java`).

### Tests

- 9 PvP checks: every module on at once with the HUD drawn, the HUD editor, menu and settings screens (with
  screenshots), toggle sprint, zoom, compact chat, fullbright and the config file (58 in total). Passed through the
  launcher, which installed the build into its own folder.

## 0.11.0-alpha

### Install

**New: modern189 Launcher.** Download `modern189-launcher.exe` below, start it, press **Play**: it downloads
everything (Java 25 too, if missing) and keeps modern189 updated. See
[docs/LAUNCHER.md](https://github.com/sebyaka864/modern189/blob/main/docs/LAUNCHER.md).

With Prism Launcher: **Update to 0.11.0-alpha** in the main menu of a 0.8.2 or later instance, or import
`modern189-0.11.0-alpha-prism.zip` (**Add Instance → Import**) and pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### New

- **modern189 Launcher**, written in Rust: install, updates, Java 25, offline name, start. Microsoft sign-in is built
  in but needs an Azure application approved by Mojang, which modern189 does not have yet; until then online servers
  need Prism Launcher.

### Fixed

- F3's first line said `1.8.9/fml,forge`; it now says `1.8.9/modern189`. Servers still receive `fml,forge`.

### Tests

- f3-brand: F3 shows modern189 while the brand sent to servers stays Forge's (49 checks in total).
- The launcher installed a build into an empty folder and started it; the in-game checks passed there too.

## 0.10.1-alpha

### Install

In a 0.8.2 or later instance: **Update to 0.10.1-alpha** in the main menu, then restart the game. Otherwise download
`modern189-0.10.1-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then pick Java 25
under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Removed

modern189 stays a base for mods: gameplay and HUD features are left for a separate client built on it.

- Zoom key, toggle sprint, toggle sneak, chat timestamps, FPS counter, durability in tooltips, copying screenshots to
  the clipboard. Their lines in `config/modern189.properties` are ignored.

### Stability

- A modern189 feature that fails, usually because another mod changed the screen it works on, is switched off with one
  log line and its stack trace; before, the main menu, Options, Mods list and reconnect tweaks could crash the game.

### Faster

- Mute in background sets the volume only when it changes, not every tick.
- Fast F3 compares its lines only when a redraw is due (at most 20 times a second), not every frame.
  Test world: 2474 FPS with F3 closed, 2443 open, 2244 with Forge's drawing.

## 0.10.0-alpha

### Install

In a 0.8.2 or later instance: **Update to 0.10.0-alpha** in the main menu, then restart the game. Otherwise download
`modern189-0.10.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then pick Java 25
under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Faster

- **F3 no longer costs FPS.** Its text is drawn into a texture at most 20 times a second instead of letter by letter
  every frame. In the test world: 2427 FPS with F3 closed, 2427 with F3 open, 2327 with Forge's own drawing.
  Switch: modern189 Settings → Fast F3 screen.

### New (all in Options → modern189 Settings)

- **Dark loading screens**: Mojang's screen and the loading screen are dark; the Mojang lettering turns light.
- **Zoom key** (C, in Controls under modern189) when OptiFine, which has its own, is not installed.
- **Remember window**: the window opens where and as large as it was when the game closed, maximized included.
- **Durability in tooltips** for damaged tools and armour.
- Off by default: **toggle sprint**, **toggle sneak**, **chat timestamps**, **FPS counter**, **copy screenshots to the
  clipboard**.

### Fixed

- A maximized window made fullscreen with F11 was larger than the monitor; it is restored first and maximized again
  when fullscreen ends.
- The loading screen's text ignored the font colour from `config/splash.properties`.

### Tests

- Fast F3 (with a screenshot to look at and FPS both ways), dark loading screens, zoom, toggle sneak, the window's
  place, screenshots on the clipboard, durability, chat timestamps, FPS counter (54 checks in total).

## 0.9.1-alpha

### Install

In a 0.8.2 or later instance: **Update to 0.9.1-alpha** in the main menu, then restart the game. Otherwise download
`modern189-0.9.1-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then pick Java 25
under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### New

- **Reconnect** on the screen shown after losing a server connection: joins the same server again.
- **Mute in background** (modern189 Settings, off by default): no sound while another window has the focus.
- **F3** shows the modern189 and LWJGL versions.

### modern189, not Forge

- The Mods list no longer shows Forge, FML and MCP. They stay loaded, since mods and servers need them.
- modern189's own entry stays visible with **Hide Libs** on.
- The main menu says modern189 and its mod count leaves out MCP, FML and Forge, with both Forge jars.
- The loading screen shows the modern189 logo instead of Forge's anvil.
- Forge's error screens (missing mods, wrong Minecraft) and the server list tooltips name modern189.
- Logs and crash reports keep Forge's name, so mod authors can still read them.
- `tools/release.ps1 -NoLaunch` publishes without starting the game, for code that already passed the tests.

### Tests

- Reconnect button, muting in the background, the F3 line, no Forge names on screen (45 checks in total).


## 0.9.0-alpha

### Install

In a 0.8.2 or 0.8.3 instance: **Update to 0.9.0-alpha** in the main menu, then restart the game. Otherwise download
`modern189-0.9.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then pick Java 25
under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### A clean start

- The startup log has no errors or warnings left from modern189's own pieces:
  - the "Unable to determine registrant mod" error from both config screens (their savers now register in preInit);
  - Log4j's warnings about package scanning and Mojang's unregistered appender (the modern189 Forge's log
    configuration no longer scans a package; log4jshim carries the appender's plugin index);
  - FML's "missing any signature data" error, which every Forge built from source shows;
  - FML's `System.exit` warning about JNA, which no longer passes through FML's class loader.
- The log notes when the main menu opened and how much memory was in use, for bug reports.

### Crash reports

- The modern189 line names the Forge jar in use (modern189 build or official) and the LWJGL 2 fallback when it is on.

### NineFix 0.5.1

- Its description in the Mods list now lists all its fixes.
- Its config screen's saver registers in preInit (the same "registrant mod" error).

### Docs

- [Known issues and compatibility](https://github.com/sebyaka864/modern189/blob/main/docs/KNOWN-ISSUES.md): what is
  tested, what is not, what cannot work, and every way the game differs from vanilla.

### Tests

- The crash report's modern189 line with both Forge jars (41 checks in total).

## 0.8.3-alpha

### Install

In a 0.8.2 instance: **Update to 0.8.3-alpha** in the main menu, then restart the game. Otherwise download
`modern189-0.8.3-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then pick Java 25
under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Twitch removed

- The four stream keys (start/stop, pause, commercial, microphone) leave **Controls**, are unbound and never fire, so
  F6 and the others are free for mods.
- The game starts with its own empty stream instead of Twitch's: the Twitch SDK and its native libraries are not
  loaded at all.

### New

- **Background framerate** (`backgroundFramerate`, default 60): a frame cap while another window has the focus, and
  10 FPS while minimized, to spare the GPU and the fans. The game keeps running at full speed; 0 turns it off.

### Fixes

- The crash report's OpenGL lines from 0.8.2 read LWJGL through the wrong class loader: they always said there was no
  OpenGL context, and with a second copy of LWJGL they could stop the JVM. They now use the game's own LWJGL.

### Tests

- Twitch keys and SDK gone, the frame cap when minimized, the crash report's OpenGL lines with and without a context
  (40 checks in total).

## 0.8.2-alpha

**0.8.1 does not start in Prism Launcher**: the launcher's LWJGL 3.4.3 follows Mojang's set, which no longer has GLFW,
and the game stopped before opening its window. This version brings GLFW itself.

### Install

Download `modern189-0.8.2-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**. A 0.8.1 instance cannot reach its update button, so import this one and
copy `minecraft/saves` and `minecraft/options.txt` over. Later versions update from the main menu.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixes

- **Prism instance starts again**: GLFW comes from Maven Central for every system the launcher knows, and building the
  zip fails if any LWJGL module the shim needs is missing.
- **A failed start shows its real error**: the crash report's OpenGL lines no longer abort the JVM when the window
  never opened, so the report says what went wrong.

### Privacy and settings

- **Snooper off**: the usage snooper (hardware and play statistics to Mojang every 15 minutes, from the client and the
  singleplayer server) is switched off and its button leaves Options.
- **modern189 Settings** takes its place in Options; from there, **NineFix Settings...** opens NineFix's options.

### New

- **Shift-drag in inventories**: hold shift and the left button and move over slots to shift-click each one. Works on
  servers (the same clicks as by hand); off when Mouse Tweaks is installed.
- **Raw mouse input**: no Windows pointer acceleration while the game has the mouse, as in 1.15+.
- **Borderless fullscreen**: F11 makes a borderless window over the monitor the game is on; instant alt-tab.
- All three have a switch in the modern189 config screen (Mods → modern189 → Config).

### Tests

- Raw mouse, borderless fullscreen, a shift-drag in a real world, the snooper and both settings buttons (37 checks in total).

## 0.8.1-alpha

### Install

Download `modern189-0.8.1-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**. Worlds and settings from an older instance can be copied over from its
`minecraft/saves` and `minecraft/options.txt`. This is the last time: from this version on, updates come from the game.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### In-game update

- When a newer modern189 is out, the main menu shows **Update to ...** next to Mods. It downloads the release's Prism
  zip and puts it into the instance; the next start runs the new version. Worlds, options, your mods and the
  instance's Java settings stay.

### Fixes

- **The cursor stays where it was when a screen opens** (Esc, inventory, chat): it is back in the middle of the window,
  as with LWJGL 2.
- **3D Anaglyph** is turned off and removed from the video settings (vanilla and OptiFine).

### Runtime

- **LWJGL 3.4.3** (was 3.3.6), the version Cleanroom uses.

### Tests

- New checks: anaglyph gone from the video screens, cursor centered after the mouse is released (33 in total), and the
  updater on the release zip.

## 0.8.0-alpha

### Install

Download `modern189-0.8.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**. Worlds and settings from an older instance can be copied over from its
`minecraft/saves` and `minecraft/options.txt`.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### modern189 Forge

- The Prism instance now runs Forge 1.8.9-11.15.1.2318 built from Forge's official source with four small patches
  (`forge/`): no security manager on Java 18+, library jars are no longer scanned for mods, the menu branding, and
  config screens that save. Same API and Minecraft patches, so mods see the same Forge.
- The agent skips its own Forge fixes when it sees this build and still applies them to the official Forge jar.

### Config screens

- **Mods → NineFix → Config** and **Mods → modern189 → Config**: a switch per fix with its description on hover,
  applied on the next start. No more editing `.properties` files by hand.

### Tests

- Releases run all 31 checks with the modern189 Forge in both launch modes and once with the official Forge jar.



### Install

Download `modern189-0.7.3-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixes (NineFix 0.4.2)

- **XP orb clumping barely merged anything**: orbs scatter when they spawn, so a 1.5 block radius left 10 orbs as 4.
  The radius is now 4 blocks; 10 orbs become 1 with the same XP.

### Tests

- The tests now play in a real world: a fresh flat singleplayer world is created, NineFix checks XP orb clumping,
  hidden own potion particles (first vs third person), ping numbers in the tab list and a "Speed VI" potion tooltip
  there, then the game quits by itself. 29 results in both launch modes.
## 0.7.2-alpha

### Install

Download `modern189-0.7.2-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixes (NineFix 0.4.1)

- **OptiFine's texts disappeared after changing the language**: OptiFine adds its strings (Quality..., Shaders...)
  only during a full resource reload, which the fast language switch skips. NineFix now asks OptiFine to reload its
  strings, and puts back any other mod string the language reload dropped.
- The language self test now checks an OptiFine string in Romanian and English and a string added by a mod.
## 0.7.1-alpha

### Install

Download `modern189-0.7.1-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixes

- **Taking a screenshot (F2) crashed the game** with `NoSuchMethodError: ClientTweaks.writeScreenshot` since
  0.3.0-alpha: the background screenshot writer was deleted by mistake while its patch stayed. It is back.
- The agent now checks that every hook a patch calls exists before patching; a missing hook skips that patch and
  logs `missing hook` instead of crashing later. The release script fails on that message.
- New test: every launch takes a real screenshot and waits for the PNG (24 results).
## 0.7.0-alpha

### Install

Download `modern189-0.7.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### NineFix 0.4.0

Six more fixes, all switchable in `config/ninefix.properties`:

- **XP orb clumping** (like Clumps/Fixeroo): nearby orbs merge into one every second with the same total XP, so mob
  farms leave far fewer entities. Runs on the server side only (singleplayer, or servers with NineFix).
- **Ping numbers**: the tab list shows ping in milliseconds, colored by quality, instead of bars.
- **Fast language switch**: choosing a language reloads only the language files (10 ms in the self test) instead of
  every texture, model and sound.
- **Smooth scrolling** for the server, world, resource pack and language lists. Dragging the scrollbar stays instant.
- **Potion levels** above IV show as V, VI... in tooltips and the inventory.
- **Hide own potion particles** in first person.

### Tests

23 results per launch. New: every class NineFix patches is loaded at startup, so a bad patch fails there instead of
in a world; a Romanian ↔ English language switch; the scrolling animation; potion level names.
## 0.6.0-alpha

### Install

Download `modern189-0.6.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### Fixes

- **Turkish and Azerbaijani systems crashed at startup**: the Guava 17 shim built method names with
  `toLowerCase()`, which turned `JAVA_LETTER_OR_DIGIT` into `javaLetterOrDıgıt`. It now lowercases with the root locale.
- **Multiplayer**: no hit delay now only applies in singleplayer. Some server anti-cheats flag attacks right after a
  miss; `noHitDelayMultiplayer=true` in `config/modern189.properties` turns it on for servers too.

### NineFix 0.3.0

All client-side, all switchable in `config/ninefix.properties`:

- **Compact chat**: a repeated message replaces the previous line with a (2), (3)... counter.
- **Chat history**: 500 lines instead of 100 (`chatLines`).
- **No potion shift**: the inventory stays centered with potion effects active, as long as the effect list still fits
  on its left.
- **No night vision flash** in the last 10 seconds of the effect.
- **Locale fix**: on Turkish and Azerbaijani systems, `toLowerCase()` maps `I` to `i` like English, so mods that
  lowercase without a locale keep working. Number and date formats keep the system's locale.

### Tests

20 results per launch: a network test (the game's server-list pinger against a fake server on localhost), chat
compaction and history length on a real `GuiNewChat`, and the locale check. All 20 also pass with a Turkish system
locale.
## 0.5.0-alpha

### Install

Download `modern189-0.5.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### NineFix 0.2.0

Four more fixes, picked from Universal Tweaks' list where they apply to 1.8.9. All are on by default and can be
switched off in `config/ninefix.properties`.

- **Enchantment levels**: levels above X show as roman numerals ("Sharpness XV") instead of
  "enchantment.level.15".
- **Keep sent messages**: the chat input history (up arrow) is no longer wiped when you leave a world.
- **Fast world loading**: joining or leaving a world no longer forces a full garbage collection.
- **Entity NaN**: NaN health or NaN damage (usually a mod bug) is ignored instead of making the entity immortal or
  corrupting its save data. Entities that override damage handling without calling vanilla's code are not covered.

The self test now has 4 checks, 17 results in total: enchantment names for levels 5 and 15, and a pig whose health
stays 10.0 after `setHealth(NaN)` and NaN damage.
## 0.4.0-alpha

### Install

Download `modern189-0.4.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### New: NineFix

A separate performance mod, included in the Prism instance and attached below as `ninefix-0.1.0.jar`.
It is built for Java 8, so it can also be dropped into a plain Forge 1.8.9 `mods` folder (not tested there yet).

- **Fast Workbench**: crafting tries the recipe that matched last before scanning every recipe, so shift-click
  crafting and refilling the grid stay fast in big modpacks. Lookup in the test setup: 7.8 µs → 0.07 µs.
- **Fast Furnace**: smelting results are remembered per item and metadata; the cache resets when the smelting list
  changes size. Lookup: 459 ns → 67 ns.

Both are on by default and can be switched off in `config/ninefix.properties`.
A self test (`-Dninefix.selftest=true`) checks every cached answer against vanilla: 119 shaped recipes and
26 smelting recipes give identical results.

If two recipes match the same grid, the cached one can win over the one Forge registered first. Turn off
`fastWorkbench` if a modpack relies on that order.
## 0.3.0-alpha

### Install

Download `modern189-0.3.0-alpha-prism.zip` below and import it in Prism Launcher (**Add Instance → Import**), then
pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

### New

- Update notifications: modern189 takes part in Forge's version check, so the Mods screen shows
  "Update Available" with a link when a newer release is out. Turn it off with Forge's `version_checking` config.
- Menus outside a world run at up to 60 FPS instead of vanilla's 30 (`menuFramerate` in
  `config/modern189.properties`; a lower frame limit in Video Settings still wins).

### For developers

- `tools/release.ps1 -Version x -Message "..."` builds, runs both test launches, writes `update.json`, tags and
  publishes a GitHub prerelease with the Prism zip.
## 0.2.0-alpha

### Install

Same as before: download `modern189-0.2.0-alpha-prism.zip` below and import it in Prism Launcher
(**Add Instance → Import**), then pick Java 25 under **Edit → Settings → Java**.
Full guide: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

To update an existing instance, import the new zip as a new instance and copy `minecraft/saves`, `minecraft/mods`,
`minecraft/config` and `minecraft/options.txt` over.

### New

- Mods screen, Cleanroom style:
  - **Website** and **Report Bug** buttons for the selected mod (Report Bug opens the GitHub issue tracker of mods
    hosted on GitHub);
  - **Favorite**: favorites are starred and listed first;
  - **Hide Libs**: hides Forge, FML, MCP and library mods (favorites stay visible).
  Choices are saved in `config/modern189-modlist.properties`. Search and the sort buttons keep working.
- Screenshots (F2) are written on a background thread: no more freeze while the PNG is encoded.
  Switch: `asyncScreenshots` in `config/modern189.properties`.
- String deduplication is on in the JVM arguments (`-XX:+UseStringDeduplication`), which lowers memory use with
  many mods.
## 0.1.1-alpha

First public alpha (the `v0.1.0-alpha` tag was never released). Forge 1.8.9 (11.15.1.2318) on Java 25.

> [!WARNING]
> Alpha: tested on Windows 11 with an AMD GPU only. Back up your worlds.

### Install (Prism Launcher or another MultiMC-based launcher)

1. Install a Java 25 runtime, for example [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25).
2. Download `modern189-0.1.1-alpha-prism.zip` below. Do not unzip it.
3. In Prism Launcher: **Add Instance → Import → Browse**, pick the zip, **OK**.
4. **Edit → Settings → Java**: tick **Java installation**, pick Java 25 (**Auto-detect** or **Browse** to its `javaw.exe`).
   Leave **Skip Java compatibility checks** ticked.
5. Put Forge 1.8.9 mods (and OptiFine, if you want it) in **Edit → Mods → Add file**, then **Launch**.

Full guide and troubleshooting: [docs/INSTALL-PRISM.md](https://github.com/sebyaka864/modern189/blob/main/docs/INSTALL-PRISM.md).

Minecraft and Forge are downloaded by the launcher; the zip only holds modern189's own jars.

### Runtime

- Java 25 with ZGC and compact object headers.
- LWJGL 3.3.6 (GLFW, OpenAL) behind an LWJGL 2 API shim.
- Log4j 2.24.3 (Log4Shell closed), Guava 33.4, commons-compress 1.27 (in place of the removed Pack200),
  Scala 2.11.12.

### Mod compatibility

- Reflection into JDK internals works again; the "remove final" trick still writes `static final` fields.
- Replacements for JDK APIs removed since Java 8: `sun.misc.BASE64Encoder`/`Decoder`,
  `javax.xml.bind.DatatypeConverter`, `sun.reflect.Reflection.getCallerClass`, `Unsafe.defineClass`,
  `Thread.stop`/`suspend`/`resume`.
- `ClassLoader.getSystemClassLoader()` is a `URLClassLoader` again.
- Mixin 0.7 and OptiFine 1.8.9 HD U M6_pre2 work.

### Client

- No lost clicks with high polling-rate mice (1000-8000 Hz).
- No hit delay after a swing that hits nothing.
- Keys held while a GUI closes take effect at once, like 1.12+.
- On Windows, the title bar follows the light/dark app theme.
- Realms is gone: no main menu button, no notifications, no Options switch.
- Options drops Super Secret Settings and Broadcast Settings (Twitch); the other buttons form a 4 by 2 grid.
- modern189 is listed in the Mods screen and named in the main menu and window title.
- The Mods screen's search label reads "Search:" instead of Forge's "Search\:".
- Crash reports name the modern189, Java and LWJGL versions.

Each client tweak can be switched off in `config/modern189.properties`.

### Known issues

- Only Windows x64 is tested. Linux and macOS natives are listed, but untested.
- Mods that ship their own LWJGL 2 natives are untested.
