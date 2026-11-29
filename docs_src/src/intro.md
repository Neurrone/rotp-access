# Introduction

ROTP Access is a screen reader accessibility mod for Remnants of the Precursors Fusion, a turn-based 4X strategy game in the style of Master of Orion. Every screen of the game speaks, the galaxy map and the combat grid have a cursor you move with the keyboard, and every button and order can be reached without the mouse.

This documentation is for version 0.1.0, built for the Fusion release of 28 November 2026.

## Features

- Narration of every game screen through any screen reader supported by Prism, falling back to Windows speech
- Works with the game's own Windows EXE, and with the game's jar for players who run it with their own Java
- Keys for every mouse button: left, right and middle click, with Ctrl, Shift or Alt held
- Review buffers to read any description, the game's event log and the battle line by line
- A key help, F1, that lists the keys that work where you are, including the game's own hotkeys
- The galaxy map as a grid with a cursor:
  - coordinates relative to your home world
  - a sweep that steps through what lies in one direction
  - a scanner that finds systems, fleets and more, nearest first
  - a surveyor that summarises what is around the cursor
  - bookmarks, a jump to your capital and a jump back
- Orders given through a targeting mode, with travel times for each valid destination
- A turn summary after each turn of what the game does not announce, such as enemy fleets newly heading for your systems
- Tactical combat with its own grid cursor, action list, scanner and narration of every ship's turn
- Your bookmarks, map cursor and log saved beside each save file, and kept separately for each player in hot seat games

## Status

This is a first release. Things not finished yet:

- The mod settings page inside the game's options is not there yet. See [Mod Settings](mod-settings.md).
- Find (`Ctrl+Shift+F`) is not there yet.
- `Home` and `End` on a slider do not jump to its minimum and maximum yet.
- The map's main button bar (Game, Systems, Fleets, Designs and the others) is reached only by the game's own hotkeys from the map, for example `S` for Systems and `F` for Fleets. F1 lists them.
- The small map controls on the left edge of the map (zoom, ranges, flight paths) are not reachable.
- In combat, the information pane's empire summary is not read yet.
- Some rare screens have not been tried in a real game yet, among them the council's ruling, the sabotage result, bombarding, ground battles, and some fleet orders that need special technologies. They are built to work; if one does not, please [report it](reporting-bugs.md).

## Links

- [Remnants of the Precursors Fusion releases](https://github.com/BrokenRegistry/Rotp-Fusion/releases)
- [Changelog](changelog.md)
