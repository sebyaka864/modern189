title: Settings
group: Use it
about: What you can change in config/modern189.properties.

Most of modern189 has no switch: there is no reason to turn a bug back on. What is a matter of taste is in `config/modern189.properties`, in the game's folder. Close the game, change a line, and start it again.

## Everything in the file

| Line | At first | What it does |
|---|---|---|
| `rawMouseInput` | `true` | Mouse movement without the system's acceleration |
| `borderlessFullscreen` | `true` | F11 makes a window without borders |
| `betterKeybinds` | `true` | Keys held while a screen closes work at once |
| `shiftDrag` | `true` | Shift and drag moves every item the mouse goes over. Off when Mouse Tweaks is installed. |
| `windowTheme` | `true` | The title bar follows Windows' light or dark mode |
| `darkLoadingScreen` | `true` | Dark loading screens |
| `rememberWindow` | `true` | The window opens where you closed it |
| `muteInBackground` | `false` | No sound while another window is in front |
| `menuFramerate` | `60` | Most FPS in menus outside a world. Minecraft has 30. |
| `backgroundFramerate` | `60` | Most FPS while another window is in front. 0 turns it off. |
| `noHitDelay` | `true` | A swing that hits nothing does not block the next hits. Singleplayer only. |
| `noHitDelayMultiplayer` | `false` | The same on servers |

> Leave `noHitDelayMultiplayer` off on servers. Some anti-cheats notice it, and you can be banned.

## Lines you can add

These fixes are on, and have no line until you write one. Put `=false` after the name to get Minecraft's look back.

| Line | What it does |
|---|---|
| `pingNumbers` | Ping as a number in the player list |
| `noNightVisionFlash` | No flashing when night vision runs out |
| `noPotionShift` | The inventory stays in the middle |
| `noPanoramaOverlay` | A clear panorama in the main menu |
