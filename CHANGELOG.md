# Changelog

## 0.1.0-alpha

First public alpha. Forge 1.8.9 (11.15.1.2318) on Java 25.

> [!WARNING]
> Alpha: tested on Windows 11 with an AMD GPU only. Back up your worlds.

### Install (Prism Launcher or another MultiMC-based launcher)

1. Download `modern189-0.1.0-alpha-prism.zip` below.
2. In Prism Launcher: **Add Instance → Import**, and pick the zip.
3. In the instance settings, under **Java**, select the `javaw.exe` of a Java 25 installation.
4. Put your mods in the instance's `minecraft/mods` folder and launch.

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
- modern189 is listed in the Mods screen and named in the main menu and window title.
- The Mods screen's search label reads "Search:" instead of Forge's "Search\:".
- Crash reports name the modern189, Java and LWJGL versions.

Each client tweak can be switched off in `config/modern189.properties`.

### Known issues

- Only Windows x64 is tested. Linux and macOS natives are listed, but untested.
- Mods that ship their own LWJGL 2 natives are untested.
- Twitch broadcasting (dead since 2016) still has its Options button.
