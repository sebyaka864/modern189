title: Mods that work
group: Start here
about: Forge 1.8.9 mods run unmodified. What is tested, and what cannot work.

Mods are never changed on your disk. What Java 25 or LWJGL 3 would refuse is put right as each class loads.

## Tested

| What | How |
|---|---|
| OptiFine HD U M6 pre2 | Menu, video settings, a world |
| ReplayMod | Starts with the game |
| OneConfig mods, such as Hytils Reborn and PolySprint | Start with the game |
| RenderLib, and the Better PvP modpack | Start with the game |
| ModernSound, and The Cloud Client Experience modpack | Start with the game |
| TexFix next to FoamFix | Items keep their sides. A mistake in TexFix is corrected as it loads. |
| Storage Drawers, built from its source | Starts with the game. Two slow spots are corrected as it loads. |
| Blood Magic, built from its source | Its armour, bound tools and demon will are corrected as they load. |
| Chisels & Bits, built from its source | Its carved blocks are corrected as they load. |
| Tinkers' Construct, built from its source | Its tools and tables are corrected as they load. |
| Mods with Mixin 0.7 | A test mod, in every release |

## Will not work

| What | Why |
|---|---|
| Mods for Fabric, or for another Minecraft version | They are made for another game |
| Mods that run JavaScript through Nashorn | Java took Nashorn out in version 15 |
| `Pbuffer`, `Controllers`, `GLSync` and mapped objects of LWJGL 2 | LWJGL 3 has nothing like them |
| Realms and Twitch streaming | Shut down for 1.8.9. Their buttons are gone. |

A mod that installs a `SecurityManager` starts, but its sandbox does nothing: Java no longer has one.

## Not tested yet

- Modpacks with more than a hundred mods.
- Mods that bring their own LWJGL 2 libraries.
- NVIDIA and Intel graphics get less testing than AMD.
- Dedicated servers. modern189 is made for the client.

## A mod does not start

Open an [issue](https://github.com/sebyaka864/corvid-client/issues) with the mod's name and version, and the crash report. Look through the report first and take out anything you do not want others to see.
