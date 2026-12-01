# Changelog

## V0.2.1

- Fleets screen: opening it lands on Select Systems, the first section of the right panel (it was Select Fleets).
- Fleets screen: the game's headings over the check boxes, "Filter by", "And building" and "Only Deploy Ships of Type", are now said as you enter the boxes under them ("Filter by, System is ultra-rich, toggle"), not as items of their own; positions count within each heading's boxes.
- Fleets screen: the section with the deployment counts and Deploy Fleets is named "Selected for Deployment", and its first line is just the counts ("0 Scout, 1 Colony Ship").
- Fleets screen: its name no longer adds "Enter selects colonies and fleets".
- The map's picker (`Enter` on a cell with several things): choosing one says only what was selected, and `Escape` says "Cancelled" (it was "Closed"); the screen's name and the whole cell are no longer read again as the picker closes.
- Fleets screen: selecting or removing a colony or fleet (`Enter`, or box select with `[` and `]`) no longer adds "N in the selection", and says "unselected" (it was "removed") when you take one out; the counts are in the Select Systems and Select Fleets panels.
- The ship design a colony builds (the colony panel on the game screen, the Colonies screen, and the Fleets screen's Select Systems actions) is a dropdown: `Enter` opens the list of your designs on the current one, arrowing through it changes nothing, `Enter` on a design builds it, `Escape` closes the list unchanged. It was a slider, so passing through designs switched production at each step (on the Fleets screen, in every selected system).
- Dropdowns work the same everywhere: `Enter` opens the list on the current choice, `Enter` on a choice picks it, `Escape` closes the list unchanged, and `Left` and `Right` do nothing. This covers the game's list settings (options and setup screens, where `Enter` used to change the value and `Ctrl+Enter` opened the list), the setup screen's opponent species and AI, the Design screen's engine, armor, weapon and special pickers, and the drop-down boxes in the game's dialogs. The mod's own lists (empire colour, language, tint, ship designs, opponent species, spy orders) open as a screen of their own, as the game's lists do: its name, then the choices as radio buttons; after a choice you are back on the dropdown and hear the new value. Dropdowns no longer say "collapsed".
- `Home` and `End` set a slider to its minimum and maximum on every slider that has ends. They were missing on bases, the ship build limit and the governor's ship share (game screen and Colonies screen), the Races screen's maximum bases and spy network, the Design screen's governor ship counts, and the governor's limits beside Transfer Funds; there they used to move focus off the slider.
- Screen names: the galaxy map is announced as "Game screen" (it was "Galaxy map"), and the Fleets and Systems screens as "Fleets screen" and "Systems screen, Explore".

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
