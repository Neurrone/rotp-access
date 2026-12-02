# Owner decisions (planning session, 2026-11-29)

These are settled: don't ask about them again. `plan.md` holds the design detail and `keymap.md` (approved) the keys.

## Scope and architecture
- Target **ROTP Fusion** (`../Rotp-Fusion`) only, not the original base game.
- A standalone javaagent mod in this repo, not a fork, copying the module layout of `../snd-access`.
- Toolchain: Temurin JDK 21, Maven and Gradle. The owner may install them with Chocolatey from an elevated shell. Package names verified 2026-11-29: `Temurin21` (21.0.13.1, the full JDK; `Temurin21jre` is the JRE only), `maven` (3.10.2), `gradle` (9.9.1). Command: `choco install Temurin21 -y --params="/ADDLOCAL=FeatureMain,FeatureEnvironment,FeatureJarFileRunWith,FeatureJavaHome"`, then `choco install maven gradle -y`, then a new terminal. Otherwise winget is approved. Check with `java -version`, `mvn -v` and `gradle -v` before installing anything.
- Dev and test launches run with the mod's speech muted (snd-access's `SND_NO_SPEECH`-style switch). The `/speech` tap still records everything that would have been spoken.
- The game's built-in VIP text console is skipped entirely. The mod targets the normal GUI.
- Every screen and mechanic is covered, including hot seat and play by email. Excluded: map editor, debug options, test battle. The game has no network multiplayer.
- Localization: ship English only, with the infrastructure complete, so adding a language means adding only its translation file.

## Map
- The map follows the Civ-V-Access model. It is always live with a cursor, Enter selects, Tab examines the selection (side panel plus action list), and targeting mode is used for orders. There are no star lanes in ROTP.
- 1x1 light-year cells, ES2-style. When a cell holds several objects, its glance lists them and Enter opens a picker.
- Coordinate origin (0, 0) is the player's original homeworld (`Empire.homeSysId`, which is final).
- **Shift+arrows are a "sweep"** (keep that word):
  - The fan is anchored at the first press's cell.
  - Pressing the same arrow again moves to the next item; the opposite arrow goes back.
  - Start and end of a sweep are announced.
  - At the last item, pressing again stays put and speaks exactly what a step speaks ("7 of 7" and the glance); the same at the first item with the opposite arrow ("1 of 7"). No special wording for either end (ruled 2026-11-29, replacing "starts a new sweep from there": an unlimited fan's last item is already the farthest, so a new fan from it finds nothing).
  - Wording (owner, 2026-11-29): a start says the fan's span and the start point, then the count: "Entities northwest up to northeast of Sol, 7 entities" (north: northwest up to northeast; east: northeast up to southeast; south: southeast up to southwest; west: southwest up to northwest). The start point is the named system in the start cell, else the start cell's coordinates. An empty fan says "0 entities northwest up to northeast of Sol" and the cursor does not move. Steps say "2 of 7" and the glance.
  - An empty fan doesn't move the cursor and says "0 entities <span> of <start point>" (see the wording below).
- Scanner: the per-other-empire system subcategories come last.
- Surveyor radius: default 10 ly, steps of 5, from 5 to 30.
- Range is spoken only on transitions ("out of range", "in range"). Travel turns are spoken only in targeting mode.
- While targeting, the map's (or the combat grid's) label becomes the instruction, e.g. "Select destination for <fleet>". The same applies to combat weapon and move targeting.
- Visuals: the map scrolls to keep the cursor cell on screen, and an outline is drawn on the cursor cell. When focus moves onto a control, the game's hover is mirrored with a synthetic mouse-move, but not on the map: moving the map cursor (or the cell picker's choices) never hovers what it is on, so the side panel changes only on Enter (selecting), on the main map, the Systems screen and the Fleets screen (owner, 2026-11-30). Exception, also the owner's ruling (2026-11-30): while targeting an order, the cursor keeps hovering the star under it, which is the game's own preview of the order (route and ETA).

## Actions and controls
- Every action of every selectable entity is in its action list, with no exception, including actions the game only offers as a hotkey, right-click or modifier-click.
- Action lists show only the actions valid at that moment.
- Entities with action lists: your colony, other systems, your fleet, your transports, your active combat stack. Alerts have none.
- Every on-screen control is reachable and usable without the game's hotkeys.
- The mod's settings are a page in the game's own options screens, with no hotkey.

## Keys
- `keymap.md` is approved.
- Each mod key works only in its own context; elsewhere the key passes through to the game.
- **Tell the owner before any mod key overrides a game binding**, including keys the owner suggested.
- Mouse buttons: Enter = left, Delete = middle, Backslash = right, everywhere. Modifiers are forwarded.
- All keys are rebindable.
- There is no event-log hotkey; the log is a review buffer.
- Ctrl+Shift+M toggles the whole mod on and off (per player in hot seat).

## Per-game state
- Each player has their own event log, turn summaries, bookmarks, map cursor and on/off state. This applies in single player too.
- That state is saved in a sidecar file next to every save and restored on load. In play by email it stays on each player's machine.

## Key overrides (ruled 2026-11-29, after the phase-0 audit in `chord-conflicts.md`)
- **Tab** on the map examines the selection, overriding the game's fleet/transport/rally destination cycling (the scanner's "valid destinations" replaces it). **Space** while targeting previews, overriding "next idle fleet" there (PgDn/PgUp still do it).
- **Ctrl+Shift+F** (Find) and **Alt+Home** (scanner: move to item) are the mod's, overriding the game's flag colour backwards and auto flag colour on all systems. Both flag actions are in the system action lists.
- **Bookmark digits** (Shift/Ctrl/Alt+digit) are the mod's on the galaxy, Fleets and Systems maps, overriding the reverse and same-colour flag loops (Shift/Ctrl+7/8). On the **History** screen the digits stay the game's (replay pace).
- **Ctrl+Left/Right** are the buffer keys everywhere, overriding the Load/Save list-width keys.
- No approval needed, because the mod avoids the clash: Plus/Minus and / bind the main-row keys only (numpad +, -, / and 9 stay the game's flag loops); mod chords match modifiers exactly (Alt+- stays "full galaxy view"); surveyor keys are not live in the map prompts; Escape on the map passes to the game when the mod has nothing to close; bare Shift, Ctrl and Alt are never consumed; a claimed chord's press, typed and release events are all consumed together.

## Glances (ruled 2026-11-29)
- Readouts say what the game shows on screen; nothing derived that a sighted player cannot see. The research glance (Ctrl+.) gives each field's share, project and "RP Remaining" as the map's research widget does, with no turns-left estimate (this overrides keymap.md's "turns left").
- The turn glance (Ctrl+K) says both turn and year, although the game's display shows one at a time (a click toggles it).

## Races Status charts (ruled 2026-11-29)
- Each chart is read as a full table, one row per turn, nothing summarised.

## Tactical combat (ruled 2026-11-29)
- Each combat round is announced as just "Turn <n>" (the game's round counter, from 1), and that line is the round boundary in the Combat buffer. The battle's opening reads "Battle at <system>, Turn 1", then the acting stack.
- When one of the player's stacks' turn starts, the grid cursor moves to it and its cell is read (again, if the cursor was already there). The acting stack's readout starts with "Acting" and includes its moves and weapons left. There is no separate "Your turn" sentence. Ctrl+/ still jumps there at any time.
- The scanner works in combat (your ships, enemy, missiles, planet).
- Narration names every stack by the square it stood on when the action began ("Silicoid Marble at (2, 4): moved to (1, 4)"), so a move says where it came from and two stacks of one design stay apart.
- Previews say only what the game draws: no hit chance.

## Positions (ruled 2026-11-29)
- A position is said as coordinates "(x, y)": on the galaxy map x east and y north of the player's original homeworld (0, 0); on the combat grid x from 0 at the left and y from 0 at the bottom. Directions between two points stay as offsets ("4 east, 1 north").

## Advisor (ruled 2026-11-29)
- The mod's F1 shadows the game's F1, which opens the on-demand advisor on the map, design and planets screens while the game's "show advisor" option is on. The advisor is reached from an "Advisor" row in the F1 key help on those screens (Enter sends F1 to the game). With the option off, the game's own Ctrl+F1 opens it, unchanged.

## Hot seat (ruled 2026-11-29)
- While the hand-off privacy cover is up, the mod uses its own neutral state, always on, so the next player always hears the hand-off ("Pass the computer to <name>"). Each seat's own on/off returns when that seat's turn starts.
- The reports panel at a seat's turn start is read on the panel only; its lines are not added to the seat's event log.

## Settings, cache, screen reader (ruled 2026-11-29)
- The ROTP Access settings button is on the game's top-level settings pages (the main menu's Settings and the in-game "Game Rules and Settings"), right after "User Interface", added through host hooks on the methods that build those lists. In a hot-seat match it is at the end of the game's display stand-in page.
- No cache of game state, map index included: systems and nebulae are re-read with everything else on each call.
- Every key stays rebindable, and "Reset to defaults" (the Keys page) needs no confirmation.
- The Java Access Bridge is kept out of the game's process (the agent sets javax.accessibility.assistive_technologies empty before AWT starts), so the screen reader does not announce the game's own Swing focus changes ("panel"). -Drotpa.accessBridge=on keeps it.

## Tooltips (ruled 2026-11-29)
- One setting, "Read tooltips automatically" (on at first): a control's tooltip is read after its readout when focus lands on it, never repeating what the readout said; it is always in the UI buffer. There is no short/long distinction (ROTP has none). For an option, its one-line description is part of its readout and its full guide is its tooltip.
- The review buffer for the focused control is called the UI buffer.
- On landing the order is: the readout, then the tooltip (when "Read tooltips automatically" is on), then the usage hint (when "Read usage hints automatically" is on). The UI buffer has the same order, with one line per usage hint.

## Sweep fans, map highlight, game release (ruled 2026-11-29)
- Sweep fans are half-open: each keeps its counter-clockwise diagonal and leaves the clockwise one to the next fan (north: from exactly northwest up to but not including exactly northeast), so no thing is in two fans. Spoken "Entities northwest up to northeast of Sol, 7 entities".
- The map highlights only the cursor cell. The scanner has no highlight of its own: Alt+Home moves the cursor (and the outline) as a normal move, and Backspace moves it back. Targeting is a mode of the same map cursor.
- Each mod release is tested with one Fusion release (gradle.properties `testedGame`), named in the player docs' installation page and the release notes; players are told to use it. At startup, another game release is announced once (after the first screen's readout, kept in the log buffer) and logged.
- No key for the game's Ctrl x20 step on the governor's auto counts.
- The ROTP Access button is the first entry of the game's settings pages (main menu Settings, in-game options, the hot-seat display page) (2026-11-29).
- Usage hints describe a control's other clicks only, never the arrows (2026-11-29). Left/Right step a control only where the game has a wheel step or drawn previous/next arrows for it; choices the game draws separately (the species screen's colour squares, the main menu's languages) are separate choices, each clicked as the mouse does.
- Map cells always end with their coordinates, "(x, y)", on the galaxy and History maps; an empty cell says only them (owner, 2026-11-29; replaces the plan's ES2 rule of coordinates on empty cells only); the combat grid's squares too (owner, 2026-12-02).
- Shift+Tab is the previous section everywhere, also in the map's panels; Escape alone goes back to the map cursor (owner, 2026-11-29).
- Slider buffers never hold the On-demand Advisor's text (upcomingResult()[1]): the game shows it only while the advisor is on, and AdvisorWatch speaks it then.
- The species screen's empire colour and the main menu's language are dropdowns (module game/Dropdown) (owner, 2026-11-29).
- Dropdowns work the same everywhere (owner, 2026-12-01; replaces "Enter or Right opens, Escape or Left closes"): Enter opens the list on the current choice, Enter on a choice picks it and closes the list, Escape closes it unchanged, Left and Right do nothing (closed or open), and no "collapsed"/"expanded" is said. The open list is a screen of its own over the dropdown's (as the game's list dialogs are): named by the dropdown, its choices radio buttons with the current one selected; closing it returns to the dropdown, saying the new value after a choice or reading the dropdown again after Escape (module screens/DropdownScreen). Where the game has a list of its own it is that list: a list setting's list dialog (its Ctrl+click), the setup AI slot's AI list, the Design screen's part pickers, a Swing combo box's popup. Where the game only cycles (ship designs, the setup species slots) the mod lists what the cycle reaches and choosing steps the game's own click until it is current. The game's other clicks (Delete for the default, Shift+Enter, Ctrl+Delete) stay where they were.
- A fleet's, transport's or monster's destination is said only where the game shows it (your own; another empire's only while Empire.knowETA), named as its cell is ("unexplored blue star", a known name) with its coordinates: "to unexplored blue star (2, 2), arrives in 3 turns"; order confirmations name it the same way. Where the game cannot show it, its red line "Scanners cannot determine destination" is read (owner, 2026-11-29).
- Enter on a cell with several things opens the picker without a "Select which" prompt; its first choice is the announcement, as in Civ V Access (owner, 2026-11-29).
- Shift+PageUp/PageDown stay the game's (previous/next auto-but-idle fleet); scanner subcategories stay on Ctrl+Shift+PageUp/PageDown (owner, 2026-11-29).
- Research screen (AllocateTechUI), owner's model 2026-11-29: the six field bars are one section, Enter opens a field (one open at a time); the open field's tree is a grid, Left/Right between tier columns ("Free", "Tier 1", ...) whose heading is said on entering, Up/Down through a column's cards, an unavailable tier's column holding its "Not Available Yet." text; the right panel is one "Research Points" section with its "Empire Tech Spending" and "Allocate Research Points" groups, headings and notes read on entering; a tech's info panel is read only after Backslash (the right click that makes the game draw it), while the game shows it.
- Research screen: G, H and I on a tech open the game's info panel for that tech, like Backslash (owner-approved override of the game's G/H/I, which follow the system pointer) (2026-11-29).
- The map is not read while a turn is being processed (the map shown between a prompt and a battle is a transition); the cursor's cell is read once the turn is done (owner, 2026-11-29).
- The box beside the hovered stack on the player's combat turn is read as its tooltip on every landing (owner, 2026-11-29).
- The Take slider (the build limit's Alt mode), the Fleets screen's mod instructions (for now) and colour meanings read as words are kept (owner, 2026-11-29).
- Colour meanings read as words also cover: a colony table row number drawn for a system with an event ("3, event"), and the green default-design icon ("Design: Scout, default design" on the colony panels; "default design" on the Races military rows) (owner, 2026-11-29).
- Tech news buttons are read with the key digit the game draws on them ("2, +25%"); the digits work as the game's hotkeys. The turn banner stays as is: "Turn processing" at the start, the turn summary at the end (owner, 2026-11-29).
- "???" opponent slots in galaxy setup are read as "random" (owner, 2026-11-29).
- An empty list the game draws empty is read as "None" everywhere (owner, 2026-11-29).
- Escape on an open guide popup in the DNA workshop closes it and says "Guide closed" (owner, 2026-11-29).
- Another empire's fleet always says its relation (Ally / Enemy), in orbit too, so affiliation is read uniformly (owner, 2026-11-29; the panel draws it only under way).
- A control the game draws greyed is listed and read as unavailable (e.g. Set Rally Point with one colony), not left out (owner, 2026-11-29).
- A scanner subcategory named as its category ("Valid destinations") is said once (owner, 2026-11-29).
- Shift+Tab is always the previous section: no screen sends it back to a map (owner, 2026-11-29).
- Nebulae are areas: crossing a nebula's edge is said once ("Entering nebula" / "Leaving nebula"), as the range words are, after the range word when both change in one move; cells no longer repeat "Nebula"; galaxy and History maps (owner, 2026-11-29).
- When an action changes the side panel's card (Cancel, Send, an order card, war view), focus lands on the new card's first item (owner, 2026-11-29).
- No key for Ctrl+wheel steps (security tax, spy spending, governor counts) (owner, 2026-11-29).
- A range or nebula change from the previous cell is said whatever moved the cursor: an arrow, a jump (scanner, bookmark, Ctrl+C, Backspace, Find) or the game setting the selection (owner, 2026-11-29).
- Shift+C says the coordinates, then In Range / Out of Range (where a range applies), then "In nebula" only when in one (owner, 2026-11-29).
- The map cursor follows the game's selection (a system or ship the game selects); when the game changes it while the side panel is open, the panel shows and reads it, and the cursor moves to it at once, silently; its cell is read on leaving the panel (Escape), with the range and nebula words, Backspace returning (owner question, 2026-11-29).

## Map sections, sweep, urge, advisor (owner, 2026-11-30)
- The galaxy map's sections go round in screen order with Tab/Shift+Tab: navigation bar (bottom), toolbar (left edge; regions by Alt+Up/Down: map display, settings and help, status, research and treasury), the galactic map (a real stop, "Galactic map"), the side panel, alerts. This replaces "Tab examines" and "Shift+Tab never goes back to a map" for this screen; Escape from any other section returns to the map.
- The map keeps its focus while a screen opened from it is up, and comes back where the player left it.
- Sweep: Shift+opposite arrow at the first item returns to the anchor and ends the sweep; Shift+perpendicular ends it without moving; every other cursor move (arrows, Alt+Home, the game's selection) ends it and says "Sweep ended".
- / says the selection's coordinates; the selected thing in a cell readout ends with "selected".
- Each colony info pane (Population, Factories, Shield, Bases, Production) is a group: its value and an "Urgent" check box (the title's click), listed while the colony is governed.
- The on-demand advisor is read only while the game draws it; "Advisor off" only when switched off.

## Systems screen scanner (owner, 2026-11-30)
- On the Systems screen the scanner's first category is the current tab, named as the game labels it, with one subcategory per kind of highlight (alert marker). Membership follows what the game draws in the current display mode (Expand and Exploit mark differently in the year and turn displays); a marker the mod cannot explain is logged and listed under "Other alerts". Expand's three "after research" variants are one subcategory, and Exploit's "below full capacity" bands are one subcategory, lowest production first.
- The map's stop label there names the tab: "Galactic map: Explore".

## Fleets screen (owner, 2026-11-30)
- Choosing the destination of Set Rally Points, Deploy Fleets and Send Transports is the map's targeting mode on the Fleets map: the map stop's label is the instruction ("Select rally destination for 4 colonies", "Select destination for 3 fleets", "Select transport destination for 2 colonies"), the scanner opens on "Valid destinations" sorted by travel turns, cells say travel turns (a range, "2 to 5 turns", when the sources differ), Space previews, the star under the cursor is hovered (the game's route preview). Enter confirms only a star the game's own check accepts (canStartRallies, canDeployFleets, canDeployTransports) and otherwise says why; after it, focus goes to the pane's Start Rallies / Deploy Fleets button, while transports go straight to the game's dialog. Targeting lasts while the pane is open: coming back to the map restarts it.
- The ship design a shipyard builds (colony panel, Colonies screen, Fleets screen) is a dropdown of the designs the game's arrows reach, in their order; choosing one steps the game's arrow until it is current (owner, 2026-12-01: a slider implied Shift steps and switched production while browsing).
- Selecting or removing on the Fleets map (Enter, box select) says only what changed, with no count of the selection (owner, 2026-12-01: "N in the selection" was confusing, the game counting systems and fleets apart).
- Escape on the Fleets map while a rally, deploy, transport (or spending) pane is open, targeting or not, backs out of the pane as its Cancel button does (approved override of the game's Escape there); with no pane open Escape stays the game's (leaves the screen). In a panel, Escape returns to the map first.
- The scanner's first category on the Fleets map is "Selection" (subcategories "Selected colonies", "Selected fleets": what the game draws as selected, its filtered sets); while targeting it comes right after "Valid destinations". The Systems category gains "rally points" there (colonies the map draws a rally line from), and a colony's cell says "rallying to Thuban (-1, 2)".
- Box select: `[` marks the first corner at the cursor, `]` selects the rectangle of cells between it and the cursor (any two opposite corners), `Shift+]` deselects it, through the game's own FleetUI.dragSelect (its rules: your colonies, assignable fleets); the result names what changed and the selection's size. Escape drops a pending corner ("Selection cancelled"). Fleets map only; rebindable (key context "on the Fleets screen's map").
- On the Fleets map `/` says the whole selection when several things are selected ("5 selected: Fierias, Thuban, ..."), and `Ctrl+/` jumps to the next selected thing on each press ("2 of 5" and the cell), wrapping.
- The selection count lines ("3 Systems Selected", "2 Fleets Selected") keep the selected names in their UI buffer.
- Buttons the game draws grey are read as unavailable: Set Rally Points and Send Transports (fewer than two colonies; their click does nothing), Deploy Fleets (no fleet selected; its click still opens the pane, so the click stays the game's).

## Targeting preview and drawn routes (owner, 2026-11-30)
- The targeting preview (Space, on every map and order) adds the stars the drawn route passes: every star the map shows the player (explored or not, not the origin or the destination) within 3 ly of the straight route segment (fixed, no setting), in the order the route reaches them, named as its cell names it, with its distance off the line to 0.1 ly and "unexplored" when it is: "Passes: Errai, 1.2 ly off the route, unexplored; Cursa, 0.4 ly off the route". Nothing extra when there are none. It never claims the fleet explores anything. Orders with several origins (the Fleets screen's mass orders from more than one source) have no single route and add nothing.
- Cells on a drawn route say so: a cell's readout (main map, Fleets and Systems maps, and whatever reads the cell: sweep, scanner, jumps) adds the route lines the game draws right now through the cell's square at the current cell size, after the cell's things and before the coordinates: "On route: Mrrshan Fleet to Mirak, 1.4 ly along, 2.1 ly to go"; the origin cell says "route start", the destination cell "route end"; several: "On routes: ...; ..."; identical lines once with their count ("..., 7 lines"); rallies "rally Fierias to Thuban", transports "transports Fierias to Thuban". Drawn lines only, by the game's own draw conditions: the targeting preview (the game's working paths), ships under way as the flight-path display shows them (none drawn, none read; other empires' only where the game draws them), rally lines and colonies' transport lines. The game's zoom-dependent hiding of rally lines is ignored, as the zoom only declutters.
- Fleets screen: opening it lands on the right panel's first stop, Select Systems (owner, 2026-12-01; replaces landing on Select Fleets).
- Fleets screen: Escape on the map also backs out of the Adjust Ship Spending pane (as its Cancel), like the rally, deploy and transport panes (owner, 2026-11-30).
- Fleets screen: Deploy Fleets drawn grey (no fleets selected) is read as unavailable, but Enter still does what the game does with a click and opens the empty deployment pane (owner, 2026-11-30).
- Systems screen ring: the toolbar, then the view tabs, then the map, then the side panel, its System History, Help and Exit; the screen opens on the tabs (owner, 2026-11-30).
- Enter on a map cell offers only what the screen's game takes on a click (MapHost.refusal: Systems takes stars; Fleets what its pane takes): one is selected at once, two or more open the picker, none says why (owner, 2026-11-30).

## Range, sounds, turn counter, key help (owner, 2026-12-01)
- Map range has three states, matching the game's "show ranges" display (GalaxyMapPanel.drawExtendedRangeDisplay, round the player's colonies and the allies' colonies the player knows of): "In Range" (within Empire.shipRange, the filled area), "In range with reserve fuel tanks" (owner's exact wording; within Empire.scoutRange = ship range plus the reserve fuel bonus, the outer outline), "Out of Range". A crossing between any two is announced, Shift+C says the state. Targeting keeps the fleet's own range (two states).
- Sounds: Tab / Shift+Tab going round the stops plays the game's MenuClick (click_menu.wav, which the game never plays itself); Ctrl+Up / Ctrl+Down at a review buffer's first or last line re-reads the line as before and plays MisClick. Both through SoundManager.playAudioClip, so they follow the game's sound-effects setting and the mod's mute. No setting to turn them off. Core reaches the Tab cue through GraphNavigator.onTabWrap, installed by the module.
- The turn / year counter (YearDisplaySprite, drawn above Next Turn) is in the main map's navigation bar stop, right before Next Turn, read as drawn (Base.longYearOrTurn). The game draws it only on the main map (not on the Systems, Fleets or History screens; History has its own turn bar). It stays a button: its click switches the game's year/turn display.
- F1 key help: the mod's own keys first (context keys, navigation, always-on keys), then the game's own hot keys for the screen (the screen's key offers).

## One model per widget kind (owner, 2026-12-01)
- A widget kind works the same everywhere. Dropdowns: see above. Sliders: "label, slider, value" (the value never inside the label), `Left`/`Right` a step, `Shift` the game's larger step where it has one (elsewhere the same step, never hinted as larger), `Home`/`End` its ends where it has them, only the new value said after a step. Toggles: "label, toggle, checked/unchecked", `Enter` flips it and says the new state, `Left`/`Right` do nothing.
- A system's flag is one dropdown wherever it appears (side panel action list, Colonies and Systems screens, prompts, combat prompt): "Flag, dropdown, Red" / "No flag", its list the game's colours in its cycle order (None first); choosing steps the game's own left click until the colour is current; `Delete` is the game's middle click (no flag). The map's `F` / `Ctrl+F` keys stay the game's. Superseded for several flags by "Range per object, nebula names, Take, flags" below.
- The game's yes/no settings (ParamBoolean) are toggles named and stated as above; their right click (another flip) is not offered, `Delete` keeps the default. One whose two values have names of their own (not Yes/No, On/Off, Enabled/Disabled), such as "Species List: Original / All Species" or "Random number of rival empires: One selection box / Two selection boxes", is a dropdown of the two. The mod's own inheriting settings add "as the global setting" after the state.
- The colony governor is a toggle named by the game's word "Governor" (the button draws "Governed"/"Ungoverned"); with several colonies shown that differ it is "partly checked".
- The Design screen's automation buttons are plain toggles; the ship count is its own slider, listed while the automation is on (the game draws the count on the design then). The ship image, which the game's arrows cycle round, is a dropdown "Ship image, dropdown, 3 of 6".
- The galaxy preview is three controls: the preview's words (text), "Minimum Empires Spacing" (a slider: the preview's wheel; `Delete` its middle click, the default) and "Grid" (a toggle: its left click). "Random or WYSIWYG" stays a slider: it is a seed number (0 = Random), not a named choice.
- One-of-several choices are radio buttons with "selected": the research screen's field headers (the open field), the sabotage targets, the colour picker's colours, Swing radio buttons in the game's dialogs. The spy report's empires are tabs (moving onto one shows its report). The options pages' search box is a text field.

## Range per object, nebula names, Take, flags (owner, 2026-12-01)
- Range is read per object, not per point of a cell: a cell holding a star takes the star's own band from the game's test for that system (SystemInfo.inShipRange / inScoutRange, as SystemPanel's "x Light-Years, Reserve Fuel Tanks Required"); a cell holding only fleets, transports or monsters takes the band at the nearest one's position; an empty cell keeps its centre point. Crossing announcements and Shift+C follow the same rule (in targeting too, with the fleet's own range at that object's position).
- Nebulae are named as the game draws them (Nebula.name()): the game's "NGC 64" becomes "NGC 64 Nebula"; once the star it is named after is known the game's own "<star> Nebula" is used as is. This covers cells, the scanner, Find, the history replay, "Entering NGC 64 Nebula" / "Leaving NGC 64 Nebula" and Shift+C's "In NGC 64 Nebula".
- The governor's ship share ("Take", the game's Alt mode of the build limit) is always listed, governor on or off (the game draws it whenever Alt is held), labelled "Take: percentage for priority fleet construction and priority research" (wording from the game's GOVERNOR_DEFAULT_SHIP_TAKE help).
- Flags (systems only; the game's SystemView: up to 4 flags per system per its "Number of flags" option, 11 colours + none, colours may repeat): with 1 flag in use, one dropdown "Flag"; with more, one dropdown per flag in use, "Flag 1, top left", "Flag 2, top right", "Flag 3, bottom right", "Flag 4, bottom left" (the positions the game's Auto-Flag option descriptions name), each listing "No flag" and every colour. Choosing steps the game's own flag click with that flag's modifiers (SystemView.getFlagId: none = 1, Ctrl = 2, Ctrl+Shift = 3, Shift = 4), so only that flag changes. `Delete` on any of them is the game's middle click: every flag cleared ("All flags cleared"; with 1 flag "No flag"). `Shift+Delete` is its Shift+middle click: Auto-Flag re-applied to a scouted system (hinted only then; on an unscouted one the game clears instead). Both are the existing "modifiers + click key = the same click with those modifiers" rule, no new binding.
- Reading flags (cells, glance, side panel, Systems screen): one position → "Flag: White"; several → "Flags: White, none, Blue": flags in order 1..n, up to the last one set, an unset one before it said "none" (owner confirmed 2026-12-01). No flag set: nothing on cells; the dropdown's value is "No flag". The Colonies table's flag column reads just the colours ("White, none, Blue") or "No flag". Flags beyond the game's current flag count are not read (the game does not draw them).
- Scanner, Flagged systems: subcategories "Flag 1" .. "Flag n" (that flag set, any colour), then "Flag 1: White", "Flag 1: Red", ... one per colour for each flag; with a flag count of 1, "Flag" and "Flag: White". Empty ones are skipped, as everywhere in the scanner. The former "all" subcategory is gone.
- The event log keeps no empty turns: a quiet turn says only its turn and year (no "No events") and keeps nothing in the log; a turn with events keeps the header line "Turn 7:" before them (owner, 2026-12-01).

## Mixed range bands, drawn flags only, Multiple (owner, 2026-12-01)
- A cell's band is its first object's band (the star; otherwise the fleet, transport or monster nearest the cell's centre); an empty cell's is its centre point's. When objects of one cell fall in different bands (only with ships in transit: an orbiting fleet sits at its star's position), the cell readout says the band after the first object and after each object whose band differs from it, as in the owner's example "Kholdan, ... In Range. Hostile Fleet, 4 ships, In range with reserve fuel tanks"; in such a cell the crossing word is not said again after the lines. Crossings and Shift+C use the first object's band. Single cells only: a zoomed-out cell is a summary of counts.
- Flags: only flags 1..the game's flag count (IFlagOptions.selectedFlagColorCount(), what SystemView.flagImage / mapFlagImage draw) are read, everywhere (readings, dropdowns, Colonies table, scanner); a system whose only set flags are beyond the count is unflagged for the mod. The "none" placeholder rule stands within the drawn positions.
- A flag dropdown acting on several systems (the Colonies screen's selection: EmpireColonyFoundedPane sets the first system's next colour on every one) reads, per flag, the colour they share or the game's "Multiple" (FLEETS_MULTIPLE_DESIGNS; the game has no flag-specific word); a choice applies to all of them through the game's click and is said "Blue, on 3 colonies"; Delete says "No flag, on 3 colonies" (several flags: "All flags cleared, on 3 colonies"). The Systems screen and the prompts act on one system. The design pickers already read "Multiple" (ColonyPanes, FleetsScreen).

## Fleets, routes, event log (owner, 2026-12-02)
- A fleet is read with what it holds, as its panel draws the stacks (visible designs; names after contact, hull sizes before): "Human Fleet: Colony Ship", "Human Fleet: 2 Destroyers", "Human Fleet: 2 Fighters, Destroyer", "Unknown Fleet: 2 small ships". Under way with a known destination: "3 turns to Sol (0, 0)"; unknown: "In transit". "Scanners cannot determine destination" is no longer read (replaces the 2026-11-29 ruling). The scanner adds the star orbited: "In orbit at Mirak (2, 1)".
- Routes (replaces "Cells on a drawn route say so"): the cell a fleet is in adds nothing for its route; a cell with a star lists the ships bound for it whose destination the player can know, "Psilon Fleet: Colony Ship, arrives in 2 turns; ...", before the range word; cells between say "On route: Psilon Fleet: Colony Ship to orange star (0, -3)", no distances.
- What the event log keeps (owner, 2026-12-03): what the game did or told the player (the turn's events, alerts, the game's prompts and notices, battles, research news, diplomacy) and the player's decisions and orders that last (a fleet sent or redirected, transports sent or cleared, a rally point set, moved or stopped, colonize or not, a research choice, a diplomatic reply, a design deployed or scrapped). Everything else is spoken only: readbacks of edits on a screen (a design's parts, copying a design, renaming one, ship counts to send), replay positions and play/pause on the History screen, cancels that change nothing, refusals ("unavailable", "the game did not apply the order"), intermediate steps (a transports' destination before Send), and navigation (a sweep ending). Every log write names its event kind (settings/Events), so `grep -rn "Events\." module/src/main/java` lists every site to audit.
- The event log never summarises: one line per item, every place with its coordinates ("Mirak (2, 1) now in range" / "now in range with reserve fuel tanks" / "no longer in range" / "no longer in range with reserve fuel tanks", "Mrrshan Fleet: Scout arrived at Kitalpha (4, -5)", "Newly seen at Mirak (2, 2): ...", "Alert, Fierias (0, 0): ..."). Other empires' and monsters' ships that change cell: "Sakkra Fleet: Gecko moved from Mirak (2, 2) to (3, 1)", the star where the cell holds one, else the cell, between empty cells too; a fleet retreating says "retreated from" (owner, 2026-12-02). Enter on such a line goes to where the ship went; on any other line, to its first coordinates. The event list reopens on the line it was left on (owner, 2026-12-02).
- A fleet the map draws as unarmed (ShipFleet.draw's scout image: isPotentiallyArmed false) says "Unarmed" after its name (owner, 2026-12-02). "Turn processing" is spoken, not logged. A colony first seen is "Discovered Human colony Earth (3, 4)". A ship newly heading for the player's systems says where it is first: "Heading for your system, now at (4, 0): ..."; a monster newly seen always says where it is: "Newly seen at Mirak (2, 1): Space Amoeba, ..." (owner, 2026-12-02). The game's own text (battle lines) is kept as it is.
- A ship between stars whose destination is hidden says nothing for it ("In transit" there is noise); leaving a star it still says "In transit".
- Ctrl+Alt+E elsewhere in a game does nothing and says nothing (no invented words). The navigation bar has an invisible "Event log, <keys>" button just before Next Turn, its keys read from the binding.
- Pressing Next Turn does not say "unavailable" as the bar greys.
- Design screen: a section each for the summary (under the design's name), Combat Stats, Engines, Components, Weapons, Special Devices; each part reads its whole row (space, power, cost; weapons count, damage, range). Races Status: each chart and each ranking its own section.
- The colony panel's check box is "Urgent for governor".
- The mod plays its own copy of the game's menu click from `<mod folder>\sounds` (the game's ogg decodes to silence); the copy is unmodified, with its CC BY-NC-ND 4.0 note.
- Combat: no invented words. An attack that does nothing is said with the word the game draws ("Miss", "Deflected", "Immune"); nothing is said where the game draws nothing.
- Ctrl+Alt+E opens the event log as a list (replaces "There is no event-log hotkey"): see keymap.md.
- Escape in a battle does nothing (the game's Escape auto-resolves); on the results page it continues.
- Every choice of a mid-turn event or prompt is a button.

## Paged prompts, design pickers on several (owner, 2026-12-01)
- The map prompts with Previous / Next (MapOverlaySystemsScouted, MapOverlayAllocateSystems; the only overlays with NextSystemButtonSprite) keep the game's wrap (Next on the last goes to the first, Previous on the first to the last). Each system's notice goes into the event log once per showing of the prompt (a showing: its turn and its list of systems; it ends when the overlay closes); going round again speaks it but adds no line. The log line is the whole page.
- On Next / Previous the position is said first, then the page without its repeated year and title: the game's own text, "2 of 3" (MAIN_ALLOCATE_BRIEF_NUMBER, which the scouted prompt draws between Previous and Next) and "Notice 2 of 3" (MAIN_ALLOCATE_NOTICE_NUMBER, under the Spending Adjustments title). No mod string. The pages of one showing are one occasion, so focus stays on the button pressed.
- Going round (Next on the last, Previous on the first) plays the game's MenuClick, the Tab-wrap cue (Cues.pagesWrapped), through the mod's buttons.
- The ship design dropdown acting on several (Colonies screen selection: ColonyShipPane switches every listed colony; Fleets screen Select Systems: SystemMassQueryPanel.setAllShipDesigns on every selected system) says after a choice "Destroyer, on 3 colonies" / "Destroyer, on 3 systems" (CycleChoice.onMany, shared with the flag dropdown). One colony or system: the value alone.
