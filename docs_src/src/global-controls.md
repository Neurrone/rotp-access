# Global Controls

## Mouse buttons

Many game controls do something different on a right click or a middle click, often with Ctrl, Shift or Alt held. The game's own rule is: left click does, right click is the reverse or the alternative, middle click resets. The mod sends these clicks to the control you are on:

- `Enter`: left click
- `Backslash`: right click
- `Delete`: middle click
- `Ctrl`, `Shift` or `Alt` with any of these: the same click with that key held

A control whose other clicks do something says so at the end of its description, for example "Backslash: previous value. Delete: reset". These hints are also in the [control buffer](buffers.md).

Examples:

- On a setting: `Enter` next value, `Backslash` previous value, `Delete` back to the default.
- On a colony in the Planets table: `Shift+Enter` selects a range, `Ctrl+Enter` adds or removes one colony.
- On the current map alert: `Enter` dismisses it, `Backslash` shows its system on the map.

## Mouse wheel

Where the game uses the mouse wheel to step a value, such as a slider or a ship count, `Left` and `Right` do the same.

## Quick checks

These work on every in-game screen. On the main menu and setup screens the keys stay the game's.

- `Ctrl+K`: turn and year
- `Ctrl+B`: treasury: reserve, tax rate and tax income per turn
- `Ctrl+Period`: research: each field's share, its project and the research points remaining

## Escape

`Escape` goes back one layer: it closes a dialog, leaves a side panel for the map, or cancels targeting. When the mod has nothing to close, `Escape` goes to the game, which then does what it would do without the mod.

## What sighted players see

When you move focus, the mod moves the game's hover highlight to the same control, as the mouse would. Lists and tables scroll so the focused row is on screen, and the map scrolls to keep the cursor in view with an outline around the cursor cell. Someone watching the screen sees what you are on. The mouse pointer itself is not moved.
