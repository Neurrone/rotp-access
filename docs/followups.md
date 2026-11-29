# Follow-ups

Loose ends found while building and merging, with where they came from. Remove a line when it is done.

- Design screen: the deploy dialog's buttons are reachable only as the name field's Enter and Escape; every on-screen control must be reachable on its own (remove them from Coverage.IGNORED and declare them). (phase 4 report)
- Tech news prompt (DiscoverTechUI): the reallocate and frame-empire modes are implemented but never seen live. (phase 4)
- Design screen: the governor's auto-design count (Alt+wheel) and the Shift/Ctrl wheel steps on auto counts are not reachable. (phase 4)
- Sliders: Home/End to minimum/maximum (keymap) is not implemented anywhere yet. (phases 1, 4)
- Options search results: focus does not point the sighted view at the focused result. (phase 1 merge)
- Hot seat: hot-seat saves go through HotSeatPersistence.save, which needs a hook so they get sidecars. (phase 9)
- SelectNewTechUI: the game's own Up/Down may overrun its list with more than 10 techs (game bug; the mod never sends it those keys). (phase 4)
- Races (phase 7): not reached live yet: the council's accept/reject ruling, the sabotage result screen, the frame-an-empire choice (DiscoverTechUI steal mode), Manage Spies and the Manage Diplomats rows with empires in range, Status charts with many turns of data.
- Races: /coverage flags fields the game leaves stale when switching between the player and another empire (Intelligence: spyMaxIncr/Decr, maxSpyBox; Military: shipListBox, maxBases*; Intelligence other: manageSpiesBox; Diplomacy other: buttonSlider). Confirm each against a screenshot of that view and teach Coverage to skip areas the current view does not draw. The empty contacts list (contactsListBox, no known empires yet) is flagged too.
- Spy report overlay: the map's bottom buttons and range areas under it are flagged; if the game still accepts clicks on them while the report is up, the mod must offer them.
- The Races abilities button opens the DNA workshop (phase 8).
- Combat prompt: its info pane also draws an empire panel (ships by hull size, planetary shields) that is not read; only the design rows are. (phase 5)
- Combat results: the "Click or Escape to Continue" line is not read. Flag colour changes say "changed" without the colour's name. (phase 5)
- Combat: narration during the game's Auto-Play runs on its thread and is caught by the per-frame check, so it can lag. (phase 5)
- Front end (audit): the main menu's restart-only state (canRestart) is untested; it needs a display change, and Restart relaunches the JVM.
- Options search: focusing the search node hovers it, but no screenshot showed the field or its results drawn; confirm what the game shows. A compact page showed a stale "Opponents Number" text the game had not refreshed (the mod reads the real value).
- Error page: the mod reads every stack line, though the game stops drawing them at the window's bottom edge.
- Species setup: returning from its help overlay lands on the species list, not on Help.
- Map warnings (memory low, autosave failed): coverage lists the map's own panels underneath; check whether those still take clicks while a warning is up.
- Map screen chrome: the main button bar (Game, Systems, Fleets, Designs, Empires, Colonies, Tech, Next Turn) and the help sprite are not reachable from the map except by the game's hotkeys; /coverage lists them. (phase 3)
- Map prompts not seen live: bombard prompt (and its result page), bombarded notice, ground battle; fleet redirect in flight (needs hyperspace communications) and retreat destination; the colony naming screen's own OK button (the game's field Enter was used). (phase 3)
- Colony panel Mandate opens the game's GovernorFrame (a separate window, phase 8); Shift and right click open its settings pages. (phase 3)
- Fleets screen (phase 6): a real mass deployment, rally to stargates, stop rallies, cancel transports and undeploy not seen live (need the orders or techs). The map control sprites (zoom, range and flight-path toggles on the map's left edge) are unreachable on the main, Fleets and Systems maps.
- Planets (phase 6): the Mandate button opens GovernorFrame (a separate window); its reading is not part of this screen. The game's hover highlight stays on the last control the mod hovered until the next hover.
- Planets screen: the multi-colony pane's per-category lock keys (Ctrl/Shift+S, D, W, E, R) are offered only as game hotkeys in F1; every action must also be a control. (phase 6)
- Governor: Mandate opens the GovernorFrame window (phase 8 agent).
