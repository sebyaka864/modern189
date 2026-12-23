# modern189 Forge

Forge 1.8.9-11.15.1.2318 built from its official source (MinecraftForge `1.8.9` branch, commit in `FORGE_COMMIT`) with
the patches in `patches/`. Same API and same Minecraft patches as the official jar, so mods see no difference.

| Patch | Why |
| --- | --- |
| `0001-no-security-manager-on-java-18` | Java 18+ refuses `System.setSecurityManager`, which FML used to trap `System.exit` from mods. |
| `0002-skip-library-jars-in-mod-scan` | FML's list of known libraries dates from 2015; jars under a `libraries/` folder and the modern189 jars are no longer scanned for mods. |
| `0003-modern189-branding` | The main menu says `modern189 <version>` instead of `Powered by Forge`, when modern189 is present. |
| `0004-config-element-set-value` | `DummyConfigElement.set()` wrote the default value, so config screens built on it saved nothing. |
| `0005-unsigned-build-is-not-an-error` | A Forge built from source has no signature; FML logged that as an error at every start. |
| `0006-log4j-config-without-package-scan` | The client log configuration found Mojang's appender by package scanning, which Log4j 2.24 warns about; log4jshim now carries its plugin index. |
| `0007-modern189-names-in-screens` | Forge's error screens and server list tooltips say modern189 instead of Forge Mod Loader / FML. |
| `0008-dark-loading-screen` | Forge's loading screen in dark colours (`darkLoadingScreen`); the logos keep their colours, and its text uses the font colour from `splash.properties`, which Forge ignored. |
| `0009-sky-colour-cache` | `ForgeHooksClient.getSkyBlendColour` stored the position's Y where the Z belongs, so its cache never matched and the sky colour was blended from the surrounding biomes on every call. |
| `0010-event-listeners` | A listener registered late on a parent event was never seen by its child events once the parent's own list had rebuilt: they all shared the parent's one flag. Each list has its own now, set for its children too; checking it no longer walks up the parents on every post. `@SubscribeEvent` handlers keep `receiveCanceled` in a field. |
| `0011-vertex-attributes` | `ForgeHooksClient.preDraw`/`postDraw`: `GENERIC` fell through to the default case and logged an unimplemented attribute on every draw. The texture unit is no longer set again when it is already the right one. |
| `0012-item-transform-kept` | `TRSRTransformation.blockCornerToCenter` keeps its result; it was worked out again for every item drawn, every frame. |
| `0013-tile-entity-unload` | `World.updateEntities` removes unloaded tile entities through an identity set, as later Forge versions do, instead of comparing two lists with each other. |

`forge/resources/` replaces files in Forge's jar: `assets/fml/textures/gui/forge.gif` is the loading screen's corner logo,
drawn by `tools/SplashLogo.java`. The path stays the same because every instance's `config/splash.properties` names it.

Translations come from the official jar (Forge took them from Crowdin at build time, they are not in git), with
`\:` and `\=` unescaped, since Minecraft's lang loader does not unescape.

The modern189 agent keeps the same fixes for the official Forge jar and skips them when it sees this one
(`FMLTweaker.MODERN189_FORK`). Fixes that depend on the Java 25 runtime (EnumHelper, `@ObjectHolder`) stay in the agent.

Build: `tools/build-forge.ps1` (downloads JDK 8 and the Forge source on first use, about 5 minutes; afterwards about
1 minute) writes `build/forge-1.8.9-11.15.1.2318-1.8.9-universal.jar`. Forge is LGPL 2.1; see the license files in its
source.