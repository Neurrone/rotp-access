# ROTP Access player guide

ROTP Access makes Remnants of the Precursors (the Fusion version) playable with a screen reader. Every screen of the game speaks, the galaxy map and the combat grid have a cursor you move with the keyboard, and every button and order can be reached without the mouse.

This guide is for version 0.1.0, built for the Fusion release of 28 November 2026.

## What you need

- Windows.
- Remnants of the Precursors Fusion, the Windows download: a zip holding a file named like rotp-Fusion-2026-11-28.exe and a jre folder. Get it from the releases page of github.com/BrokenRegistry/Rotp-Fusion. It needs no installation: extract it to a folder of your own, for example in Documents.
- A screen reader such as NVDA or JAWS. The mod speaks through the one that is running; with none running it uses Windows speech.

If you run the game's jar file with your own Java instead of the EXE, that works too: see "Running the jar" below.

## Installing

1. Extract the ROTP Access zip into the game folder, the folder holding the rotp-Fusion EXE. Keep the zip's folders: it adds a mods folder with a rotp-access folder inside, and puts two command files beside the EXE.
2. Run rotp-access-install.cmd from the game folder. A console window opens, says what it did, and waits for a key.
3. Start the game as usual, with the EXE.

The installer copies nothing outside the game folder. It adds the mod's lines to the file the game's EXE reads its Java settings from, named like the EXE with .l4j.ini at the end. If you already had that file, the installer first saves a copy of it ending in .rotpa-backup, and uninstalling puts it back.

If you extracted the zip somewhere else, give the installer the game folder: from a command prompt, run rotp-access-install.cmd followed by the game folder in quotes. You can also drop the game folder onto rotp-access-install.cmd in File Explorer.

### When the game updates

Each Fusion release has an EXE with a new name, so run rotp-access-install.cmd again after you put a new game version in the folder. Installing again is always safe: it replaces the mod's lines and files, and keeps your settings.

A new game version can change screens the mod reads. If something stops speaking after a game update, look for a newer ROTP Access release.

### Running the jar

If the game folder holds a rotp-Fusion jar file, the installer also writes rotp-access.cmd there. Start the game with that file instead of opening the jar directly. It needs Java 17 or newer on your PATH. Opening the jar directly starts the game without the mod.

## Starting

When the game starts you hear "ROTP Access 0.1.0 loaded", then "Main menu" and the first button.

If you hear nothing:
- Check that rotp-access-install.cmd said it installed, and that you started the EXE named in its output.
- Start your screen reader before the game.
- The speech library needs the Microsoft Visual C++ runtime, which most computers have. If the mod loads but never speaks, installing the latest "Visual C++ Redistributable" (x64) from Microsoft may fix it.

## The basics

- Up and Down arrows move through the items of a screen, Left and Right through columns, values or steps.
- Enter activates what you are on. It is a left click.
- Escape goes back or closes one layer.
- Tab and Shift+Tab move to the next or previous section of a screen.
- Alt+Up and Alt+Down move to the previous or next group inside a section.
- Home and End go to the first and last item.
- On a slider, Left and Right are one step, Shift+Left and Shift+Right a large step, and Enter toggles its lock.
- F1 lists the keys that work where you are: the mod's keys and the game's own hotkeys for that screen. Arrow through the list; Enter on a game hotkey presses it for you. Escape closes it.
- Ctrl on its own stops speech.
- Ctrl+Shift+M switches the whole mod off and on. Off, the mod says nothing and takes no keys, so the game behaves exactly as without it.

The game's own hotkeys keep working everywhere unless the mod uses that key in that place. The F1 list tells you which game keys are live.

### Other mouse buttons

Many game controls do something different on a right click or a middle click, often with Ctrl, Shift or Alt held. The mod sends those clicks to the control you are on:
- Enter: left click.
- Backslash: right click. Usually the reverse or the alternative, for example the previous value.
- Delete: middle click. Usually a reset.
- Hold Ctrl, Shift or Alt with any of these to click with that key held.

A control whose other clicks do something says so at the end of its description, for example "Backslash: previous value. Delete: reset".

### Review buffers

Everything the mod speaks is kept in review buffers, so you can read it again line by line:
- Ctrl+Up and Ctrl+Down: previous and next line.
- Ctrl+Home and Ctrl+End: first and last line. In the log, Ctrl+End is the latest event.
- Ctrl+Left and Ctrl+Right: previous and next buffer.

The buffers are: control, every detail of what you are on; log, what happened this game, turn by turn; and on some screens more, such as the selected system or fleet, and Combat during a battle.

### Quick checks during a game

- Ctrl+K: turn and year.
- Ctrl+B: treasury: reserve, tax rate and tax income per turn.
- Ctrl+Period: research: each field's share, project and research points remaining.

## The galaxy map

The map is a grid of cells, one light year each, with a cursor you move. Positions are said as coordinates in brackets, x east and y north, with your original home world at (0, 0). The same keys work on the map of the Fleets, Systems and History screens.

Moving:
- Arrows: move the cursor one cell. The cell is described: star, owner, colony, fleets and more.
- Plus and Minus: make the cells larger or smaller (1, 3, 5 or 9 light years), to move faster over empty space.
- Shift+C: the cursor's coordinates.
- Ctrl+C: jump to your capital.
- Backspace: go back to where you were before the last jump.
- Alt+Left and Alt+Right: for the fleet under the cursor, jump to where it came from or where it is going.

Selecting:
- Enter: select what is in the cell. If there are several things, a list opens to pick one.
- Tab: examine the selection: its panel, with every detail and its list of actions.
- Shift+Tab or Escape: back to the map.
- Slash: where the selection is from the cursor.
- Ctrl+Slash: move the cursor to the selection.

Bookmarks (main row digits):
- Shift+digit: set a bookmark at the cursor.
- Ctrl+digit: jump to it.
- Alt+digit: its distance and direction.

### Sweep

Shift+arrow sweeps in that direction: it lists what is in the quarter of the map in that direction, nearest first, and goes to the first one. It says the span, where it starts and the count, for example "Entities northwest to northeast of Sol, 7 entities". Press the same Shift+arrow again for the next one and the opposite one to go back. Each step says "2 of 7" and describes the cell. A plain arrow, Enter, a jump or a sideways Shift+arrow ends the sweep, and the next sweep starts from where you are.

### Scanner

The scanner lists everything on the map you can see, by category, nearest to the cursor first:
- Ctrl+Page Up and Ctrl+Page Down: category, such as your systems, other empires' systems, fleets.
- Ctrl+Shift+Page Up and Ctrl+Shift+Page Down: subcategory.
- Alt+Page Up and Alt+Page Down: the item, nearest first.
- Alt+Home: move the cursor to the item.
- Alt+End: the item's distance and direction again.

### Surveyor

The surveyor summarises what is within a radius of the cursor, 10 light years at first:
- Shift+W and Shift+X: radius larger and smaller, in steps of 5 from 5 to 30.
- Shift+Q: star systems by owner.
- Shift+A: your fleets.
- Shift+Z: other fleets and monsters.
- Shift+E: systems you can colonize.
- Shift+D: threats: hostile ships and how soon they can reach the cursor.

### Range

When the cursor leaves your ships' range the mod says "out of range" once, and "in range" when it comes back.

### Orders and targeting

Select your fleet or colony with Enter and press Tab: its actions are listed, only the ones possible right now. For a fleet, for example: move, ship counts, retreat. For your colony: send transports, rally point, flag colour and more.

An action that needs a destination, such as moving a fleet, starts targeting. The mod says what to choose, for example "Select destination for" and the fleet. Then:
- Move the cursor as usual, or use the scanner, which opens on the valid destinations, sorted by travel time. Each valid star says how many turns away it is.
- Space: preview the star at the cursor: distance, turns, slowdowns.
- Enter: confirm.
- Escape: cancel and go back to the actions.
- Tab: back to the panel, for example to change how many ships go.

### Next turn and events

The game's N key ends the turn. During and after the turn the mod speaks what happens, and every prompt (colonize, combat, research, diplomacy and others) opens as a screen you answer with the usual keys. Everything is also kept in the log buffer.

## Tactical combat

When you fight a battle yourself, the combat grid has its own cursor. Squares are said as coordinates, (0, 0) at the bottom left. Each round is announced as "Turn" and its number. When one of your ships' turns starts, the cursor moves to it and it is described, starting with "Acting", with its moves and weapons left.

- Arrows: move the combat cursor one square.
- Shift+arrows: next occupied square in that direction.
- Tab: the acting ship's actions: move, teleport, fire all, each weapon, each special device, retreat, done.
- Enter on the grid: while targeting, confirm the target. Otherwise the default action at the cursor.
- Space: preview at the cursor, such as path length and which weapons reach.
- Slash: describe the acting ship. Ctrl+Slash: move the cursor to it.
- Shift+C: the cursor's square.
- Ctrl+Page Up and Ctrl+Page Down: scanner category: your ships, enemy, missiles, planet.
- Alt+Page Up and Alt+Page Down: scanner item. Alt+Home: move the cursor to it.

Choosing move, teleport or a weapon starts targeting: the mod says what to choose, each square says whether it is a valid target, Enter confirms and Escape goes back to the actions. What happens in the battle is spoken and kept in the Combat buffer.

## Settings

The mod's settings are a page inside the game's own settings, named "ROTP Access settings". There you choose which parts of each description are spoken, their order, and which events are spoken and kept in the log. They are saved in mods\rotp-access\settings.json in the game folder and shared by every game.

Your bookmarks, map cursor, log and on/off state belong to each game: they are saved next to each save file, in a file ending .rotpa.json, and come back when you load it. In hot seat games each player has their own.

## Uninstalling

Run rotp-access-uninstall.cmd in the game folder. It puts the game's .l4j.ini file back as it was (or deletes it if the mod created it) and removes the mod's files. Your mod settings stay in mods\rotp-access unless you run it as rotp-access-uninstall.cmd /all. The game then starts without the mod. You can delete rotp-access-install.cmd, rotp-access-uninstall.cmd and this guide afterwards.

## Known limitations

This is a first release. Things not finished yet:
- Find (Ctrl+Shift+F) is not there yet.
- Home and End on a slider do not jump to its minimum and maximum yet.
- The map's main button bar (Game, Systems, Fleets, Designs and the others) is reached only by the game's own hotkeys from the map, for example S for Systems and F for Fleets; F1 lists them.
- The game's advisor opens from the "Advisor" row in the F1 list on the map, design and planets screens.
- Some rare screens have not been tried in a real game yet, among them the council's ruling, the sabotage result, bombarding, ground battles, and some fleet orders that need special technologies. They are built to work; if one does not, please report it.
- In combat, the information pane's empire summary is not read yet.
- The mod keeps no log file of its own errors yet, so if something goes wrong, describe what you did and what you heard.
