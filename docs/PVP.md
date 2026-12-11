# modern189 PvP

The PvP client: a separate mod (`pvp/`, `m189pvp-<version>.jar`) on top of modern189, installed and kept up to date by
the [modern189 Launcher](LAUNCHER.md). modern189 itself stays a base for mods; everything a PvP client adds lives here.

**Right Shift** opens the menu: every module is a card, a click switches it, the dots (or a right-click) open its
options. **Edit HUD Layout** shows every HUD module: drag them where you want, scroll over one to resize it,
right-click for its options; they snap to the screen's edges and centre (hold Shift not to snap). Everything is saved
in `config/m189pvp.json`. The keys are under **modern189 PvP** in Controls.

## Modules

| Module | What | On at first start |
|---|---|---|
| HUD | Shows the HUD modules; text colour, background, opacity, shadow, brackets, hidden with F3 | yes |
| FPS | Frames per second | yes |
| CPS | Left (and right) clicks per second | yes |
| Keystrokes | W A S D, mouse buttons with their CPS, space bar; pressed keys light up | yes |
| Armor Status | Armour and held item with durability (number or %), coloured by what is left | yes |
| Potion Effects | Active effects with icon, level and time; blinks in the last 10 seconds | yes |
| Coordinates | X Y Z, direction, biome | yes |
| Ping | Latency to the server (hidden in singleplayer) | yes |
| Clock | Your computer's time, 24 or 12 hours | |
| Server Address | The server you are on | |
| Combo Counter | Hits landed in a row; resets when you are hit | |
| Reach Display | Distance of your last hit. A display only: reach stays vanilla | |
| Speed | Blocks per second | |
| Memory | Memory the game uses | |
| Item Counter | Healing splash potions, golden apples, ender pearls, arrows | |
| Compass | A compass strip with degrees | |
| Toggle Sprint | Press sprint once to keep sprinting; optionally toggle sneak; status text | yes |
| Zoom | Hold C; scroll to zoom further; smooth camera and animation. Off by default with OptiFine, which has its own | yes |
| Fullbright | Full brightness. options.txt keeps your slider value | |
| Custom Crosshair | Length, gap, thickness, colour, centre dot, outline | |
| Block Outline | Colour, opacity, width, fill of the selected block's outline | |
| Chat Timestamps | `[HH:mm]` (or with seconds) before chat messages | |
| Durability Tooltip | Durability left in item tooltips | yes |
| Screenshot to Clipboard | F2 also copies the picture, ready to paste | |
| Compact Chat | The same message again shows as (x2), (x3) instead of new lines | |
| Time Changer | Morning, noon, sunset, night or sunrise on your screen only | |
| Hit Particles | Sharpness and critical particles on every hit, up to 5 times | |
| Nick Hider | Your name in chat shows as You, Player or Me | |

## Fair play

Everything is client side and visual, or does what a player could do by hand (holding the sprint key): no reach,
no aim help, no automatic clicking, no free look, no health of other players. A server sees a Forge client with one
more mod that it does not need to have (`acceptableRemoteVersions = *`). Rules differ between servers; check theirs.

## Stability

A module that throws (another mod changed what it draws on, a server sent something unusual) switches itself off with
one line and stack trace in the log; the game goes on. Removing the jar leaves modern189 exactly as before.

## Building

`tools/build-pvp.ps1`. The code uses Minecraft's readable (MCP stable_22) names: the script makes a Minecraft and a
Forge jar with those names to compile against (`tools/McpTools.java mcpjar`, from the mappings inside Forge's jar and
the MCP names from Forge's Maven), then renames every Minecraft reference to the names the game has at runtime
(`reobf`), as ForgeGradle would. `tools/srgname.py` looks up runtime names for code that needs reflection.