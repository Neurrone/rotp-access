# Galaxy Map

The map is a grid of cells with a cursor you move. The same keys work on the maps of the Fleets and Systems screens, and most of them on the History screen.

## Coordinates

Positions are said as coordinates in the form "(x, y)", where x is east and y is north. Your original home world is at (0, 0). That origin never moves, even if you lose your home world.

Directions between two points are said as offsets, for example "4 east, 1 north".

## Moving the cursor

- Arrows: move one cell. The cell is described: star, owner, colony, fleets and more, then its coordinates. An empty cell says only its coordinates.
- `Plus` / `Minus`: larger or smaller cells: 1, 3, 5 or 9 light years. A large cell summarises what it holds, which is faster over empty space.
- `Shift+C`: the cursor's coordinates, which range band the cell is in, and the nebula it is in, if any ("In NGC 64 Nebula")
- `Ctrl+C`: jump to your capital
- `Backspace`: go back to where you were before the last jump
- `Alt+Left` / `Alt+Right`: for the fleet or transport under the cursor, jump to where it came from or where it is going

`Plus`, `Minus` and the digits are the main-row keys. The numpad keeps the game's own meanings.

Cells on a route line say so: when the map draws a fleet's or transports' route, a rally line or the preview of an order through the cell, the cell ends (before its coordinates) with "On route: Mrrshan Fleet to Mirak, 1.4 ly along, 2.1 ly to go", or "route start" and "route end" at its two ends. Only lines the map draws are read, so the toolbar's flight path setting decides which fleets' routes you hear. The Fleets and Systems screens' maps do the same.

Range is in three bands, the ones the game's "show ranges" display draws round your colonies and your allies': "In Range" (the filled area: your ships' fuel range), "In range with reserve fuel tanks" (out to the outer line: only ships with Reserve Fuel Tanks reach it) and "Out of Range". When the cursor crosses from one band to another the mod says the new one once. Nothing is said while it stays in one band.

A cell's band is the band of what it holds. A cell with a star takes the star's own band, the one the star's side panel shows ("6.0 Light-Years, Reserve Fuel Tanks Required" is "In range with reserve fuel tanks"), even when part of the cell lies across a range line. A cell with only fleets or transports takes the band of the one nearest its centre, and an empty cell the band at its centre. When the things in one cell are in different bands (a fleet in flight next to a star across a range line), the cell says the band after the first thing and after each one in a different band: "unexplored white star, In Range. Darlok Fleet, 1 ship, In transit, ..., In range with reserve fuel tanks". The band said when crossing and by `Shift+C` is the first thing's.

Nebulae are areas of the map, not points: when the cursor moves into one the mod says "Entering", then its name, and "Leaving" with the name when it moves out, before the coordinates. A nebula is named as the map labels it: "NGC 64 Nebula" (the game writes "NGC 64" on the map), or the game's own "Sol Nebula" once you know the name of the star it is named after. When one step changes both, the range word comes first, for example "Out of Range. Entering NGC 64 Nebula. (4, 0)". The same is said however the cursor got there: an arrow, a jump (the scanner, bookmarks, Ctrl+C, Backspace) or the game moving it to a selection. The scanner's Nebulae category finds each nebula.

## Sweep

`Shift+Arrow` sweeps in that direction. It lists what lies in the quarter of the map in that direction, nearest first, and goes to the first one. The quarter for `Shift+Up` runs from exactly northwest up to, but not including, exactly northeast, which belongs to `Shift+Right`; the other three turn the same way, so a thing is never in two quarters. It says the span, where it starts and the count, for example "Entities northwest up to northeast of Sol, 7 entities".

- Press the same `Shift+Arrow` again for the next one, and the opposite one to go back. Each step says "2 of 7" and describes the cell.
- At the last one, the key stays put and says the step again, such as "7 of 7".
- The opposite `Shift+Arrow` at the first one goes back to where the sweep started and ends it.
- A sideways `Shift+Arrow` ends the sweep and the cursor stays where it is.
- If there is nothing in that direction, the cursor does not move and you hear "0 entities" with the span.
- A plain arrow, `Enter`, a jump (such as `Alt+Home`) or the game selecting something ends the sweep ("Sweep ended") and moves as usual. The next sweep starts from where you are.
- During a sweep, `Backspace` returns to where the sweep started.

## Scanner

The scanner lists everything on the map you can see, by category, nearest to the cursor first. Categories include your systems, other empires' systems, colonizable systems, fleets and transports; the systems of each other empire come last.

Flagged systems are sorted by flag. With one flag per system (the game's "Number of flags" setting), the subcategories are "Flag" (every flagged system), then one per colour in use, such as "Flag: White". With more flags per system, they are "Flag 1", "Flag 2" and so on (the systems with that flag set, whatever its colour), then one per flag and colour, such as "Flag 1: White" or "Flag 3: Blue". Empty subcategories are skipped.

- `Ctrl+PageUp` / `Ctrl+PageDown`: previous / next category
- `Ctrl+Shift+PageUp` / `Ctrl+Shift+PageDown`: previous / next subcategory
- `Alt+PageUp` / `Alt+PageDown`: previous / next item
- `Alt+Home`: move the cursor to the item
- `Alt+End`: the item's distance and direction again
- `Backspace`: return the cursor to where it was before the jump

### Find

`Ctrl+Shift+F` searches the map by name. Type part of a name (each letter is echoed; `Backspace` removes one), then press `Enter`; `Escape` closes it without searching. You hear how many things match and the first one, for example "3 matches for sol. Search results for sol, Systems. Sol, 2 east, 1 north, 1 of 2".

The matches become the scanner's last category, "Search results", with one subcategory per scanner category (Systems, Fleets and so on). Names that start with what you typed come first, then the nearest. Walk them with the scanner keys above; `Alt+Home` moves the cursor to one. Leaving the category with `Ctrl+PageUp` or `Ctrl+PageDown` ends the search, and a new search replaces the last one. When nothing matches you hear "Nothing matches" and the scanner stays where it was, on the last search's results if you were in them. Finding does not move the cursor: the scanner only points at the match, as its keys do. Only what you can see on the map is searched.

## Surveyor

The surveyor summarises what is within a radius of the cursor, 10 light years at first.

- `Shift+W` / `Shift+X`: larger / smaller radius, in steps of 5 from 5 to 30
- `Shift+Q`: star systems by owner
- `Shift+A`: your fleets
- `Shift+Z`: other fleets and monsters
- `Shift+E`: systems you can colonize
- `Shift+D`: threats: hostile ships and how soon they can reach the cursor

## Bookmarks

There are ten bookmarks, on the main-row digits `1` to `0`.

- `Shift+Digit`: set the bookmark at the cursor, replacing any earlier one
- `Ctrl+Digit`: jump to it
- `Alt+Digit`: its distance and direction from the cursor

Bookmarks are saved with each game.

## Selecting and examining

- `Enter`: select what is in the cell. If several things are there, a list opens to pick one; `Enter` picks, `Escape` closes it.
- `Tab` / `Shift+Tab`: next / previous section. The sections go round in this order: the navigation bar along the bottom (Game, Systems, Fleets, Designs and the others, then the turn or year the game shows above Next Turn, such as "Turn 6", then Next Turn; `Enter` on the turn switches the game between showing the turn and the year), the toolbar on the map's left edge, the galactic map, the side panel of the selection (with every detail and its list of actions), and the alerts. From the map, `Tab` goes to the side panel.
- `Escape`: back to the galactic map, with the cursor where it was.
- `Ctrl+Up` / `Ctrl+Down` on the map: review the cursor's cell, one thing per line, then its coordinates.
- `Slash`: what is selected, its coordinates and where it is from the cursor. When the cursor reads a cell, the selected thing in it ends with "selected".
- `Ctrl+Slash`: move the cursor to the selection

The toolbar is in four groups, reached with `Alt+Up` and `Alt+Down`: map display (zoom and the display toggles such as ranges and flight paths), settings and help, status (clean colonies, spy reports), and research and treasury. The game's hotkeys for its controls, listed by F1, work too. When you open a screen from the toolbar and come back, focus is where you left it.

The side panel is the game's own panel, read section by section. For your colony it holds the colony's figures (each a group with its value and, while the colony is governed, an "Urgent for governor" check box that tells the governor to give it priority), the five spending sliders with their locks, ship building and the governor. For a fleet it holds its ships, with a count for each design to send.

## Action lists

Every selected fleet or colony has an action list in its side panel. It holds only the actions possible right now, including those the game offers only as a hotkey or a right click. For example:

- Your fleet: move, change ship counts, retreat or guard, undeploy.
- Your colony: send transports, abandon, set or stop a rally point, move all rally points from here, the flag (a dropdown), automatic flag colours, colony view.
- Other systems: the flag and automatic flag colours.

Flags: with the game's "Number of flags" setting at 1, a system has one flag, a dropdown: "Flag, dropdown, White" (or "No flag"). With 2 to 4 flags, there is one dropdown per flag, with the place the game draws it: "Flag 1, top left", "Flag 2, top right", "Flag 3, bottom right", "Flag 4, bottom left". Each lists "No flag" and every colour; choosing one changes only that flag, and two flags may have the same colour. `Delete` on any of them clears every flag of the system ("All flags cleared", or "No flag" with one flag). `Shift+Delete` applies the game's Auto-Flag settings to the system again, when you have scouted it. Cells, the glance and the side panel read the flags in order: "Flag: White", or "Flags: White, none, Blue" when flags 1 and 3 are set (an unset flag before the last set one is "none"). A system with no flag says nothing about flags. Only the flags the game draws are read: a flag set beyond the "Number of flags" setting (set while it was higher) is not read, and a system with only such flags counts as unflagged.

## Targeting orders

An action that needs a destination, such as moving a fleet, sending transports or setting a rally point, starts targeting. The mod says what to choose, for example "Select destination for" and the fleet, and says it again whenever you come back to the map. Then:

- Move the cursor as usual, or use the scanner, which opens on the valid destinations, sorted by travel time. Each valid star says how many turns away it is. Range words use the selected fleet's own range.
- `Space`: preview the star at the cursor: distance, turns, slowdowns, then the stars the route passes within 3 light years of its line, in the order it reaches them, with how far off the line each is ("Passes: Errai, 1.2 ly off the route, unexplored")
- `Enter`: confirm. The order is read back from the game, for example the fleet's destination and arrival.
- `Escape`: cancel and go back to the actions
- `Tab`: back to the side panel, for example to change how many ships go

## Alerts

The game's map alerts, such as trespassing fleets or destroyed factories, are spoken when they arrive and kept in the log. The side panel's last section, reached with `Tab`, lists every alert not yet dismissed, with a count.

- `Enter` on the current alert dismisses it.
- `Backslash` shows its system on the map and moves the cursor there. For a spy report alert, it opens the report.

## Ending the turn

The game's `N` key ends the turn. The mod says "Turn processing". During the turn, every prompt the game opens, such as a battle, a colony ship arriving, new research or a diplomat's message, is a screen you answer with the usual keys.

Two of the map's prompts cover several systems, one at a time: the newly scouted systems and the Spending Adjustments notices. They have Previous and Next buttons. Next says the position first, as the game draws it, then the new system: "2 of 3. Our ships have scouted this system. Langwell. ..." (Spending Adjustments: "Notice 2 of 3. Langwell has completed ..."). Focus stays on the button, so `Enter` again goes on. Next on the last system goes round to the first, as the game does, and plays the game's menu click (so does Previous on the first). Each system's notice goes into the log buffer once, however often you come back to it.

When the turn is over you hear the turn summary, for example "Turn 42. 3 events" and the events. It holds what the game does not announce on its own:

- other empires' or monsters' fleets newly seen, or newly heading for your systems, with their arrival
- other empires' or monsters' fleets that moved, from where to where: "Sakkra Fleet: Gecko moved from Mirak (2, 2) to (3, 1)" (a star where the cell holds one, else the cell)
- your fleets that arrived
- systems that changed owner or were colonized, where you can see them
- systems that came into or left your ships' range: "Mirak (2, 1) now in range", "now in range with reserve fuel tanks", "no longer in range", "no longer in range with reserve fuel tanks"
- colonies newly under threat, or no longer threatened

Every item is also a line in the log buffer, one per fleet or system, and every place in it has its coordinates ("Discovered Human colony Earth (3, 4)"). A quiet turn says only the new turn and year, and adds nothing to the log.

## Event log list

`Ctrl+Alt+E` on the game screen opens the event log as a list, the latest event focused. Each turn is a region headed "Turn 82". `Enter` on an event that has a place moves the map cursor there and returns to the galactic map. `Escape` closes the list. Elsewhere the key does nothing. The navigation bar also has an Event log button, just before Next Turn; it names the key as it is bound now.

## Game hotkeys on the map

The game's own map keys keep working, for example:

- `G` game menu, `S` systems, `F` fleets, `D` design, `R` races, `C` colonies, `T` tech, `O` options
- `F2` / `F3` cycle colonies, `F9` / `F10` your fleets, `F7` / `F8` threatened colonies
- `PageDown` / `PageUp` next and previous idle fleet
- `Shift+S` spy report

When one of these selects something, the mod's cursor follows it. F1 lists all the game keys live on the map.
