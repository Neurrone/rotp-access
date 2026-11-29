# Follow-ups

Loose ends found while building and merging, with where they came from. Remove a line when it is done.

- Design screen: the deploy dialog's buttons are reachable only as the name field's Enter and Escape; every on-screen control must be reachable on its own (remove them from Coverage.IGNORED and declare them). (phase 4 report)
- Tech news prompt (DiscoverTechUI): the reallocate and frame-empire modes are implemented but never seen live. (phase 4)
- Design screen: the governor's auto-design count (Alt+wheel) and the Shift/Ctrl wheel steps on auto counts are not reachable. (phase 4)
- Sliders: Home/End to minimum/maximum (keymap) is not implemented anywhere yet. (phases 1, 4)
- Options search results: focus does not point the sighted view at the focused result. (phase 1 merge)
- SelectNewTechUI: the game's own Up/Down may overrun its list with more than 10 techs (game bug; the mod never sends it those keys). (phase 4)
- Races (phase 7): not reached live yet: the council's accept/reject ruling, the sabotage result screen, the frame-an-empire choice (DiscoverTechUI steal mode), Manage Spies and the Manage Diplomats rows with empires in range, Status charts with many turns of data.
- Races: /coverage flags fields the game leaves stale when switching between the player and another empire (Intelligence: spyMaxIncr/Decr, maxSpyBox; Military: shipListBox, maxBases*; Intelligence other: manageSpiesBox; Diplomacy other: buttonSlider). Confirm each against a screenshot of that view and teach Coverage to skip areas the current view does not draw. The empty contacts list (contactsListBox, no known empires yet) is flagged too.
- Spy report overlay: the map's bottom buttons and range areas under it are flagged; if the game still accepts clicks on them while the report is up, the mod must offer them.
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
- Fleets screen (phase 6): a real mass deployment, rally to stargates, stop rallies, cancel transports and undeploy not seen live (need the orders or techs). The map control sprites (zoom, range and flight-path toggles on the map's left edge) are unreachable on the main, Fleets and Systems maps.
- Planets (phase 6): the game's hover highlight stays on the last control the mod hovered until the next hover.
- Planets screen: the multi-colony pane's per-category lock keys (Ctrl/Shift+S, D, W, E, R) are offered only as game hotkeys in F1; every action must also be a control. (phase 6)
- On-demand advisor (phase 8): the game's F1 on the map, design and planets screens opens it when the "show advisor" option is on (the default), but F1 is the mod's key help, so it is reachable only with that option off (then Ctrl+F1). Its welcome and each element's help are spoken (extras/AdvisorWatch) as the game's hover reaches an element, which the mod's focus does for few of them; its round OK button (MainUI.nextTurnControls) has no control on the map. Owner question: a key for it, or leave it.
- Map advice (MapOverlayAdvice, phase 8): the mod reads it as a prompt (title, text, Dismiss); the game keeps the map's controls live under it, which the mod reaches after Dismiss. /coverage lists them while it is up.
- Governor window (phase 8): changing "% Size" or "% Bright" restyles the window, which briefly loses the keyboard; focus lands back on its first control.
- History (phase 8): the replay draws no fleets (its map handler's drawShips is false), so plan 3.4 item 36's "fleet summary" has nothing to read.
- Game over (phase 8): Exit to the main menu (without "A few more turns") not walked live.
- Installer (phase 10): snd-access's installer is a Rust + wxWidgets GUI (cargo, libclang, CMake, Ninja, a wxWidgets build of several GB), not a simple copy; the release ships `rotp-access-install.cmd` instead. Port it when the toolchain and disk allow, with the install logic of deploy.ps1 (ini block, backup, uninstall).
- Player docs (phase 10): `docs_src/src/mod-settings.md` marks the "ROTP Access settings" page (plan 6.4) and key rebinding as upcoming; rewrite it against the page when the settings work lands, and drop the line in `intro.md`'s Status. The Find key (Ctrl+Shift+F) is listed there as missing.
- Hot seat (phase 9): not seen live in a real match: an auto-resolved battle and invasion report (the panel was walked with the game's own report texts appended by /eval), the council vote and ruling, diplomatic offers between humans, bombard/espionage/sabotage missions with their native screens, the research decision reached by a finished tech, a seat eliminated mid-match. The HotSeatReportsPanel lines are read on the cover but not kept in the seat's event log.
- Dev environment (phase 9): the /eval JShell replaces the game's default uncaught-exception handler, so error pages (ErrorUI) never show in dev runs unless SwingExceptionHandler is put back; the different-build load error was verified that way.
- Error page (phase 9): the different-build message is its fifth line; focus lands on "OS = WINDOWS".
