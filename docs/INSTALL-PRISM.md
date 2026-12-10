# Installing modern189 in Prism Launcher

Works the same in MultiMC and other MultiMC-based launchers.

## 1. What you need

- [Prism Launcher](https://prismlauncher.org/download/) 8 or newer, signed in with your Microsoft account.
- A **Java 25** runtime, for example [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25)
  (choose the JRE or JDK `.msi` for Windows x64 and keep "Set JAVA_HOME" ticked).
- `modern189-<version>-prism.zip` from the [latest release](https://github.com/sebyaka864/modern189/releases).
  Do not unzip it.

## 2. Import the instance

1. In Prism, click **Add Instance**.
2. Pick **Import** on the left, click **Browse** and select the zip. (Dragging the zip onto the Prism window works too.)
3. Click **OK**. Prism downloads Minecraft 1.8.9, Forge 11.15.1.2318 and LWJGL 3 on the first launch.

## 3. Point the instance at Java 25

1. Select the instance and click **Edit** → **Settings** → **Java**.
2. Tick **Java installation**, click **Auto-detect...** and pick the entry with version `25`.
   If it is not listed, click **Browse...** and choose `javaw.exe` from the Java 25 folder,
   usually `C:\Program Files\Eclipse Adoptium\jre-25...\bin\javaw.exe`.
3. Leave **Skip Java compatibility checks** ticked: Prism would otherwise insist on Java 8 for Minecraft 1.8.9.

The instance ships with 4 GB of memory and ZGC. Change the memory under **Settings → Java** if you need to.
Keep the JVM arguments as they are.

## 4. Add mods

- Click **Edit** → **Mods** → **Add file**, or right-click the instance → **Folder** and put the jars in
  `minecraft/mods`.
- Use mods made for **Forge 1.8.9**, unchanged. OptiFine 1.8.9 goes in the same folder.

## 5. Launch

Click **Launch**. The main menu shows `modern189 <version>` in the bottom-left corner and the window title ends in
`(modern189)`.

## Updating

From an instance made with 0.8.1 or later: when a new version is out, the main menu shows **Update to ...** next to
Mods. Click it, wait for **Restart to update**, quit and start the instance again. Worlds, options, your mods and the
instance's Java and memory settings stay. If Prism still starts the old version, close and reopen Prism once.

Older instances: import the new zip as a new instance and move your `minecraft/saves`, `minecraft/mods`, `minecraft/config` and
`options.txt` over, or copy the new `libraries/` folder and `patches/` folder over the old instance's.

## Do not

- change the Forge or LWJGL version in the **Version** tab: the `org.lwjgl` and `dev.modern189` components replace
  them on purpose;
- run the instance with Java 8, 17 or 21: modern189 needs 25.

## Troubleshooting

| Symptom | Fix |
|---|---|
| "Unsupported class file major version" or the game closes at once | The instance is not using Java 25 (step 3). |
| 0.8.1: `FATAL ERROR in native method ... No context is current` at start | GLFW was missing from that zip. Import 0.8.2 or later. |
| Prism asks for Java 8 | Tick **Skip Java compatibility checks** in **Settings → Java**. |
| A mod crashes the game | Open an [issue](https://github.com/sebyaka864/modern189/issues) with `minecraft/logs/latest.log` and the crash report from `minecraft/crash-reports`. |

What is tested and what is not: [KNOWN-ISSUES.md](KNOWN-ISSUES.md).
