# ROTP Access — plan for making Remnants of the Precursors (Fusion) fully screen-reader accessible

Status: plan, written 2026-11-29 for the next (autonomous) session. Game source: `../Rotp-Fusion`
(Java 17, Maven, Swing). All `src/...` cites below are relative to `../Rotp-Fusion/src/rotp/`.

## 0. Owner rulings (do not relitigate)

- `docs/keymap.md` is authoritative for every key. Where this plan names a key, keymap.md wins.
- Target game: **ROTP Fusion only** (this checkout, `../Rotp-Fusion`), not the original base game.

- Standalone javaagent mod in `../rotp-access` (confirmed). Toolchain install via winget approved (Temurin JDK 21, Maven, Gradle).
- The game's built-in VIP text console is **not used or supported**: the mod targets the normal GUI, which is fully playable on its own.
  The console's code is read only as a reference for which game calls work without the mouse. The mod claims PageUp/PageDown on the main menu,
  so the game's PageUp shortcut cannot switch the console on by accident.
- Keys: `docs/keymap.md` is APPROVED. Any new key, and any mod key that would override a game binding, needs the owner told first; all mod keys are rebindable (one table + capture flow in settings).

- Goal: every screen and mechanic, starting at the main menu. Excluded: map editor, debug options, test battle.
- Galaxy map + fleet orders follow **Civ-V-Access**: the map is always live (as if inspect mode were on),
  a cursor moves over it, an entity is selected on it, and **Tab examines the selected entity's contents**.
  Orders are given by putting the game into a target mode and choosing a target with the cursor.
  No ES2-style tree / star lanes: ROTP has no lanes (fleets fly straight to any star within fuel range of the nearest
  owned/allied colony: `ShipFleet.canSendTo` model/galaxy/ShipFleet.java:578, `SystemInfo.distances[]`).
- The map is **discretized ES2-style** (`../endless-space-2-access/ES2Access/ES2/UI/InspectGrid.cs`, `CellSkip.cs`):
  1x1 light-year cells; several objects in one cell are handled the Civ V way (glance lists them; picker on select).
- ES2's `docs/generic/` is the design rulebook (graph UI, scanner, buffers, input, tooltips, perf).
  snd-access is the infrastructure to reuse (Java).

## 1. Answers recorded from the planning session

**Q2 sparse map.** Coordinates are float light-years. Area ~= `adjust_density * N * sizeFactor` ly² (GalaxyRectangularShape.java:200-246),
i.e. ~11-27 ly² per star; minimum star spacing 1.9 ly x density factor (`sysBuffer`, GalaxyShape.java:84, IAdvOptions.java:112).
Default Small = 50 stars ≈ 24x24 ly; Medium 100 ≈ 35x35; Huge 500 ≈ 80x80; max 50,000 ≈ 1,100x1,100.
With 1-ly cells: **at most one star per cell** (cell diagonal 1.41 < 1.9), but ~93% of cells are empty, plus whatever lies
outside a non-rectangular shape. So it is less sparse than ES2, but arrowing cell by cell is still mostly silence → jump keys
(directional sweep), scanner and surveyor are essential, not optional. Starting fuel range is 3 ly (TechFuelRange.java:56-69),
which is ~3 cells — distance in cells == game distance, a strong reason for 1-ly cells.

**Q3 driving via HTTP.** Yes. Port snd-access's DevServer (JDK `com.sun.net.httpserver`, loopback :8771): `/eval` (JShell, game
runs fine on JDK 21), `/reload`, `/module`, `/speech`, `/log`, `/wait`, `/input`, `/screenshot`, `/gui`, `/typeinfo`, plus new
`/loadsave`, `/newgame`, `/quit`. Swing differences: run game-touching jobs on the EDT (`SwingUtilities.invokeLater/AndWait`
with timeout), synthesize `KeyEvent`s into the KeyboardFocusManager for `/input`, screenshot by painting the frame's root pane into a
`BufferedImage` (no GL caveats). The turn runs on a `NextTurnProcess` thread (GameSession.java:1412-1423) that blocks in
`waitUntilNextTurnCanProceed` for each prompt; `/wait` predicates are how tests wait for "turn finished" or "prompt X up".

**Q4 fork vs standalone.** Recommended: **standalone javaagent mod in its own repo (`../rotp-access`)**, compiled against the
jar built from `../Rotp-Fusion` (unobfuscated, and we have the source, which is better than SnD's decompile). Reasons:
(1) hot reload of the module without restarting the game, which is the inner loop of autonomous work, and a fork cannot have it without
building the same loader anyway; (2) upstream commits almost daily (2,442 commits), and a fork touching large UI files
(MainUI 1,559 lines, ShipBattleUI, DesignUI 4,440 lines) would be in constant merge conflict, whereas an agent breaks as compile errors
against the new jar; (3) players keep using stock Fusion releases: the Windows package is a launch4j EXE, which reads JVM
options from `<exe-name>.l4j.ini` → deploy adds `-javaagent:` there (VERIFY in phase 0). Upstream PRs are kept for real
bugs found along the way (e.g. RotPUI.java:370-372 sets `selectedPanel = setupGalaxyUI` while showing SetupRace).
**Confirmed by the owner.**

## 2. Architecture (clone snd-access's 5-module Gradle layout)

| Module | Reuse | ROTP changes |
|---|---|---|
| `contracts` (permanent) | as-is: Dispatcher, ModModule/HostServices, SpeechPipeline, TextFilter, SndLog/LineLog, Bridge | rename package `rotpa.contracts`; TextFilter rules for ROTP's text (HTML `<br>`, `&emsp;` from VIP strings, `[...]` none?) |
| `core` (reloadable, pure, tested) | as-is: graph, nav, buffers, input, loc, search, settings/Announcements, text, update | + new `core.map` package (below), + `core.combat` grid helpers |
| `host` (permanent fat agent) | SndAgent skeleton, ModuleLoader+BridgeLoader, PrismLib/Backend, DevServer, JShell bridge | new hooks (§2.2); drop HostWake; EDT pump |
| `module` (reloadable) | shape only (SndModule, Keys table, Input, DevDriver, watchers) | all ROTP screens |
| `devrepl` | as-is (JShellEvaluator) | none |

Copy, do not symlink; keep a `docs/reuse-provenance.md` naming the snd-access commit each file came from.

### 2.1 Runtime model
- **Pump:** a `javax.swing.Timer` (~30 ms, EDT) installed by the host calls `Dispatcher.frame()` (drain jobs → frame waits →
  `module.tick()`). ROTP has no render loop; RotPUI's own animation Timer (RotPUI.java:251) is an optional second source.
- **Screen identity:** each tick the module derives the active screen from game state: glass pane (`BasePanel.glassPane()`,
  RotPUI's `selectedPanel`/`currentPane`, `MainUI.overlay`, `SpriteDisplayPanel` current card). Poll-and-diff (ES2 ScreenManager), not hooks.
- **Input:** host installs a `KeyboardFocusManager` `KeyEventDispatcher` that forwards to the module; a key the mod's key
  table claims is consumed (returns true) so RotPUI.keyPressed (RotPUI.java:1061, the single game key path) never sees it;
  everything else falls through to the game. Watch: `HotSeatDesktop` also installs a dispatcher (ui/multiplayer/HotSeatDesktop.java:36,129);
  RotPUI grabs focus on every paint (RotPUI.java:350); real text fields (save name, colony name, design name, notes) must keep
  typing keys — the key table yields while a `JTextComponent` owns focus.
- **Threading rule:** model reads and all game actions happen on the EDT. Hooks fired on the NextTurnProcess thread
  (screen selections, notifications) only enqueue to the Dispatcher. Never block the turn thread.
- **Actions:** prefer the game's own handlers/model calls (e.g. `FleetPanel.sendFleet`, `Colony.allocation`,
  `TechCategory.allocation`, the overlay's `handleKeyPress` with the game's own hotkeys); synthesize a mouse click only where
  a control has no other path (log it). The VIP console code (ui/vipconsole/*) is the catalogue of which calls work headless.
- **Text:** game strings come from the game (`Base.text(key, ...)` / `LanguageManager`, labels in `lang/<lang>/labels.txt`);
  mod strings from `Loc` tables. Reuse the VIP formatters' *facts and calls*, not their HTML strings
  (`IVIPConsole.viewSystemInfo/viewFleetInfo/longEmpireInfo`, `VIPStarView`, `VIPEmpireView`, `VIPResearchView`, `VIPDesignView`).
- **Fog discipline:** every spoken fact passes the game's own visibility rule (`Empire.sv` / `SystemView` scouted,
  `isVisible` for fleets, spy-report age). Never say what the sighted UI would not show.

### 2.2 Hooks (Byte Buddy Advice → Dispatcher only; the no-leak invariant)
- `RotPUI.selectPanel`, `selectDialogPanel`, `BasePanel.enableGlassPane/disableGlassPane`, `MainUI.setOverlay`-equivalent setters → "screen changed" nudge.
- `GameSession.addAlert` / `GameAlert` creation → event log (map alerts).
- `RotPUI.processNotifications` / each `TurnNotification.notifyPlayer` → event log.
- `GameSession.nextTurn` start / turn completed (GameSession.java:1818) → "turn N" event + turn summary.
- Combat: `ShipCombatManager` action entry points and `CombatStack` damage/destroy/retreat → combat narration via
  before/after snapshot diff of all stacks (SnD `CombatChanges` principle: narrate the diff, not per-weapon cases).
- Ground battle: `Colony.singleCombatAgainstTransports` result → per-round narration.

### 2.3 Launch and deploy
- **Dev:** `run-dev.ps1` builds the game jar (`mvn -q package -Dmaven.javadoc.skip=true` in ../Rotp-Fusion, cached by source hash),
  copies it into `../rotp-access/devgame/` (config `Remnants.cfg` and saves live next to the jar, Rotp.jarPath() Rotp.java:285,
  so dev never touches the player's files), and launches `java -javaagent:host.jar -Drotpa.dev=1 -Drotpa.module=... -Xmx3g -jar rotp.jar arg1`.
  **Always pass an argument**: with no args the game relaunches itself with more memory (Rotp.java:112-113) and the agent
  would be lost. VERIFY restartWithMoreMemory.
- **Player:** `deploy.ps1` stages jars + prism.dll into `<game>\mods\rotp-access\` and writes/patches the launch4j `.l4j.ini`
  (backup kept); a `.cmd` launcher for jar users. Done in phase 10 and verified on the official EXE release (facts in CLAUDE.md
  "Player deploy and release"); the release zip installs with `rotp-access-install.cmd`. A GUI installer is a follow-up.

## 3. Complete coverage inventory

Every item gets: a screen class (or contributor), a graph declaration, events, the game's hotkeys live there listed in F1 help,
and a test walk. "VIP" = the VIP console already drives it (its code shows the headless calls).

### 3.1 Front end
1. Main menu — `ui/game/GameUI` (Continue, New, Load, Save, Settings, Restart, Exit, Manual, language, version check, window size). VIP partial.
2. Species setup — `SetupRaceUI` (species list, leader name, homeworld name, ship set, custom species → DNA workshop, help, next).
3. Custom species editor — `model/empires/species/DNAWorkshopUI` and `NameEditorUI`.
4. Galaxy setup — `SetupGalaxyUI` (shape + 4 shape options, size, difficulty, opponents count, per-opponent species/AI, AI, global abilities,
   preview (describe: counts and spread, not a picture), new races, tune / compact / classic option buttons, start; hot seat button).
5. Options framework — `BaseCompactOptionsUI`, `AbstractOptionsUI` (`AdvancedOptionsUI`, `MainOptionsUI`), all ~75 sub-UIs in
   `ui/options/AllSubUI.java:29-114`, `ListDialogUI` (JList), `StringDialogUI`, the search box. Built **once, generically, from IParam**
   (`getLabel/getGuiDisplay/getGuiDescription/getHelp/next/prev/toggle`, ui/util/IParam.java:65-152) → one widget per ParamX type
   (Boolean, Integer, Float, List, ListMultiple, String, SubUI, Title, Spacer, Tech, FlagColor, Directory, ...). Covers setup "tune",
   in-game settings, governor options-as-params, rules. Skip Debug/VIP params per ruling.
6. Load / Save — `LoadGameUI`, `SaveGameUI` (sortable list, name field, directories), restart picker `SelectRestartEmpireUI`.
7. Race intro — `RaceIntroUI` (story text → buffer).
8. Help overlays — `HelpUI` (help bubbles per screen: read as a list), `GuideUI` (hover guide → node details), `AdvisorPanel` / `MapOverlayAdvice`,
   hotkey lists (`*_HELP_HK` labels) — folded into F1 key help.
9. Error screens — `ErrorUI`, `ErrorDialogPanel`, memory-low / Java-32-bit / autosave-failed overlays.
10. Game over — `GameOverUI` (+ replay into HistoryUI).

### 3.2 Main map (MainUI) and its side panels
11. Galaxy map cursor (see §4) — stars, fleets in orbit/in transit, transports, monsters (incl. Orion Guardian), nebulae, range, flight paths, flags.
12. Map hotkeys of the game kept working via fall-through (`MapOverlayNone.handleKeyPress` ui/main/overlay/MapOverlayNone.java:70-375):
    F2/F3 colonies, F5/F6 shipbuilding colonies, F7/F8 threatened, F9/F10 own fleets, F11/F12 enemy fleets, Space/PgDn/PgUp idle fleets,
    flag cycling, N next turn, screen letters. The mod hooks their *result* (selection changed → cursor follows + glance).
13. Side panels (SpriteDisplayPanel cards, examined with Tab):
    - own colony `EmpireSystemPanel`: info pane, founded pane (name, flag), colony info (pop, factories, bases, shields; B/Shift+B),
      **spending pane** (5 sliders Ship/Def/Ind/Eco/Res with locks, governor toggle, eco/tech readouts), ship-build pane (design, limits, rally);
    - alien / explored / unexplored system panels; colony view `ColonyViewUI`;
    - `FleetPanel` (composition, per-design counts to send, speed, ETA, retreat/guard, hidden fleet);
    - `TransportDeploymentPanel` (Ctrl+T troops/population, Ctrl+A abandon);
    - `TransportPanel` (en route); `RallyPointPanel` (Ctrl+R; Alt+R all); `WarViewPanel` (W threats);
    - `GovernorFrame`/`GovernorOptionsPanel` (real Swing JFrame: check Access Bridge first; else graph it).
14. Turn flow — Next turn, "turn processing" progress, turn summary event, year display.
15. Map alerts — every `GameAlert` subclass (alliance breaking/weakening, bases/factories destroyed, invaders killed, spy report, tech stolen,
    trade matured, transports captured/killed/perished, trespassing): event log + dismiss.

### 3.3 Mid-turn prompts and reports (block the turn thread; each must be answerable and dismissable)
16. Ship combat prompt `MapOverlayShipCombatPrompt` (E tactical, A auto, S smart, R retreat all, W war, H/I info, F flag, harmless-colony toggles).
17. Tactical combat `ShipBattleUI` (§5). Battle results screen.
18. Colonize prompt `MapOverlayColonizePrompt` + naming `ColonizePlanetUI`.
19. Bombard prompt `MapOverlayBombardPrompt` (Y/N/S target, results page) and `MapOverlayBombardedNotice`.
20. Ground battle `GroundBattleUI` — cutscene: narrate rounds, troop counts, result; Space/Esc to skip.
21. Espionage mission `MapOverlayEspionageMission` (choose tech/category), spy report `MapOverlaySpies`.
22. Sabotage `SabotageUI` (target choice, animation, result; enemy sabotage report).
23. Tech discovered/traded/plundered/stolen/frame empire/reallocate — `DiscoverTechUI` (all modes).
24. Select new research `SelectNewTechUI` (tech list, who knows it).
25. Diplomatic messages `DiplomaticMessageUI` (remark, 1-6 replies, detail lines; model `ui/diplomacy/DiplomaticMessage` is clean text).
26. Galactic council `GalacticCouncilUI` (announce, voters, player vote, result, accept/reject ruling).
27. GNN news `GNNUI` (rankings, events, random events).
28. Ships constructed `MapOverlayShipsConstructed`; systems scouted `MapOverlaySystemsScouted`; allocate new colonies `MapOverlayAllocateSystems`.

### 3.4 Management screens
29. Planets list `PlanetsUI`: tabs Ecology/Industry/Budget/Military, sortable table (GraphSheet), single and multi-colony spending
    (`MultiColonySpendingPane`), quick-select groups, notes/name fields, tax rate, reserve, security/spy costs, `TransferReserveUI`.
30. Fleets screen `FleetUI`: filters (design, stargate, rally, transports, resources, has orders), mass panels (`FleetMassQueryPanel`,
    `FleetMassDeployPanel`, `SystemMassQueryPanel`, `SystemMassRallyPanel`, `SystemMassTransportPanel`, `SystemMassSpendingPanel`, `MassTransportsDialog`).
31. Systems screen `ui/map/SystemsUI` (Explore/Expand/Exploit/Exterminate tabs, `SystemInfoPanel` events/flags) — map-based: reuse §4 cursor with tab-specific glance.
32. Ship design `DesignUI`: 6 slots, hull size, engine, computer, armor, shield, ECM, maneuver, 4 weapons (type+count), 3 specials,
    the 8 `Design*SelectionUI` pickers, `ConfirmCreateUI` (name), `ConfirmScrapUI`, auto-design keys (A/B/E/F/G/H/I/M/P), auto-send options,
    and the derived stats (cost, space, speed, combat speed, attack/defence levels).
33. Races `RacesUI`: empire list + Status (charts → numbers table, opens HistoryUI), Diplomacy (relations, incidents, Audience → diplomacy menus,
    manage diplomats/spies, rename leader, abilities read-only DNA view, security tax), Intelligence (spies slider, max, mission Hide/Espionage/Sabotage,
    known techs), Military (designs seen, max bases, ship rename `RacesShipRenameUI`), `RacesSetColorUI`, `ManageDiplomatsUI`, `ManageSpiesUI`.
34. Player-initiated diplomacy: `DiplomacyMainMenu` (Treaties/Trade/Technology/Offer Aid/Threaten/Declare War/Goodbye) and every sub-menu in `ui/diplomacy/*`.
35. Research `AllocateTechUI`: 6 categories (`TechTree.NUM_CATEGORIES`), sliders + locks, equalize, current project + progress + ETA,
    category tree/"more" views, tech info, free tech.
36. History `HistoryUI` (turn replay: per-turn ownership/fleet summary, play/step).

### 3.5 Multiplayer (in scope; built last)
The game has hot seat and play by email (`../Rotp-Fusion/doc/multiplayer/hot-seat.md`, `play-by-email.md`). It has no network play.
Their panels are real Swing components (`ui/multiplayer/*`, styled by `HotSeatStyle`), read by the generic Swing walker.
37. Hot seat:
    - setup: the player editor in galaxy setup, "Use Hot Seat", `HotSeatSetupPanel`;
    - `HotSeatPrivacyPane`: "pass to <name>", Continue;
    - "Finish Player Turn";
    - `HotSeatDecisionPanels`: the game's screens for a decision, or a fallback list of legal choices;
    - `HotSeatReportsPanel`, `HotSeatReportReplay`, `HotSeatResultPanel`;
    - "Save checkpoint", and the restore-last-safe error screen.
    Battles auto-resolve in hot seat, so there is no tactical combat; the summary of auto-resolved battles is read.
38. Play by email: the PIN (choose or enter), `PlayByEmailSendPanel` (standing orders review, Send turn, "<name> is here"),
    `PlayByEmailFinishPanel`, the final-result file, and the different-build error.
Seat rules for the mod:
- Every readout, the scanner, the turn watcher and the fog checks use the **current seat's** empire.
- Map cursor, bookmarks, sweep state and the event log are kept per seat (the game already keeps a separate map position per seat).
- At every handoff the mod stops speech and switches to the next seat's buffers, so the next player can't hear or read the previous player's information.
  Each seat's buffers, bookmarks and map cursor are kept and restored when that seat's turn comes round again (see "Per-game mod state" below).
- **Mod on/off toggle (Ctrl+Shift+M, owner choice):** a key that switches the whole mod off and on. Off means it claims no keys (every key goes to the game),
  speaks nothing and draws nothing, except the toggle key itself, which says "ROTP Access off" / "on". In hot seat the state is per seat and restored at each handoff.
- The mod never announces anything during another player's seat.
- `HotSeatDesktop` installs its own key dispatcher (`HotSeatDesktop.java:36,129`); verify the order of the two dispatchers, and that the privacy cover blocks the mod's keys exactly as it blocks the game's.

### 3.6 Cross-cutting
- Event log buffer (turn events, alerts, notifications, combat lines) — ES2 event-narration + SnD `EventLog`.
- Review buffers (Ctrl+arrows), type-ahead, F1 key help, settings menu (Announcements parts), localization (follow game language).
- Global "where am I / what's selected" readouts: treasury/reserve, research status, turn/year, current selection.

## 4. Galaxy map design (Civ V model over ES2 grid)

Engine-free in `core.map`, unit-tested: `Grid` (cell of size s ly, half-open tiling; port InspectGrid.cs), `CellSkip` (signature skip),
`Compass` (port ES2 `CompassDirections.cs`: "3 east, 2 north", short form), `Scanner*` (port ES2 ScannerCursor/Table/Walk + Civ taxonomy),
`Surveyor` (Civ SurveyorCore). The module supplies a `MapSource` reading live game state.

- **Coordinates:** origin = player's homeworld cell; x east, y north (ROTP's y grows downward → north = -y). Shift+? key speaks coordinates.
- **Arrows:** move one cell; speak the cell's **glance**: star (name or "unexplored <colour> star", owner, colony pop, planet type if known),
  then fleets in orbit (own first: "your 3 fleets", "Alkari fleet 12 ships"), transports, monsters, objects in transit through the cell
  (with destination + ETA if known), nebula, flag. Empty cell: coordinates only (ES2 rule) — plus "edge of galaxy" at bounds.
  Range is spoken only on transitions: "out of range" once when the cursor leaves the empire's ship range, "in range" once when it
  re-enters (in targeting mode: the selected fleet's range). Travel turns are spoken only in targeting mode, on valid destinations.
- **Shift+arrows (directional sweep, see keymap.md):** repeated presses step through the objects of the first press's fan, anchored at its origin;
  first press: jump to the nearest object inside the 90° fan in that direction (ranked by distance, ties by angle),
  speaking the offset travelled and the glance. Not ES2's straight-line CellSkip: with stars at float positions, a straight row
  of 1-ly cells almost never passes through the next star. CellSkip's straight-line run skip is kept only for cell sizes > 1.
- **Cell size** +/- (1, 3, 5 ly...) — ES2 inspect zoom; contents summarised by category when s > 1.
- **Enter:** select the cell's entity (the game's own `mainUI().selectSystem/selectSprite`, MainUI.java:513-537, so the side panel follows);
  several entities → picker (Civ CursorActivate). Selection is spoken; camera recentres for sighted onlookers (`recenterMapOn`).
- **Tab:** examine the selection: focus moves into the side panel's graph (colony spending, fleet composition, etc.); Shift+Tab / Escape returns
  to the map with the cursor where it was. This is the ES2 "contributor" pattern: the side panel is part of the map screen, not a new screen.
- **Action lists:** a selected fleet / colony / system has an action list in its side panel (fleet: Move, ship counts, Retreat/Guard,
  Undeploy, Info; colony: Send transports, Abandon, Rally, Flag colour, Colony view). No standalone "move" key.
- **Targeting mode** (Civ UnitTargetMode, ES2 flow): choosing an action that needs a target moves focus to the map and asks
  "Select destination for <fleet>".
  Actor = selected fleet/colony, cursor = target. Space = preview (ETA, distance, nebula slowdown, range), Enter = commit through the game's
  own path (the same call a map click makes via `useClickedSprite` → FleetPanel), Escape = cancel. Valid targets only star systems.
  Scanner "valid destinations" category active while in target mode, sorted by travel turns.
- **Scanner** (Ctrl+PgUp/PgDn category, Shift+PgUp/PgDn subcategory, PgUp/PgDn item, Home jump, Backspace return, End repeat distance):
  Systems (yours, allied, unowned explored, unexplored, colonizable now, colonizable later, special/artifacts, Orion, then one subcategory
  per other empire — the per-empire subcategories always come last),
  Fleets (yours, yours idle, allied, enemy, monsters, in transit toward you), Transports, Threatened systems, Nebulae, Flagged, Valid destinations.
  Nearest-first from the cursor, rebuilt every press, re-seated by stable key.
- **Surveyor** (radius around cursor: default 10 ly, steps of 5, min 5, max 30): own/enemy fleets, systems by owner, colonizable, threats.
- **Bookmarks** (digits), jump to capital, jump to selection.
- **Visuals:** the map scrolls so the cursor cell is always on screen (only when it would leave the view), and an outline is drawn
  around the cursor cell (Advice at the end of `GalaxyMapPanel` painting → Dispatcher → module painter). Nothing else is highlighted: the scanner and targeting
  move the outline only when they move the cursor (owner ruling 2026-11-29).
- Same map component reused by FleetUI, SystemsUI and HistoryUI with screen-specific glance parts.

### 4.1 Implementation of jumps, scanner, surveyor
- `MapIndex` (module): entities = star systems, visible fleets, transports, monsters (and nebulae as areas), each with a stable key
  (system id; empire+fleet id; transport), kind, owner class, float position. Filtered by the player's fog at build time.
  Bucketed by cell. Rebuilt when a cheap game-state key changes (turn number, fleet/transport counts, selection, launch/redirect
  hooks), never per frame. 50,000 stars is fine for a per-keypress linear scan; the per-frame glance only reads one bucket.
- Fan jump, scanner and surveyor are pure functions in `core.map` over `List<MapEntity>` + cursor, unit-tested
  (direction fan, ordering, ties, bounds, empty results, re-seating by key after a rebuild).
- Scanner engine = port of ES2 `ScannerCursor`/`ScannerTable`/`ScannerWalk` (skip empty categories, wrap, first press announces
  without moving, nearest-first from the cursor; in target mode, by travel turns from the actor). ROTP taxonomy in the module.
- Surveyor = Euclidean circle query around the cursor, results as counts plus nearest items with offsets.
- Offsets via the port of ES2 `CompassDirections` ("3 east, 2 north"), plus straight-line ly, plus travel turns when a fleet is selected.

## 4.2 Localization
- Game text: always through the game's own `text(key, ...)` / labels, so it follows the game language (22 language folders in `lang/`).
- Mod text: `Loc` tables `locale/<game language dir>/ui.json`, English source; the language is followed live
  (`LanguageManager.selectedLanguageDir()`, polled). Each string is a whole phrase with placeholders; plurals via a port of ES2 `PluralRules`.
- Ship English first; other locales fall back to English per key; a locale lint test checks placeholders and keys.
- Owner ruling: ship English only, with the infrastructure complete, so adding a language is just adding its `ui.json`
  (no code change, no registration): lookup by the game's language directory, per-key English fallback, plural rules for
  every game language present from the start, lint test run over any locale file that exists.

## 5. Tactical combat design (ShipBattleUI)

- Grid 10x8 (`ShipCombatManager.maxX=9,maxY=7`), asteroids, planet stack, stacks with count/hp/shields, missiles as stacks.
- Arrows move a combat cursor (game already has a hovered-cell cursor; drive that so sighted onlookers see it). Glance: occupant
  (side, design, count, hp), asteroid, and for the active stack's options: "can move, 2 squares" / "in range of beam laser".
- On each player stack's turn: announce stack, moves left, weapons ready; F-key/glance of enemy initiative order.
- **Actions** computed from the model, not paint (paint builds `shipActionButtons`, ShipBattleUI.java:592-650 — mirror its rules:
  `canTacticallyMoveTo`, `canTeleportTo`, weapon range/ammo/already-fired reasons). Enter = default (move here / fire all);
  Tab = action menu for the cursor target (Done, Move, Teleport, Retreat, Fire All, each weapon, each special) — Civ Tab menu.
- Narration: after every action and every AI stack turn, the snapshot diff of all stacks (destroyed, damage, retreat, missiles launched/impact).
  AI turns run on the EDT with `paintImmediately`/sleep (ShipCombatManager.java:438-462): speech queued, not interrupting.
- Game keys kept: A play/pause, N next, R retreat stack, E/Esc finish, auto-resolve / retreat all boxes.
- Results screen read as a buffer.

## 6. Phases (each ends with a dev-server walk proving it, and a commit)

0. **Toolchain + skeleton.** Install Temurin JDK 21, Maven, Gradle (winget; approved by the owner). Build ROTP jar. Create repo, copy snd-access modules,
   rename packages, EDT pump, key dispatcher, Prism speech "ROTP Access loaded", dev server up, `/eval` reaches `rotp.ui.RotPUI.instance()`,
   `/input`, `/screenshot`, `/reload` with leak canary. Verify l4j.ini deploy and the relaunch-with-memory behaviour.
1. **Front end:** main menu, generic IParam options engine (covers ~75 sub-UIs at once), species setup, galaxy setup, load/save, race intro,
   error screens. Exit criterion: start a new game and load a save by keyboard alone.
2. **Map core:** grid cursor, glance, skip, coordinates, selection + side panels examine (own colony spending, system info, fleet panel read),
   next turn + turn events + alerts, scanner, game hotkey fall-through with follow.
3. **Orders:** target mode for fleets (incl. subfleet counts), transports, rally, retreat; colonize/bombard/scouted/ships-built/allocate prompts;
   ground battle narration.
4. **Research + design:** AllocateTechUI, SelectNewTechUI, DiscoverTechUI (all modes), DesignUI + selectors + create/scrap.
5. **Combat:** combat prompt, tactical battle, results.
6. **Empire management:** PlanetsUI (table + multi-spending + reserve), FleetUI + mass panels, SystemsUI.
7. **Diplomacy & espionage:** RacesUI all tabs + sub-dialogs, diplomacy menus, incoming messages, council, GNN, espionage, sabotage, spy reports.
8. **Remaining:** HistoryUI, GameOverUI, help/advisor/guide, DNA workshop, governor frame, colony view, set colour/rename.
9. **Multiplayer:** hot seat, play by email.
10. **Polish:** settings menu, localization, installer/deploy, player docs, full regression walk, perf check (a build must stay < 1 ms).

## 6.4 Mod settings screen (owner request: visible, inside the game's own options)
- The mod's settings are a ROTP options page built from the game's own `IParam`/`ParamSubUI` classes (ParamBoolean/ParamList/ParamInteger subclasses).
  The game draws it like any other option page, so it is visible on screen. The mod's generic IParam reader (needed anyway for the ~75 game pages) reads it.
- Reached from the game's Settings on the main menu and the in-game options, through an entry added by a hook (e.g. registering the page in `AllSubUI`). It has no hotkey (owner ruling).
- Values persist to the mod's own `settings.json`, not the game's option files: the Param subclasses override load and save.
- Announcement-part ordering and key rebinding (capture a chord, reject conflicts) need custom Param types or a small mod-drawn page in the same style.
- To verify first: that a page can be added without patching the game's source, and how the game persists Params.

## 6.3 Narration and change detection
**What the game announces itself** (`ui/notifications/*`), each spoken and logged:
- prompts: combat, colonize, bombard, espionage, sabotage, research choice, council, diplomacy;
- reports: tech discovered, traded, plundered or stolen; ships constructed; systems scouted; new colonies to allocate; spy reports; GNN news and random events;
- map alerts: trespassing, transports captured, killed or perished, bases or factories destroyed, invaders killed, alliance breaking or weakening, trade treaty matured, tech stolen.

**What the game does NOT announce**, so the mod's turn watcher must (an ES2/Civ V style diff of a snapshot taken at the end of the player's turn against the state when control returns):
- enemy or monster fleets newly seen, or newly heading for your systems, with their ETA (the game only draws them and offers F7/F8 cycling);
- your fleets that arrived or became idle;
- systems that changed owner, or were colonized by others, where visible;
- systems that entered or left your ship range because of a range tech or a new colony;
- colonies newly under threat, or no longer under threat.

The watcher's output is one turn summary event ("Turn 42. 3 events: ..."), with every item also kept as its own line in the log buffer. Each category can be switched on and off in the mod settings.

**Narration of actions**: every action the player takes is confirmed with its result, read back from the game after it applies, never assumed:
- fleet sent ("Scout fleet to Rigel, arrives in 3 turns"), redirected, retreated;
- transports launched, rally point set, slider changed (the new value plus the game's result text), design created, tech chosen, treaty signed, and so on.

In combat, the player's own actions and every AI stack's actions (moves, shots, missile launches and impacts, planet fire, retreats, ships destroyed) are narrated from the before/after snapshot diff of all stacks. AI turns are queued, never interrupting.

## 6.33 Map alerts (the game's only notification list)
- The game queues `GameAlert`s (`GameSession.alerts`, `currentAlert()`, `numAlerts()`, `dismissAlert()` GameSession.java:465-508). It shows only the current one, in a box on the map.
- In the game, a left click dismisses the alert and the next one appears. A right click moves the map to the alert's system (`GameAlert.sysId()`), or opens the spy report for a `SpyReportAlert` (AlertDismissSprite.java:72-90).
- Turn notifications (`TurnNotification`) are not a list: each opens its own screen or prompt automatically during turn processing, one after another.
- Mod: an "Alerts" stop on the main screen lists every queued alert (not just the current one), with a count. Alerts get no action list (owner ruling): they follow the game's mouse buttons through the click keys. Enter = left click = dismiss. Backslash = right click = show on map, which moves the mod cursor too (for a spy report alert, it opens the report). The usage hint says so. A new alert is spoken when it arrives and goes into the log.

## 6.34 Which things have an action list (reached with Tab from the selection)
Rule: an **entity you select** (on the map or in combat) gets an action list holding every action the game offers on it, including those the game only offers as a key, a right click or a modifier click. Plain on-screen buttons stay plain buttons in their screen's sections. Alerts get none (owner ruling).
- **Your colony:** Send transports (targeting), Abandon colony, Set rally point (targeting), Stop rally, Move all rally points from here to... (targeting; the game's right click on a second star, or Alt+R), Flag colour (next, previous, reset), Colony view, War view for this system.
- **Another empire's or an unowned system:** Flag colour (next, previous, reset), War view where relevant, Spy report for that empire (if any).
- **Your fleet** (in orbit or in transit): Move / redirect (targeting; ship counts chosen in the panel first, with Select all), Cancel order, Set rally, Auto-retreat toggle, Retreat (when the game allows it), Undeploy (if any).
- **Your transports in transit:** Redirect (if the game allows it), Cancel, Surrender (the game's transport panel buttons).
- **Your active combat stack:** Move, Teleport, Fire all, each weapon, each special device, Retreat, Done.
- **Enemy fleets, monsters, enemy combat stacks:** no actions; their details are in the review buffer.
**Only actions valid at that moment are listed** (owner ruling). The list is rebuilt from the game's own checks every time it is read, so it changes as soon as the game state does. Examples of those checks: `canSendTo`/`canSend`, retreat allowed this turn, transports needing enough population, rally only where the game permits it, redirect only with the game's in-transit rules. Focus stays on the same action if it is still valid, and otherwise moves to its neighbour. An action is never shown and then refused.
Exact labels and availability come from the game's panels (FleetPanel `MAIN_FLEET_*`, EmpireSystemPanel `MAIN_COLONY_*`, TransportPanel `MAIN_TRANSPORT_*`), to be verified in phase 2.

## 6.35 Readouts with orderable parts (snd-access Announcements model)
Every readout declares its parts once. The player can switch any part off and reorder the parts in the settings page; a global switch per fact applies everywhere. The readouts:
- **control focus line:** name, value, role, state (locked, selected, disabled), "n of m" position;
- **map cell glance:** star name, owner, colony population, planet type and environment, minerals or specials, flag, fleets in orbit, objects in transit, nebula, coordinates;
- **fleet:** owner, ship count, designs, destination, ETA;
- **colony:** population, factories, bases, spending summary;
- **scanner item:** name, distance, direction, subcategory;
- **sweep step:** "n of m", offset, glance;
- **combat cell and stack:** side, design, count, HP, shields, weapons ready;
- **event lines:** per event type, whether it is spoken and whether it is kept in the log.

## 6.45 Per-game mod state (single player, hot seat and play by email alike)
- Each **player** (empire) has its own event log and turn summaries, bookmarks, last map cursor position and mod on/off state. Single player is the same model with one player.
- It is saved in a mod sidecar file next to every save, including autosaves and the game's recent save (`<save name>.rotpa.json`), and loaded with that save. So after a reload a player can still review the previous turns' log and use their bookmarks. Writing happens when the game saves, through a hook on the game's save path.
- Sidecars whose save is gone (the game's backup rotation recycles old backups; saves deleted by hand) go to the recycle bin after the next save, through the game's own MoveToTrash.
- Hot-seat saves are written by `HotSeatPersistence.save`, which ends in `writeSessionAtomically` (`GameSession.writeHotSeatEnvelope`), so they get sidecars through the same hook; hot-seat loads (Load Game and the restore of the last safe checkpoint) come through `GameSession.restoreHotSeatEnvelope`, hooked in phase 9.
- Play by email: the sidecar stays on each player's own computer, keyed by match ID and seat, and is never put in the turn file.
- The log kept in the sidecar is capped (e.g. the last 20 turns) so it can't grow without limit.
- Global preferences (key bindings, announcement parts, verbosity) stay in `settings.json` and are shared by all players.

## 6.5 Modals
Every modal is a screen on the mod's screen stack. Focus moves into it, its title and content are announced, and Escape closes one layer.
The modals are:
- glass panes (help, guide, options, design pickers, create/scrap confirm, transfer reserve, manage diplomats/spies, rename, set colour, restart picker, race intro, history, error);
- dialog cards (diplomacy, new tech, discover tech, colony naming, colony view, ground battle, GNN, council);
- map overlays (prompts, notices, reports, advice, warnings);
- the current map alert with its dismiss button;
- real windows (`ListDialogUI`/`StringDialogUI` JDialogs, `JOptionPane` boxes, `GovernorFrame`, DNA workshop), read by a generic Swing-component walker.

## 6.6 Coverage risks (none blocks full coverage; all game logic is readable Java)
- Data drawn only as graphics: race status charts and history become number tables; galaxy preview becomes the shape, size and spread parameters; planet and ship images, flag and empire colours become their names.
- Hover-only info (fleet info under the mouse, tech details, weapon "why not" reasons): computed from the model for the focused node, into its buffer.
- Mouse-only gestures (right-click rally change, FleetUI drag-select, mouse wheel quantities, right-click "skip animation"): actions and controls in the mod.
- Combat action availability is computed in paint: reimplement from the model and assert parity in dev.
- Spending result texts ("+3 factories", "clean") are produced in paint code: find and call the same methods.
- Animated cutscenes (ground battle, sabotage, colonization): narrate from the model, and keep skip working.

## 7. Known traps

- The turn thread mutates Swing directly (RotPUI select* from NextTurnProcess): never speak/build from hooks; poll on the EDT.
- Prompts block the turn thread with a 200 ms sleep-poll; a mod bug that leaves a prompt unanswerable freezes the game — every blocking screen
  needs a tested way out.
- Combat action availability is computed in paint; reimplement from the model and cross-check against paint in a dev assertion.
- RotPUI requests focus on every paint; mod-owned focusable components would fight it — keep the mod's UI virtual (graph), not Swing.
- Game hotkeys are dense (MapOverlayNone, ShipBattleUI 1883-1988, PlanetsUI 818-990). The mod's own keys must be chosen to avoid them,
  or deliberately shadow them with the same meaning; keep a conflict table in the key table's tests.
- Game text is partly HTML (VIP strings use `<br>`) — TextFilter.
- Map at 50,000 stars: scanner and glance must use spatial indexing (bucket stars by cell once per turn), never an all-systems scan per keypress.
