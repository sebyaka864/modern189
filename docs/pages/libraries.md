title: What is inside
group: Start here
about: LWJGL 3.4.3, Java 25 and the other parts that are newer than in Forge 1.8.9.

## Versions

| Part | Forge 1.8.9 | modern189 |
|---|---|---|
| Java | 8 | **25** |
| LWJGL | 2.9.4 | **3.4.3** |
| Log4j | 2.0-beta9 | 2.24.3 |
| Guava | 17 | 33.4.0 |
| Scala | 2.11.1 | 2.11.12 |
| Forge | 11.15.1.2318 | The same one, with our [fixes](forge-fixes/) |
| Netty | 4.0.23 | The same one |

## LWJGL 3.4.3

LWJGL is the part that opens the window, reads the mouse and keyboard, plays sound and talks to the graphics card. Forge 1.8.9 comes with LWJGL 2, which got its last version in 2015.

Mods were written for LWJGL 2, so modern189 gives them LWJGL 2's classes on top of LWJGL 3. That includes what LWJGL 3 dropped: `Quaternion`, `Sphere`, `Color`, the GLU tessellator and mipmaps, `Sys.getClipboard`, sound devices as `ALCdevice` objects and more.

> The log says `3.4.3-snapshot`. It is the official 3.4.3: LWJGL names its own builds that way.

## Java 25

It runs with the ZGC garbage collector and smaller object headers. What Java took out since version 8 is put back for mods. [How that works](mod-authors/)

## Log4Shell

The hole from 2021 is closed twice. Log4j 2.24.3 does not have it, and the class it came through always answers with nothing.

## Why Netty stays

Mojang ships its own build of Netty 4.0.23, and many 1.8.9 mods work directly on it. A newer one would break them and bring little to a client.
