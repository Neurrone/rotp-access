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
- Restart-only state (follow-up, 2026-11-29): reached through the game's own Shrink control (window size 93% to 88%, which makes `GameUI.canRestart` true): the menu showed only Restart and Settings (screenshot). Fixed: the mod listed Settings before Restart; the menu now follows the drawn order (top to bottom). Added: Shrink and Expand say the window size the game shows beside them while hovered ("(88%)", `winSizeText`, which they now claim). Coverage 13 areas, 0 uncovered. Restart was not pressed (it relaunches the JVM); Expand brought the size back to 93% and the full menu returned.

### Species setup (SetupRaceUI)
- Coverage: 0 uncovered (2 without hotspot: Random species and Rename species, the game's R and N hotkeys).
- Fixed: every control had no hotspot; the colour picker claims all 16 squares, the ship set its six ship pictures (no click of their own), the name fields their boxes, the chosen-species text its panel. With "original species only" the mod listed 16 species while the game shows 10 (the other 6 are under the portrait); it now lists the 10. The species boxes' guide text ("The graphical representation of the player species...") is now in each species' details.
- Fixed (game bug, worked around): N (rename species) hides this panel and the names page's close never shows it again; the window showed the main menu's backdrop and the mod went silent. The mod now reopens the panel the game's way (`selectSetupRacePanel`) when the page closes; logged as a game bug.
- Checked: species Enter/arrows, custom toggle, ship set, name fields (edit, commit), colour, Help (Enter: help overlay, 11 bubbles, 0 uncovered; Backslash: hot keys), Next, Cancel.
- Open: the DNA Workshop (Customize) has no mod screen at all (plan phase 8; `DNAWorkshopUI` and `NameEditorUI`, about 2200 lines). Returning from the help overlay (follow-up, 2026-11-29): focus now lands back on Help (checked: Help, Enter, the overlay, Escape: "Select Your Avatar", "Help, button, 3 of 7").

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
- Search (follow-up, 2026-11-29): the game draws its search field and result list only while the mouse is over the field, and not at all under a guide bubble (SearchTextField.paintComponent). Focus on the search control now hovers the page at the search box (the last control's guide bubble goes) and sends the field its mouseEntered (the game's newSearch): the screenshot shows the field with its query and the ten result lines, in the order the mod reads from the bottom up. Each result and its page claim their part of their line (left and right of the game's " |-> ") and focus rests the mouse there (the result list's caret, checked by /eval on the focused line). Leaving the search stop sends the field its mouseExited, which hides the list as the game does (screenshot). Coverage on the in-game Rules page with results up: 276 areas, 0 uncovered (102 controls, all with hotspots). A compact "Opponents Number" painted a stale 5 while the setting was 8 (the game had not refreshed that text; the mod reads the setting): a game bug, not a mod gap.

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
- Error page (ErrorUI): was read from the report file's text (with a junk last line and a Java version the screen does not show); now reads what the page paints, and its control is the game's "Click or Escape to Continue...". The page has no hit areas (coverage 0 areas). Escape returns to the main menu. Stack lines (follow-up, 2026-11-29): the mod lays the page out as ErrorUI.paint does (same fonts, wrapping and bottom margin) and reads the stack only as far as the game draws it: a 60-frame test exception (shown by /eval through selectErrorPanel) read frames 0 to 17, the screenshot's last line frame17. The memory figures the page draws in its corner (drawMemory, a diagnostic) are not read.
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
| Colony naming (ColonizePlanetUI) | 0 uncovered | Walked 2026-11-29: the game refocuses the name field on every paint, so it is declared held (`TextEdit.heldByGame`); Down from the field reaches OK (focus owner still the field, as the game keeps it), Enter on OK colonized ("Shum has been colonized" notice followed). Screenshot: title, Colony Name field, OK. |
| Allocate new colonies (MapOverlayAllocateSystems, in turn) | 1 area, 0 uncovered (during the turn only the overlay's areas count) | Notice text matched; the new colony's panel was editable from the prompt; Close resumed once. |
| Bombarded notice (MapOverlayBombardedNotice, in turn) | 1 area, 0 uncovered (8 controls) | Seen live (a Meklar fleet staged at the homeworld): title, the turn the notice draws beside it ("Turn 3", added), population and factories with their losses, bases, shield, planet name and classification, matching the screenshot; Continue resumed. |
| Bombard prompt and its result page (MapOverlayBombardPrompt, in turn) | 4 areas, 0 uncovered | Seen live (30 bombers built at the Meklar home by `/eval`, the game's turn): the turn it draws (added), title, question, population and factories with their estimates, bases, shield, planet; Yes, No and the flag buttons. Fixed: after Yes the mod kept reading the question and Yes/No while the game showed "Bombardment Completed." and "Click or Escape to Continue...": `Reflect.is` looked only for a method, and `bombarded` is a field (it now reads a boolean field too; the colony naming and ground battle screens' `exited` checks had the same fault). The result page now matches the screenshot. |
| Ground battle (GroundBattleUI, in turn) | 0 areas (the whole screen is the click), 0 uncovered | Seen live (transports sent by the colony's own `scheduleTransportsToSystem`, landing after several turns): title, subtitle, each side's count and now its equipment line ("Titanium Suits, Light cape, Assault Rifle", as drawn under each count), the skip/continue control; the capture result and the allocation notice that followed matched the screenshot. |

`/mapcoverage` (every star, fleet, transport and monster the main map draws in view, looked up in the mod's index at the cell the cursor lands on): at 1-ly view 24 systems, 3 fleets, 0 uncovered; at the 9-ly view 50 systems, 6 fleets, 1 transport, 0 uncovered.

Operated and confirmed by read-back (speech) and screenshot: targeting for Move (partial and whole), Change destination, transports (destination, amount by arrows and Backslash fill, Send: the colony's scheduled transport read back), Abandon up to its card then Cancel, Set Rally Point (rally path drawn), Move rally points from here to..., Escape out of targeting back to the action, Tab to the panel and Shift+Tab back with the instruction respoken, Space preview, the scanner's valid destinations sorted by turns, range words with the colony ship's own (shorter) range, urge toggle, subsidy coin cycle.

## Empire management (phase 6): Planets, Fleets, Systems, 2026-11-29

Walked on a quick-start game (Silicoid, 1427x892) with six extra colonies made by `/eval` (`Empire.colonize`), port 8776. Every readout below was compared with a `/screenshot` of the same state; every control listed was operated and its result read back from the game (speech) and, where it matters, checked by `/eval`.

The Fleets and Systems screens are maps: the main map's cursor, sweep, scanner, surveyor, bookmarks and jumps work over their `GalaxyMapPanel` (`map/MapHost`, `MapHosts`; a host screen supplies Enter, Tab, the hover, the selection and a glance part). Like the main map they have two states: on the cursor the graph is empty and the side panels are reached by Tab (Shift+Tab or Escape returns); so /coverage on the cursor lists the side panels' areas, all of which are in the Tab state's graph.

| Screen / state | /coverage | Notes |
|---|---|---|
| Planets (PlanetsUI), each of the four views, one colony selected | 79 areas, 0 uncovered (142 mod controls, 3 without a hotspot: the game's quick-select hotkeys Ctrl+A, Q, Y offered as buttons) | Table rows, sort headers, tabs, name and notes fields, the single-colony panes, empire income, spending costs, treasury. |
| Planets, several colonies selected (MultiColonySpendingPane) | 60 areas, 0 uncovered (96 controls, 6 without a hotspot: the quick-select keys and the three below) | Category buttons (select, Backslash order), the five level buttons, then "Smart Max: Ship", "Lock: Ship", "Unlock: Ship" for the selected category: the game's Alt/Ctrl/Shift + S, D, W, E, R (PlanetsUI.keyPressed, no button of their own), named by the game's HK_SEL_E words and run through its key handler; then governor, funding, mandate. Checked with four colonies selected: Lock read back "Ship: locked", Unlock "Ship: unlocked", Smart Max each colony's share (66%, 100%...), confirmed by /eval. |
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
- Fleets (follow-up, 2026-11-29): staged by `/eval` with the game's model (stargates on two colonies, a rally point with `sv.rallySystem`, a transport order with `scheduleTransportsToSystem`, ships built and one fleet deployed with `ships.deployFleet`). Walked: Cancel Transports (`/eval` 1 to 0), Stop Rallies (1 to 0, and 4 to 0), Start rallying nearest stargates (rallies set 2->1, 13->0, 3->1, 5->1), Cancel Deployments in the deploy panel (deployed fleets 2 to 0), a real mass deployment (all fleets selected, Ursa picked on the map as target, Deploy Fleets: 3 fleets deployed). Fixed: those buttons were read back with the screen's title; they now say what changed in the game's words ("1 selected systems have already scheduled transports", "N selected fleets already have assigned deployments.") or "No selected system has a rally point" / "... is sending transports". Coverage 0 uncovered in each panel.
- Map control sprites (follow-up, 2026-11-29): reachable on all maps, see "Map chrome" below.
- Planets (follow-up, 2026-11-29): the Military View with F12 (the game's key) gains the Accrual column: the header row grew from 11 to 12 cells and each row reads its accrual ("0"), matching the screenshot; coverage 78 areas, 0 uncovered. Mandate in the single-colony panel (Down from the name field to "Mandate, button, 11 of 26", Enter) opened the governor window (GovernorFrame took the keyboard; 61 areas, 0 uncovered); Escape closed it and the Planets screen took the keys again.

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

## Ship design (phase 4 follow-ups), 2026-11-29

Dev port 8775, quick-start Bulrathi game, 1427x892.

| Screen / state | /coverage | Notes |
|---|---|---|
| Rename / deploy dialog (ConfirmCreateUI) | 3 areas, 0 uncovered (3 controls, all with hotspots) | The name field, then Rename (Deploy) and Cancel as controls of their own. The game refocuses the field on every paint, so the field is declared held by the game (`TextEdit.heldByGame`): Up/Down leave it for the buttons, and on a button the mod's keys apply. The buttons are no longer in `Coverage.IGNORED`. |

| Automation buttons of a deployed design (Auto Scout, Attack, Colonize) | the button's area is claimed by both of its controls | Each button is followed by "Governor's Scout Count: 1" (the game's GOVERNOR_AUTO_*_COUNT words), a slider standing for the game's Alt+wheel over the button; on the button itself Left/Right are the wheel (1 ship) and Shift+Left/Right the Shift wheel (5). The game's Ctrl+wheel (20) has no key of its own (Ctrl+arrows are the buffer keys); every count is reachable by 1 and 5 steps. |

Operated and confirmed: Auto Scout on (Enter), Right, Shift+Right: "checked, 2 ships, own count", "7 ships"; the governor's count Right, Shift+Right, Left: 2, 7, 6; `/eval` read own 7, governor 6. Dialog: typed into the name (echoed), Down to Rename, Enter: "Renamed to ScoutX" and `/eval` read the new name; Cancel: "name unchanged"; a new design from the Available slot (D), Down to Deploy, Enter: "Paw deployed", `/eval` active. The screenshot showed the dialog with the focused button hovered.

## Sliders: Home/End (keymap), 2026-11-29

Home/End on a slider with ends take it to its minimum / maximum (`NodeVtable.onExtreme`, run by the navigator; `game/Sliders.withEnds` repeats the slider's own large step, the game's click or wheel, until the readout stops changing). Given to: colony spending sliders (map card and Planets/Fleets panes), the Planets tax rate, research allocation, fleet ship counts, the transport amount, mass transports, funds transfer amount, the History turn bar, the design weapon counts, the Races spending bars (intelligence, diplomacy, Manage Spies), bounded number settings of the options pages (not wrapping, range up to 10000), and the governor window's spinners (the model's own minimum and maximum). Not given to choosers that wrap round (language, ship set, design to build, colour, flags, component pickers, missions) nor to counters the game leaves open or wraps (missile bases, build limit, default max bases), where Home/End keep their list meaning. Checked on the homeworld's Ind slider (Eco locked): Home 0% ("Need 75.0", Tech took 66%), End 66% again, read back as the game's values; the F1 help says "on a slider, its minimum / maximum".

## Map chrome: control sprites and the main button bar (follow-up), 2026-11-29

`map/MapChrome`: the map's own controls outside the side panels are a "Map controls" stop in each map's Tab state (main map examine graph, Fleets and Systems panels), in screen order (top to bottom): the help "?", Star Display, Ship Display, flight paths, circular grid, ranges (each a display setting with its value as the sprite writes it on hover, e.g. "Every moving things"; Enter next, Backslash previous), zoom in, zoom out, Settings, Rules, colony cleanliness, spy reports (only while the game draws its icon), the treasury and six research fields (only where the game draws them: `showTreasuryResearchBar`, the main map), the year/turn display, A few more turns (only in that state). The main map adds a "main-buttons" stop: Game, Systems, Fleets, Designs, Empires, Colonies, Tech and Next Turn (its label as the game paints it). Every control is clicked where the game draws it through the map's own hover and release.

| Screen / state | /coverage | Notes |
|---|---|---|
| Main map, homeworld examined | 64 areas, 0 uncovered (61 controls) | Was 9 uncovered (button bar and help sprite). |
| Fleets, panels | 14 areas, 0 uncovered | 10 map controls (no treasury or research bar, as drawn). |
| Systems, panels | 11 areas, 0 uncovered | 10 map controls. |

Operated: Ship Display (Enter: "Transports and armed ships", Backslash back: "Every moving things", /eval `shipDisplay` All), zoom in, the year display (Enter twice: "Year 14215", "Turn 1"; /eval `displayYear` restored), main bar Fleets (opened the Fleets screen). Screenshots of the main map and the Fleets map matched the lists (hover highlight on the focused sprite; the Fleets map draws no research bar, so none is offered).

## Combat follow-ups (unread texts), 2026-11-29

Staged on the dev game (port 8775): war with the Meklar by `/eval`, 8 of their ships built at the homeworld, the game's N.

- Combat prompt, fleet information: the pane's empire panel is now read before the designs, as drawn (RacesMilitaryUI.paintAlienData / paintPlayerData): "Ships by Hull Size", the four sizes (with counts when the report has them), the report line ("No data. Need additional spies to infiltrate."), then Planetary Shields, Deflector Shields, Armor, Missile Base, Ground Troop Bonus. The lines come from the Races Military tab's own readers (`RacesMilitaryTab.sizes`, `defense`, now public). Compared with a screenshot of the enemy pane: same lines and values (blank Armor and Missile Base as drawn), then "8 Calculator, Hull Medium, Armor 18, ...".
- Combat prompt, flag: the control now says the flag's colour as its value ("No flag"), and a change speaks the new colour by the game's name ("flag White", Shift+Enter back to "No flag").
- Results page: the game's bottom line "Click or Escape to Continue..." (BasePanel.drawSkipText) is read after Exit, with a hotspot on the text; Escape continued the turn (the scouted-systems notice followed). Coverage on the results page: 1 area, 0 uncovered (10 controls). The screenshot also showed the game's "Advancing to Turn 2... Ship Combat" notice over the dimmed page.

## Hover highlight left behind (follow-up), 2026-11-29

`game/Mouse`: a synthetic hover on another component first sends the last hovered one its mouseExited (as a real mouse leaving it), and focus landing on a control with no hover of its own (`RotpaModule.tickHover`) sends it too. The game's highlight no longer stays on the last control the mod hovered (seen on the main button bar: "Game" lit, focus moved to the colony card's title line, the screenshot shows the bar unlit; the same mouseExited clears the Planets panes' hover).

## Races: stale areas of the other view (follow-up), 2026-11-29

Each Races tab paints a player view and an other-empire view and keeps the other view's shapes at their last bounds (they are still hit-tested by the game's mouseMoved: a game bug). Coverage now skips them by the view shown (`Coverage.HIDDEN_WHEN`, from the game's paint code): Intelligence, player shown: the spy-count arrows and box and the mission box (drawAISpyOrders); Intelligence and Diplomacy, other empire shown: Manage Spies (drawPlayerIntelligenceBureau); Military, other shown: the missile-base maximum (drawPlayerDefenseInfo, stop 0); Diplomacy, other shown: the security bar and its arrows (drawSecuritySliderBar). The empire list's whole area (`RacePlayerRelationsPane.contactsListBox`, drag and wheel scrolling; its rows are the controls) is in IGNORED. Walked: each of Intelligence, Military, Diplomacy with the player, then the Meklar, then the player again: 0 uncovered in every state (before: 3, 1, 3, 3, 1 uncovered). The screenshot of the player's Intelligence view shows no spy-count arrows where the stale shapes sat (702,205). The Military `shipListBox` gap noted in phase 7 did not reappear.

## What stays live under map overlays (follow-up), 2026-11-29

From the game's code: an overlay that takes the map's clicks (`IMapOverlay.consumesClicks`, the default: spy report, memory low, autosave failed, 32-bit Java) leaves only its own buttons among the map's sprites (`MainUI.clickingOnSprite` passes clicks to `nextTurnControls` only), but the Swing panels above the map (the side panel, the main button bar) keep taking clicks outside a turn. The map advice takes no clicks at all (`consumesClicks` false), so everything stays live beside it.

- Spy report (MapOverlaySpies): adds the turn and "Current Spy Report" lines it draws, hotspots on Close, Intelligence and Threaten, then the main button bar (the game hides the side panel while the report is up). Coverage: 9 areas, 0 uncovered (11 controls). Coverage skips MainUI's own sprites under a click-taking overlay (all but its nextTurnControls) and the Intelligence/Threaten buttons while no empire's report is shown (they are drawn only then).
- Map warnings (autosave failed shown by `/eval` `showAutosaveFailedPrompt`): after the warning's text and OK, the side panel and the button bar (`MapChrome.under`). Coverage 63 areas, 0 uncovered. Operated under the warning: the Ind slider Right (70% to 72%), then OK.
- Map advice (MapOverlayAdvice, shown by `/eval` `showAdvice`): after title, text and Dismiss, the side panel, the button bar, the alerts and the map's control sprites (`MapChrome.beside`). Coverage 66 areas, 0 uncovered (the year display is skipped while an alert shows: neither drawn nor hit-tested then). The map's own objects stay the map cursor's, after Dismiss.

## Closed without a change (follow-ups), 2026-11-29

- History: the replay draws no fleets (`HistoryUI`'s map handler has `drawShips` false), so there is no fleet summary to read; the mod reads what the replay draws (stars, owners, nebulae).
- Choose research (SelectNewTechUI): the game's own Up/Down can overrun its list when more than 10 techs are offered (a game bug); the mod moves through the list itself and never sends the game those keys, so its players do not meet it.

## Tech news, reallocate mode (follow-up), 2026-11-29

Reached through the game's own path: `/eval` `player().learnTech("RoboticControls:2")` (the game's DiscoverTechNotification), then the game's N. The prompt read "Bulrathi Scientists Achieve a Computers Breakthrough", the tech and its description, Continue; then the reallocate page: "Should we increase the industry ratios of all of our colonies to upgrade our factory controls?" and No, +25%, +50%, +75% (screenshot: the same question and the four buttons). Coverage: 4 areas, 0 uncovered (5 controls). +25% read back "+25%"; `/eval` showed the homeworld with an industry order; the turn went on (the bombarded notice followed). The frame-empire mode is still not seen live (followups.md).

## Governor window: restyle (follow-up), 2026-11-29

"% Size" and "% Bright" make the game hide and reshow its window (GovernorOptionsPanel.resetPanel), which takes the keyboard away for a moment. The screen now remembers the focused control by the panel's field holding it and, when the window comes back within 3 seconds, lands on that field's (possibly rebuilt) control. Checked: % Bright Right then Left (101, then 100, restored): after each restyle "Governor options" then "Aspect, % Bright, slider, 100, 4 of 4" (it used to land on "All Governors ON"). The game's brief hide is still heard as "Galaxy map" in between.

## On-demand advisor's X (follow-up), 2026-11-29

While the on-demand advisor shows, its round "X" (IAdvisor.EXIT_BOX, added to the map's next-turn controls as it draws) is a control in the map's "Map controls" stop, clicked through its own handler (the game's `ADVISOR.advanceMap`). Opened by `/eval` `toggleOnDemandAdvisor` (the welcome was spoken), X found as "X, button, 14 of 19", Enter: the screenshot shows the advisor gone and the control left the list. Coverage with the advisor up: 64 areas, 0 uncovered.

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
| Keys, and each context page (Menus, lists and panels; Galaxy map cursor; Combat grid ...) | 33 / 60 / 32 areas, 0 uncovered | One button per rebindable key: Enter captures a new chord, Delete puts back the default; "Reset to defaults" on the Keys page. |

Operated and confirmed (settings.json read after each): hints off and on (the hint part left every readout, then came back; flipping back to the default unsets the value); a part moved twice and reset; map "cursor north" rebound: Ctrl+K refused (Turn and year, in-game screens), Shift+S refused (a game key on the galaxy map), Ctrl+X taken, then Ctrl+X moved the cursor on a live map, plain Up no longer did, and the F1 key help listed "Ctrl+X"; the middle-click key: K refused, Ctrl+; refused (a click key takes no modifiers), ; taken, then ; on the row reset it; Reset to defaults emptied the file's key entries. Readouts compared with screenshots: top page, Buttons readout page, galaxy-map keys page, Events, the User Interface page with the new button.

## Espionage: steal and frame (follow-up), 2026-11-29

Staged through the game's own code: contact between all four empires (`embassy().setContact()`), a Psilon and a Klackon colony founded near Meklon (`Empire.colonize`, so both are in the victim's economic range), four techs learned by the Meklar (`tech().learnTech`) and the player's spy network refreshed (`updateTechList`), then an `EspionageMission` built from that network and handed to the game's own `espionageDecisionAdapter().present` on a thread standing in for the turn thread.

| Screen / state | /coverage | Notes |
|---|---|---|
| Choose a category (MapOverlayEspionageMission) | the overlay's areas covered; the side panel was flagged only because this staging runs outside a turn (in a real turn the map's controls are inert) | Fixed: its title went to the log as "a [alien_race] base" (the token was not replaced; now "a Meklar base", as drawn); the turn it draws at the top left is now read ("Turn 15"). Categories with nothing to steal read "No Available Technology, unavailable", matching the screenshot. |
| Stolen tech (DiscoverTechUI, spy view) | n/a (one Continue) | "Our spies have infiltrated the Meklar research center at Meklon.", the tech and its description. |
| Frame an empire (MODE_FRAME_EMPIRE) | 2 areas, 0 uncovered | "Our spies have managed to frame another empire for the theft.", "Choose the victim empire:", Psilon Republic, Klackon Hive: matched the screenshot. Klackon chosen: "Klackon Hive framed"; the reallocate page followed (the stolen tech is a terraforming one), No; back on the map, the player knows Improved Terraforming +20 (`/eval`), the homeworld now "Size 100+". |

## Sabotage: mission and results (follow-up), 2026-11-29

Staged through the game's own `RotPUI.selectSabotagePanel(new SabotageMission(spyNetwork, spy), sysId)` on a thread standing in for the turn thread (the Meklar colony 32 Serpens given 40 factories, and fully scanned by the player's `sv.refreshFullScan` so the missions are available), and `selectSabotageResultReport(player, homeworld, FACTORIES, 3)` for a report of sabotage against the player.

| Screen / state | /coverage | Notes |
|---|---|---|
| Choose the mission (SabotageUI, REQUEST_MISSION) | 6 areas, 0 uncovered (13 controls) | Added: the system picture's line ("32 Serpens, Meklar World, Arid, Size 70, Ultra Poor, Fertile"), which claims the picture's star and planet circles (hovering them changes the detail text); `SpyDetailPane.textureClip` (a texture) in IGNORED. Mission buttons unavailable where the game's `sv.canSabotage*` say no (an unscanned colony: all three). Take No Action ends the panel (the game's exit). |
| Animation, then the result | 0 areas | "Escape or Click to Skip Animation", then "Your spies destroyed 1 factories." and "Click or Escape to Continue..." (screenshot matched); `/eval`: factories 40 to 39. If the animation ends just as the skip key is pressed, that press continues past the result (the game's own state machine; one step per press). |
| Report of sabotage against the player | 0 areas | The same pages; the game itself draws "Your spies destroyed 3 factories." for this report (its wording), and the mod reads what it draws. |

In these stagings the game's wait for the turn returns at once (no turn running), so the map was brought back by `/eval` `selectMainPanel`; in a turn the turn thread does that.

## Galactic council: vote, ruling, game over Exit (follow-up), 2026-11-29

Staged through the game's own turn: the council's private schedule set to convene on the next turn (`nextAction` CONVENE, `actionCountdown` 1, status ACTIVE, by reflection), then the game's N; the council opened from the turn (CouncilVoteNotification). For the ruling, twelve Psilon colonies were founded with `Empire.colonize` and populated (`setPopulation`) so their leader could reach two thirds.

| Screen / state | /coverage | Notes |
|---|---|---|
| Convene (ANNOUNCE) | 2 areas, 0 uncovered | Turn, "The High Council Convenes", the text with both candidates by name; View Voter Summary, Begin Voting. Matched the screenshot. |
| Each vote (SHOW_VOTE_RESULT) | 1 area, 0 uncovered | "The Psilon Republic cast 2 votes for Dynalon!", each candidate's total, "4 votes required to win election.", Continue. |
| Player's vote (ASK_PLAYER_VOTE) | 4 areas, 0 uncovered | Added the turn the box draws ("Turn 16"); "Select a candidate.", "We must cast our 1 votes.", totals; Dynalon, Ixitixl, Abstain, View Voter Summary. Voting Dynalon read back as "The Bulrathi Empire cast 1 votes for Dynalon!"; with no two thirds the council adjourned ("The High Council Adjourns"). |
| Ruler elected (ACCEPT_RULING) | 2 areas, 0 uncovered | Second convention, the player voted Ixitixl, Dynalon won 11 of 11 required: turn (added), "Ruler of the Galaxy Elected!", the ruler, totals; Accept Ruling, Reject Ruling. Accept: `/eval` leader Psilon, the player allied with the council; the game ended in "Diplomatic Loss". |
| Game over (GameOverUI), Exit | 3 areas, 0 uncovered | Title, the story's paragraphs, A few more turns, Replay, Exit; Exit took the game to the main menu ("Continue Game" first, Save Game unavailable with no game loaded). |

Reject Ruling (the final war) was not taken, to keep the game; it is the same button path as Accept.

## Races: Manage Spies, Manage Diplomats, Status charts (follow-up), 2026-11-29

Turn-16 game with three known empires (Meklar at war, Psilon and Klackon in contact, all in range).

| Screen / state | /coverage | Notes |
|---|---|---|
| Manage Spies (ManageSpiesUI, S) | 0 uncovered (was 21) | Fixed: the rows' spending bar and arrows, mission box and arrows and OK had no hotspots (the game keeps them in lists per row; `ManageSpiesUI.listBox`, a scroll area, and its texture clip are in IGNORED); the time to the next spy the game draws beside the bar was not read ("0 BC/year: 327 Years"); the rows were a table row whose sliders take Left/Right, so the mission column could not be reached: each empire is now a group read down (name, Spending, spies, Spy Orders). Operated: Meklar spending one step (`/eval` allocation 1 to 2, "655 Years" to "327 Years"), Spy Orders Right ("Espionage", `/eval` mission Espionage). Screenshot matched (bars, years, "No spies", orders). |
| Manage Diplomats (ManageDiplomatsUI, D) | 0 uncovered (was 9) | Fixed: Audience, Recall/Reinstate Diplomat and Mute/Unmute Warnings had no hotspots. Operated on Klackon: Mute ("muted", button now Unmute), Recall ("Klackon: Our diplomat recalled", the Audience cell then reads "Our diplomat recalled" as drawn), both undone (`/eval` muted false, recalled false). |
| Status, an empire selected (line charts) | 27 areas, 0 uncovered | Six charts, each a table with one row per turn (Turn 1 to 16), the player's value and the other empire's ("blank" where the chart says No Data); population read 58, 59, 61... matching the rising start of the drawn line. "Show Bulrathi History" opens the History replay (walked in phase 8). |

## Fleet orders in flight: redirect and retreat destination (follow-up), 2026-11-29

- Redirect: the player given Hyperspace Communications (`tech().learnTech("HyperspaceComm:0")`), a fleet sent with the game's `ships.deployFleet`, one turn played. Found by the scanner ("Fleets, yours"), Enter, Tab: the action list reads "Redirect" (plus Rallying and "Automatically retreat upon arrival"); Redirect entered targeting ("Select destination for Bulrathi Fleet, 6 ships"), the scanner opened on valid destinations ("Durzol: 1 turn"), Alt+Home, Enter: "redirected to Durzol, arrives in 1 turn"; `/eval`: destination Durzol (was 32 Serpens). The screenshot shows the new flight path.
- Retreat destination: an armed fleet retreated with the game's `ships.retreatFleet` (so it is retreating this turn); its action list reads "Choose retreat destination"; targeting offered the game's allowed retreat systems (8, nearest "32 Serpens: 2 turns"), Enter: "to 32 Serpens, arrives in 2 turns", `/eval` destination 32 Serpens (was Ursa).
- Also seen on the way: the council's Reject Ruling (Final war: the Psilon leader's message followed, `/eval` finalWar true).

## Hot seat in a real match (follow-up), 2026-11-29

A two-human hot-seat match started from galaxy setup (Players: Use Hot Seat, both default humans, Start), hand-offs answered with Enter. Staged with the game's model between hand-offs: war between Player 1 and the Alkari with six Alkari ships at Player 1's homeworld (`startAlwaysAtWar`, `ships.buildShips`), later thirty Player 1 bombers at the Alkari homeworld.

- Research decision: after both players ended turn 1 ("Resolving the shared turn..."), Player 1's hand-off led to "Select the next computer technology our researchers should focus on." with two techs and the cover's Save checkpoint (2 areas, 0 uncovered; screenshot matched); Enter chose Deep Space Scanner (`/eval` current tech Scanner:1), the other fields followed.
- Auto-resolved battle report (HotSeatReportsPanel): "Player 1 - Reports": two "Space battle" entries at Ursa ("Your forces lost or withdrew from the battle.", "Scout lost: 2", "Colony Ship lost: 1"), the Empire report alert, Continue: line for line as the screenshot.
- Bombard prompt in the match (the game's native prompt during the resolved turn): turn, "Our forces are orbiting an enemy Alkari colony.", the estimates, Yes/No/flag; Yes applied it (`/eval` Altair population 55 to 36, factories 33 to 0) and the next research decision followed.

Not reached in this session (followups.md): an invasion report, the council under hot seat, offers between the humans, espionage and sabotage missions there, a seat eliminated.

## Species colour and main-menu language as the game's choices, 2026-11-29

Owner: the colour's Left/Right stepping and its arrow hint were never authorised. The game draws the empire colours as separate squares (SetupRaceUI.colorBox, no wheel) and the languages as a list shown while the flag is hovered (GameLanguagePane.lang, picked by a click), so each is now a group of choices: "Empire Color" with 16 colours, "Language" with 21 languages, the current one selected, Enter clicking the square or the language as the mouse does (the language through hovering the flag, then its line; the mod no longer calls selectLanguage itself). Operated: green chosen (screenshot: the green square outlined); Français chosen (the menu turned French, "Continuer la Partie"), English chosen back. Coverage: main menu with the list open 38 areas, 0 uncovered (the flag is claimed by every language); species setup 47 areas, 0 uncovered. The arrow usage hints (flag colour, ship design, ship set, empire spread) are gone: usage hints describe other clicks only; Left/Right stay where the game has a wheel step or drawn previous/next arrows.

## Colour and language dropdowns, 2026-11-29

Operated: main menu Language: Enter opened on English (the game's list drawn, screenshot), Down to Français (highlighted in the game's list), Escape closed it (list gone, screenshot); Enter, Down, Enter chose Français (LanguageManager.selectedLanguage() 1, the dropdown read "Language, dropdown, Français, collapsed"), and English chosen back (0). Species setup Empire Color: Enter opened on red, Down twice to yellow (the square highlighted, screenshot), Enter chose it ("Empire Color, dropdown, yellow, collapsed"); Down from the closed dropdown went on to Random species.

## Re-verification (group 4: research and design), 2026-11-29

Dev port 8775, the Mrrshan save (recent.rotp) played on from turn 5 to 8 (research prompts answered, a Silicoid fleet at the homeworld disbanded with `/eval` so turns could run), 1427x892. Every state below: screenshot, each element reached with the keys (Tab/Shift+Tab, arrows), its readout and UI buffer (`/buffers`) compared with the screenshot, controls operated and the game state read back with `/eval`. The owner's new research-screen model (decisions.md) was implemented in this pass.

| Screen / state | /coverage | Wrong before | Fixed |
|---|---|---|---|
| Research (AllocateTechUI), Computers / Construction open, free techs shown | 36 areas, 0 uncovered (26 controls, 4 without a hotspot: the panel's description and spending text lines) | The info panel (TechText.fieldInfo, Tech.getTechInfo) was in the sliders' and techs' UI buffer, though the game draws it only after a right click or G/H/I. "Research Points", "Empire Tech Spending"'s "Sum of all colonies' tech spending.", "Allocate Research Points" were never read; "Balanced spending..." was Equalize's tooltip. The field headers read the project's cost (drawn only in the open tree) as a tooltip and not the research bubble they draw; the sliders read the project (not drawn there); tech descriptions (drawn in the card) were tooltips. | Owner's model: field bars one section (focus starts on the open one; Enter opens, "Construction open"); the tree a grid of tier columns (Left/Right, heading said on entering a column: "Tier 1, Reduced Industrial Waste 80%...", "Tier 2, Not Available Yet. Learn a technology in previous tier to unlock.", "Free, Suits, learned...", Up/Down within, focus on the unavailable column scrolls the tree to it, screenshot); Research Points one section with its two groups and notes. Headers read the bubble ("research 1% now, 1% expected" / the drawn discovery %), "Researching: X", the effects; sliders "Level 1, 2.78 RP" as drawn. Backslash on a tech calls the game's own loadInfo for it (the game finds the tech under the system pointer, which the hover mirror does not move): the three panels drawn (screenshot) and read by the help overlay; Escape closes, focus back on the tech (the screen stays active under the overlay). |
| Research, info panel (HelpUI over the screen) | n/a | | "CATEGORY COMPUTERS: Current technology level 1, Level after selected tech discovery 6 (+5), Level after hovered tech discovery 5 (+4), Technology level impact...", "Current Tech related Info: Battle Computer Mark II...", "Hovered Tech related Info: Deep Space Scanner..." as drawn. |
| Research, help (?) and its hotkeys (Backslash) | n/a | | The 11 bubbles and the hotkey list read; focus back on Help. |
| New research prompt (SelectNewTechUI), 2 to 5 techs | 2 areas, 0 uncovered | The tech's getTechInfo (drawn only by the On-demand Advisor) was in the UI buffer; the box's title and footer were not reachable; the description was a tooltip; the game's F1 (the advisor, always on this screen) was shadowed by the mod's F1 with no way to reach it. | Title and "This choice can be changed..." are text lines around the list (focus starts on the first tech); description is readout; the key help offers "Advisor: F1", which toggled the advisor (its welcome and each hovered tech's info spoken, then "Advisor off"). Choices operated through 6 prompts ("Researching: Battle Computer Mark II", `/eval` currentTech BattleComputer:2). |
| Tech news (DiscoverTechUI): discovery, reallocate | 4 areas, 0 uncovered (reallocate) | The buttons were not hovered on focus (no game highlight). | Hovered (screenshot: +25% lit). Discovery: title, tech, description as drawn; reallocate: question and No/+25/+50/+75 (No chosen). The frame and steal modes were not reached again (covered in the espionage follow-up). |
| Ship design (DesignUI), deployed Scout | 75 areas, 0 uncovered (75 controls) | The On-demand Advisor's help texts (SHIP_DESIGN_HELP_*, copy, size, prototype, auto, auto-send-fleet) were in buffers and the copy button's tooltip; slot counts, part descriptions were tooltips; "Design Slots", the Engines note "Powers your ship and its components." were never read, and range to available space were under "Combat Stats", which heads only the right column; the default-design marker's label was read although the game draws it only while hovered. | Help texts removed (AdvisorWatch reads them while the advisor is on); drawn texts are readouts; headings as drawn (the design's name over range to available space, Combat Stats over hit points to combat speed); the marker hovered on focus (screenshot: "Set as Default Design" drawn); Fighter set and unset as default (`/eval`). |
| Ship design, new design in the Available slot | 75 areas, 0 uncovered | Tint stepped with Left/Right over separate colour squares the game gives no wheel. | Tint is a dropdown of the game's squares, named by the game's colour ids (purple chosen, `/eval` shipColor 3, the ship drawn purple; no tint chosen back). Armour stepped with Right/Left (Titanium II and back, totals read back) and picked in the game's picker (row columns now readout: "Titanium II, Cost 2, Size 14"). |
| Deploy dialog (ConfirmCreateUI) | 3 controls | The "Once deployed..." note it draws was a tooltip. | Readout; Cancel: "Not deployed". |
| Design help (?) | n/a | Focus went back to the first slot after the help closed. | Focus stays (screen active under the help overlay). |

Also fixed: a screen's Exit button clicked by the mod stayed yellow the next time the screen opened (the hover's mouse-exit skipped components no longer showing).

Not verified this pass: the frame-empire and steal pages (staged in the espionage follow-up), the scrap confirmation, the "Skip next reports" button (needs a trade notification), "More techs: all tiers" trees with out-of-reach cards, hot-seat research prompts. Open for the owner: the game's G/H/I keys still use the system pointer (they show the category and project panels, or the tech under the real mouse); the mod could make them show the focused tech's panel as Backslash does, which would override the game's binding. The digits the game draws on the tech news buttons ("1 No") are not read.
## Re-verification (group 6), 2026-11-29

Strict element-by-element pass over space combat, game over, History and the multiplayer panels, on a dev game on port 8777 (English, 1427x892): the dev save's turn 6 with 16 Silicoid ships orbiting Fierias (combat prompt, then a battle reloaded from a copy of the save for each path); a two-human hot-seat match started from galaxy setup. For each state: `/screenshot` listed against the readout, every stop walked by key with `/speech` and `/buffers`, controls operated with the game state read back, `/coverage`.

| Screen / state | /coverage | Wrong before | Now |
|---|---|---|---|
| Combat prompt (MapOverlayShipCombatPrompt) | 6 areas, 0 uncovered | Focus moved without the game's hover, so the hover boxes the game draws were never drawn: Smart-Resolve's retreat box ("Our fleet will retreat immediately", "They're stronger than us") was spoken as a usage hint; the empire flag's box (treaty status; when not at war also Trade Treaty, Current Trade Income, Military and Empires Power Ratio, "Click the icon to declare War.") was read only as the treaty. The flag sprite was driven by keys: Backslash (right click) gave the next colour, not the previous. The forces were read in model order, not the drawn order. The fleet pane's column heading (Tactical Information, Weapons, Special Devices) was not read. | Each sprite is hovered on focus (screenshots: Smart-Resolve lit with its box; the "At war" box over the flag); the boxes are tooltips. The flag is clicked as the mouse clicks it: Enter next (White, Red), Backslash previous, Delete none (read back by `/eval`, restored to no flag), Ctrl+Enter the prompt's Home (automatic). Forces in the game's HashMap order. Heading line added to the pane's buffer; enemy and own panes matched their screenshots. Not at war was not reachable in this save (the box's other lines follow the code, unverified live). |
| Battle, player's stack's turn | 89 areas, 0 uncovered (87 controls) | Every occupied square read hit points and shield whatever the game drew, and its buffer held the whole scan in every state (also on AI turns, when the game draws no box). With Combat Stats on, the attack, beam and missile defence circles drawn on the grid were not read. The planet read "0 Missile Bases", which the game does not draw. The box the game draws beside the hovered stack (its title "Enemy fleet targeted.", "Select a weapon or device.", the numbered buttons "1 - Fire All Weapons", "2 - Laser x1" or a greyed one's "Out of Range") was not read; the planet's scan lacked its weapons and devices and gave base hit points as current/max where the game draws the maximum; the ship scan was in another order than drawn. | A square reads its name and count; with Combat Stats on also what is drawn over the stack (ships: hit points, shield, attack, beam defence, missile defence; planet: shield, population, factories; bases and hit points only when it has bases). The box is the square's tooltip, line by line in the game's order (weapons and devices each one label with its values), less what the readout said; the buffer holds the square's coordinates. Compared with screenshots in both stats states (Bomber 0/5/2/2, Marble 0/1/2/2, the Fierias scan, the Marble scan "2 x Laser, 1 x Laser, 1 x Laser, 1 x Laser"). |
| Battle opening | n/a | The acting stack was read twice and "Turn 1" said again after "Battle at Fierias, Turn 1" (the new battle's reset ran after the screen's name). | "Battle at Fierias, Turn 1", then the acting stack once; "Turn 1" is the Combat buffer's first line. |
| Targeting (move, single weapon) | as above | Verified: Move read "Select square to move to, invalid, ..." then "valid, empty", Enter moved the Fighter ("your Fighter at (0, 3): moved to (1, 3)"); Laser x1 read "Select target for Laser, valid, Silicoid Marble, 16 ships", Space "Silicoid Marble, Shield Class 0, Hit Points 18, Laser ready", Enter fired ("Hit Points 1 of 18"). Backslash did nothing. | Backslash is the game's right click: on a valid target while aiming a weapon, device or Fire All it fires without the animation (hint "Backslash: fire without the animation"; fired, "Hit Points 8 of 18"); elsewhere it returns to the acting stack, as the game's right click on the grid does. |
| Auto-Play, Retreat All, Auto-Resolve (bar and prompt) | n/a | Retreat All (which resolves the rest when no ship can retreat) and Auto-Resolve spoke a bare "Turn 2" ... "Turn 14", one line per round, nothing else. | No round lines under auto-resolve (the results page says it). Auto-Play: each AI move narrated, then "Turn n", as before; "Pause Battle" read back. |
| Results page | 0 game areas, 0 uncovered (10 controls) | The page's name said the battle's round ("Battle at Fierias, Turn 14"), which the page does not draw. | Its name is the drawn title. Lines matched the screenshot (Fighter 6 to 0 DESTROYED, Bomber 2 to 0 DESTROYED, Population 54 to 54, Factories 8 to 8, Silicoid Imperium VICTORIOUS, Marble 16 to 16, "Click or Escape to Continue..."). Exit and Escape both continued the turn. |
| History (HistoryUI), known and full replay | 8 areas, 0 uncovered (9 controls) | Play pressed through the mod said "Pause" twice. | Said once. Title and turn, the map cursor (stars by colour, Fierias and its owner, coordinates; sweep), the turn bar (Right twice: Turn 2 of 5), Back, Play to the end then Reset, Exit, the empire list (full replay: Mrrshan, Silicoid, Sakkra, Human with their systems) matched the screenshots. |
| Game over (GameOverUI), military win set by `/eval` | 3 areas, 0 uncovered (7 controls) | Focus on a button did not light it as the mouse does. | Hovered on focus (screenshot: Replay lit). Title, the three story paragraphs, A few more turns, Replay (into the full History, Escape back), A few more turns (back to the map). |
| Hot-seat roster (HotSeatSetupPanel) | 12 areas, 0 uncovered | The "Empire slot" column heading was not read. | Each row's context is "Empire slot 2: ???". Use Hot Seat set "Players: 2 humans (Hot Seat)", Start began the match. |
| Hand-off (HotSeatPrivacyPane, no PIN) | 1 area, 0 uncovered | Continue carried the usage hint "Enter: continue, once the named player has the computer" (not another click: owner ruling). | Removed; the panel's own line says it. Enter acknowledged (Player 1, then Player 2); "Resolving the shared turn..." said once. |
| Reports (HotSeatReportsPanel, shown by `/eval` with the game's texts) | 2 areas, 0 uncovered | none | Title, each line, Continue: line for line as the screenshot. |
| Yes/no fallback with Save checkpoint (HotSeatDecisionPanels, by reflection) | 4 areas, 0 uncovered | The Save checkpoint's Swing tooltip (the game shows it on hover) was only a buffer line. | Swing tooltips are tooltips, read after the readout (SwingNodes.common, shared by every Swing-walked screen, and the hot-seat footer), unless they repeat the name: "Save this pending choice as HotSeat-Decision.rotp". |
| Espionage fallback lists | not reopened | Their usage hint "Left and Right arrows: change" broke the owner ruling (no arrow hints). | Removed (Left/Right still step the list). |
| PIN fields | not reopened (no PIN in this match) | Their buffer held a mod instruction ("Type the PIN; it is never read aloud..."), not drawn. | Removed. |
| Finish turn (PlayByEmailFinishPanel) | 12 areas, 0 uncovered | none | Question groups, the drawn selection said "selected"; Always chosen and read back selected. Screenshot matched. |
| Send turn, final (PlayByEmailSendPanel) | 2 areas, 0 uncovered | none | Title, file line, Show results. |

Not verified live (no such state reached in this session): a monster battle, an enemy colony with missile bases (the planet box's weapons line), missiles in flight, teleport, special devices, a stack in stasis, the combat prompt when not at war, the PIN panel, the match result panel, the resolution-failed panel. Their readouts follow the same code paths, written from the game's paint code.

Seen and left open: between the prompt and the battle the game shows the map for a moment and the mod reads its glance ("Galaxy map, Fierias, ...") before "Battle at Fierias"; `/screenshot` of the battle and of the results page shows the game's "Advancing to Turn 6... Ship Combat" notice (RotPUI.paint draws it whenever the whole frame repaints during a turn), which the mod does not read; whether a player's screen shows it outside a full-frame repaint was not established.
## Re-verification (group 3: empire management), 2026-11-29

Strict re-walk after the owner found drawn text left unread and read text the game does not draw. Dev game on port 8774, the Mrrshan turn-5 save, 1427x892; colonies added with the game's `Empire.colonize` (7, later 23 for scrolling), ships with `ships.buildShips` at three colonies. Each state was screenshotted (the governor window painted from its root pane by `/eval`), every stop walked with Tab/Shift+Tab and arrows with the speech and the UI buffer read, and the readout compared line by line with the picture and the game's paint code.

Found throughout: the UI buffer held the On-demand Advisor's help (every `AdviceBox` text: info panes, governor, coin, result boxes, ship queue, multi-colony buttons, view tabs, table header help, the funds dialog's buttons and slider, the income/spending/treasury panels). The game shows these only while the advisor is on, when AdvisorWatch speaks them; all removed from the buffers.

| Screen / state | /coverage | Wrong, and fixed |
|---|---|---|
| Planets, each view (Ecology, Industry, Budget, Military), one colony | 93 areas, 0 uncovered (248 controls, 3 without a hotspot: the quick-select keys) | Planet picture read the map glance (descriptive name, population): now what it draws (name, stargate, transports, alien factories, type, environment, resources, event, size). Treasury's line "Tax your colonies to add to the empire's treasury." drawn but only in the buffer: now a line. Flag column read "blank" where the grey flag is drawn: "No flag". Type column's colour (maroon hostile, green fertile/gaia) unread: "Irradiated. Hostile", "Terran. Fertile". The coin was read ("Treasury funding, needs the governor") while not drawn (ungoverned): only while drawn, as "Subsidies" with its meaning and clicks as on the map panel. Result boxes had no click hints: added (smart max, all available, alternate, Shift/Ctrl). Production's green (governor's ROI trigger) unread: "ROI trigger reached". The limit box's Alt mode (the governor's build share, "Take: 100%") had no control: a slider after Build Limit (Alt+wheel, Alt+click), checked 100 to 95 to 100. Developed-only check box: Delete hint (its middle-click default). All four views' cells matched the screenshots. |
| Planets, two and four colonies (multi pane) | 77 areas, 0 uncovered (250 controls, 6 without a hotspot: quick-select and Smart Max/Lock/Unlock keys) | Picture "4 Systems", Aggregate Values, the coin only while any is governed. Operated: 75%, 25%, None ship spending on four colonies, read back per colony and restored to 0. |
| Funds transfer (TransferReserveUI) | 31 areas, 0 uncovered (34 controls) | The dialog's own help page (its Ctrl+F1) was unreachable: a Help toggle, its 13 bubbles read while shown (checked against the screenshot), off again. "cancel or redo. all or part" split at the game's line break: joined. Check boxes and limits got their param hints. |
| Governor options (GovernorFrame) | 61 areas, 0 uncovered (44 controls) | Each control's Swing tooltip sat in the buffer only; it is now the control's tooltip (read after the readout when tooltips are read), in every Swing-walked screen. Readout matched the painted window. The game's Swing tooltip could not be seen appearing with the game window in the background (ToolTipManager shows only for the active application). |
| Colony view (ColonyViewUI) | 0 areas | "one per 10 population" and the like were the mod's derivation, not drawn: counts only ("6 population figures", "1 factory figure"). The game's F1 help bubble is offered in the key help (F1 is the mod's). Ships matched the picture (Fighter 6, Bomber 2; Marble 16 at war). |
| Systems, panels; each tab | 11 areas, 0 uncovered (23 controls) | Picture read the map glance: now what it draws, first (name only for an unscouted star; no line when it draws no text), then the summary's name. History read "no events" where the pane draws only its title: the title is a line, no placeholder. Tabs' map labels (distance, type and size, alerts) checked by sweeps in all four tabs. |
| Fleets, query panels | 14 areas, 0 uncovered (43 controls) | Matched the screenshot with 0 and with 7 systems / 4 fleets selected. |
| Fleets, rally panel | as above | "Target: none" read for the empty black box: the target line only once picked, as its picture draws it ("Fierias, Terran, Size 100"). "Start rallying nearest stargates" drawn grey with no stargate: unavailable. Operated: rallies to Fierias (6 set, /eval), Stop Rallies (0). |
| Fleets, spending panel | as above | The mode said "Enter chooses the target system" though a star click does nothing there (FleetUI.clickSystem): no mode, Enter on a star says unavailable. Operated 25% and None on 7 colonies (restored to 0). |
| Fleets, transport panel and mass-transport dialog | panels as above; the dialog's coverage not re-measured | Target picture "Size 90 (20)" (the panel's size and population). Dialog: alert rows (red) unread: "alert". "No transports to send" and the synch button were read while not drawn (no transports set): only while drawn; the synch button's label was inverted (it now reads "Synch" while unsynched, "Unsynch" while synched, as drawn); "Send  Transports" double space. Operated: 5 transports from Fierias set by Right, Home back to 0, Delete (Stable 3), then Cancel. |
| Fleets, deploy panel | as above | Matched the screenshot; Cancel. |

Also checked: row focus scrolls the game's table (23 colonies: End put Sadr in view, `startY` 125; Down from the header back to 0). Shift+Tab is the previous section in all these panels, Escape returns to the map (Systems, Fleets). Dev `/input` now releases held modifiers after the key, as a keyboard does: the game's ModifierKeysState had stayed on Shift after `shift+tab` (the info pane then drew "Workers" and "Production per Worker").

Not verified: the funds transfer's amount slider with money in the treasury (reserve 0 BC); a colony with a stargate, incoming transports or alien factories in the picture (code read, not seen); the ROI green (no colony triggered it); hot-seat editing locks. Fierias' funding mandate was clicked by mistake and set back with its Delete (default).
## Re-verification (group 5: races and diplomacy), 2026-11-29

Strict element-by-element pass: each state screenshotted, every drawn text and control listed from the screenshot and the paint code, every stop walked with Tab/Shift+Tab and the arrows (speech and the UI buffer read back from `/speech` and `/buffers`), controls operated with the game state read back by `/eval`, `/coverage` taken per state. Game: the dev save played on to turn 82 by the game's own autoplay (Base AI) from turn 5, dev port 8776, then autoplay off; Mrrshan player, Silicoid in contact and in range (trade, later a pact), Sakkra in contact out of range, Humans unmet. Window 1427x892, English. AI messages were queued with `DiplomaticNotification.create` and shown by a real Next Turn; espionage, sabotage, the sabotage report and the council were staged with the game's own entry points as in the earlier audits (`espionageDecisionAdapter().present` on a thread, `selectSabotagePanel`, `selectSabotageResultReport`, `openConvention` + `selectCouncilPanel`).

### Races (RacesUI)

| State | /coverage | Walked and checked; what was wrong (fixed) |
|---|---|---|
| Empire list (every state) | covered | Each row: civilization name, report age (the game's "-" or number on the colour dot, read "no report" / "report N turns old"), treaty (cold war, alliance stars), trade or "Out of Ship Range", the relations bar as the meter's word, muted. **Missing: the text the game writes over a portrait** ("Diplomats recalled", "<race> diplomat recalled", and the struck-through portrait of an out-of-range empire whose diplomat we recalled): now read. |
| Colour icon ("screen" stop) | covered | Enter and Backslash open the colour picker (operated: Sakkra fuchsia to brown, `/eval` colorId changed, back to fuchsia). **Fixed: other clicks were not forwarded**, so the game's Ctrl+Shift+right-click empire swap (RACES_HELP_0H, BETA) was unreachable: every click now goes to the icon, with the usage hint "Ctrl+Shift+Backslash: set this empire as the player empire (beta)". The swap itself was not operated (it changes the player). |
| Help "?" | covered | Enter opens the help overlay (8 texts, Next, Close help; no markup), Escape closes; hint "Backslash: Hot keys". |
| Diplomacy, player | 15 areas, 0 uncovered (35 controls) | Name, homeworld, Leader (rename button), trade income and treaties, abilities; the events table (turn, empire, incident: description, effect) in the game's order; the three bureaus with descriptions, counts, Manage Diplomats, Manage Spies, the security tax (operated 2% to 3% and back, `/eval` internalSecurity 3 then 2). Screenshot matched. |
| Diplomacy, Silicoid (in range) | 11 areas, 0 uncovered | Header lines, character, status, abilities, relations meter; events; bureau text and Audience; trade summary ("Trade Treaty*"); foreign relations. **Fixed: each event row named the empire**, but the other-empire table has no empire column (drawAIDiplomaticEvents). |
| Diplomacy, Sakkra (out of range) | 9 areas, 0 uncovered | The out-of-range texts of the three bureaus, no Audience, no foreign list; the empty events table reads "no events" (mod text for a drawn empty table, kept). Leader rename opened (the game's StringDialog: prompt, field, Cancel, Set), cancelled with Cancel (the game's dialog has no Escape). |
| Intelligence, player | 16 areas, 0 uncovered | Counter-intelligence (bonus, spending, tax bar, tax text), bureau (description, spies, spending, Manage Spies), the unknown-tech report and its six fields with who knows each tech. **Fixed: the tax bar did not say its fill** (the Diplomacy tab's did). **Missing: the game's tech tips** (H toggles them; a hovered tech's description is drawn): focus on a tech line now hovers its row and, with tips on, the drawn description is the line's tooltip (screenshot: "Reduces factory construction costs to 9 BC each." drawn and read; H off: no tooltip). |
| Intelligence, Silicoid | 21 areas, 0 uncovered | Report age, Spy Networks (operated 0/1 to 0/2 and back, `/eval` maxSpies 2), Spending (operated: "9 Years, 2 BC/year, bar at 5%" and back), description, Spy Orders (operated Hide to Espionage and back), Spy Bonus, orders text, the war warning, the six fields (unknown techs marked, known ones plain). Screenshot matched. |
| Military, player | 10 areas, 0 uncovered | Fleet by hull size, defences, the default missile-base maximum (operated 0 to 1 and back; **its hint said "the game's Shift step", now "5 steps"**), five designs with status, tactical columns, weapons, specials. **Fixed: the designs were headed by an invented "Ship designs"**: now the game's column titles (Tactical Information, Weapons, Special Devices). |
| Military, Silicoid | 7 areas, 0 uncovered | Fleet report age, defences from the spy report, two designs "Last Seen N Years"; a design opened the rename dialog (field, Rename, Cancel; Escape cancelled). |
| Status, player | 21 areas, 0 uncovered | Title, "vs.", known empires, history, scale and value buttons, six rankings with report ages. Value button cycled (% to Total, % to Player, Absolute, back), values matched the screenshot (Max Technology 5.0 / 3.4). |
| Status, Silicoid and Sakkra | 21 areas, 0 uncovered | The six charts as tables (owner ruling), "No Data" where drawn. **Fixed: the buttons were in the wrong order**: now left to right as drawn (player history, scale, other empire's history). |

### Races dialogs

| Dialog | /coverage | Notes |
|---|---|---|
| Manage Diplomats | 4 areas, 0 uncovered | Only Silicoid listed (as drawn); Audience, Recall Diplomat, Mute Warnings; OK. Screenshot matched. |
| Manage Spies | 7 areas, 0 uncovered | **Fixed: the spending bar's fill was not said**. Screenshot matched. |
| Colour picker | covered | Description, 16 colours (current one selected), "Click or Escape to Exit...". **Fixed: the focused colour read "unavailable" on landing** (its shapes exist only after the dialog's first paint). |
| Ship rename | covered | Field (mod name "Design name"), Rename, Cancel; Escape cancels. |

### Diplomatic messages (DiplomaticMessageUI)

Walked: the audience (main menu, Propose Treaty, trade amounts, a 50 BC trade accepted and its reply, Offer Aid, the Declare War confirmation, Forget It, Good Bye); AI messages queued and shown by Next Turn: Offer Pact (accepted; the reply, and "Silicoid Imperium: Non-aggression pact" read back), Praise-Trade, Offer Joint War against the Sakkra (declined). Every screen matched its screenshot (name, personality, treaty above the diplomat; the remark; numbered replies). 1 area, 0 uncovered. The reply-less message's "Continue" is the mod's (the game takes a click anywhere). Seen, not changed: the game's own A key opens an audience with an out-of-range empire (RacesUI.keyPressed), where the tab has no Audience button.

### Espionage, sabotage, spy report

| State | /coverage | Notes |
|---|---|---|
| Steal: choose a field (MapOverlayEspionageMission) | the six fields covered; the map's buttons are flagged only because the staging runs outside a turn | Turn, title, subtitle, six fields, footer. **Wrong: every field's tech names were kept in the UI buffer**, but the game shows them only on a hovered field offering several, and focus did not hover the field: focus now hovers it (screenshot: Propulsion grown to list Deuterium Fuel Cells, Nuclear Engines, Irridium Fuel Cells) and that list is part of the focused field's readout. **Fixed: the title was spoken a second time** by the map's fallback prompt notice, cutting off the focus readout. Propulsion chosen: "Our spies have infiltrated the Silicoid research center at Cryslon.", the tech and its description (DiscoverTechUI), Continue to the map. The frame page did not come up (the staged spy could not frame) and was not re-walked. |
| Sabotage: choose (SabotageUI) | 6 areas, 0 uncovered | Treaty warning, four missions (unavailable as drawn), system data. **Fixed: the target list named the colony "Silicoid Homeworld"** where the map labels the star "Cryslon". Destroy Factories: the skip button, then "Your spies destroyed 3 factories." and "Click or Escape to Continue...", screenshot matched. |
| Sabotage report against the player | 0 areas | "Your spies destroyed 2 missile bases." (the game's wording for this report), matched. |
| Spy report (MapOverlaySpies, Shift+S) | 12 areas, 0 uncovered after the fix (a stale `GalaxyMapPanel.hoverSprite` left by the espionage overlay aside) | Turn, title, empire, treaty, the sabotage line; Manage Spies, Close. **Fixed: the lone empire tab the game draws was not offered** (only with two or more) and had no hotspot; **the title was spoken twice** (as for espionage). |

### Galactic Council

| State | /coverage | Notes |
|---|---|---|
| Convene | covered | Matched the screenshot. |
| Voter summary | 3 areas, 0 uncovered | **Fixed: raw markup spoken** ("population.<br>10 votes", COUNCIL_SUMMARY): every game text the diplomacy screens read now loses the game's markup. **Missing: the turn drawn at its top left**: now read first. Voters with votes and treaties; Skip to Mrrshan Vote, Continue Voting. |
| Player's vote, adjournment | covered | Candidates (leader, empire), Abstain, View Voter Summary; Abstain: "The Mrrshan Clan abstains (3 votes)", totals; "The High Council Adjourns" with Continue. Each matched its screenshot. |

### Not verified, open

- Accept/Reject Ruling (ends the game), the frame page, Manage Diplomats' recall and mute (operated in the earlier audit, not again), alliances (stars, the "Ally" cells) and final-war texts: this game reached none of them.
- GNN alliance notices and the diplomatic map alerts (alliance weakening, trade matured, trespassing) were not brought up.
- The StringDialog's field is named "text" (DialogScreen's fallback; front-end screens).
- The game's Ctrl+click 20-step on the security tax has no key (as ruled for the governor's counts); Home/End reach the ends.
## Re-verification (group 1, front end), 2026-11-29

Strict element-by-element pass after the owner found drawn text left unread and undrawn text read. Dev game on port 8772 (own worktree devgame, English, 1427x892 window; its save directory reset to that devgame). Per state: screenshot, every stop walked with Tab/Shift+Tab and the arrows, speech and `/buffers` read on landing, a screenshot with the element focused, `/coverage`. Guide on and Guide off were both walked on species setup, galaxy setup, the option pages and the DNA workshop (popup drawn and read with the Guide on; neither with it off).

### Across screens (shared code)
- **Guide popups were read whatever the Guide switch.** Option tooltips (ParamNodes), box help (ModBoxes, the ModPanels buttons, galaxy setup boxes, species boxes), list-dialog rows and the DNA workshop put the game's guide in the tooltip or the UI buffer unconditionally, and as the F1 full help (`getFullHelp`) rather than what the hover shows (`getGuide`). Fixed: new `game/Guide` (the game's `showGuide` / `dialGuide`); each such tooltip is `Guide.gated(...)` and reads `Box.getGuide` / `IParam.getGuide`; the buffer no longer carries it.
- **Descriptions read where none is drawn.** An option's description was in the readout on the setup screens, which draw none (only their help overlay does). Now only on the compact pages (description pane) and the classic pages (the line under each setting, `getGuiDescription` only, as `AbstractOptionsUI.paintSetting`).
- **Readouts composed before the hover.** GraphNavigator spoke a landing before running its `onFocus` (the hover mirror), so hover-drawn text (the DNA workshop's description line) was one control behind. Fixed in core: the landing's `onFocus` runs first (arrows, Tab/Shift+Tab stop landings, Find results, the differ); its tooltips and hint still follow the readout. Core tests pass. This applies to every screen.
- Sub-page buttons said "N new" (the game draws another folder icon, no count): now "new".

### Main menu (GameUI)
- Walked: full menu (7 entries), the other stop (Shrink, Expand, Version, Discuss Online), credits. The restart-only state was reached by accident (Expand to 98%): Restart and Settings, readout matched; Shrink restored 93% (`/eval`).
- Missing: the Version link's hover info box ("Github Repository: ...", "Click to check ...", after a check the new/no-new-version line) and the update links' boxes. Fixed: read as their tooltips while the game draws them (`hoverBox`); screenshot with Version focused matches. The Version click (a network check) was not pressed.
- Undrawn: the slideshow illustrator credit was read from stale bounds; the game draws it only while the menu fades for the slideshow. Fixed.
- Not changed: the title logo (an image of the game's name; the screen is announced "Main menu"). The language group is out of scope (being rebuilt); note for it: Tab into the "other" stop lands on the selected language, not on Shrink.
- Coverage: 0 uncovered.

### Species setup (SetupRaceUI)
- Walked: species list (10), the player stop (chosen species, custom toggle, DNA Workshop, ship set, homeworld, leader, Random/Rename), buttons; Guide on and off.
- Undrawn: every species row's buffer held that species' four descriptions; the game shows them only for the chosen species. Removed.
- Missing/undrawn: the chosen species read as mod words "Your species: Human", its descriptions in the buffer only. Now the name, then the descriptions in the drawn order (1, 2, 4, then the story, 3).
- Homeworld and leader: focus did not hover their box (no outline, no popup) while the buffer held its help unconditionally. Now focus hovers the box (screenshot: yellow outline and the popup), the help is the gated tooltip. Editing checked: "Earth" to "EarthX" and back (`/eval`).
- The colour group is out of scope (being rebuilt); note for it: Tab into the player stop lands on the selected colour, not on the stop's first item.
- Game behaviour, not changed: after visiting galaxy setup, Escape on species setup goes to the hidden galaxy panel (RotPUI's selected panel) and does nothing visible; Cancel works.
- Help overlay: 11 bubbles, matches the screenshot. Coverage 0 uncovered.

### DNA workshop (DNAWorkshopUI)
- Walked: fleet, the GMO file box, the name and description settings, randomizer, folder buttons, total value and malus, the settings columns (radio groups say their drawn titles on entry), bottom buttons; Guide on.
- Missing: the bottom description line was never read, the guide popup only as an unconditional buffer copy. Now each control reads the description line the game shows for it (part of the readout) and, while the Guide is on, the popup (its tooltip, less the description it repeats), both read from the drawn panes (`Guide.descriptionPaneLines` / `popupLines`, `SwingNodes.readDrawnHelp`). A control named by its tip does not repeat it.
- Wrong: the GMO file box read "File List, Species 40\Alkari 20"; the game paints "Load GMO File" over it (RComboBox.paintComponent). It stepped with Left/Right, which the box does not have (no wheel listener). Now "Load GMO File"; Enter opens the game's list, whose files are choices (focus highlights the row and reads the tip the game then shows), Enter picks, Escape closes the list (checked: opened, two rows walked, Escape, focus back on the box). Picking a file was not done (it replaces the edited species).
- Game behaviour: with the Guide on, the first Escape only closes the guide popup (GuideUI); a second one leaves. The first is silent.
- Coverage: 97 controls, 11 areas, 0 uncovered.

### Name editor (NameEditorUI, from a DNA description setting)
- Walked: the tab bars, the page's fields, the bottom stop; left with Cancel. Same drawn-help reading as the workshop; Escape closes an open language list. Coverage 0 uncovered. The "<+", "-", "+>" buttons are named by their tooltips (the game draws symbols only).

### Galaxy setup (SetupGalaxyUI)
- Walked: galaxy, opponents, buttons; Guide on and off; help overlay (14 bubbles, matches).
- Wrong names: Size and Difficulty were named by their parameters ("Galaxy Size", "Game Difficulty Selection"); now by the headings the game paints (Shape, Size, Difficulty).
- Undrawn: the preview's buffer held the spreading setting's description and help, an opponent slot's every species description, the AI slot's the parameter help, the hot-seat button a help key. Each now reads its box's guide popup while the Guide is on, nothing otherwise.
- Missing: the autoplay warning written under the preview (SETTINGS_AUTOPLAY_WARNING) is read while drawn (code path only; autoplay was not turned on).
- Kept: a random opponent slot says "random" where the game draws "???" (the game's own guide says "Selected Value: Random").
- Coverage: 27 controls, 51 areas, 0 uncovered.

### List dialogs (ListDialogUI)
- Wrong: landing in a list the game opened with no selection (its value matching no row: galaxy size "Small" vs "Small (50)") selected, and so previewed, the first row: the size became Random merely by opening, and Escape left it. Now landing selects nothing; moving does, as the list's own arrows. Checked by `/eval` (selection -1 after landing, size unchanged; Down previews Dynamic). Size and opponent count restored.
- Game behaviour: Cancel does not undo a previewed value.
- Row guides are read only while the dialog's Guide is on.

### Option pages
- Galaxy Configuration (Setup), Game Rules and Settings (from galaxy setup, and in game with O), Tune Galaxy, Game Settings (classic, main menu), the ROTP Access pages (top, Announcement parts, Readouts, Buttons, Keys, Everywhere): walked; readouts match the screenshots (titles, faded rows, the "------" row, section titles).
- Missing: the classic pages' instruction line ("Click, Right-Click, or Scroll to toggle each game setting.") is now a header stop above the settings (the page still opens on its settings). Tune Galaxy's "First, close "Advanced Galaxy Configuration" panel" (drawn where Start was) is read after the preview.
- Search: after the query box the game's result list was not shown again (the mouse no longer over the field), yet the results were read, and the field read "N results" (not drawn). Now the field gets the mouse back, results exist only while the list is shown (screenshot: five lines), each result reads its line only (no page description or guide, which the list does not show), and the field says its query. Rules page with results: 93 controls, 278 areas, 0 uncovered.
- Not changed: the game's F1 (contextual full help) stays shadowed by the mod's key help (keymap); the same text is the guide tooltip while the Guide is on.

### Load, save, restart picker (LoadGameUI, SaveGameUI, SelectRestartEmpireUI)
- Undrawn: the sort buttons said "sorted, newest first" (the game draws no sort mark). Now a button says its name; a sort says the file the list now starts with (checked: by Date twice, g5-turn81 then !!! To Replay Last Turn !!!).
- Walked: both directory tabs (Right switches; 19 backups, End reaches the last, screenshot), turn and year on the save screen; restart mode (Ctrl+Start) to the picker: 4 empires, each column with its drawn heading. Save and Load of a file were not pressed. Coverage 0 uncovered on all three.
- Kept: "no saved games" for an empty list (the game draws an empty list); full file names where the game clips long ones with "...".

### Race intro, error page, hot-seat roster, help overlays, key help
- Race intro (a new game started): home system, title, five paragraphs, Begin: match.
- Error page (shown by `/eval`): matches; the memory figures ErrorUI draws in its corner are now read. Escape returns to the main menu.
- Hot-seat roster: matches (slot labels as groups, Human toggles, name fields, four buttons); 12 areas, 0 uncovered. Left with Cancel.
- Help overlays: main menu (H, 1 bubble), species (11), galaxy (14): match. F1 key help on species setup and on an options page: the game's own keys, then the mod's.

### Not verified
- The Version click (network), Save, Load of a file, picking a GMO file, the error box (ErrorDialogPanel) and the map warnings (not re-walked), the mod's Events page (not opened), a real rebind on the Keys pages (not repeated), the autoplay warning live.

## Leader rename dialog (StringDialogUI), 2026-11-29

Its request sits above the field as read-only text (StringDialogUI.requestText), not a label, so the field fell back to "text". A read-only text before a field now names it: opened with the game's own title and label texts, the dialog read "Enter the new Khan Mrrshan Name:, text field, Miamar"; Cancel (Tab, Enter) closed it unchanged. Open: Escape while the field has the real keyboard focus was reported to do nothing (seen only through the dev /input, which sends unclaimed keys to the main window): to be checked with real keys.
## Re-verification (group 2: galaxy map), 2026-11-29

Walked on a copy of `recent.rotp` (Mrrshan, turn 5, at war with the Silicoid) in a separate instance (port 8773), played to turn 42 through the game's own turn flow, staged with `/eval` only where a state would not come in time: scouts and two colony ships built at the homeworld (`ships.buildShips`, `deployFleet`), contact and alliance with the Sakkra (`embassy().setContact()`, `signAlliance()`), 30 bombers at the Silicoid home, transports scheduled to Hemat (`scheduleTransportsToSystem`), the advisor toggled (`toggleOnDemandAdvisor`). Each element was reached by Tab/arrows, its speech and UI buffer (`/buffers`) taken, and compared with a `/screenshot` of the same state.

| Screen / state | Walked | Wrong, now fixed | /coverage |
|---|---|---|---|
| Cell readouts (own, unexplored, explored unowned, allied, uncontacted empire's colony; fleets own, enemy in orbit, enemy in transit; transports) | arrows, scanner jumps, targeting | "Enemy" was read for an enemy fleet in orbit (the fleet panel draws Ally/Enemy only for a fleet under way). The star's map label was half read: the "P: F: B:" box's factories and bases ("No Data" when unspied) and the shipyard project under an own colony ("Ship Build Queue: Fighter") are now read after the line. Travel turns and the range word came after the coordinates; they now come before, so every cell ends with its coordinates (owner ruling). | `/mapcoverage`: 34 systems, 5 fleets, 0 uncovered |
| Own colony card | info, spending, ships, actions | The ships pane had a "None" line the game never draws (the shipyard's upcomingResult); the pane draws the expected ship count over the image only when ships are expected, now joined to the design line ("Design: Scout, 2 ships expected"). The picture pane's line now follows SystemPanel.drawPlanetInfo (type, environment, resources/artifacts as "Artifacts + Rich", event, size, incoming/outgoing transports "Pop(-5)", other empires' factories) instead of a population figure the pane does not draw. | 65 areas, 0 uncovered |
| Other systems: explored unowned, allied colony, uncontacted empire's colony (Earth), unexplored | info, actions | The grey planet (or star) description at the panel's foot was not read; it is now. The range pane read only "Allied Colony" for an ally's colony; it draws the range word too, and the distance as "4.0" (Base.df1). The colony name's click (Races diplomacy on that empire) is now an "Empire" action for other empires' colonies. The treaty status (Ally / Enemy) the picture pane draws is read. | Sssla, Earth, Alnitak: 0 uncovered |
| War view (own and other colonized systems) | info, Exit War View | The mod kept reading the colony's info, spending and shipyard panes while the game shows its War view card (WarViewPanel). The card is now its picture line, "Years · Incoming Fleets", one row per year and side as the pane builds them ("0: 1 Colony Ship, 1 Scout, yours"), and Exit War View (the game's button). The colony's "Empire" action is not offered there (no name is drawn to click). | 15 areas, 0 uncovered (the empty list's pane is claimed by its title) |
| Fleet card: own in orbit, deployed, in transit; enemy in orbit, in transit | info, ships, actions | The picture pane's lines are read as drawn (In orbit, by X; Deployed, from, to; In transit, to; Enemy only under way). The detail pane's destination line followed the mod's own logic ("Choose destination..." for every fleet in orbit, never drawn there); it is now FleetDetailPane.drawInfo's (nothing for a fleet in orbit, "ETA to Alnitak: 3 Years", "Scanners cannot determine destination", an invalid or out-of-range destination) plus its red nebula line. Ship counts read "6", or "3/6" only while fewer are chosen, as drawn (was always "6/6"); the duplicate design lines are gone while the counts are controls. The retreat check box is offered whenever the game draws it (with Rallying), not only in flight. The Cancel button (deselect) was missing; it is offered where the button pane draws it (an enemy fleet in flight draws none). While a destination is shown the button is "Deploy Fleet" and sends there (was "Move", which restarted targeting). The "L to loop through overlapping fleets" line is read when drawn. | own in orbit 0 uncovered |
| Transports in flight (own) | info, actions | Read as the cell glance; now the picture pane's lines (In transit, from, to), the count, the troops' equipment when bound for another empire's colony, the surrender check box, and the one button ("ETA to Alnitak: 2 years", or "Cancel" when the destination is unknown). Surrender toggled twice; the button selected Alnitak. | - |
| Transport order card | info, actions, Send | The amount read "0 of 25"; the game draws only "0". The source's pane now reads "Fierias, Terran, Pop 50/100" as drawn; the destination's pane its figures (population, factories, shield, bases) or its red error; screen order (source, prompt, amount, travel time, destination). Sent 5 to Alnitak ("Transports: 5 to Alnitak, leaving at the end of the turn"). | - |
| Rally point card | info, actions, Start Rally | Read the current rally ("No Selection") where the game draws the destination being chosen, its heading and "Travel time to Alnitak: 3 Years" or "Selecting this destination will clear any existing rally point."; the source pane's lines were missing. The button is now the game's "Start Rally" / "Stop Rally" for the star shown (it commits). Started a rally from the panel: `/eval` rallySystem(Fierias) = Alnitak. | - |
| Alerts | Enter, Backslash | Every pending alert was listed, though the map draws only the current one; now only the drawn one, titled "Alert" (or "Alert - 2 of 3") as drawn, with the turn the box writes in its corner. Backslash showed the system, Enter dismissed. | - |
| Map controls and main button bar | every control; Enter, Backslash, Delete | Their UI buffers held the controls' advisor help, with raw keys ("SYSTEM_NAME_SPRITE" and the setting's guide): the map draws it only through the On-demand Advisor (screenshot with Star Display hovered: only its value line). Removed; the advisor still speaks it while on. The display settings' middle click (default) is now in their hints. Star Display operated: Enter "Hide texts under the stars", Delete back to the default. | 65 areas, 0 uncovered |
| On-demand advisor (owner's check) | welcome, Help sprite, Game button, Star Display | AdvisorWatch speaks only while the advisor is on and not on hold, and only what it draws: the welcome on opening, then the hovered element's help (screenshots: the Help sprite's hot-key list, "Game - returns to the opening menu..." beside the avatar). With Star Display hovered the welcome stayed drawn and nothing new was said. Added: the top-left advice the advisor draws for an element (the AdviceBox top-left key; the X's "MAIN_TOP_LEFT_HELP"). "Advisor off" on closing. No other map element reads advisor or Guide text: the slider buffers (fixed before), the map controls and the button bar (fixed here); the map draws no Guide popups. | - |
| Targeting (fleet move, transports, rally) | arrows, scanner valid destinations, Space, Tab to the panel, its send button | Readouts as above (turns before coordinates); range words on leaving and re-entering range. | - |
| In-turn overlays: systems scouted (one and several), colonize prompt, allocate systems, bombard prompt and result, bombarded notice, ground battle | every line and button | Systems scouted, colonize prompt, ships constructed and allocate notices now read the turn they draw (bombard and bombarded already did). Prompt flags: two buttons (next / previous flag colour) replaced by the one flag the prompt draws, with its colour as value; Enter next, Backslash previous, Delete remove (SystemFlagSprite). Previous / Next on the scouted notice in screen order. The same bombard prompt on the next turn (same fleet, same colony) was neither announced nor answerable ("Already answered"): the occasion now includes the turn. Ground battle: lines matched the screenshot (attackers drawn once landed). | scouted 3 areas, colonize 4, bombard 4, bombarded 1, ground battle 0: 0 uncovered each |
| Scanner (contents only) | systems subcategories | An uncontacted empire's scouted colony (Earth, drawn "Human Homeworld") was in no subcategory and Find did not reach it; an empire known by a scouted colony now has its subcategory. | - |

Verified as ruled, unchanged: coordinates end every cell; Shift+Tab goes to the previous section in the panels, Escape back to the map cursor; the picker no longer says "Select which" (from main).

Not verified, and why: monsters (none in this galaxy), nebulae (this galaxy has none), the ships-constructed notice after the turn line was added (it came once while a script answered it; the change is the same `displayYearOrTurn()` line the other notices use), a deployed fleet's count arrows (drawn by the game; the mod offers counts only in orbit, see open questions), the colony naming field (the game went straight to the allocation notice in this run).

## Galaxy map sections, focus return and hover (day 2), 2026-11-30

Psilon quick game, turn 1, dev port 8771, advisor on. Each result checked with `/gui`, `/speech` and a `/screenshot` of the same state.

| Check | Result |
|---|---|
| Map Tab ring | Tab from the map: info, Spending, Ship Build Queue, Actions, Navigation bar, Toolbar, Galactic map. Shift+Tab reverses; Escape from any section lands on the map. Toolbar regions by Alt+Up/Down: Map display, Settings and help, Status, Research and treasury, matching the screenshot's left edge (and the "?", the turn display). |
| Map: focus back from a screen opened from it | Toolbar, Construction research field, Enter (Tech screen), Escape: back on the Construction icon. |
| Covered screen keeps focus | Colonies, Transfer Funds From Treasury, Enter (TransferReserveUI over it), Escape: back on Transfer Funds From Treasury. Design, new design, Weapons 1, Enter (DesignWeaponSelectionUI), Escape: back on Weapons 1. Leaving Colonies for the map and reopening it lands on the table's first row (fresh). |
| Info panes | Side panel and Colonies: "Population, 50, maximum 100", "Factories, 30, maximum 200", "Shield Level, 0", "Bases, 0, maximum desired 1" after one step (screen: 0/1), "Production, net 44, gross 56"; each with an Urgent check box while governed. Checking Population's turned its title magenta (screenshot) and set `govUrgePop()`; unchecked again. |
| Hover on landing | Side panel Population value: the advisor box for Population drawn (screenshot), spoken, and in the UI buffer line by line. Colonies, Annual Income: the advisor's Total Income help drawn and spoken (that pane had no hover before). |
| Advisor visibility | Advisor on, then New Game (species, galaxy, Start): nothing of it read on the menu, setup pages or the story; the welcome read once the map showed after Begin (screenshot); leaving to the menu said nothing. |

| Focus return under every other cover the game uses (`enableGlassPane` callers) | Contact with the Klackons staged by `/eval` (`viewForEmpire(...).embassy().setContact()` both ways). Races: Manage Spies, Manage Diplomats, the empire colour panel, a design's rename (Military tab), Help: each opened by Enter and closed by Escape, focus back on the control that opened it. Map toolbar Settings (BaseCompactOptionsUI): back on Settings. |

| Every screen that shows the galaxy map, same places in the ring (screenshot each) | Fleets (toolbar left, panels right, no navigation bar; Exit): lands on Select Systems (owner, 2026-12-01; was Select Fleets); ring Select Systems, system actions, Select Fleets, Selected for Deployment, Help/Exit, toolbar, galactic map. Systems (view tabs top, toolbar, panel right, Exit): lands on the system panel; ring panel, history, Help/Exit, tabs, toolbar, galactic map. History (turn 81 save; zoom top left, empire list top right, Back/Play/Forward/Exit with the turn bar at the bottom): lands on the map; ring map, empires, buttons, turn bar, zoom toolbar. Map advice (MapOverlayAdvice by `mainUI().showAdvice`): the box named by its title, then navigation bar, toolbar, side panel. Spy report (`mainUI().showSpyReport()`): report, Close, navigation bar (side panel hidden and toolbar dimmed by the game). History at turn 1 cannot be drawn by the game itself (`HistoryUI$HistoryButtonsPanel.paintComponent` divides by zero), which is why the Status tab offers no History button then. |

| Hover on landing, more screens | Designs (advisor on via the F1 key help's Advisor row): Engines Required hovered the Engines panel; the advisor drew and read its Engines help (screenshot). Fleets: Fleet is in orbit drawn with the game's yellow hover box (screenshot). Tech: a card's own focus action scrolls the tree and hovers the card's centre; the game outlines only cards it offers to select (`techSelections`), so Deep Space Scanner and the current research show no outline, as with the mouse. The default hover now also runs after an onFocus that only scrolls (it is skipped only when the landing hovered itself). |
| Find vs arrows | Map side panel, advisor on: Find "220" and Up/Down onto Factories both read "Factories, 220", then the advisor's Factories help; the UI buffer holds the same lines either way. |

Not yet audited: hover on landing on every other screen (the default now hovers every control with a hotspot; checked only where listed above).

## Hover on landing: turn screens and the rest (day 2, continued), 2026-11-30

g5-turn81 save (turns 81 to 93), then HotSeat-LastSafe. `/hoveraudit` counts are OK / NO-HOVER / OUTSIDE / NOT-DRAWN / NO-HOTSPOT. A control left as NO-HOTSPOT is one the game does not draw: it takes a click anywhere or a hotkey. Situations were staged with `/eval`: RotPUI's `select*Panel` on a thread of its own when the game waits on them, `mainUI().show*` for the map overlays, `GalacticCouncil.convene()` with `suspendNextTurn` set, `randomlyStealATech`, a `SabotageMission`, fleets made with `ships.buildShips`, and a `Transport` with its troop techs set by reflection.

**Blank DiplomaticMessageUI with no access screen.** The cause: the display mode had been changed (Windowed to Borderless in `devgame/Remnants.cfg`) and the game was not restarted. RotPUI puts its dialog panels in its layout by the display mode it started with, but shows them by the current one. So the panel was selected but never drawn: the game showed an empty dialog frame, `isShowing()` was false, and no screen took it. Fix 2eddb70: such a panel is treated as showing (`GameScreen.stranded`), since RotPUI still passes keys to its selected panel. The player is told once that the game is not drawing it and that a restart applies the display mode. Tested in Borderless without a restart: the research choice and a diplomatic audience were read and answered (screenshot: blank frame).

| Screen | Before | After | Fixed (commit) | Screenshot check |
|---|---|---|---|---|
| Diplomatic message (offer, audience menus, treaty, aid, war, reply) | 6/0/0/0/0 | same | already clean | Trade offer: reply 1 highlighted; reply "not a fair one" |
| Discovered tech | 0/0/0/0/4 | 3/0/0/0/1 | lines by DrawnText (9b6800d) | tech name at its drawn box (878,150) |
| Stolen tech, frame an empire (DiscoverTechUI modes) | 3/0/0/0/1, 4/0/0/0/0 | same | | frame buttons as drawn |
| Research choice (SelectNewTechUI) | 2/0/0/0/2 | 4/0/0/0/0 | question and note (9189305) | box title and note |
| GNN (story, ranking) | 2/0/0/0/1, 5/0/0/0/1 | same | Continue is a click anywhere | story box |
| Colony naming (ColonizePlanetUI) | 0/0/0/0/2 | 2/0/0/0/0 | title, click-to-skip note (19ebabb) | title and note; name field and OK |
| Ground battle | 1/0/0/0/6 | 7/0/0/0/0 | title, landing line, counts, each side's gear found under its own count (577b2cd) | landing and result |
| Galactic council (announce, summary, vote, result, adjourn) | 5/0/0/1/0 | 6..11, clean | "Turn  89" drawn with two spaces: DrawnText squeezes white space (a61c88f); the result's Continue on its note (77674bc) | vote page, Guanar highlighted |
| Espionage mission (steal tech) | 10/0/0/0/0 | same | | category buttons |
| Sabotage (orders, result) | 12/0/0/0/1, 1/0/0/0/1 | 13/0/0/0/0, 2/0/0/0/0 | target star on the sabotage map (e41fd61); result Continue on its note (bb2612c) | map and orders; result |
| Combat prompt | 6/0/0/0/4 | 9/0/0/0/1 | summary on the header, planet lines inside the box (ec1107d) | prompt; Fleet information is the H key |
| Tactical combat | 85/2/0/1/0 | 87/0/0/1/0 | an action hovers its numbered tab on the stack's cell; hovering the button itself moved the game to the cell under it and the buttons went (7559b1d) | "2 - Retreat" highlighted; Move here is drawn only over an empty cell |
| Combat results | 2/0/0/0/5 | 7/0/0/0/0 | lines by DrawnText (83ae6a1) | results page |
| Ships constructed, systems scouted, allocate systems, bombard prompt and result, bombarded notice, colonize prompt | ships 1/0/0/0/4, others clean | all clean | overlay text lines by DrawnText, the overlay's draw being the latest (42a418a) | Alkes found in the box, not on the map label behind it |
| Colony view | 7/0/0/0/0 | same | | |
| Governor options (window) | 44/0/0/0/0 | same | | |
| Transfer Funds | 28/0/0/5/1 | 33/0/0/0/1 | five text lines (483eb38); Help is Ctrl+F1 only | dialog |
| Fleets, Send Transports mode | 29/0/0/2/0 | 31/0/0/0/0 | pane title, grey Deploy by its label (fe81b64) | Send Transports pane |
| Map picker | 0/0/0/0/2 | 3/0/0/0/0 | star click area, a fleet's selectBox (02f31d8) | |
| Mass transports | 50/0/0/0/0 | same | | table and buttons |
| Manage Diplomats | 8/0/0/1/0 | 9/0/0/0/0 | "Both diplomats recalled" in its row (c2382b1) | dialog |
| Manage Spies, empire colour | 9 and 18 clean | same | colour 11 read "color.lime": named (c75309c) | |
| Design rename | 2/0/0/0/1 | 3/0/0/0/0 | the text field (ba091b0) | |
| Game over | 7/0/0/0/0 once its buttons fade in | same | | Military Win page |
| Hot seat privacy pane | 3/0/0/0/0 | same | | |

Notes:
- `/drawn` and DrawnText start empty after a module reload. Text the game painted once into an image (the colony-naming title, `ColonizePlanetUI.init`) is found only after the screen is opened again. The audits above were run after a repaint or a reopen.
- Staging leaves artefacts that are not gaps: a dialog shown outside a turn has nothing to select the map after it closes, so the panel stays selected with no screen until `selectMainPanel`.
- Not reached this pass: the hot-seat council, colonize and bombard covers, the error dialogs, DNA workshop, name editor, restart picker, race intro and hot-seat setup (front-end screens with focus audits in group 1, but no hover audit). The help overlay did not open from the map's Help in the hot-seat game.

## Fleets screen: targeting, selection, box select, routes (2026-11-30)

Dev game on port 8771, the turn-81 save `g5-turn81.rotp` (Mrrshan, colonies Fierias (0, 0), Thuban (-1, 2), Rigilkent (0, -2)), 1427x892; the greyed buttons on a quick-start game (one colony). Each readout below was compared with a `/screenshot` of the same state and the game state read by `/eval`.

| State | /coverage | /hoveraudit |
|---|---|---|
| Fleets, query panes (selection) | 15 areas, 0 uncovered (44 controls) | OK 43, clean |
| Deploy pane, targeting | 8 areas, 0 uncovered | OK 28, clean |
| Rally pane, targeting on a star (its system picture shown) | 11 areas, 0 uncovered | OK 29, clean (the rally count line was NOT-DRAWN before: the count lines now take the band the game draws them in) |
| Transport pane, targeting | 0 uncovered | OK 31, clean |

The system picture's star and planet circles keep their last bounds while a pane shows no system (SystemGraphicPane draws stars only then): Coverage hides them in that state (HIDDEN_WHEN), and when a system is shown they are the pane's system line's hotspot.

Operated and confirmed:
- Box select: `[` at Thuban (-1, 2), `]` at (0, -2): "Selected 3 colonies and 2 fleets: Fierias, Rigilkent, Thuban, Mrrshan Fleet, Mrrshan Fleet. 5 in the selection"; the screenshot showed 3 Systems Selected, 2 Fleets Selected and the three colonies circled. `[` and `Shift+]` on Rigilkent: "Removed 1 colony: Rigilkent. 4 in the selection". Escape with a corner pending: "Selection cancelled".
- `/`: "5 selected: Fierias, Rigilkent, Thuban, Mrrshan Fleet, Mrrshan Fleet". `Ctrl+/` six times: 1 of 5 ... 5 of 5, then 1 of 5 again, each with its cell.
- Scanner: first category "Selection, Selected colonies. Fierias, here, 1 of 3", then "Selected fleets"; Systems > rally points listed Fierias and Rigilkent after the rally. The count line's UI buffer held the selected names.
- Rally from Fierias and Rigilkent to Thuban: Set Rally Points put focus on the map, "Select rally destination for 2 colonies, Thuban ... 3 to 5 turns. (-1, 2)"; Space "Thuban. 2 colonies, 3 to 5 turns"; the screenshot showed the game's purple preview lines and Start Rallies green. Enter: "Target: Thuban (-1, 2)", focus on Start Rallies; Enter: the game's "2 selected systems already have assigned rally points", focus on the Systems Selected line. Rigilkent then read "rallying to Thuban (-1, 2)", the purple lines matching the screenshot (/eval: rallySystem Thuban for both).
- Deploy of the two selected fleets to Mirak: the route preview (two green lines) in the screenshot, cells "3 to 4 turns"; Enter on Errai refused: "Not a valid destination. Errai. Out of range for Mrrshan Fleet, Mrrshan Fleet" (Deploy Fleets grey in the screenshot); Enter on Mirak: "Target: Mirak (2, 2)", Deploy Fleets: "2 selected fleets already have assigned deployments.", the fleets drawn leaving for Mirak.
- Transport from Fierias to Thuban: "Select transport destination for 1 colony", Space "Thuban. 1 colony, 3 turns. Passes: Mirak, 2.3 ly off the route", Enter opened the game's dialog (screenshot: Send Transports From: Fierias, 3 turns). Escape closed it; back on the map, targeting resumed.
- Escape on the map in each pane: "Send Transports cancelled", "Set Rally Points cancelled", "Fleet Deployment cancelled", the query panes back with no preview line left (screenshot). From a panel, Escape first returns to the map (targeting resumed), the second backs out.
- Greyed buttons (one colony, no fleet selected): "Set Rally Points, button, unavailable", "Send Transports, button, unavailable" (Enter says "unavailable", the game does nothing), "Deploy Fleets, button, unavailable" (its click still opens the pane, as the game's does); all three grey in the screenshot.
- F1 on the Fleets map lists the three box-select keys.

Routes (all maps): a fleet in transit to Cursa read "On route: Mrrshan Fleet to Cursa, route start" at (3, 0) and "route end" at Cursa (4, 0), the cell beside, (3, 1), nothing; deployed fleets' and rally lines on the Fleets map read along their cells ("On route: rally Rigilkent to Thuban, 1.3 ly along, 3.2 ly to go. (0, -1)"), matching the lines in the screenshots; the Move preview from Errai to Alkes ("route end" at Alkes) with nothing passed ("Alkes. 2 light years. ETA to Alkes: 3 Years"), and to Cursa ("Passes: Mirak, 2.6 ly off the route"); a transport order Fierias to Thuban read "transports Fierias to Thuban" along its cells; with the toolbar's flight paths set to Hide all, fleet routes were no longer read (rally lines, which that setting does not hide, still were).

## Widget consistency pass (2026-12-01)

Verified live (muted dev game, readouts from /speech, state from /eval):
- Flag dropdown: map action list "Flag, dropdown, No flag" → list "No flag, radio button, selected, 1 of 12" → Blue: "Blue", flagColorId 3; `Delete` "No flag" (0); `Delete` with no flag says "No flag". Colonies screen: Dark Green (11), `Delete` → 0. Systems screen: Red (2), screenshot shows the red flag beside "Darlok Homeworld"; `Delete` → 0. Systems-scouted and colonize prompts: "Flag, dropdown, No flag, 2 of 2", Blue chosen, `Delete` "No flag".
- `Escape` from a dropdown list: "Actions, Flag, dropdown, No flag, 5 of 10" then "Delete: no flag"; galaxy setup "Rival Empires, Opponent 2, dropdown, random, 2 of 5" with its hints.
- Governor: map "Spending, Governor, toggle, checked" → `Enter` "unchecked" / "checked" (isGovernor confirmed); Colonies screen single colony and two colonies selected ("Governor, toggle, checked, 4 of 19" → "unchecked", both colonies false, then back).
- Yes/no settings: Rules page "Dynamic Difficulty, toggle, unchecked" — `Right` silent, `Enter` "checked" (dynamicDifficulty true), `Delete` "unchecked". Galaxy setup "Random number of rival empires, dropdown, One selection box" → Two selection boxes (randomNumAliens true, the two limit sliders appear) and back; "Species List, dropdown, Original" → All Species (showNewRaces true) and back; "Selectable, toggle, unchecked" `Enter` checked/unchecked, `Delete` ignored. Transfer Funds "Excess to Research, toggle, checked", hint "Delete: reset to default", `Left` silent.
- Custom species: `Left`/`Right` silent, `Enter` checked/unchecked.
- Galaxy preview: "Galaxy preview, Total Systems: 100, ...", "Minimum Empires Spacing, slider, 100% (5.7 ly)" → 101%, 102%, Shift 107%, `Delete` 100%; "Grid, toggle, unchecked" → checked → unchecked. Opponent slots "Opponent 1, dropdown, Silicoid, 1 of 5".
- Design screen: "Auto Scout, toggle, unchecked, governor on" → "checked, governor on", then "Auto Scout ships, slider, 1 ship, governor's count" → "2 ships, own count", Shift "7 ships", `Left` "6 ships"; "Governor's Scout Count, slider, 1"; toggled off (isAutoScout false). "Ship image, dropdown, 1 of 6" → "Image 4" chosen: "4 of 6".
- Sliders: "Build Limit, slider, None" → 1, 2, Shift 7, `Enter` None (hint "Enter: reset the limit. Shift+Left or Right: steps of 5"); "Take, slider, 100%"; "Reserve Tax, slider, 0%. No Taxes" → "1%. No Taxes"; "Bases, slider, 0"; fleet "Scout, slider, 2" → "1/2" → "2"; transports "Population, slider, 0" → 1, Shift 6; "Capital Max pct, slider, 50%" → 49%; research "Computers, slider, 17%" hint "Enter: lock or unlock", steps say only "18%, 0 RP".
- Research headers: "Computers, radio button, selected, 1 of 6, ..."; `Enter` on Construction "Construction open" (selectedTechCategory 1).
- Races: "Sakkra colour, dropdown, yellow" → game list "3: yellow, radio button, selected, 4 of 18" → blue (colorId 3), back to yellow. Intelligence (contact made through the game's Empire.makeContact): "Spy Orders, dropdown, Hide" → Espionage, Sabotage, Hide (missionName confirmed each time).
- Fleet actions: "Rallying, toggle, unchecked" → checked → unchecked.
- Dialog text field (options search box): "Search the options for, text field, blank", hint "Enter: OK. Escape: Cancel"; the search box "Search, text field", hint "Enter: edit".
- Colonies screen category tabs: "Ship, tab, 1 of 5", hint "Backslash: order or cancel the order", `Backslash` "Ship. ordered" / "Ship. no order".

Not reached live: Manage Spies dialog rows (the only contact was out of economic range, so the game lists no row), spy report tabs and sabotage targets (no spy event), combat prompt flag (no battle), Swing dialog radio buttons, hot seat PIN, Mass Transports cell.

## Slider fixes: Take, number settings, state order (2026-12-01)

Verified live (muted dev game, /speech, /eval):
- Take (Colonies screen, one colony and two selected; game screen colony panel, new): `Right` at 100% "100%" (govShipBuildSparePct stays 0; the game's wheel wraps it to 90 = 10%, PlanetsUI/EmpireSystemPanel.incrementGovBuildPct); `Left` "95%"; Shift "75%, 55%, 35%, 15%", then "10%" (spare 90), `Left` "10%"; `Home` "10%", `End` "100%"; `Enter` resets "100%" (spare 0).
- Spending sliders: map "Eco, slider, locked, 30%, Growth, Growth +2.5"; "Ind, slider, locked, 68%, ..."; Colonies screen "Ind, slider, locked, ordered, 68%. Need 75.7"; unlocked "Ind, slider, 68%. Need 75.7". `Backslash` once each: map "Ind: spending order on" / "off"; Colonies "68%. Need 75.7. ordered", "unlocked. no order" (an order lifts the lock in the game; locked/hasOrder confirmed).
- Colonies screen category tab `Backslash`: "Ind. ordered" / "Ind. no order", once each (hasOrder true/false on both colonies).
- Number settings: Rules page "Custom Difficulty, slider, 100%": `Enter` nothing (100%), Ctrl+Enter 120%, Ctrl+Backslash 100%, Ctrl+Shift+Enter 200%, Ctrl+Shift+Backslash 100%, `Backslash` 99%, `Right` 100%, Shift+Right 105%, `Delete` 100%. Search results: Custom Difficulty the same; "Capital Max, slider, 100000 BC" `Enter` nothing, Ctrl+Enter 101000, Ctrl+Backslash 100000. Sound volume hint "Enter: switch on or off. Backslash: next value. Shift+Backslash: previous value" (not operated: the game stays muted).


## Research tree choices, map Find, Colonies bases (2026-12-01)

The game's rule for changing research (TechCategory.researchStarted, AllocateTechUI.drawTechBox's allowSelect): a field's project can be switched only on the turn it was chosen (researchStarted, set by currentTech(t), cleared by allocateResearchBC at the next turn's research; or selectionTime == numberTurns). The prompt after a discovery says so: "This choice can be changed on the Technology screen before advancing to the next turn." A project chosen during the next turn's first phase (a tech learned between turns) is not switchable: the game draws no "Click to Research" box then.

Verified live (muted dev game, /speech, /eval, /screenshot):
- Tree named after the field: `Tab` "Weapons, Tier 2, Ion Cannon, 3296 RP, selected, ..."; `Shift+Tab` from the Research Points section the same; Find "Neutron" "1 match for Neutron. Weapons, Tier 2, Neutron Pellet Gun, 1700 RP, ...".
- Change allowed (Weapons, the turn Anti-Missile Rockets was chosen after a Gatling Laser breakthrough; researchStarted true): "Anti-Missile Rockets, 1200 RP, selected", "Neutron Pellet Gun, button, 1700 RP, 2 of 4", "Hyper-X Rockets, button, 2100 RP, 3 of 4", "Ion Cannon, button, 3300 RP, 4 of 4"; screenshot: the three with the yellow "Click to Research this Technology", Anti-Missile the yellow current card. `Enter` on Ion Cannon "Researching: Ion Cannon, 3300 RP" (currentTech ShipWeapon:3), Anti-Missile then a button; `Enter` on Ion Cannon "Ion Cannon: 3300 RP, selected".
- Change not allowed (next turn; and Computers after a tech learned between turns): "Hyper-X Rockets, 2100 RP" (text), `Enter` "Hyper-X Rockets: 2100 RP", currentTech unchanged; screenshot: no "Click to Research" boxes.
- More techs "all tiers": "Hand Lasers, unavailable", "Fusion Bomb, unavailable" (grey cards in the screenshot). `G` on a tech opens the info panel ("Current Tech related Info ..."), `Escape` back on the tech; no longer logs a helpFrame error.
- Colonies screen: "Bases, slider, 0"; `Right` "0, maximum desired 1"; `Left` "0".
- Map Find: "Nazin" "1 match for Nazin. Search results for Nazin, Systems. Nazin, here, 1 of 1"; "a" "104 matches", Alt+PgDn/PgUp step and wrap (3 of 3 to 1 of 3 on "nebula"), Ctrl+Shift+PgDn Fleets / Nebulae / Systems subcategories; moving the cursor keeps the scanner on the results (items re-sorted by distance, re-seated by key); "Darlok" the fleet; "zzz" now "Nothing matches zzz" with the scanner left where it was (it said "0 matches for zzz. Systems, yours. Nazin..."); a second search replaces the first; Ctrl+PgUp/PgDn leaves the results and ends the search.
- Galaxy setup Find: `Ctrl+Shift+F` gives "Find: type a name, then Enter" on every control of all three sections, in an open dropdown list and on the Setup options page, by /input and by a KeyEvent posted to the system queue (the real focus-manager path). Not reproduced.

## Range bands, cues, turn counter, key help order, main-menu console, nebula jumps (2026-12-01)

Muted dev game, Darlok start, turn 6 (ship range 3, reserve-fuel range 6, no allies).

- Range: arrowing west from the homeworld (0, 0) said "In Range" (0..-3), "In range with reserve fuel tanks. (-4, 0)", "Out of Range" at (-7, 0); east, "In range with reserve fuel tanks. (4, 0)" and back "In Range. (3, 0)"; Shift+C at (0, 0) "(0, 0). In Range", at (-8, 0) "(-8, 0). Out of Range". Cell centres are whole light years from the capital, so the boundaries are exactly shipRange 3 and scoutRange 6 (`/eval` Empire.shipRange()/scoutRange()). Screenshot at (-6, 0): the cursor square sits on the outer outline, the filled disc ending at 3. Allies' systems not exercised (no ally in this game).
- Cues: Tab from the toolbar round to the map, and Ctrl+Up / Ctrl+Down at the control buffer's first and last lines (7 presses, 7 cues) each logged "cue MenuClick/MisClick not played: game sound off or muted"; Shift+Tab without a wrap and steps between lines logged nothing. With sound on the clip goes through SoundManager.playAudioClip (not heard: the game stayed muted).
- Turn counter: main map navigation bar "Game ... Tech, Turn 6, button, 8 of 9, Next Turn"; Enter said "Year 36" and the screenshot drew "Year 36" above "Next Year"; Enter again "Turn 6". `/coverage` on the main map: 63 game areas, every one covered. The game draws the counter only on the main map (YearDisplaySprite in MainUI's controls; History has its own turn bar).
- F1: galaxy map, 79 rows, the glances and map keys first, the navigation and buffer keys, then the game's hotkeys from "Advisor: F1" on; research screen, 21 rows, the game's "1 to 6 ... Show free techs: F" last.
- Main menu: PageUp, PageDown, Shift/Ctrl/Alt/Ctrl+Shift with them all consumed by the mod; IDebugOptions.selectedShowVIPPanel() stayed false. The main menu's F1 list has no console row.
- Nebulae: Alt+Home on each of the three nebulae said "... Out of Range. Entering nebula. (-9, -11)" and Backspace "... In Range. Leaving nebula. (0, 0)"; screenshot: the cursor inside NGC 64. Before the fix the scanner sat at the nebula box's top-left corner, outside the nebula (reproduced without a reload).

## Range per object, nebula names, Take label, multi-flag controls (2026-12-01)

Muted dev game, Darlok, turn 6 (ship range 3, reserve range 6).

- Range per object: (0, -3), a white star 2.66 ly from Nazin (sv.inShipRange true), now "unexplored white star. (0, -3)" then Shift+C "(0, -3). In Range" (it said "In range with reserve fuel tanks"). (-3, -5), the orange star at 5.90 ly (inScoutRange only): Shift+C "In range with reserve fuel tanks"; Enter, screenshot: its panel "6.0 Light-Years, Reserve Fuel Tanks Required", the star drawn on the outer line.
- Nebulae: scanner "Nebulae, all. NGC 64 Nebula, 9 west, 11 south, 1 of 3", "NGC 8 Nebula", "NGC 45 Nebula" (the map draws "NGC 64"); Alt+Home "unexplored red star. Out of Range. Entering NGC 64 Nebula. (-9, -11)"; Shift+C "(-9, -11). Out of Range. In NGC 64 Nebula"; arrowing east "Leaving NGC 64 Nebula. (-2, -11)".
- Take: "Take: percentage for priority fleet construction and priority research, slider, 100%" in the map colony panel and the Colonies screen with Nazin's governor off ("Governor, toggle, unchecked").
- Flags, count 3 (IFlagOptions.flagColorCount set by /eval): action list "Flag 1, top left, dropdown, White", "Flag 2, top right, dropdown, No flag", "Flag 3, bottom right, dropdown, No flag", hint "Delete: clear all flags. Shift+Delete: Auto-Flag". Flag 3 → Blue, Flag 2 → White (repeat): SystemView "White,White,Blue"; map line "Flags: White, White, Blue"; screenshot: two white flags and a small blue one at bottom right in the panel. Delete: "All flags cleared" (None,None,None). Shift+Delete with Auto-Flag 1 = type, 3 = environment: "Flag: Green" (Green,None,None). Colonies screen Flag 2 → Aqua through the pane's Ctrl+click ("Green,Aqua,None"), Delete "All flags cleared", table column "No flag". Systems screen Flag 3 → Red through the Ctrl+Shift click ("White,None,Red"); screenshot: white flag with a small red one at bottom right. Glance on (0, -3) with flags 2 and 3 only: "unexplored white star, Flags: none, White, Blue".
- Scanner, count 3: "Flag 1", "Flag 2", "Flag 3", "Flag 1: Red", "Flag 1: Green", "Flag 2: White", "Flag 3: Red", "Flag 3: Blue", then round; count 1: "Flag", "Flag: White", "Flag: Red" (the system with only flags 2 and 3 not listed).
- Count 1: "Flag, dropdown, No flag", hint "Delete: no flag. Shift+Delete: Auto-Flag"; White chosen, Delete "No flag".

Not verified live: a cell holding only a fleet or transport (no ship in flight in this game); the scouting, colonizing and combat prompt flags with several flags (no prompt came up; they use the same per-flag modifiers through Modifiers.around / GameControls.withModifiers); Flag 4 (count 4).

## Mixed range bands, drawn flags only, Multiple flag (2026-12-01)

Muted dev game, Darlok, turn 7 (ship range 3, reserve range 6).

- Mixed bands: a scout sent from Nazin to the yellow star at (0, -5), its transit origin moved by /eval (ShipFleet.setXY) so that it sat at (42.40, 16.45), 3.05 ly from Nazin, in the cell of the white star at 2.66 ly (no natural case: ships move 1 ly a turn from a whole-ly start, so they land at 2.98 ly). Cell (0, -3): "unexplored white star, In Range. Darlok Fleet, 1 ship, In transit, to unexplored yellow star (0, -5), arrives in 4 turns, In range with reserve fuel tanks. On route: ... (0, -3)". Shift+C "(0, -3). In Range". Down to (0, -4) "... In range with reserve fuel tanks. (0, -4)", back up: the cell line as above, no extra crossing word. Screenshot: the star inside the filled disc, the fleet just past its edge. Origin restored afterwards.
- Drawn flags only, count 1: Nazin with flag 1 cleared and flag 2 Blue (/eval) read "Nazin, Darlok Homeworld, ..., selected" with no flag (it read "Flag: White" with flag 1 White). Game code: flagImage / mapFlagImage draw flags 1..selectedFlagColorCount() only.
- Multiple: Langwell and Cardolan colonized by /eval (Empire.colonize) to have three colonies; Colonies screen, all three selected (screenshot "3 Systems", "Aggregate Values"): "Flag, dropdown, Multiple" (Nazin White, the others none); Blue chosen: "Blue, on 3 colonies", SystemView Blue on all three. Again with Langwell and Cardolan Red and Nazin Blue: "Multiple", Blue chosen (the game's click cycles round) "Blue, on 3 colonies", all Blue. Delete: "No flag, on 3 colonies", all None.

Not verified live: Multiple with a flag count above 1 (same per-flag code); a mixed cell with a monster or transport.

## Paged prompts, design pickers on several (2026-12-01)

Muted dev game, Darlok, turn 7, colonies Nazin, Langwell, Cardolan.

- Scouted prompt, 3 systems (MainUI.showSystemsScouted from /eval, outside the turn): opening "Turn 7. Scientists Catalogue A New Star System. Our ships have scouted this system. Cardolan. Darlok World. Classification: Ocean Size: 65. 1 of 3", focus "Previous, button, 1 of 4". Next x4 (focus stayed on Next): "2 of 3. Our ships have scouted this system. Langwell. ...", "3 of 3. ... Nazin. Darlok Homeworld. ...", "1 of 3. ... Cardolan. ...", "2 of 3. ...". Previous: "1 of 3", again "3 of 3". The log buffer held each system's whole page once (Cardolan, Langwell, Nazin, "... 1 of 3" / "2 of 3" / "3 of 3"); `/log` "cue MenuClick not played: game sound off or muted" once on Next 3 to 1 and once on Previous 1 to 3, nothing on other steps. Screenshot on Nazin: "3 of 3" between Previous and Next, as read. Closing and showing it again in the same turn read the full page again (a new showing).
- Spending Adjustments, 3 colonies (MainUI.allocateSystems from /eval, a missile-base reason each): "Turn 7. Spending Adjustments. Notice 1 of 3. Cardolan has completed upgrading its missile bases. System spending allocations may be adjusted at this time"; Next: "Notice 2 of 3. Langwell ...", "Notice 3 of 3. Nazin ...", "Notice 1 of 3. Cardolan ..." with the wrap cue logged; the log buffer had the three pages once each.
- Colonies screen, all three selected: "Design, dropdown, Multiple"; Fighter chosen: "Fighter, on 3 colonies", every shipyard Fighter (/eval).
- Fleets screen, the three colonies box-selected ("3 Systems Selected"): "Design, dropdown, Multiple"; Bomber chosen: "Bomber, on 3 systems", every shipyard Bomber; screenshot: "Bomber" in the Select Systems picker.

Not verified live: the prompts from a real turn (set up by /eval with the game's own init); the cue heard (game muted); the game's own `N`/`P` keys (no cue: the cue follows the mod's buttons).
