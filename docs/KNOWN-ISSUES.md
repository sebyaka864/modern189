# Known issues and compatibility

What has been checked, what has not, and what cannot work. If something here is wrong or missing, open an
[issue](https://github.com/sebyaka864/modern189/issues) with `minecraft/logs/latest.log` and the crash report.

## Tested

| What | How |
|---|---|
| Windows 11, x64, Java 25 (Eclipse Adoptium) | Every release: 49 in-game checks, three launches (modern189 Forge, the same in Prism's flat classpath, the official Forge jar) |
| Prism Launcher 12 | Import, first start, in-game update from 0.8.2 to 0.8.3 |
| AMD Radeon (OpenGL 4.6) | Real GPU, every release |
| OptiFine 1.8.9 HD U M6_pre2 | Menu, video settings, a world |
| Mixin 0.7 | A test mod that shades Mixin 0.7.11 and applies a mixin |
| Multiplayer | A real server list ping; joining servers uses vanilla's code unchanged |

## Not tested yet

- **macOS and Linux.** The Prism zip lists their LWJGL natives, but nobody has started the game there.
- **NVIDIA and Intel graphics.**
- **Other launchers** based on MultiMC (MultiMC itself, PolyMC) and the official launcher.
- **Large modpacks.** Single mods and OptiFine are tested; packs of 100+ mods are not.
- **Mods that bundle their own LWJGL 2 natives.**
- **Dedicated servers.** modern189 targets the client; a server keeps running on its usual Java 8 Forge.

## Will not work

| What | Why |
|---|---|
| Mods that run JavaScript through Nashorn (`javax.script` with `nashorn`) | Nashorn left the JDK in Java 15 |
| Mods that install a `SecurityManager` | Removed from Java; the call is ignored, so the mod's sandbox does nothing |
| Mods that call `Thread.suspend` / `resume` | These do nothing on modern Java; `stop` becomes an interrupt |
| Twitch broadcasting | Twitch shut its API for Minecraft down in 2016; the keys and SDK are removed |
| Mods that use LWJGL 2's `Pbuffer`, `Controllers`, mapped objects or `GLSync` | LWJGL 3 has no such classes and the shim does not add them |
| Realms | Shut down for 1.8.9; its button and notifications are removed |

## Behaviour that differs from vanilla 1.8.9

All of these are client-side and do not change what a server sees, except where noted. Each one can be switched
off in **Options → modern189 Settings** unless marked "always".

| Change | Notes |
|---|---|
| No 10-tick attack delay after a missed swing | Singleplayer only by default; "on servers" is a separate switch, off, because some anti-cheats notice it |
| Keys held while a screen closes take effect at once | Like 1.12+ |
| Raw mouse input | No Windows pointer acceleration in game |
| Borderless fullscreen | At the desktop resolution; other resolutions stay exclusive |
| Shift-drag in inventories | Normal shift-clicks, one per slot; off when Mouse Tweaks is installed |
| Reconnect button after losing a server connection | Joins the same server again |
| Mute in background | Off by default |
| F3 text drawn at most 20 times a second | Values at most 50 ms old |
| Dark loading screens | |
| Window opens where it was closed | |
| A modern189 feature that fails | Switched off with one log line and stack trace; the game goes on |
| Menu framerate 60, background framerate 60, minimized 10 | The video setting still wins when lower |
| Screenshots saved in the background | |
| Fixes that were the NineFix mod | See the README's [Fixes](../README.md#fixes): ping numbers in the tab list, no night vision flash, 500 lines of chat history... |
| Snooper off (always) | No usage statistics to Mojang |
| 3D Anaglyph removed (always) | |
| Cursor centered when a screen opens (always) | As with LWJGL 2 |

## Known quirks

- Forge is still there underneath: mods and servers need it. Only what the player sees says modern189; logs and
  crash reports keep Forge's and FML's names for mod authors. With the official Forge jar (`-OfficialForge`), the loading
  screen and Forge's error screens keep Forge's look.
- The main menu counts mods without OptiFine, which has its own line there, as Forge always did.
- The LWJGL version in the log reads `3.4.3-snapshot`. It is the official 3.4.3 from Maven Central; LWJGL labels
  its own builds that way.
- Prism lists the Twitch libraries under the instance's libraries. They come with Prism's Minecraft component; the
  game does not load them.
- Updating from the main menu needs an instance made from 0.8.2 or later. 0.8.1 instances do not start (GLFW was
  missing); import a new zip instead.
