# Screen audit

Each screen is done when `GET /coverage` reports nothing uncovered in its main states (or each remaining area is shown, from the game's code, not to be a control and listed in `Coverage.IGNORED`), every control has been operated with the game state confirmed, and the readout matches a `/screenshot` of the same state.

## Combat (phase 5), 2026-11-29

Walked on a quick-start game with a Meklar fleet built at the player's homeworld by `/eval` (war declared), through the real turn flow (Next Turn, the prompt during the turn, the battle, Exit resuming the turn).

| Screen / state | /coverage | Notes |
|---|---|---|
| Combat prompt (MapOverlayShipCombatPrompt, during the turn) | 6 game areas, 0 uncovered (10 mod controls, 4 without a hotspot: the summary and planet lines, and the fleet information toggle, which the game has only as the H/I key) | Coverage now scans a map overlay's sprite fields; while the turn is processing the map's own controls are inert (MainUI.selectSprite, MainButtonPanel.enableButtons) and are skipped. `MapOverlayShipCombatPrompt.mask` (the map darkening) is in IGNORED. |
| Tactical battle, player's stack's turn | 88 areas, 0 uncovered (87 mod controls, all with hotspots) | Grid cells, the battle bar; with an enemy hovered, 90 areas incl. the action buttons, 0 uncovered. |
| Results page | 1 area (Exit), 0 uncovered | On the results page only Exit is live (ShipBattleUI.mouseReleased); Coverage drops the stale grid and bar rectangles there. |

Operated and confirmed: prompt Enter battle, Auto-Resolve, fleet information cycle (pane content matched the screenshot), the war button (disabled when already at war); battle: move, fire all, single weapon in targeting mode, Escape out of targeting, Turn done, Retreat All, Auto-Play, Exit (turn resumed once; the next turn prompt followed). Readouts compared with screenshots: prompt forces and planet lines, cell glances (stacks, hit points, shields, asteroids, planet population and factories), the stack scan overlay, the results page.

## Front-end screens, 2026-11-29

Method, per screen and state: `GET /coverage` (the game's drawn clickable areas against the mod controls' hotspots), every control driven by key through `POST /input` with the result checked by `/eval` and `/speech`, and `GET /gui` compared with a `/screenshot`. Dev game on port 8772, English, 1427x892 window.

Coverage counts below are the final ones. "Without hotspot" means mod nodes that stand for nothing the game draws (a hotkey offered as a button, a "click anywhere" action).

### What changed across screens
- `Hotspot` can claim extra areas (`with(...)`); `Coverage` counts them. Coverage now scans a modal dialog when one is up, lists help bubbles, and skips what is not a control: the Guide popup's three panes and the compact pages' description pane (their text is in every control's details), options section titles and spacer rows (titles are spoken as the section's name, spacers draw nothing; neither reacts to a click), `BaseModPanel.boxHelpList` (help registry; a pooled page keeps stale entries), the file lists' `listBox` (drag area), the restart picker's column headings (never hit-tested), species boxes 10-15 while "original species only" (painted over by the centre portrait).
- `ModBoxes` controls (species setup) declare their box; their details carry the box's full help (what the Guide popup and F1 show).
- `ParamNodes`: a setting the compact page draws faded says "faded"; the description falls back to the tooltip as `Box.getDescription` does; the hover on focus waits for the page's first paint (it used to leave the previous page's guide popup up).

### Main menu (GameUI)
- Coverage: 0 uncovered (39 areas with the language list open).
- Fixed: the language control now also claims the game's language list (`GameLanguagePane.lang`), which appears on focus.
- Checked: entries match the screenshot in game and no-game states (Save unavailable without a game); Continue, New Game, Ctrl+Enter quick start, Settings, Save, H help overlay.
- Not reached: the `canRestart()` state (Settings and Restart only) needs a display change; Restart relaunches the JVM.

### Species setup (SetupRaceUI)
- Coverage: 0 uncovered (2 without hotspot: Random species and Rename species, the game's R and N hotkeys).
- Fixed: every control had no hotspot; the colour picker claims all 16 squares, the ship set its six ship pictures (no click of their own), the name fields their boxes, the chosen-species text its panel. With "original species only" the mod listed 16 species while the game shows 10 (the other 6 are under the portrait); it now lists the 10. The species boxes' guide text ("The graphical representation of the player species...") is now in each species' details.
- Fixed (game bug, worked around): N (rename species) hides this panel and the names page's close never shows it again; the window showed the main menu's backdrop and the mod went silent. The mod now reopens the panel the game's way (`selectSetupRacePanel`) when the page closes; logged as a game bug.
- Checked: species Enter/arrows, custom toggle, ship set, name fields (edit, commit), colour, Help (Enter: help overlay, 11 bubbles, 0 uncovered; Backslash: hot keys), Next, Cancel.
- Open: the DNA Workshop (Customize) has no mod screen at all (plan phase 8; `DNAWorkshopUI` and `NameEditorUI`, about 2200 lines). Returning from the help overlay lands on the species list, not on Help.

### Galaxy setup (SetupGalaxyUI)
- Coverage: 0 uncovered in every state tried: all 15 shapes (2 to 4 shape options, text and bitmap shapes), fixed / dynamic / random size, fixed / random opponent count, AI "Selectable" (per-opponent AI), selectable abilities, classic options (B), hot-seat button.
- Fixed: each value box claims its arrows (`shapeBoxL/R` ... `oppBoxU/D`); the hot-seat JButton has a hotspot. Readouts corrected against screenshots: stars per empire is "10 s/e" as painted (was "10"); each opponent's abilities slot reads what is painted ("From Abilities top box", was the raw "Selection"); the opponent boxes are named by the headings the game paints ("Play against", "Abilities", "Species List", "Selectable", and "Alkari vs. Rival Empires" for the count and the random range); the preview reads the game's own "Galaxy size: 58 ly x 58 ly" and "Minimum Empires Spacing: 100% (7.6 ly)" (were mod words and the spreading setting).
- Checked: Left/Right on shape and size (state checked by /eval), list dialogs (Enter on a ListDialog option), opponent species Enter/Right, AI slot Right, Selectable toggle, Tune Galaxy, Setup, Rules, Advanced Options, hot seat, Help, Ctrl+Start (restart).
- Open: the screen's "Click, Right-Click..." style mouse instructions are not read (the hints replace them).

### Hot-seat roster (HotSeatSetupPanel, from galaxy setup's Players button)
- Was: no access screen; the panel (12 check boxes, 12 name fields, 4 buttons) was silent. New `HotSeatSetupScreen`.
- Coverage: 0 uncovered (28 areas).
- Checked: Human toggle, name editing (typed text reached the field), unavailable name for a non-human slot, Escape = the panel's Cancel (the game binds no key there), focus returns to the Players button.

### Option pages (compact: Setup, Rules, Tune Galaxy, sub-pages, in-game O, species names; classic: Game Settings from the main menu, Advanced Options)
- Coverage: 0 uncovered on Tune Galaxy, Setup (Galaxy Configuration), Rules, Game Difficulty sub-page, species names page, in-game Rules, Game Settings, Advanced Options.
- Fixed: a compact row's label text is part of its control (it was the value only); the search box and icon have a hotspot; Tune Galaxy adds the galaxy preview it leaves in view, read as galaxy setup reads it.
- Checked: Left/Right/Shift+Right/Delete on an integer (Backup 5, 6, 11, back to 5 by /eval), sub-page open and Escape back to the same row, Ctrl+Enter list dialog, search (input box, 5 results).
- Open: the compact page's search field and results are only shown by the game while the mouse is over the field; focusing the search node hovers the field, but the screenshot did not show it. A compact "Opponents Number" read 8 while the page painted a stale 5 (the game had not refreshed that text; the mod reads the value).

### Dialog windows (ListDialogUI, JOptionPane, JFileChooser)
- Coverage: 0 uncovered (list dialog 4 areas, input box 3, file chooser 11).
- Fixed: dialog controls had no hotspots; the list dialog's description label (it labels the list) was never read; each list row now carries the game's guide for that value (`param.getGuide(index)`, what its Guide shows); the "?" button is named by the game's "Guide"; check/toggle state is spoken after the name.
- Checked: list rows preview live and Enter sets, Escape cancels; search input box; file chooser (Save Directory) read and closed with Escape.

### Load game (LoadGameUI), including restart mode
- Coverage: 0 uncovered with 26 saves, both directory tabs (1 without hotspot: "no saved games" when empty).
- Fixed: no control had a hotspot; rows claim the game's row while in its 20-row window.
- Checked: End/Home scroll the game's window to the focused row (start 6, selection 19 at the last file), sort by name, tab switch on arrow (25 vs 1 files), Enter on a row in restart mode opens the restart picker.

### Save game (SaveGameUI)
- Coverage: 0 uncovered.
- Fixed: hotspots; the "Turn: 1" and "Year: 299" the screen paints were not read; focus on a file row now scrolls the game's window to it (it stayed out of view).
- Checked: typing a name and Enter saved `audit one.rotp`; Enter on a row copies its name into the field.

### Restart picker (SelectRestartEmpireUI)
- Coverage: 0 uncovered (15 empires).
- Checked: table matches the screenshot; Down moves the game's selection (`selectedOpponent` 2 after two Downs); Escape returns to galaxy setup.

### Race intro (RaceIntroUI)
- Coverage: 0 uncovered; story and Begin have hotspots.
- Checked: home system, title (screen name) and paragraphs match the screenshot; Begin starts the game (then the tutorial help overlay: 19 bubbles, 0 uncovered).

### Help overlay (HelpUI)
- Coverage: 0 uncovered on galaxy setup (14 bubbles), species setup, main menu (H), in-game tutorial. Bubbles now have hotspots; Next and Close stand for "click anywhere" and Escape.

### Error screens and map warnings
- Error page (ErrorUI): was read from the report file's text (with a junk last line and a Java version the screen does not show); now reads what the page paints, and its control is the game's "Click or Escape to Continue...". The page has no hit areas (coverage 0 areas). Escape returns to the main menu. Open: all stack lines are read; the game stops drawing them at the bottom of the window.
- Error box (ErrorDialogPanel): message has a hotspot; OK stands for "click anywhere". Checked with `showError`.
- Map warnings (autosave failed, memory low, 32-bit Java): read and dismissed (Skip, OK); their buttons have hotspots (map sprites). Open: while a warning is up, coverage lists the map's own panels (map work, not audited here); whether the game still takes clicks there was not checked.

### Shared files touched
`Coverage.java`, `game/Hotspot.java`, `game/ModBoxes.java`, `game/ParamNodes.java`, `screens/FrontEndScreens.java` (one registration), `locale/en/ui.json` (added `param.ghost`; removed the unused `galaxy.preview.size` and `error.back`). No change to RotpaModule, RotpaInput, RotpaKeys or core.

## Map orders and map prompts (phase 3), 2026-11-29

Walked on a quick-start game (Darlok), dev port 8775, 1427x892, through the real turn flow to turn 54: scouts sent by targeting, ship building and research raised, the colony ship sent to Gondor, its colonize prompt answered, the new colony named and allocated, transports and rally points ordered between the two colonies. `GET /mapcoverage` is the map's own check (below).

| Screen / state | /coverage | Notes |
|---|---|---|
| Own colony card (EmpireSystemPanel), examined | 65 areas, 9 uncovered: the main button bar (7 buttons and Next Turn) and the help sprite, all map-screen chrome outside the side panel (followup) | Every side-panel area is covered: info values (urge = title click), bases arrows and value, governor, subsidy coin, Mandate, each slider (label, bar, arrows) and its result box, ship design, build limit, rally / transports / abandon buttons, flag, colony name. `GalaxyMapPanel.shipRangeArea` / `scoutRangeArea` (painted shading, never hit-tested) are in IGNORED. |
| Transport order card (TransportDeploymentPanel), sending and abandoning | 0 uncovered in the card (the map chrome above remains) | From and destination system panes, amount slider and arrows, prompt, Send / Abandon, Clear, Cancel. |
| Rally point card (RallyPointPanel) | not run separately: Set Rally Point commits straight from targeting; the card's controls are declared with hotspots (forward rallies, chain rallies, start, stop, cancel) | |
| Fleet card (FleetPanel), own fleet in orbit / deployed | ship-count rows, All, None, Move/Change destination (deploy button) declared with hotspots | Counts read back from the panel's own adjustment; partial send left the remainder selected with the game's counts (screenshot). |
| Systems scouted (MapOverlaySystemsScouted, in turn) | 3 areas, 0 uncovered | Text matched the screenshot (title, subtitle, name, classification, environment). Flag next changed the flag; Close resumed once. |
| Ships constructed (MapOverlayShipsConstructed, in turn) | 1 area (the map mask), 0 uncovered | "Click or Escape to continue" claims the whole map (ClickToContinueSprite takes a click anywhere). Resumed once; the next prompt followed. |
| Colonize prompt (MapOverlayColonizePrompt, in turn) | 4 areas, 0 uncovered | Text matched the screenshot. Yes opened the naming screen. |
| Colony naming (ColonizePlanetUI) | not run (screen left within a second) | Skip stepped the animation to naming; the name field took the keyboard as the game focuses it, and its Enter (the game's own) colonized and resumed once. |
| Allocate new colonies (MapOverlayAllocateSystems, in turn) | 1 area, 0 uncovered (during the turn only the overlay's areas count) | Notice text matched; the new colony's panel was editable from the prompt; Close resumed once. |
| Bombard prompt, bombarded notice, ground battle | not seen live (no war or invasion reached) | Built from the game's paint code (keys, values, guards); answers guarded once per page. |

`/mapcoverage` (every star, fleet, transport and monster the main map draws in view, looked up in the mod's index at the cell the cursor lands on): at 1-ly view 24 systems, 3 fleets, 0 uncovered; at the 9-ly view 50 systems, 6 fleets, 1 transport, 0 uncovered.

Operated and confirmed by read-back (speech) and screenshot: targeting for Move (partial and whole), Change destination, transports (destination, amount by arrows and Backslash fill, Send: the colony's scheduled transport read back), Abandon up to its card then Cancel, Set Rally Point (rally path drawn), Move rally points from here to..., Escape out of targeting back to the action, Tab to the panel and Shift+Tab back with the instruction respoken, Space preview, the scanner's valid destinations sorted by turns, range words with the colony ship's own (shorter) range, urge toggle, subsidy coin cycle.

## Empire management (phase 6): Planets, Fleets, Systems, 2026-11-29

Walked on a quick-start game (Silicoid, 1427x892) with six extra colonies made by `/eval` (`Empire.colonize`), port 8776. Every readout below was compared with a `/screenshot` of the same state; every control listed was operated and its result read back from the game (speech) and, where it matters, checked by `/eval`.

The Fleets and Systems screens are maps: the main map's cursor, sweep, scanner, surveyor, bookmarks and jumps work over their `GalaxyMapPanel` (`map/MapHost`, `MapHosts`; a host screen supplies Enter, Tab, the hover, the selection and a glance part). Like the main map they have two states: on the cursor the graph is empty and the side panels are reached by Tab (Shift+Tab or Escape returns); so /coverage on the cursor lists the side panels' areas, all of which are in the Tab state's graph.

| Screen / state | /coverage | Notes |
|---|---|---|
| Planets (PlanetsUI), each of the four views, one colony selected | 79 areas, 0 uncovered (142 mod controls, 3 without a hotspot: the game's quick-select hotkeys Ctrl+A, Q, Y offered as buttons) | Table rows, sort headers, tabs, name and notes fields, the single-colony panes, empire income, spending costs, treasury. |
| Planets, several colonies selected (MultiColonySpendingPane) | 0 uncovered | Category buttons (select, Backslash order), the five level buttons, governor, funding, mandate. |
| Funds transfer (TransferReserveUI, glass pane) | 31 areas, 0 uncovered (33 controls) | Governor budget buttons in the game's left-to-right order, check boxes, the two limits, amount slider, info, action buttons. |
| Systems, cursor | 11 areas, all the Tab state's | Range shading (`GalaxyMapPanel.shipRangeArea`, `scoutRangeArea`) added to IGNORED: painted fills, not controls. |
| Systems, panels | 11 areas, 0 uncovered (12 controls) | Tabs, system name and planet, flag, alert, notes (JTextArea), history lines, help, exit. |
| Fleets, cursor | 13 areas, all the Tab state's | |
| Fleets, panels: selection, rally, spending, deploy, transport | 0 uncovered in each (selection: 13 areas, 33 controls) | Texture regions and the panels' painted arrows added to IGNORED. |
| Fleets, mass-transport dialog | 34 areas, 0 uncovered (88 controls) | The dialog's table (a transports slider cell per row) plus the side panels, which stay live beside it. |

Operated and confirmed:
- Planets: the four tabs (the table's columns follow); Enter, Shift+Enter (range from the anchor), Ctrl+Enter (toggle) on rows, with the selection count read back and the right panel switching to the multi-colony pane; sort by a column twice (ascending then reversed; first row read back, matching the screenshot); a colony name edited in the game's own field (committed through `setFieldValues`); spending slider steps, lock toggle, the result box's smart max; multi-colony Eco 25% (each colony's share read back: 26% after the game's minimum cleanup); build limit up and reset; tax slider steps and Shift step; the developed-only check box; the funds transfer opened from the panel and closed with Escape. Row focus scrolls the game's list (`startY`).
- Systems: entering from the map (title, tab and glance), sweeps with each tab's glance part (`systemLabel2` and `alertDescription`), Enter selecting a star, Tab into the panels, flag next/previous/reset by Enter, Backslash, Delete and the wheel, notes edited (the game's placeholder replaced, committed on leaving), tab switching.
- Fleets: Enter on a colony and on a fleet in the cell picker toggles them in the selection (the replacement for right-drag box selection; the count read back); the glance says selected / filtered out / target; filters and their alternate wording; Deploy Fleets opens the deploy panel, Enter on a star sets the target (Deploy stays unavailable when the game's `canDeployFleets` says no), Cancel; rally panel (chain rallies check box); spending panel (50% applied to every selected colony, read back); Send Transports, target picked on the map, the dialog's per-colony transport slider (steps, Fill, Stable), Send (the dialog closes; transports read back).

Not reached or open:
- Fleets: an actual mass deployment (the test fleet could not reach the targets tried; the button follows the game's own check), Rally to stargates (no stargates), the stop-rallies and cancel-transports buttons (shown only when such orders exist), undeploy.
- The map's control sprites on the map's left edge (zoom, ranges, flight paths and so on) are not reachable on these screens, as on the main map (they are sprites, not fields).
- Planets: the "accrued" Military column (F12) and the governor options windows (Mandate opens the separate GovernorFrame, read by the generic window screen if any) were not walked.

## Remaining screens (phase 8), 2026-11-29

Walked on a quick-start Bulrathi game played to turn 49 with the Next Turn key (research prompts answered), dev game on port 8773, English, 1427x892 window. Each state: `GET /coverage`, every control driven through `POST /input` with the game state read back by `/eval` and `/speech`, `GET /gui` compared with a `/screenshot` (for the governor's own window, an image of its root pane painted by `/eval`, since `/screenshot` captures only the main frame).

| Screen / state | /coverage | Notes |
|---|---|---|
| History (HistoryUI), full replay from the game-over screen and from `/eval`, known replay | 8 areas, 0 uncovered (12 mod controls, all with hotspots) | The map node is the cursor over the replayed turn (stars by name, owner at that turn; nebulae); the turn bar, Back, Play/Pause/Reset, Forward, Exit, the two zoom widgets, the empire list (systems or Extinct, the game's order). The game's arrow glyphs in its button labels are not spoken. |
| Game over (GameOverUI), military win | 3 areas, 0 uncovered (7 controls) | Title, story paragraphs (split on the game's '#'), A few more turns, Replay, Exit. A button pressed during the fade first skips it (the game's Escape). |
| Map advice (MapOverlayAdvice) | 66 areas, 64 uncovered: the map's own controls, live under the advice box; the mod reaches them after Dismiss (followups.md) | Title, message, Dismiss (the game's OK sprite clicked through its own click path). |
| Colony view (ColonyViewUI), homeworld with ships in orbit; Z (landscape only) | 0 game areas (the picture is painted, the whole panel is the exit click), 0 uncovered | Population, factory and missile-base figures (one per 10, as drawn), stargate, ships in orbit by design and count in the game's groups. |
| DNA workshop (DNAWorkshopUI), editable from species setup, and the Races abilities view (read only) | 11 areas (editable), 3 (view), 0 uncovered; 97 and 83 controls, all with hotspots | Every setting as the game titles it (cost included), bullet settings as choices, the ship-set preview, GMO folder, samples, file list, randomizer, cost and malus, the bottom buttons; view mode: settings as text and the AI button. The guide popup (GuideUI) follows focus. |
| Name editor (NameEditorUI) | 36 areas, 0 uncovered (42 controls) | Civilization and language bars (toggles, insert/remove), each labelled field (edited in place: Home world typed into and read back), Fill from names, Guide, Cancel, Exit. |
| Governor options (GovernorFrame, its own window) | 61 areas, 0 uncovered (44 controls); Coverage scans the window while it has the keyboard | Sections by titled panel, controls in reading order, each spinner named by the label beside it. |
| F1 key help on History, the main menu, galaxy setup and the options pages | n/a | The game's own `*_HELP_HK` lists (HISTORY, SETUP_GAME, SETUP_GALAXY, MOD_OPTIONS), in its words; F1 itself is the mod's. |

Operated and confirmed: History: cursor moves, sweep, Shift+Q survey (owners at the turn), scanner categories and items, Alt+Home, Alt+End, Shift+C, Ctrl+C, the turn bar (a turn, a tenth), Back (15 times: turns and the owner changes read back), Play to the end (each turn spoken, then Reset), the game's own F and B keys, Escape back to the screen that opened it; the cursor outline matched the screenshot. Game over: Replay (into History and back), A few more turns (back to the map). Advice: Dismiss. Colony view: Z both ways, Back to the map. DNA workshop: Erratic and Ship Attack Bonus stepped (the total value changed 40 to 43), a ship-size choice (Small selected), a description setting opening the name editor, its Cancel returning, Exit to species setup; view mode's Escape back to Races. Governor: Auto Attack toggled and its ship count stepped (GovernorOptions read back: true, 2; then restored), % Bright stepped and restored, Escape closing the window and the keyboard returning to the game. Advisor: switched on and off by `/eval` (its welcome and "Advisor off" spoken).

Not reached or open: see followups.md (advisor key, advice coverage, governor restyle focus, game-over Exit to the main menu). RacesSetColorUI and the ship and leader rename dialogs were already covered by the Races screens (phase 7) and were not re-audited.

## Multiplayer: hot seat and play by email (phase 9), 2026-11-29

Walked on two-human hot-seat and play-by-email games started from galaxy setup (Players: two Human slots, Use Hot Seat / Use Play by Email, Start), dev game on port 8772, English, 1427x892 window. Every cover panel is the frame's glass pane while `HotSeatDesktop.blocksNavigation()`; read by `multiplayer/HotSeatScreen` (SwingNodes over the real components, reading order by position). Each state: `GET /coverage`, `/gui` against `/screenshot`, controls driven through `POST /input` (the dev driver now sends keys through the focus manager in a hot-seat game, so the desktop's own dispatcher sees them), game state read back by `/eval` and `/speech`. States the game reaches only deep in a match (the research decision, the fallback decision lists, the resolution-failed screen, an auto-resolved battle's report, the match end) were opened on the live desktop by `/eval` calling the game's own code (`HotSeatDecisionPanels.research/espionage/yesNo`, `HotSeatController.showStatus/presentPlanning`, `HotSeatInbox.append` with the game's own COMBAT and ALERT texts).

| Screen / state | /coverage | Notes |
|---|---|---|
| Hand-off (HotSeatPrivacyPane, no PIN) | 1 area, 0 uncovered (3 controls) | Name = "Pass the computer to <name>"; lands on the detail line; Continue says "Enter: continue, once the named player has the computer". Enter is left to the game (a fresh press acknowledges; press, typed and release all pass); arrows, buffers and F1 are the mod's; nothing else answers. |
| PIN, choose (two fields) and enter (one) | 3 areas, 0 uncovered | Lands on the PIN field (it holds the keyboard); a field says "N characters", never its text; typing echoes "*"; Tab goes to the repeat field (focus followed); the game's error line ("Use 4 to 12 characters...", "That PIN is not correct.") is spoken as it appears. |
| "Resolving the shared turn..." status | 0 areas | Said once (the landing), not twice. |
| Reports (HotSeatReportsPanel): auto-resolved battle + alert | 2 areas, 0 uncovered (8 controls) | Title, then each report line on its own (Space battle, system, won/lost, ships lost by design; Empire report, alert text), Continue. Matched the screenshot line for line. |
| Research decision (SelectNewTechUI on the cover) | 3 areas, 0 uncovered | Read by the research screen itself (question logged, techs with cost and detail); the cover's Save checkpoint is a second stop; "Checkpoint saved." spoken when the game writes it. |
| Espionage fallback (two combo boxes, Confirm, Save checkpoint) | 5 areas, 0 uncovered | Heading, the steal and frame lists said by their choice ("choice 1 of 2", Left/Right change: read back), Confirm, Save checkpoint, in reading order (the game adds the footer first). |
| Yes/no fallback (colonize) | 4 areas, 0 uncovered | Question, the two answers, Save checkpoint; the pressed answer disables both, read back as unavailable. |
| Resolution failed (restore last safe) | 2 areas, 0 uncovered | Title, Restore last safe checkpoint (Enter restored it: the hand-off came back and the sidecar was read), Return to menu. |
| Match result (HotSeatResultPanel), also from the -final file | 1 area, 0 uncovered | Outcome title, one line per human, Return to menu; the final file opens straight to it with no PIN. |
| Finish turn (PlayByEmailFinishPanel) | 12 areas, 0 uncovered (13 controls) | Detail, then each question as a group of choices named by the question (colon dropped), the drawn selection said "selected"; Enter selects (read back); Back, Send turn. |
| Send turn (PlayByEmailSendPanel), for a player and the final file | 3 areas / 2 areas, 0 uncovered | Title, the file line, Return to menu, "<name> is here" (opens that player's PIN) / Show results. |
| Different build (PBEM_BUILD_MISMATCH) | n/a | The game's error page (ErrorScreens) reads the message as its fifth line. In the dev game JShell replaces the default uncaught-exception handler, so the page appears only with the game's handler put back (followups.md). |
| Native decision screens on the revealed map (colonize prompt via `selectHotSeatColonize`) | the map's own chrome uncovered (known, followups.md) | Read by the existing prompt screens; No answered the game's callback (false). |

Seat isolation checked: during the cover the log buffer is empty (the cover's own state) and Ctrl+K and other glances are not claimed; each seat's log, cursor ((2, 0) kept for one seat, its own homeworld for the other), bookmarks and on/off come back at its hand-off (Ctrl+Shift+M off for one seat: silent at its turns, the other seat and the cover unaffected; back on: its pending turn summary is said); each seat's turn summary diffs its own previous view; speech stops at every hand-off; the map's sweep, scanner and targeting reset per seat; alerts and combat narration are not spoken under the cover. Sidecars: HotSeat-LastSafe and recent got `.rotpa.json` (both seats); Load and restore-last-safe restored them (`restoreHotSeatEnvelope` exit hook; the saves a hot-seat load makes before its own event are written after the load is applied). Play by email: no sidecar next to any turn file; each seat that played here is in `mods\rotp-access\pbem\<match>\<seat>.rotpa.json`, restored on loading that match's files (cursor (2, 0) came back).

## Mod settings pages (phase 10), 2026-11-29

Reached by the game's own options: main menu Settings → User Interface → ROTP Access, and in game O (Rules) → User Interface → ROTP Access; in a hot-seat match the User Interface page is the game's MULTIPLAYER_DISPLAY page, which carries the same button (checked by `/eval` on its map; opening it inside a live match is not yet walked). Dev game on port 8773, English, 1427x892.

| Page | /coverage | Notes |
|---|---|---|
| ROTP Access (top) | 20 areas, 0 uncovered (11 mod controls, all with hotspots) | Usage hints toggle; buttons to the four sub-pages, each saying Default or Custom as the game's own sub-page buttons do. |
| Announcement parts | 88 areas, 0 uncovered | Per part (a section title): Speak, Include suffix punctuation. |
| Readouts → Buttons (and Containers) | 32 to 88 areas, 0 uncovered | Per part: Order ("1 of 10", Left/Right and clicks move it, Delete restores the default order), Speak and suffix "as the global setting" until set. |
| Events | 56 areas, 0 uncovered | Per event: Announce, Add to the log buffer. |
| Keys, and each context page (Menus, lists and panels; Galaxy map cursor; Combat grid ...) | 33 / 60 / 32 areas, 0 uncovered | One button per rebindable key: Enter captures a new chord, Delete puts back the default; "Put every key back to its default" on the Keys page. |

Operated and confirmed (settings.json read after each): hints off and on (the hint part left every readout, then came back; flipping back to the default unsets the value); a part moved twice and reset; map "cursor north" rebound: Ctrl+K refused (Turn and year, in-game screens), Shift+S refused (a game key on the galaxy map), Ctrl+X taken, then Ctrl+X moved the cursor on a live map, plain Up no longer did, and the F1 key help listed "Ctrl+X"; the middle-click key: K refused, Ctrl+; refused (a click key takes no modifiers), ; taken, then ; on the row reset it; Put every key back emptied the file's key entries. Readouts compared with screenshots: top page, Buttons readout page, galaxy-map keys page, Events, the User Interface page with the new button.
