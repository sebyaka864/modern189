# modern189 Launcher

A launcher for modern189 written in Rust (`launcher/`): one `.exe`, no installer, nothing else needed.

## What Play does

1. Asks GitHub for the newest modern189 release and, when it is not the installed one, downloads its instance zip
   (the same one Prism Launcher imports) and puts its jars, component files and mods in place. Without a connection
   the installed version starts.
2. Fetches what is missing, each file checked against its SHA-1: Minecraft 1.8.9 and its libraries from Mojang, Forge's
   libraries, LWJGL 3, the sounds and languages. Libraries listed twice keep the newer version, as in Prism.
3. Finds a Java 25 (its own download, `JAVA_HOME`, the usual install folders, `java` on the PATH) or downloads
   Eclipse Temurin 25 from adoptium.net.
4. Starts the game with the same arguments as the Prism instance: ZGC, compact object headers, the modern189 agent.
   The JVM options go in `instance/launch-args.txt`; the account's token stays on the command line only.

## Folders

Everything is in `%APPDATA%\modern189-launcher` (`M189_LAUNCHER_HOME` picks another folder):

| Folder | What |
|---|---|
| `minecraft` | The game folder: `mods`, `saves`, `config`, `options.txt`, `screenshots` |
| `instance` | The installed modern189 release |
| `libraries`, `assets`, `versions`, `natives` | Minecraft, its libraries and sounds |
| `runtime` | Java 25, when the launcher downloaded it |
| `logs/game.log` | The last game's output |
| `launcher.json` | Name, memory, account |

## Accounts

- **Name** (offline): singleplayer and offline-mode servers. The UUID is the one vanilla gives the name.
- **Microsoft**: online servers need a Microsoft sign-in, which needs an Azure application that Mojang has approved
  for Minecraft. Put its ID in `launcher.json` as `microsoft_client_id` (or build with `M189_MS_CLIENT_ID`); the
  button then shows a code to enter at microsoft.com/link. The refresh token is saved in `launcher.json` so later
  starts need no sign-in. modern189 has no approved application yet, so the button is off by default.

## Command line

`modern189-launcher.exe --play [--name NAME] [--zip modern189-X-prism.zip]` installs and starts without a window and
waits for the game to end. `--zip` installs a local instance zip instead of the newest release (used to test a build
before releasing it).

## Building

`cargo build --release --manifest-path launcher/Cargo.toml`. In a folder whose path is long, set `CARGO_TARGET_DIR`
to a short one: the MSVC linker cannot write past Windows' 260-character limit.