# Controlling for 1.8.9

[Controlling](https://github.com/jaredlll08/Controlling) by Jaredlll08 (MIT, `LICENSE`), continued from its branch for
1.8.9 (7.0.0), with its translations. A mod of its own, not part of modern189.

- Search the keys in Controls by name, group or key, show only conflicts or unbound ones, and sort them.
- Names and keys in use are read from the game's own list, so keys of other mods are in it as before.

## Different from the source

| | 7.0.0 | Here |
|---|---|---|
| The screen | Another one in the place of the game's | The game's own, with one more row, so other mods' changes to it stay |
| Searching a name, a group or a key | One at a time, chosen with two boxes | All at once. One letter that is a key finds what is on that key |
| Groups while searching | Gone, except when searching for a group | Each keeps its heading |
| Conflicts | The key in red | Also which actions share it, over the name and the key |
| A to Z | By the names in the code | By the names you see |
| Changing the window's size | Clears what was typed | Keeps it |
| A key held down | One letter in the search | Repeats, and a key you just gave to an action is not typed |
| Escape | Does nothing while you type | Clears the search, and closes the screen when it is empty |
| Other languages | The words leave the buttons | The buttons are as wide as their words |
| On the internet | Reads a list of patrons at every start | Nothing. There is no Patreon button |

Build and test: `tools/build-port.ps1 -Name Controlling -Test`. Without a game it checks the search, held keys and the
buttons in every language. `ControlsTest` is for a game: it sends keys and clicks to the screen and takes pictures.
