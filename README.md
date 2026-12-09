# modern189

modern189 brings **Minecraft Forge 1.8.9** to the modern Java platform, in the spirit of
[Cleanroom](https://github.com/CleanroomMC/Cleanroom) for 1.12.2.

- Runs on modern Java (**Java 25**), with ZGC and compact object headers.
- Uses **LWJGL 3.3.6** (GLFW + OpenAL) through a shim for the LWJGL 2 API.
- Ships **current libraries** (Log4j 2.24, Guava 33), with the Log4Shell hole closed.
- Aims to run existing 1.8.9 Forge mods **unmodified**.

Forge itself is not rewritten. A Java agent patches Forge, LaunchWrapper and mods as their classes load.

> [!WARNING]
> Early alpha. It is tested on Windows 11 with an AMD GPU only, and there is no installer yet.
> Back up your worlds.

Romanian version: [README.ro.md](README.ro.md).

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
| Mod compatibility layer | 🚧 next | `Field.modifiers` hacks, OptiFine, Mixin |
| Performance | 📋 planned | |

## Runtime

- Java 25 (tested with Temurin 25.0.5)
- LWJGL 3.3.6, with `lwjgl2shim` for the LWJGL 2 API (based on
  [legacy-lwjgl3](https://github.com/Zarzelcow/legacy-lwjgl3))
- Log4j 2.24.3, Guava 33.4.0, commons-compress 1.27 (replaces the removed `java.util.jar.Pack200`)
- Netty 4.0.23 (Mojang's build)
- Default JVM flags: `-XX:+UseZGC -XX:+UseCompactObjectHeaders`, `-Xms` = `-Xmx` (4G)

## Running

Requirements: a **JDK 25** and **Python 3**, on Windows.

```powershell
python tools/setup.py        # downloads Minecraft 1.8.9, Forge 11.15.1.2318, libraries and assets into run/
./tools/build-shim.ps1       # builds the lwjgl2shim, log4jshim and guavashim jars
./tools/build.ps1            # builds build/boot.jar (bootstrap + agent)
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

Minecraft and Forge jars are **not** in this repository. `setup.py` downloads them from Mojang and Forge.

## FAQs

**Is this a fork of Forge?**
No. Forge 1.8.9 and Minecraft are used exactly as published.
- At launch, a Java agent (`boot/`) rewrites the bytecode that no longer works on modern Java or with the newer libraries.
- That rewrite also applies to mods, which is how old mods keep working without being recompiled.

**Will my mods work?**
Most plain Forge mods should. The mods most likely to break are:
- mods that use `sun.*` internals or set `Field.modifiers` to change `static final` fields;
- mods that bundle their own LWJGL 2 natives;
- OptiFine and Mixin-based mods.

Those are the focus of the next phase. Please open an issue and attach the crash report.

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
| `boot/` | Bootstrap (`Boot`) and Java agent (`Agent`, `Hooks`, `Remaps`, `MethodRedirects`, `Lwjgl3Compat`), built with `--release 25` |
| `lwjgl2shim/` | LWJGL 2 API on LWJGL 3 (`Display`, `Keyboard`, `Mouse`, `GLContext`, ...) |
| `log4jshim/` | Log4j 2.0-beta9 APIs that were removed from Log4j 2 |
| `guavashim/` | Guava 17 APIs that were removed from Guava 33 (`CheckedFuture`, ...) |
| `testmod/` | Smoke-test mod, compiled against the *old* Log4j and Guava APIs on purpose |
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
| `tools/launch.ps1` | Launches the client |
| `tools/api_diff.py` | Finds the library APIs that consumer jars use but that a newer library version no longer has |
| `tools/import_shim.py` | Re-imports the upstream legacy-lwjgl3 sources |

## License

- modern189 is licensed under the [MIT License](LICENSE).
- The files in `lwjgl2shim/` that come from legacy-lwjgl3 are licensed under the LGPL-2.1. See
  [lwjgl2shim/NOTICE.md](lwjgl2shim/NOTICE.md).
- Minecraft is © Mojang. Forge is © its authors. Neither is distributed here.
