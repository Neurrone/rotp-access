# Global Controls

## Mouse buttons

Many game controls do something different on a right click or a middle click, often with Ctrl, Shift or Alt held. The game's own rule is: left click does, right click is the reverse or the alternative, middle click resets. The mod sends these clicks to the control you are on:

- `Enter`: left click
- `Backslash`: right click
- `Delete`: middle click
- `Ctrl`, `Shift` or `Alt` with any of these: the same click with that key held

A control whose other clicks do something says so after its tooltip, for example "Backslash: previous value. Delete: reset". These hints are also in the [UI buffer](buffers.md), one per line.

Examples:

- On a setting: `Enter` next value, `Backslash` previous value, `Delete` back to the default.
- On a colony in the Planets table: `Shift+Enter` selects a range, `Ctrl+Enter` adds or removes one colony.
- On the current map alert: `Enter` dismisses it, `Backslash` shows its system on the map.

## Sounds

The mod uses two of the game's own sounds, at the game's sound-effects volume (off when the game's sound effects are off):

- `Tab` or `Shift+Tab` going round, from the last section back to the first or from the first to the last, plays the game's menu click.
- `Ctrl+Up` or `Ctrl+Down` at the first or last line of a [review buffer](buffers.md) plays the game's invalid click.

## Find

`Ctrl+Shift+F` searches the screen you are on by name, every list and group of it at once. Type part of a name (each letter is echoed; `Backspace` removes one), then press `Enter`; `Escape` closes it without searching. Focus moves to the best match and you hear how many matched. `Up` and `Down` step through the matches, `Home` and `End` go to the first and last, and `Escape` ends the search; any other key ends it too and works as usual. On the galaxy map, `Ctrl+Shift+F` searches the map instead (see [Galaxy Map](galaxy-map.md)).

In lists, you can also just type the first letters of an item to jump to it, where the game does not use those letters itself.

## Dropdowns

A dropdown says its name and current choice, for example "Empire Color, dropdown, green". Every dropdown works the same way: `Enter` opens its list as a screen of its own, named after the dropdown, landing on the current choice (for example "Empire Color", then "green, radio button, selected, 2 of 16"); `Up` and `Down` move through the choices without changing anything; `Enter` picks one, closes the list, comes back to the dropdown and says the new choice; `Escape` closes it unchanged and reads the dropdown again. `Left` and `Right` do nothing on a dropdown. Where the game has a list of its own (a setting's list, the Design screen's part pickers, the Races screen's empire colour) that list is what opens. Examples: the main menu's language, the game's list settings, a colony's ship design, a system's flag, the Design screen's ship image, and a yes/no setting whose two values have names of their own ("Species List, dropdown, Original").

A system's flag is a dropdown everywhere it appears (the side panel's action list, the Colonies and Systems screens, the prompts): "Flag, dropdown, Red", or "No flag". Its list is the colours in the game's order; `Delete` removes the flag.

A toggle says its name, "toggle" and its state: "Governor, toggle, checked". `Enter` switches it and says the new state. `Left` and `Right` do nothing on a toggle. The game's yes/no settings, the colony governor, the Design screen's automation buttons and the check boxes are toggles; on a setting `Delete` puts back its default.

## Mouse wheel

Where the game uses the mouse wheel to step a value, such as a slider or a ship count, `Left` and `Right` do the same. `Shift+Left` and `Shift+Right` take the game's larger step where it has one (elsewhere they step as `Left` and `Right` do), and on a slider `Home` and `End` go to its minimum and maximum. A slider says its name, "slider", any state such as "locked", then its value ("Build Limit, slider, 5", "Eco, slider, locked, 30%"); after each step only the new value is said. `Enter` on a slider does nothing unless its hint says what it does (lock, reset).

## Quick checks

These work on every in-game screen. On the main menu and setup screens the keys stay the game's.

- `Ctrl+K`: turn and year
- `Ctrl+B`: treasury: reserve, tax rate and tax income per turn
- `Ctrl+Period`: research: each field's share, its project and the research points remaining

## Escape

`Escape` goes back one layer: it closes a dialog, leaves a side panel for the map, or cancels targeting. When the mod has nothing to close, `Escape` goes to the game, which then does what it would do without the mod.

## What sighted players see

When you move focus, the mod moves the game's hover highlight to the same control, as the mouse would. Lists and tables scroll so the focused row is on screen, and the map scrolls to keep the cursor in view with an outline around the cursor cell. Someone watching the screen sees what you are on. The mouse pointer itself is not moved. On the map, moving the cursor does not change the side panel: it keeps showing what you selected until you press `Enter` on something else. While you choose a destination for an order, the game previews the route and arrival time to the star under the cursor.
