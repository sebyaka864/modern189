# modern189

modern189 brings **Minecraft Forge 1.8.9** to the modern Java platform, in the spirit of
[Cleanroom](https://github.com/CleanroomMC/Cleanroom) for 1.12.2.

- Runs on modern Java (**Java 25**), with ZGC and compact object headers.
- Uses **LWJGL 3.4.3** (GLFW + OpenAL) through a shim for the LWJGL 2 API.
- Ships **current libraries** (Log4j 2.24, Guava 33), with the Log4Shell hole closed.
- Aims to run existing 1.8.9 Forge mods **unmodified**.

Forge itself is not rewritten. A Java agent patches Forge, LaunchWrapper and mods as their classes load.

> [!WARNING]
> Early alpha. It is tested on Windows 11 with an AMD GPU only. Back up your worlds.

## If you want to...

- **Play.** See [Running](#running).
- **Know what works.** See [Status](#status) and [FAQs](#faqs).
- **Hack on it.** See [Development](#development).

## Status

| Area | State | Notes |
|---|---|---|
| Forge 1.8.9 on Java 25 | ✅ done | SecurityManager, Pack200, `@ObjectHolder`, `EnumHelper` fixed |
| LWJGL 3 | ✅ done | GLFW window, fullscreen, resize, OpenGL 4.6 context, OpenAL sound |
| Log4j 2.0-beta9 → 2.24.3 | ✅ done | Log4Shell closed; old Log4j API calls bridged |
| Guava 17 → 33 | ✅ done | removed APIs bridged for Minecraft, Forge and mods |
| Netty | ⏸ stays 4.0.23 | see the [FAQs](#faqs) |
| Mod compatibility layer | ✅ done | reflection unlocked, "remove final" hack, removed JDK APIs, Mixin 0.7 ([details](#mod-compatibility)) |
| OptiFine | ✅ works | 1.8.9 HD U M6_pre2: menu, world, connected textures; ~1700 FPS in the bench world |
| Performance | 🔨 started | faster agent class scan, Forge libraries skipped in the mod scan ([details](#performance)) |
| Prism Launcher / MultiMC instance | 🧪 new | `tools/build_prism.py`, see [Running](#running) |
| Scala 2.11.1 → 2.11.12 | ✅ done | 2.11.1 throws on Java 9+ version checks; 2.11.12 is binary compatible |
| Branding and main menu | ✅ done | modern189 in the mod list and the menu corner, Realms removed ([details](#client-tweaks)) |
| Client tweaks | ✅ done | high polling-rate mice, no hit delay, 1.12-style keybinds, themed title bar ([details](#client-tweaks)) |

## NineFix

`ninefix/` (built into `build/ninefix-<version>.jar` by `tools/build-ninefix.ps1`) is a separate Forge 1.8.9 coremod with
performance fixes, in the spirit of Chibi. It targets Java 8 bytecode and Forge's own ASM 5, so it does not depend on
modern189. The Prism instance ships it in `minecraft/mods`.

| Fix | Switch | What it does |
|---|---|---|
| Fast Workbench | `fastWorkbench` | Crafting tries the last matching recipe before scanning them all (7.8 µs → 0.07 µs per lookup) |
| Fast Furnace | `fastFurnace` | Smelting results are remembered per item and metadata (459 ns → 67 ns) |
| Enchantment levels | `enchantmentLevels` | Levels above X show as roman numerals (Sharpness XV) instead of `enchantment.level.15` |
| Keep sent messages | `keepSentMessages` | The chat input history (up arrow) survives leaving a world |
| Fast world loading | `fastWorldLoading` | No forced full garbage collection when a world loads or unloads |
| Entity NaN | `entityNaN` | NaN health or damage, usually from a mod bug, is ignored instead of corrupting the entity |
| Compact chat | `compactChat` | A repeated chat message replaces the previous line with a (2), (3)... counter |
| Chat history | `chatLines` | Chat lines kept for scrolling: 500 instead of 100 (100–32767) |
| No potion shift | `noPotionShift` | The inventory stays centered when potion effects are active, as long as the effect list still fits on the left |
| No night vision flash | `noNightVisionFlash` | No flashing in the last 10 seconds of night vision |
| Locale fix | `localeFix` | On Turkish and Azerbaijani systems, lowercasing works like English, so mods using `toLowerCase()` do not break on the dotless i |
| XP orb clumping | `xpOrbClumping` | XP orbs within 4 blocks merge into one every second, with the same total XP (like Clumps/Fixeroo). Server side only, so it does nothing on servers without NineFix |
| Ping numbers | `pingNumbers` | The tab list shows ping in milliseconds, colored green/yellow/orange/red, instead of bars |
| Fast language switch | `fastLanguageSwitch` | Picking a language reloads only the language files (about 10 ms) instead of every texture, model and sound |
| Smooth scrolling | `smoothScrolling` | Lists such as servers, worlds, resource packs and languages glide to where the mouse wheel sends them; dragging the scrollbar stays instant |
| Potion levels | `potionLevels` | Effects stronger than IV show V, VI... in potion tooltips and the inventory instead of a raw key or nothing |
| Hide own potion particles | `hideOwnPotionParticles` | In first person, the swirls of your own effects no longer spawn around the camera; others still see them |

Switches live in `config/ninefix.properties`, or in game under **Mods → NineFix → Config** (applied on the next start). `-Dninefix.selftest=true` (set by `tools/launch.ps1`) compares every
cached answer with vanilla's. The stubs in `ninefix/stubs` only give the compiler the SRG names the game uses at
runtime.

## Runtime

- Java 25 (tested with Temurin 25.0.5)
- LWJGL 3.4.3, with `lwjgl2shim` for the LWJGL 2 API (based on
  [legacy-lwjgl3](https://github.com/Zarzelcow/legacy-lwjgl3))
- Log4j 2.24.3, Guava 33.4.0, commons-compress 1.27 (replaces the removed `java.util.jar.Pack200`)
- Netty 4.0.23 (Mojang's build)
- javax.annotation-api 1.3.2 (`javax.annotation.*` left the JDK in Java 11; Mixin 0.7 needs it)
- Scala 2.11.12 (Forge 1.8.9 ships 2.11.1)

## Mod compatibility

This layer plays the role of Cleanroom's ImagineBreaker and Fugue. Everything happens as classes load, so mods are
never modified on disk.

| Java 8 idiom used by mods | Breaks since | What modern189 does |
|---|---|---|
| `setAccessible(true)` on JDK internals | Java 16 | Opens every JDK package to everyone at startup |
| `Field.class.getDeclaredField("modifiers")` | Java 12 | Empties the JDK reflection filters, so the field is found again |
| Writing a `static final` field after clearing `FINAL` | Java 18 | Redirects `Field.set*` so that the write still happens |
| `(URLClassLoader) ClassLoader.getSystemClassLoader()` | Java 9 | Returns the game's `URLClassLoader` |
| `sun.misc.BASE64Encoder` / `BASE64Decoder` | Java 9 | Points them at replacements built on `java.util.Base64` |
| `javax.xml.bind.DatatypeConverter` | Java 11 | Hex and base64 replacement |
| `sun.reflect.Reflection.getCallerClass` | Java 9 | Replacement built on `StackWalker` |
| `sun.misc.Unsafe.defineClass` | Java 11 | Calls `ClassLoader.defineClass` through a trusted lookup |
| `Thread.stop` / `suspend` / `resume` | Java 20 | `stop` interrupts the thread; `suspend` and `resume` do nothing |
| Mixin 0.7 (`MixinTweaker`) | Java 11 | Ships `javax.annotation.Resource` |

`testmod/` and `mixintest/` check every row above in game. Look for `RESULT ... PASS` in the log.

## Client tweaks

Small fixes in the spirit of Patcher, each with a switch in `config/modern189.properties` (written on first start), also
in game under **Mods → modern189 → Config** (applied on the next start).
They change no Minecraft class signatures, so mods that use or mix into the same code keep working.

| Tweak | Switch | What it does |
|---|---|---|
| High polling-rate mice | always on | Mouse motion events that follow each other are merged into one. A 4000 Hz mouse used to fill the 200-event queue between two game ticks and lose clicks. Button and wheel events are never merged or dropped. |
| No hit delay | `noHitDelay` | A swing that hits nothing no longer blocks attacks for 10 ticks. Singleplayer only, unless `noHitDelayMultiplayer=true` (some server anti-cheats flag it) |
| Better keybinds | `betterKeybinds` | Keys held while a GUI closes take effect at once, like 1.12+ |
| Themed title bar | `windowTheme` | On Windows, the title bar follows the light/dark app setting, like Cleanroom |
| Async screenshots | `asyncScreenshots` | F2 encodes the PNG on a background thread, so the game does not freeze |
| Menu framerate | `menuFramerate` | Menus outside a world run at up to 60 FPS (vanilla: 30) |

`fmlplugin/` (built into `build/fmlplugin.jar`) registers modern189 with FML through `-Dfml.coreMods.load`, which `Boot`
sets. It changes no bytecode and only uses Forge events:
- modern189 is listed in the Mods screen, with logo, version and links, and named in the window title;
- Options drops Super Secret Settings and Broadcast Settings (Twitch, shut down in 2016); the other eight buttons fill a
  4 by 2 grid. A mod that rearranges the screen keeps its layout.
- Realms for 1.8.9 is shut down: its main menu button and the Realms Notifications switch in Options are gone, and the
  notifications (which contact the Realms servers from the main menu) are turned off. The Mods button takes the free row.
- 3D Anaglyph (red/cyan glasses) is turned off and its switch leaves the video settings, vanilla's and OptiFine's;
  the options after it move up, so no gap is left.
- Opening a screen (Esc, the inventory, chat) puts the cursor in the middle of the window, as with LWJGL 2. GLFW put it
  back where it was before the game captured the mouse.
- The usage snooper (statistics to Mojang every 15 minutes) is off and its button leaves Options; **modern189
  Settings** takes its place, and its screen has **NineFix Settings...** when NineFix is installed.
- Twitch (shut down in 2016) is gone: its four stream keys leave Controls and are unbound, and the game starts with its
  empty stream, so the Twitch SDK and its native libraries are never loaded.
- **Background framerate** (`backgroundFramerate`, default 60): frame cap while another window has the focus, 10 FPS
  while minimized; 0 turns it off.
- **Raw mouse input** (`rawMouseInput`): while the game has the mouse, movement comes straight from the device, without
  Windows' pointer acceleration, as in 1.15+.
- **Borderless fullscreen** (`borderlessFullscreen`): F11 at the desktop resolution makes a borderless window over the
  monitor the game is on, so alt-tab is instant and there is no black flash. A different fullscreen resolution picked in
  the video settings still uses exclusive fullscreen.
- **Shift-drag in inventories** (`shiftDrag`): hold shift and the left button and move over slots; each one is
  shift-clicked, so a row moves in one sweep. Every move is the same click a player makes by hand, so it works on
  servers. Off when Mouse Tweaks is installed, which does the same.
- **Reconnect button** (`reconnectButton`): the screen shown after losing a server connection gets **Reconnect**, which
  joins the same server again.
- **Mute in background** (`muteInBackground`, off by default): no sound while another window has the focus; the Master
  slider's volume comes back with the focus.
- **F3** says `Minecraft 1.8.9 (1.8.9/modern189)` in its first line and shows the modern189 and LWJGL versions under
  the Java and GPU lines. Servers still receive the brand `fml,forge`, which they and their anticheats expect.
- **Fast F3 screen** (`fastDebugScreen`): the F3 text is drawn into a texture at most 20 times a second instead of
  letter by letter every frame. In the test world F3 then costs no measurable FPS (2474 FPS with F3 closed, 2443 open,
  2244 with Forge's drawing). The lines are still collected every frame, after every mod has added its own.
- **Dark loading screens** (`darkLoadingScreen`): Mojang's screen and Forge's loading screen are dark; the Mojang
  lettering turns light and its red stays. Colours set by hand in `config/splash.properties` stay.
- **Remember window** (`rememberWindow`): the window opens where and as large as it was, maximized included.
- **A failing feature never takes the game down:** if another mod changes a screen modern189 works on, that feature is
  switched off with one line and stack trace in the log, and the game goes on.
- Gameplay and HUD features (zoom, toggle sprint, timestamps, ...) are not part of modern189; they are left for a
  separate client built on it.
- **modern189, not Forge, on screen:** the Mods list no longer shows Forge, FML and MCP (they stay loaded: mods and
  servers need them), the main menu says `modern189 <version>` and counts only real mods, the loading screen shows the
  modern189 logo instead of Forge's anvil, and Forge's error screens and server list tooltips name modern189. Logs and
  crash reports keep Forge's name, so mod authors can read them.

The Mods screen gets Cleanroom-style extras: **Website** and **Report Bug** (GitHub issues) for the selected mod,
**Favorite** (favorites are starred and kept on top) and **Hide Libs** (hides Forge, FML, MCP and library mods; favorites
stay). Both choices are saved in `config/modern189-modlist.properties`.

modern189 also joins Forge's version check (`update.json` in this repository), so the Mods screen says when a newer
release is out.

The agent also replaces the "Powered by Forge" line of the main menu with "modern189 <version>", as Cleanroom does.
The Forge version stays visible in the Mods screen.

## Performance

- The agent reads each class's constant pool once and skips classes with nothing to patch. It used to search the raw
  bytes for every needle, which took about 11% of startup.
- Forge's library jars are no longer scanned for mods.
- Startup to the main menu: 6.70 s → 6.42 s (median of 5 runs, `tools/bench-startup.ps1`). The rest is texture,
  sound and OpenGL setup.
- `-Dm189.bench=true` with `testmod` opens a test world and logs the FPS every second.
- Default JVM flags: `-XX:+UseZGC -XX:+UseCompactObjectHeaders`, `-Xms` = `-Xmx` (4G)

## Running

### modern189 PvP (launcher and client)

`modern189-launcher.exe` from the [latest release](https://github.com/sebyaka864/modern189/releases) is the
launcher of the **modern189 PvP** client, written in Rust: start it, add an offline name (or a Microsoft account) and
press **Play**. The client adds HUD mods you place with a HUD editor (FPS, CPS, keystrokes, armour, potions,
coordinates and more), toggle sprint, zoom, fullbright, a custom crosshair and block outline: Right Shift in game.
See [docs/PVP.md](docs/PVP.md). At the first start it downloads modern189, Minecraft 1.8.9, its
libraries and sounds (about 200 MB) and, if no Java 25 is installed, Eclipse Temurin 25; later starts update modern189
when a new release is out. Settings, the game folder (`minecraft`, with `mods`, `saves` and the options) and logs are
in `%APPDATA%\modern189-launcher`. Details, Microsoft accounts and the command line: [docs/LAUNCHER.md](docs/LAUNCHER.md).

### Prism Launcher (or another MultiMC-based launcher)

Step-by-step guide and troubleshooting: [docs/INSTALL-PRISM.md](docs/INSTALL-PRISM.md).

1. Download `modern189-<version>-prism.zip` from the [releases](https://github.com/sebyaka864/modern189/releases), or build it:
   `python tools/build_prism.py` (after the build steps below) writes it to `build/`.
2. In Prism Launcher: **Add Instance → Import**, and pick the zip.
3. In the instance settings, under **Java**, select the `javaw.exe` of a Java 25 installation.
4. Put your mods in the instance's `minecraft/mods` folder and launch.

The instance takes Minecraft 1.8.9 from the launcher. Three local components do the rest:
- `net.minecraftforge` is the launcher's Forge 11.15.1.2318 component with the modern189 Forge build as its jar;
- `org.lwjgl` swaps LWJGL 2 for LWJGL 3 and the shim;
- `dev.modern189` adds the agent, the entry point and the newer libraries.

**Updating** (from an instance made with 0.8.1 or later): when a new version is out, the main menu shows
**Update to …** next to Mods. It downloads the release's Prism zip and puts its jars and launcher files into the
instance; the next start runs the new version. Worlds, options, your mods and the instance's Java and memory
settings stay. Every jar carries its version in its name, so nothing the running game holds open is overwritten;
old jars Windows keeps locked are removed on the next start. Older instances need one more import.

### Tests

Every test launch (`tools/launch.ps1`) reports `RESULT ... PASS/FAIL` lines, 58 in total (9 for the PvP client), and the release script
needs all of them in both launch modes with the modern189 Forge, and once more with the official Forge jar:

- Java compatibility (EnumHelper, Guava 17, removed JDK APIs, Mixin), a network ping and a real screenshot.
- NineFix against vanilla: every crafting and furnace recipe, chat, language switch, scrolling, patched classes.
- Both config screens open through Forge's Mods list, draw, and save a changed switch to their file.
- 3D Anaglyph is gone from vanilla's and OptiFine's video screens; the cursor is centered after the mouse is released.
- Raw mouse motion is on while the mouse is captured; F11 gives a borderless window over the monitor and back.
- A crash report names the modern189 version and which Forge jar runs.
- The F3 text drawn from a texture (with a screenshot and FPS with F3 closed, open and as Forge draws it), dark
  loading screens, the window's place.
- No MCP, FML or Forge in the Mods list or on the main menu, and modern189's loading logo.
- Reconnect on the disconnected screen, muting in the background (master volume 0, then the slider's) and the F3 line.
- No Twitch stream key in Controls and no Twitch SDK loaded; minimized, the frame cap drops to 10; the crash report's
  OpenGL lines work with and without a context.
- Options has no Snooper button, the snooper is off, and modern189 Settings and NineFix Settings open their screens.
- In the test world, a shift-drag over three inventory slots moves the two after the press to the hotbar, server side.
- **In a world**: the test mod creates a flat singleplayer world, and NineFix checks there that 10 XP orbs become one
  (sometimes two, when they scatter far apart) with the same XP, that your own potion particles are hidden only in first person, that the tab list draws ping
  numbers and that a level VI potion tooltip reads "Speed VI". The game then quits by itself.

## Multiplayer

modern189 and NineFix are client-side and do not change the network protocol, so you can join vanilla and Forge
1.8.9 servers, and servers do not need either of them installed:

- Neither registers itself as a network mod, so Forge's mod list check on servers ignores them.
- Nothing changes packets. Crafting and furnace caches only answer the same question faster, and the server stays in
  charge of the real result.
- No hit delay is off on servers by default (see the table above).
- The test mod pings a local fake server with the game's own server-list pinger on every launch
  (`network-ping`): Netty 4.0 on Java 25, 1.8 packet framing and status parsing.

## Releasing

`./tools/release.ps1 -Version <version> -Message "<summary>"` publishes the version at the top of `CHANGELOG.md`:
it builds everything, requires 58/58 PASS with the modern189 Forge in both launch modes and with the official Forge
jar, checks the in-game updater on the new zip (`UpdaterTest`: an older instance updated in place, plus a download of
the last published zip), writes `update.json`, commits, tags, pushes and creates
the GitHub prerelease with the Prism zip (needs the GitHub CLI). `-DryRun` stops before git.

### From source

Requirements: a **JDK 25** and **Python 3**, on Windows.

```powershell
python tools/setup.py        # downloads Minecraft 1.8.9, Forge 11.15.1.2318, libraries and assets into run/
./tools/build-shim.ps1       # builds the lwjgl2shim, log4jshim and guavashim jars
./tools/build.ps1            # builds build/boot.jar (bootstrap + agent)
./tools/build-forge.ps1      # optional: the modern189 Forge build (JDK 8 and Forge source downloaded, ~5 min once)
./tools/launch.ps1           # starts the client in offline mode
```

- Put mods in `run/game/mods`.
- Logs go to `run/last-launch.log` and `run/game/logs/`.
- Crash reports go to `run/game/crash-reports/`.

`launch.ps1` options:

| Option | Effect |
|---|---|
| `-Memory 6G` | Heap size (`-Xms` and `-Xmx`) |
| `-Lwjgl2` | Uses the original LWJGL 2.9.4 instead of LWJGL 3, to compare behavior |
| `-JvmArgs '...'` | Extra JVM arguments |
| `-TimeoutSec N` | Stops the game after N seconds (for automated tests) |
| `-Flat` | Puts every library on `-cp`, the way Prism Launcher does |
| `-OfficialForge` | Uses the official Forge jar even when `build/` has the modern189 Forge build |

Minecraft and Forge jars are **not** in this repository. `setup.py` downloads them from Mojang and Forge.

## FAQs

**Is this a fork of Forge?**
Since 0.8.0, a light one: [`forge/`](forge/README.md) builds Forge 1.8.9-11.15.1.2318 from its official source plus
four small patches (no security manager on Java 18+, faster mod scan, branding, a config screen bug). The API and the
Minecraft patches are unchanged, so mods see the same Forge. Minecraft itself is used exactly as published.
- At launch, a Java agent (`boot/`) rewrites the bytecode that no longer works on modern Java or with the newer libraries.
- That rewrite also applies to mods, which is how old mods keep working without being recompiled.
- With the official Forge jar the agent applies the same Forge fixes itself, so both jars work.

**Will my mods work?**
Most plain Forge mods should, and so should mods that use Mixin 0.7. The compatibility layer
([Mod compatibility](#mod-compatibility)) handles the Java 8 tricks that old mods rely on.

What is tested, what is not and what cannot work: [docs/KNOWN-ISSUES.md](docs/KNOWN-ISSUES.md).

If a mod crashes, please open an issue and attach the crash report.

**Why is Netty not upgraded?**
- Mojang ships a modified Netty class (the server blocklist).
- Netty 4.1 moved epoll into a separate module.
- Many 1.8.9 PvP and client mods hook directly into the Netty pipeline.

The risk of breaking mods outweighs the benefit on a client.

**How do you know which library APIs mods need?**
`tools/api_diff.py` lists every class, method and field that a set of jars uses but that a newer library version no longer has:

```powershell
python tools/api_diff.py com/google/common/ --consumers mymod.jar --library guava-33.4.0-jre.jar
```

**Is Log4Shell really fixed?**
Yes, in two ways:
- Log4j is 2.24.3, which is not affected.
- The agent also makes `JndiLookup` return nothing, as a second safeguard.

The test mod logs a `${jndi:...}` string, and it appears as plain text.

## Development

| Directory | Contents |
|---|---|
| `boot/` | Bootstrap (`Boot`) and Java agent (`Agent`, `Hooks`, `Remaps`, `MethodRedirects`, `Lwjgl3Compat`, `ReflectionUnlock`, `ModCompat`), plus replacements for removed JDK classes (`dev.modern189.compat`). Built with `--release 25` |
| `lwjgl2shim/` | LWJGL 2 API on LWJGL 3 (`Display`, `Keyboard`, `Mouse`, `GLContext`, ...) |
| `log4jshim/` | Log4j 2.0-beta9 APIs that were removed from Log4j 2 |
| `guavashim/` | Guava 17 APIs that were removed from Guava 33 (`CheckedFuture`, ...) |
| `testmod/` | Smoke-test mod, compiled on purpose against the *old* Log4j, Guava and JDK 8 APIs |
| `mixintest/` | Mod that shades Mixin 0.7.11 and applies a mixin, the way 1.8.9 client mods do |
| `tools/` | Setup, build, launch and analysis scripts |

Shims are compiled with `--release 8`, because FML scans the classpath with ASM 5.

### How patching works

1. `Boot` loads the game into its own class loader and starts LaunchWrapper.
2. For every class, `Agent` applies, in this order:
   1. `Lwjgl3Compat`, which adds LWJGL 2 method names to the LWJGL 3 classes;
   2. targeted patches for specific Forge and LaunchWrapper classes;
   3. `MethodRedirects`, which redirects calls to methods that were removed from libraries;
   4. `Remaps`, which renames moved types in the constant pool.
3. All of this uses the JDK's `java.lang.classfile` API, so the agent needs no ASM.

### Main tasks

| Script | Behavior |
|---|---|
| `tools/setup.py` | Downloads the game and libraries and writes `run/classpath.txt` |
| `tools/build.ps1` | Builds `build/boot.jar` |
| `tools/build-shim.ps1` | Builds the shim jars |
| `tools/build-testmod.ps1` | Builds the test mod into `run/game/mods` |
| `tools/build-mixintest.ps1` | Builds the Mixin test mod (`-Remove` deletes it again) |
| `tools/launch.ps1` | Launches the client |
| `tools/api_diff.py` | Finds the library APIs that consumer jars use but that a newer library version no longer has |
| `tools/import_shim.py` | Re-imports the upstream legacy-lwjgl3 sources |

## License

- modern189 is licensed under the [MIT License](LICENSE).
- The files in `lwjgl2shim/` that come from legacy-lwjgl3 are licensed under the LGPL-2.1. See
  [lwjgl2shim/NOTICE.md](lwjgl2shim/NOTICE.md).
- Minecraft is © Mojang. Forge is © its authors. Neither is distributed here.
