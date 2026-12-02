# Changelog

## V0.2.3

- Sending part of a fleet confirms the ships that actually went, named as the fleet readout names them: "Mrrshan Fleet: Fighter to Mirak (2, 2), arrives in 3 turns" (it used to count the whole fleet).
- The event log list (`Ctrl+Alt+E`) opens on the line you left it on; it starts on the latest only the first time.
- In the event log list, `Enter` on "... moved from Mirak (2, 2) to (3, 1)" goes to where the ship went, not where it came from.
- A fleet the map draws as unarmed (a small triangle without exhaust trails) says "Unarmed": "Sakkra Fleet: Gecko, Unarmed, Enemy, Retreating". Another empire's fleet is unarmed only once every design in it has been scanned and found unarmed.
- The log says "Sakkra Fleet: Gecko retreated from Cursa (4, 0) to (5, 1)" for a fleet that is retreating, instead of "moved"; `Enter` on it goes to where it went.
- "Heading for your system" says where the ship is now, "Heading for your system, now at (4, 0): ...", and a newly seen monster always says where it is, "Newly seen at Mirak (2, 1): Space Amoeba"; `Enter` on either goes there.
- The event log's turn headers follow the turn the game is on when each line is logged, as the game's own pages do. A colonize prompt at the start of a turn ("Turn 71. Our Colonists are orbiting Selye ...") is no longer filed under the next turn ("Turn 72").
- The event log keeps only what the game did or told you and the orders and decisions that last. Design screen readbacks (each part chosen, copying, renaming), the History screen's replay position and play/pause, ship counts to send, cancels, refusals, the transports' destination before Send, and "Sweep ended" are spoken but no longer logged.
- Combat squares end with their coordinates, "(3, 4)", as galaxy map cells do.
- `Enter` on a tech you cannot pick on the research screen ("Improved Space Scanner: unavailable") is no longer written to the event log.

## V0.2.2

### Combat

- An attack that does no damage says the word the game draws over the target, "your Scout at (0, 4), Miss" (or "Deflected", "Immune"), with the game's animations on. The mod's "no change" line is gone.
- `Escape` during a battle does nothing (it used to resolve the battle at once). On the results page it still continues.
- Arrow keys on the battle bar or the action list could crash the game (an "Index -1 out of bounds" error report). They no longer reach the game there.

### Fleets and routes

- Fleets say what they hold, as the fleet panel shows it: "Human Fleet: Colony Ship", "Human Fleet: 2 Destroyers", "Human Fleet: 2 Fighters, Destroyer"; before contact, hull sizes ("Unknown Fleet: 2 small ships"). This is used everywhere a fleet is read: the map, the scanner, the picker, the log.
- A fleet under way says "3 turns to Sol (0, 0)". Where the game hides another empire's destination it says nothing about it between stars, and "In transit" as it leaves a star (no more "Scanners cannot determine destination").
- The scanner says where a fleet is: "In orbit at Mirak (2, 1)".
- Routes: a star's cell lists the fleets bound for it, "Psilon Fleet: Colony Ship, arrives in 2 turns", for yours and for others' where the game shows their destination. Cells in between say "On route: Psilon Fleet: Colony Ship to orange star (0, -3)". The fleet's own cell no longer repeats its route, and the distances along the route are gone.
- Transports and monsters under way also say "3 turns to Sol (0, 0)".

### Event log

- `Ctrl+Alt+E` on the game screen opens the event log as a list: a region per turn, the latest event focused. `Enter` on an event with a place moves the map cursor there and returns to the galactic map. The navigation bar has an Event log button just before Next Turn.
- Other empires' and monsters' ships that move are logged: "Sakkra Fleet: Gecko moved from Mirak (2, 2) to (3, 1)".
- Range changes say "Mirak (2, 1) now in range", "now in range with reserve fuel tanks", "no longer in range" or "no longer in range with reserve fuel tanks".
- "Turn processing" is still spoken but no longer added to the event log.
- Nothing is summarised: one line per fleet seen and per system coming into or leaving range (it used to stop after four with "and 2 more").
- Every place has its coordinates: "Mrrshan Fleet: Scout arrived at Kitalpha (4, -5)", "Newly seen at Mirak (2, 2): Sakkra Fleet: Gecko", "Alert, Fierias (0, 0): ...".
- An existing colony seen for the first time (a scout comes into range) is logged as "Discovered Human colony Earth (3, 4)", not "Earth colonized by the Human".
- A turn's prompts and reports come under that turn's "Turn 82:" line.

### Design and Empire Reports screens

- The Design screen is in sections: the design's summary, Combat Stats, Engines, Components, Weapons, Special Devices (it was one long section). Each part reads its whole row: "Maneuver, Class 1, Combat Speed 1, Space 1.9, Power 2.0, Cost 0.7"; weapons add count, damage and range.
- Empire Reports, Status tab: each chart is a section of its own (they were all one), so `Home` and `End` go to its first and last turn. On your own empire each ranking is a section.

### Colony panel

- The Urgent check box is "Urgent for governor".

- "Production, net 269, gross 283" (it repeated "Production - Net (Gross)").
- The Take slider is named "Take: percentage for priority fleet construction and research for the governor".

### Other

- A report the game shows as a turn starts (Fleet Production Summary, ships built) is read when it appears; on a short turn "Turn processing" used to cut it off.
- The release zip no longer puts `rotp-access-changelog.md` in the game folder; the changelog is a page of the guide in `rotp-access-docs`.
- The research prompt's choices ("Select the next weapon technology...") are buttons.
- `Tab` on a screen with only one section plays the wrap sound.
- The wrap sound (the game's menu click) is heard at last. The game's own copy decodes to silence, so the mod plays its own copy from `mods\rotp-access\sounds`.
- Pressing Next Turn no longer says "unavailable" as the bar greys.

## V0.2.1

### Dropdowns, sliders and toggles work the same everywhere

- Dropdowns: `Enter` opens the list on the current choice, `Up` and `Down` move through it without changing anything, `Enter` on a choice picks it and you hear the new value, `Escape` closes the list unchanged and reads the dropdown again with its section and hint. `Left` and `Right` do nothing, and dropdowns no longer say "collapsed". The list opens as a screen of its own (its name, then the choices as radio buttons), whether it is the game's own list or the mod's.
- Now dropdowns: the game's list settings on the option and setup pages (`Enter` used to change the value, `Ctrl+Enter` opened the list), the species setup's ship set, the galaxy setup's opponent species and AI, the Design screen's engine, armor, weapon and special pickers and its ship image ("Ship image, dropdown, 3 of 6"), the Races screen's empire colour, spy orders, the drop-down boxes in the game's dialogs, and a yes/no setting whose two values have names of their own ("Species List, dropdown, Original").
- The ship design a colony builds (game screen colony panel, Colonies screen, the Fleets screen's Select Systems actions) is a dropdown. It was a slider, so passing through designs switched production at each step. With several colonies or systems selected, it says "Multiple" when they differ, and a choice says what it applied to ("Destroyer, on 3 colonies").
- Sliders read their name, "slider", any state, then their value ("Eco, slider, locked, 30%"), and after a step only the new value. `Home` and `End` set every slider with ends to its minimum and maximum (they were missing on bases, the build limit, Take, maximum bases, the spy network, the Design screen's governor counts and the governor's limits, where they moved focus off the slider). Plain `Enter` does nothing on number settings, as on other sliders; where `Enter` does something (a research share's lock, the build limit's reset, a volume's on/off) it is hinted.
- Toggles say "checked" or "unchecked" after their name and `Enter` switches them: the colony governor ("Governor, toggle, checked"; on the Colonies screen it was a button), the game's yes/no settings (they said "Yes"/"No" and `Left`/`Right` flipped them), and a fleet's rally and auto-retreat. `Left` and `Right` no longer flip any toggle.
- Other controls have their real role: the research screen's field headers are radio buttons (they said "expanded"/"collapsed"), the spy report's empires are tabs, sabotage targets and radio buttons in the game's dialogs are radio buttons, and the options search box is a text field. Text fields in the game's dialogs say what `Enter` and `Escape` do.

### Game screen and map

- Screen names: "Game screen" (it was "Galaxy map"), "Fleets screen", "Systems screen, Explore".
- Range has three bands, as the game draws them: "In Range", "In range with reserve fuel tanks" (only ships with Reserve Fuel Tanks get there) and "Out of Range". A cell with a star says the star's own band, as its side panel does; a cell with only ships uses their position, an empty cell its centre. When things in one cell fall in different bands, the band is said after each. Crossings are announced as the cursor moves, and `Shift+C` says the band.
- Nebulae are named as the map labels them: "NGC 64 Nebula" in cells, the scanner and Find, "Entering NGC 64 Nebula" / "Leaving NGC 64 Nebula". The scanner places a nebula inside it, so jumping to one lands in the nebula (it used to land outside).
- Flags: one dropdown per flag the game shows ("Flag, dropdown, Red"; with the game's "Number of flags" above 1, "Flag 1, top left" to "Flag 4, bottom left"), on the side panel, the Colonies and Systems screens and the prompts. `Delete` clears the system's flags, `Shift+Delete` applies Auto-Flag again. Flags are read "Flag: White" or "Flags: White, none, Blue", only those the game draws. On the Colonies screen with several colonies selected, the dropdown says their shared colour or "Multiple", and a choice sets them all ("Blue, on 3 colonies"). The scanner's flagged systems have subcategories by flag and by colour ("Flag 1", "Flag 1: White").
- The map's picker (`Enter` on a cell with several things): choosing says only what was selected, `Escape` says "Cancelled", and the screen's name and cell are not read again as it closes.
- Map Find: when nothing matches it says "Nothing matches" and the scanner stays where it was; a new game drops the last game's search.
- The turn or year the game shows above Next Turn is in the navigation bar, just before Next Turn; `Enter` switches between turn and year, as a click does.
- The governor's "Take" slider is named "Take: percentage for priority fleet construction and priority research", is on the game screen's colony panel too, and stops at 10% and 100% (one step used to come round from 100% to 10%).
- Event log: a turn with events keeps the line "Turn 7:" before them; a quiet turn says only its turn and year and adds nothing to the log.
- Scouted systems and Spending Adjustments prompts: Next and Previous say the position first ("2 of 3") and keep focus; going round plays the menu click; each system's notice is logged once, however often you go round.

### Fleets screen

- Opening it lands on Select Systems.
- "Filter by", "And building" and "Only Deploy Ships of Type" name the check boxes under them, not items of their own.
- The deployment section is named "Selected for Deployment"; its first line is just the counts.
- Selecting says "Mentar selected" or "Mentar unselected", without "N in the selection".

### Colonies and research screens

- Colonies screen: the bases slider says its name; `Backslash` on a category tab or a spending slider says the order once, and "no order" when it cancels one.
- Research screen: the tech tree is named after its field ("Weapons, Tier 2, ..."). On the turn a field's project was chosen, while the game lets you switch it, its other researchable technologies are buttons; the project in research says "selected", greyed technologies "unavailable".

### Everywhere else

- Sounds: `Tab` or `Shift+Tab` going round plays the game's menu click, and an arrow at a review buffer's first or last line plays its invalid click. Both follow the game's sound-effects setting.
- Key help (`F1`) lists the mod's keys first, then the game's hotkeys.
- Main menu: `Page Up` and `Page Down` no longer open the game's Command Console.
- Going Back from galaxy setup no longer reads the wrong screen or warns that the display mode was changed (a game bug records the wrong screen there).

## V0.2.0

- The map toolbar's "?" is named by what it does: "Advisor" while the game's "help shows the advisor" setting is on (it then toggles the on-demand advisor), otherwise "Help".
- Help bubbles (the game's help and info panels, such as a tech's info on the research screen) are in the UI buffer line by line, as the game draws them. "Next" is offered only where the help has another page, as "Next page, page 1 of 2"; elsewhere it only closed the help.
- `Enter` on a map cell offers only what the screen lets you select: on the Systems map a star with a fleet beside it is selected at once (the game takes only stars there); on the Fleets map only what the open pane takes. The picker opens only when two or more can be selected; when none can, you hear why.
- Map toolbar display settings (star display, ship display, flight paths, circular grid, starry background and ranges): on the Fleets screen, whose map takes the right button for box selection, `Backslash` is no longer offered as "previous value" (the game ignores the right click there too); `Enter` and `Delete` still work. `Delete` on a setting already at its default, or `Backslash` where it changes nothing, now says the value instead of nothing.
- Fleets screen: Set Rally Points, Deploy Fleets and Send Transports choose their destination on the map in targeting mode: the map says what to choose, the scanner opens on the valid destinations sorted by travel time, each valid star says its travel turns, `Space` previews, `Enter` takes only a star the game accepts and says why otherwise, then focus goes to Start Rallies or Deploy Fleets (transports open their dialog). `Escape` on the map backs out of the open panel, as its Cancel button does.
- Fleets screen: box select with `[` (first corner) and `]` (select the rectangle to the cursor; `Shift+]` removes it from the selection). `/` says the whole selection, `Ctrl+/` steps through the selected colonies and fleets. The scanner's first category is "Selection", and Systems has "rally points"; a colony with a rally point says where it rallies to. The selected counts keep the selected names in their review buffer.
- Fleets screen: Set Rally Points, Send Transports and Deploy Fleets say "unavailable" when the game shows them greyed.
- Choosing a destination: `Space` also names the stars the route passes within 3 light years of its line, in the order the route reaches them.
- Map cells on a route line the game draws (a fleet or transports under way, a rally line, the preview of an order) say so, with how far along the route they are, or "route start" / "route end". The cells follow the line as drawn: a fleet leaving or orbiting a star has its line drawn from its icon beside the star, a line that only grazes a cell's corner is not read there, and neither is the stretch from that icon back past its star (the fleet is still at the star).
- Moving the map cursor no longer changes the side panel, on the galaxy map, the Systems screen and the Fleets screen: it keeps showing your selection until you press `Enter`. While choosing a destination for an order, the game still previews the route and arrival time to the star under the cursor.
- Cancelling a fleet's Move with `Escape`, or leaving the map while choosing its destination, no longer leaves the previewed route on the map and the Fleets screen, or "ETA to" the last star in the fleet's panel: the fleet is back as it was before Move.
- Choosing a destination for a fleet ends when the game selects another fleet (`F9`, `F10`): the order no longer carries over to that fleet. When the game moves the selection while you choose a destination (`F2`, `F3`, `F9`, `F10`), the new selection is read without the old order's travel time.
- Systems screen: the scanner's first category is the current tab (Explore, Expand, Exploit, Exterminate), with one subcategory per kind of star the tab marks, as the game draws its markers in the current year or turn display ("Expand, Colonizable now. Cursa"). The map section is named after the tab, "Galactic map: Expand". Where the game's alert text does not explain a marker (Expand and Exploit in the year display) the alert says what the marker means ("System Alert: Rich resources"), and a space monster's alert is read as a sentence instead of a raw game key.
- Empire colours: the lime colour is named "lime" (it was read as a placeholder).
- After the display mode is changed without restarting, the game shows its turn prompts (diplomatic messages, new technology, research choice, colonize, ground battle, GNN, council) as a blank screen. These are now still read and answered with their usual keys, and the mod says once that the game is not drawing them and that a restart applies the display mode.
- The galaxy map's sections now go round in screen order with `Tab` and `Shift+Tab`: the navigation bar, the toolbar, the galactic map, the side panel, the alerts. The map is a real stop named "Galactic map", so `Shift+Tab` from the side panel goes back to it; `Escape` anywhere else also returns to it.
- The Fleets and Systems screens work the same way: their map is a "Galactic map" section, the toolbar comes before it (on Systems, the toolbar, then the view tabs, then the map), and the screen's panels after it; `Escape` in a panel returns to the map. Opening Fleets lands on Select Fleets, opening Systems on its view tabs (Explore, Expand, Exploit, Exterminate). The History screen's map is also "Galactic map", in the same place in its ring: the bottom bar (Back, Play, Forward, Exit, then the turn bar), the zoom buttons as its toolbar, the map, then the empire list. Over the map, the game's advisor messages are named by their title ("Mrrshan Advisor") and followed by the navigation bar, toolbar and side panel in that order.
- Systems screen: a star the current tab marks with an alert reads it, "System Alert: Colony at 83% total production capacity"; a star without one reads no alert (the alert text stays in the side panel).
- The toolbar on the map's left edge is in four groups, reached with `Alt+Up` and `Alt+Down`: map display, settings and help, status, research and treasury. The bottom bar is called the navigation bar.
- Coming back to the map from a screen opened from it (a research field, a toolbar setting) puts focus back where it was. Every screen now keeps its focus while something covers it, such as Transfer Funds over the Colonies screen; a screen you left and open again starts at its top.
- On the map, `Ctrl+Up` and `Ctrl+Down` review the cursor's cell: one thing per line, then its coordinates (while choosing a destination, the instruction first).
- Sweep: the opposite `Shift+arrow` at the first item returns to where the sweep started and ends it; a `Shift+arrow` at right angles ends the sweep without moving. Anything else that moves the cursor (arrows, `Alt+Home`, the game selecting something) ends it and says "Sweep ended".
- The selected thing is said as "selected" when the cursor reads its cell. `/` also says the selection's coordinates, on the map and in combat.
- The side panel's Population, Factories, Shield Level, Bases and Production (and the same on the Colonies screen) are each a group with the value and an "Urgent" check box, shown while the colony is governed. It replaces the old usage hint. Values say what their second number is, in the words of the game's help: "50, maximum 100" for population, factories and shields; "0, maximum desired 5" for bases, the target the arrows set; "net 44, gross 56" for production.
- The on-demand advisor is read only while the game shows it: not on the main menu or the setup pages, and not over a new game's story. Leaving a screen no longer says "Advisor off"; only turning it off does. What the advisor shows for the focused control is also in the UI buffer, line by line, while the game shows it; every control with a place on screen now gets the game's hover when focus lands on it, so the game shows its highlight and the advisor its help. The advisor's help for a control follows "Read tooltips automatically".

## V0.1.2

- Every screen re-verified against what the game draws: text that was drawn but not read is now read, and text the game does not show (advisor and guide help while they are off, info panels before their click) is no longer read or kept in the UI buffer.
- Map cells always end with their coordinates. Fleet destinations are said only where the game shows them, named as their cell is, with coordinates.
- Shift+Tab is the previous section in the map's panels; Escape goes back to the map. The map is silent while a turn is being processed.
- The species colour, the main menu's language and the design screen's tint are dropdowns. The picker for a cell with several things opens without a prompt.
- The research screen's tech tree is a grid of tier columns; G, H, I or Backslash on a tech opens the game's info panel for it.
- Nebulae are announced when the cursor enters or leaves one, like range; cells no longer repeat "Nebula". Range and nebula changes are said however the cursor moved: arrows, jumps, or the game selecting something. `Shift+C` adds whether the cell is in range, and "In nebula" when it is.
- The map cursor follows a selection the game makes, also while the side panel is open.
- Other empires' fleets always say Ally or Enemy. A deployed fleet offers its ship counts. Controls the game shows greyed, such as Set Rally Point with one colony, are read as unavailable.
- Empty lists say "None". Colours the game uses for meaning are read as words (a governed colony, alert rows, planet types, a system with an event, the default ship design).
- "ROTP Access" is the first entry of the game's settings pages; sub-menu buttons no longer read a "Default" the game does not show.
- In the DNA workshop, Escape on the guide popup says "Guide closed".
- After an action changes the side panel's card, focus goes to the new card's first item.
- Tech news buttons say their key digit, as the game draws it ("2, +25%").
- Front-end screens read only what the game draws: option guides only while the game's Guide is on, descriptions only where the page shows them; and they now read text they used to miss (the version link's info box, the chosen species' descriptions, the DNA workshop's description line, the classic settings pages' instruction line, Tune Galaxy's "close this panel first" line, the autoplay warning).
- The DNA workshop's GMO file box opens its list with `Enter`; its files are choices and `Escape` closes it.

## V0.1.1

- Each ROTP Access release now names the Fusion release it is tested with (Fusion-2026-11-28 for this one); see Installation. If the game is a different release, the mod says so when the game starts and keeps the message in the log buffer.
- Find (`Ctrl+Shift+F`): search the galaxy map by name (the matches become the scanner's last category) or the current screen's controls.
- "Read tooltips automatically": an item's tooltip, such as an option's full guide, is read after it. "Read usage hints automatically" reads the usage hints after the tooltip. Both are on at first, and the UI buffer (formerly the control buffer) shows everything in the same order, one usage hint per line.
- A setting's one-line description is now part of its readout.
- Sweep quarters no longer overlap: `Shift+Up` covers from northwest up to, but not including, northeast, and so on. The start now says "Entities northwest up to northeast of Sol".
- `Home` and `End` on a slider go to its minimum and maximum.
- The map's left-edge controls and main button bar are reachable from the map's examine view; the design dialog's buttons, and Smart Max, Lock and Unlock for several colonies, are now controls.
- Many screens checked in real games, with fixes to what they read.

## V0.1.0

- Initial release.
