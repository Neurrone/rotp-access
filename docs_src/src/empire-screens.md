# Colonies and Empire Screens

## Planets

The Planets screen, the game's `C` key on the map, lists your colonies.

- The four view tabs, Ecology, Industry, Budget and Military, choose the table's columns.
- The colony table: `Up` and `Down` move through colonies, `Left` and `Right` through columns. `Enter` on a column heading sorts by it; press again to reverse.
- `Enter` on a row selects that colony. `Shift+Enter` selects a range from the last one, `Ctrl+Enter` adds or removes one colony.
- In the Budget view, `Delete` on a colony opens the funds transfer.
- The selected colony's name and notes are text fields you can edit.
- The right-hand panel shows the selected colony's panes, the same as on the map. With several colonies selected, it shows the multi-colony spending pane: choose a category, then set its level for every selected colony.
- The colony's flag is a dropdown, or one dropdown per flag when the game's "Number of flags" setting is above 1 ("Flag 2, top right, dropdown, Aqua"), as on the [galaxy map](galaxy-map.md). `Delete` clears all the flags, `Shift+Delete` applies Auto-Flag again. The table's flag column reads the flags in order ("White, none, Blue") or "No flag". With several colonies selected the flag dropdown says the colour they share, or "Multiple" when they differ; choosing a colour sets it on all of them ("Blue, on 3 colonies"), and `Delete` clears them all.
- The ship design is a dropdown of your designs. With several colonies selected it says the design they share, or "Multiple"; choosing one sets it on all of them and says so ("Destroyer, on 3 colonies").
- The ship build pane (in the right-hand panel here, and in the colony panel on the game screen) has "Take: percentage for priority fleet construction and priority research", the governor's share that the game shows while `Alt` is held over the build limit. It is always there, whether the governor is on or off: `Left`/`Right` step 5%, `Shift` 20%, `Home`/`End` 10% and 100%, `Enter` the default.
- The empire's income, spending costs and treasury follow, with the tax slider.
- The game's quick-select groups are buttons.

## Fleets

The Fleets screen, the game's `F` key on the map, is a map with the same cursor, sweep, scanner, surveyor and bookmark keys as the [galaxy map](galaxy-map.md).

- `Enter` on one of your colonies or fleets adds it to the selection, or takes it out. If a cell holds several things, pick one from the list.
- Box select, the game's drag-select with the mouse: `[` marks a corner at the cursor; move to the opposite corner and press `]` to select every colony and fleet of yours in the rectangle, or `Shift+]` to take them out of the selection. The mod says what changed and how many are selected. `Escape` drops a corner you marked.
- Each cell also says whether what is there is selected, filtered out or the target, and a colony with a rally point says where it rallies to ("rallying to Thuban (-1, 2)").
- `/` says the whole selection ("5 selected: Fierias, Thuban, ..."); `Ctrl+/` jumps to the next selected colony or fleet on each press ("2 of 5").
- The scanner's first category is "Selection": selected colonies, then selected fleets. The Systems category also has "rally points".
- `Tab` goes to the side panels: the system and fleet selections with their filters, the mass actions, and the deploy, rally, transport and spending panels. `Tab` and `Shift+Tab` move to the next and previous panel; `Escape` returns to the map. The "Systems Selected" and "Fleets Selected" lines keep the selected names in their review buffer.
- Set Rally Points, Deploy Fleets and Send Transports choose their destination on the map, as [targeting](galaxy-map.md#targeting-orders) does on the galaxy map: the map says what to choose ("Select rally destination for 2 colonies"), the scanner opens on the valid destinations sorted by travel time, each valid star says its travel turns, `Space` previews and `Enter` confirms a star the game accepts (otherwise the mod says why). Then focus goes to Start Rallies or Deploy Fleets, which the game still needs; Send Transports opens its dialog with one row per colony, each with its own transports slider.
- `Escape` on the map while one of these panels is open backs out of it, as its Cancel button does. With no panel open, `Escape` leaves the screen.
- The Select Systems panel's ship design is a dropdown that sets every selected system's design, as the game's arrows do; a choice says so ("Destroyer, on 3 systems").
- Buttons the game shows greyed say "unavailable": Set Rally Points and Send Transports need two colonies, Deploy Fleets a selected fleet.
- Route lines on this map are read in the cells they cross, as on the [galaxy map](galaxy-map.md#moving-the-cursor): the previews while you choose a destination, deployed fleets' routes and rally lines.

## Systems

The Systems screen, the game's `S` key on the map, is a map too, with the same keys.

- Its tabs, Explore, Expand, Exploit and Exterminate, change what each star adds to its description: the label the game draws under the star and its alert.
- The scanner's first category is the current tab: its subcategories are the kinds of star the tab marks with an alert cross, in the current year or turn display (the game's `Y` key switches it, and Expand and Exploit mark differently in each). For example on Expand: event at your system, colonizable but guarded, colonizable now, colonizable after research, no planet. Switching tabs switches the category.
- `Enter` on a star selects it, and the side panel shows it. Moving the cursor does not change the side panel.
- Opening the screen lands on its tabs. `Tab` and `Shift+Tab` go round: the toolbar on the map's left edge, the tabs, the map ("Galactic map: Explore" and so on), the side panel (the system's name and planet, flag, alert and notes), its System History (the system's events by turn, as text), then Help and Exit.

## Your colony on the map

Select your colony on the galaxy map and press `Tab` to manage it directly:

- the colony's figures: population, factories, bases and shields
- the five spending sliders, Ship, Defence, Industry, Ecology and Research: `Left` and `Right` to change, `Enter` to lock. Each change reads back the game's result text.
- ship building: the design, its limit and the rally point
- the governor, a toggle: "Governor, toggle, checked"
- the [action list](galaxy-map.md#action-lists)

Colony view, from the action list, reads the colony's population, factories, missile bases and the ships in orbit.
