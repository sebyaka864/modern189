title: Ported mods
group: Use it
about: Open source mods continued for 1.8.9, each as a mod of its own.

They are not part of modern189, and you do not need them. To install one, put its file in the `mods` folder of your game.

## Just Enough Items 2.29.1

[Download the mod](ports/JustEnoughItems-1.8.9-2.29.1.jar) (257 KB)

The item list and recipe viewer, continued from mezz's last version for 1.8.9 (2.28.18). Remove the old file first. Your settings stay, and add-ons made for 2.28 should go on working.

- **Starts faster:** the list was ready in 154 ms instead of 427, with 15,000 items and 6,000 recipes.
- **Draws faster:** 225 microseconds a frame instead of 410, with 299 items on the screen and the same picture.
- **Pages and search:** no empty last page, no item listed twice, and a new search starts at page one.
- **Broken items:** an item of another mod that crashes while it is drawn is left out of the list. The game goes on.
- **On a server:** the button that moves a recipe's items can no longer be used to make more of them.

Tested in a world of one player. Not tested yet: other mods' add-ons, a dedicated server, and Forge without modern189.

## Resourceful Crops 3.0.0

[Download the mod](ports/ResourcefulCrops-1.8.9-3.0.0.jar) (132 KB)

TehNut's crops that grow iron, diamonds and other resources, brought back from the version for 1.12. It needs modern189 1.0.37 or newer.

- **Seeds:** 53 come with it. Each is a file in `config/resourcefulcrops/seeds`, and you can add your own.
- **Harvest:** a right click takes what has grown and plants it again. You can turn this off.
- **Settings:** in the mod list, under Config.

Worlds with the old 1.8.9 version are not converted, because its blocks have other names. Keep a copy of a world before you change its mods.

Tested in a world of one player. Not tested yet: a dedicated server, and together with large modpacks.

## AppleSkin 2.0.0

[Download the mod](ports/AppleSkin-1.8.9-2.0.0.jar) (17 KB)

squeek502's food information for the hunger bar, which was never made for 1.8.9. It needs modern189 1.0.43 or newer.

- **Saturation:** a gold outline on the hunger bar shows how much you have left.
- **Food in hand:** blinks on the bar, as much as eating it would add.
- **Exhaustion:** fills up behind the bar until you lose the next point.
- **Tooltips:** food shows its hunger and saturation in a small box.
- **Settings:** each of these can be turned off in the mod list, under Config.

On a server without the mod there is no exhaustion, and saturation is what the server last sent. With it there too, both are exact.

Tested in a world of one player, next to Corvid and Just Enough Items. Not tested yet: a dedicated server, and Forge without modern189.

## Controlling 7.1.0

[Download the mod](ports/Controlling-1.8.9-7.1.0.jar) (18 KB)

Jaredlll08's search for the Controls screen, continued from the last version for 1.8.9 (7.0.0). Remove the old file first.

- **Search:** by name, group or key. Type one letter to see what is on that key.
- **Conflicts:** show only the keys used twice. Point at one to see what else uses it.
- **Unbound and sorting:** show only what has no key, or sort from A to Z.
- **Reset Keys:** asks before it resets them all.
- **The game's own screen:** it gets one more row and is not replaced, so other mods' changes to it stay.

Tested next to Corvid and Just Enough Items. Not tested yet: Forge without modern189, and large modpacks.

## Who made them

Just Enough Items is by [mezz](https://github.com/mezz/JustEnoughItems), Resourceful Crops by [TehNut](https://github.com/TehNut/ResourcefulCrops) and Controlling by [Jaredlll08](https://github.com/jaredlll08/Controlling), all under the MIT licence. AppleSkin is by [squeek502](https://github.com/squeek502/AppleSkin), who gave it to the public domain. Each file holds its licence. These versions are not theirs, so please report problems with them [here](https://github.com/sebyaka864/corvid-client/issues) and not to them.
