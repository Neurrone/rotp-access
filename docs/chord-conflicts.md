# Chord conflicts: mod keys against the game's own key handlers

This is the phase-0 audit that `keymap.md` asks for. It comes from reading every `keyPressed` / `keyReleased` / `keyTyped` / `handleKeyPress` handler, every InputMap/KeyStroke registration and the one `KeyEventDispatcher` in `Rotp-Fusion/src/rotp` (75 files). Paths below are relative to `Rotp-Fusion/src/rotp/`.

The Conflict column uses these values:
- **YES**: the game gives this exact chord its own meaning, and `keymap.md` does not list it. Claiming it removes a game function. The owner must approve it, or the mod must rebind.
- **Listed**: a distinct game binding that `keymap.md` already lists as shadowed.
- **Dup**: the game ignores the modifier, so the chord only repeats the base key. The base key stays with the game, so nothing is lost.
- **No**: the game does nothing with this chord here.

## How keys reach the game

- `RotPUI` (a JPanel holding focus) is the only key listener on the main window (`ui/RotPUI.java:287`). `keyPressed` / `keyReleased` / `keyTyped` go to the visible glass pane if there is one (help overlay, design list, error dialog, hot-seat cover). Otherwise they go to the selected screen (`RotPUI.java:1062-1084`).
- `RotPUI.keyReleased` calls `e.consume()` on **every** key release ("To fix some Alt-Key problems", `RotPUI.java:1076`).
- The main map: `MainUI.keyPressed` (`ui/main/MainUI.java:1520-1527`) sends the key to the current overlay (prompt). If the overlay returns false, it goes to `MapOverlayNone`. `MapOverlayNone.handleKeyPress` (`ui/main/overlay/MapOverlayNone.java:70-373`) handles its own keys. Anything that matches no case falls through `default:` (line 370) to the side panel: `SpriteDisplayPanel` → `EmpireSystemPanel` / `FleetPanel` / `RallyPointPanel` / `TransportDeploymentPanel`. A key that `MapOverlayNone` handles **never reaches the side panel**. While a turn is being processed, every key goes straight to the side panel instead (line 78-83).
- Every handler matches on `getKeyCode()`. The only character-based binding is `getKeyChar() == '?'`, which is help on the map, Design, Fleets and Systems screens.
- Many handlers call `setModifierKeysState(e)`. This is a global record of which modifiers are down (`util/ModifierKeysState.java`), and later hover and click code reads it (see phase-0 answer 2).

## Main map (MapOverlayNone, then the side panel)

| Chord | Mod meaning | Game meaning here | Conflict? | Evidence |
|---|---|---|---|---|
| F1 | Key help | Help or the on-demand advisor (depends on an option) | Listed | MapOverlayNone.java:262-275 |
| Shift+F1 / Ctrl+F1 | (none, if the mod claims only bare F1) | Shift: hot-key list. Ctrl: the other of help/advisor | Only if the mod ignores modifiers on F1 | same |
| Ctrl (tap) | Stop speech | Updates the modifier state; Ctrl changes hover priority | No, as long as the mod does not consume it | MainUI.java:1521; GalaxyMapPanel.java:1440-1460 |
| Ctrl+Arrows | Review buffer / buffers | Pans the map (modifier ignored) | Dup | MapOverlayNone.java:118-129 |
| Ctrl+Home | First buffer line | Home: force auto flag colour on the selected system (modifier ignored except Alt) | Dup | MapOverlayNone.java:130-136 |
| Ctrl+End | Last buffer line | Nothing (End is unused) | No | — |
| Ctrl+K | Turn and year | Nothing; the side panel ignores K | No | — |
| Ctrl+B | Treasury | B: own colony's max bases +1 (Ctrl ignored; Shift+B is -1) | Dup | EmpireSystemPanel.java:126-131 |
| Ctrl+. | Research summary | Nothing | No | — |
| Ctrl+Shift+M | Mod on/off | M: nothing on the map | No | — |
| **Ctrl+Shift+F** | Find | **Flag colour backwards** (`toggleFlagColor(id, shift)`; Ctrl+F goes forwards). This is the only key for the reverse direction on the map. With no star system selected it opens the Fleets screen | **YES** (keymap says it acts as Ctrl+F) | MapOverlayNone.java:145-156 |
| Enter | Select cell / left click | Rally panel: create or cancel the rally path. Transport panel: accept the transport. Nothing with a fleet or other panel | Overrides the rally/transport confirm (the mod's targeting replaces it) | RallyPointPanel.java:148-153; TransportDeploymentPanel.java:158-164 |
| Delete, Backslash (any modifiers) | Middle / right click | Nothing | No | no VK_DELETE / VK_BACK_SLASH in the source |
| Arrows, Shift+Arrows, Alt+Arrows | Cursor / sweep / origin-destination | Pan the map; all modifiers ignored | Listed (pan) / Dup | MapOverlayNone.java:118-129 |
| + / = (main row) | Cell size larger | Zoom in (VK_EQUALS or VK_PLUS, modifiers ignored) | Listed | :108-111 |
| - (main row) | Cell size smaller | Zoom out. **Alt+- = full galaxy view** | Listed; Alt+- is YES if the mod's Minus ignores Alt | :112-117 |
| **Numpad + / Numpad -** | (Plus/Minus, if the mod binds the numpad) | **Flag loops 3 and 2** (VK_ADD, VK_SUBTRACT) | **YES** if the mod binds them; bind main-row keys only | :352-354, 366-369 |
| Tab | Examine the selection (side panel) | Fleet / transport / rally panel: **cycle to the next valid destination** | **YES** (not in the shadowed list) | FleetPanel.java:419-454; TransportDeploymentPanel.java:165-185; RallyPointPanel.java:155-173 |
| Shift+Tab | Back to the map cursor | Same handlers: any modifier jumps to the **first** destination (a game bug: it tests `getModifiersEx()==1`, but Shift is 64) | YES (same functions) | same |
| Escape | Back / cancel | Side panel can escape: cancel the fleet / rally / transport. Otherwise **opens the game menu**. During auto-run: pause | Mod must pass it when the cursor has nothing to close | MapOverlayNone.java:74-77, 94-99 |
| / | Speak the selection | Nothing. **Numpad /** (VK_DIVIDE) is flag loop 4 | No (VK_SLASH); YES for numpad / if the mod binds it by character | :361-365 |
| Ctrl+/ | Jump to the selection | Nothing | No | — |
| Shift+/ ('?') | — | Help | stays the game's | :89-92 |
| Ctrl+C | Jump to capital | C: Colonies screen (modifiers ignored) | Dup | :195-198 |
| Backspace | Cursor back | Nothing | No | — |
| Shift+C | Coordinates | C: Colonies screen | Dup (not in keymap's list) | :195-198 |
| Shift+1..5 | Set bookmark | Colony slider decrement (Transport panel: Shift+1 = **fewer transports**) | Listed (sliders); **YES** for the transport Shift+1 | EmpireColonySpendingPane.java:393-442; TransportDeploymentPanel.java:148-154 |
| Ctrl+1..5 / Alt+1..5 | Jump / distance to bookmark | Slider lock / smart max | Listed | EmpireColonySpendingPane.java:393-442 |
| **Shift+7, Shift+8** | Set bookmark 7/8 | **Flag loops 1 and 2, reversed** (when no fleet panel is shown) | **YES** | MapOverlayNone.java:346-360, 395-398 |
| **Ctrl+7, Ctrl+8** | Jump to bookmark 7/8 | **Flag loops 1 and 2, same colour only** | **YES** | same |
| Alt+7, Alt+8 | Distance to bookmark | Plain flag loop (Alt ignored) | Dup | same |
| Shift/Ctrl/Alt + 6, 9, 0 | Bookmarks | Fleet panel: ship-count presets 6 and 9 (modifiers ignored); otherwise nothing | Dup | FleetPanel.java:462-489 |
| Shift/Ctrl/Alt + 1..9 with a fleet selected | Bookmarks | Fleet speed/count preset (modifiers ignored) | Dup | FleetPanel.java:462-489 |
| Ctrl+PgUp / Ctrl+PgDn | Scanner category | Previous / next idle fleet (Ctrl ignored) | Dup | :330-342 |
| Ctrl+Shift+PgUp / PgDn | Scanner subcategory | Shift+PgUp/PgDn: automated-but-idle fleets (Ctrl ignored) | Dup | same |
| Alt+PgUp / Alt+PgDn | Scanner item | Idle fleets (Alt ignored) | Dup | same |
| **Alt+Home** | Move to scanner item | **Force auto flag colour on all systems** (`forceAutoFlagColor(id, altDown)`) | **YES** (listed under game hotkeys but missing from the shadowed list) | :130-136 |
| Alt+End | Repeat item distance | Nothing | No | — |
| Shift+W | Surveyor radius + | War view toggle (Shift ignored; Alt+W = grid) | Listed | :254-260 |
| Shift+X | Surveyor radius - | Nothing (X is unused on the map) | No | — |
| Shift+Q | Systems by owner | Colony governor toggle (side panel, modifiers ignored) | Listed | EmpireSystemPanel.java:138; EmpireColonySpendingPane.java:443-447 |
| Shift+A | Your fleets | A without Ctrl: error click only (Ctrl+A = abandon) | Dup (plain A does nothing either) | :220-235 |
| Shift+Z | Other fleets | Nothing | No | — |
| Shift+E | Colonizable | E: Races screen (Shift ignored; Alt/Ctrl+E are the rally keys) | Listed | :165-194 |
| Shift+D | Threat | D: Design screen (modifiers ignored) | Listed | :141-144 |
| Space (targeting) | Preview | **Next idle fleet** (Shift: automated idle). It would move the selection off the fleet being targeted | **YES** (not listed) | :330-336 |
| Home / End (lists) | First / last item | Home: auto flag colour; End: nothing | Only if the mod claims Home on the map | :130 |
| Alt+Up / Alt+Down | Group | Pan (Alt ignored) | Dup | — |

Side-panel keys that `keymap.md` lists but that **cannot be reached from the map**, because `MapOverlayNone` takes the key first: colony **S** (next ship design → Systems screen instead), **F** (flag → Fleets screen), **W** (auto ships → war view); fleet **Space** (send → next idle fleet). They only work while a turn is being processed, when all keys go to the panel (EmpireSystemPanel.java:132-137, EmpireColonySpendingPane.java:448, FleetPanel.java:415).

## Map prompts (overlays above MapOverlayNone)

All of them first run `baseHandleKeyPress` (`IMapOverlay.java:36-61`): F1 help/advisor (same as the map), and Home / **Alt+Home** auto flag. Most return true for every key ("misClick" by default), so nothing falls through to the map.

| Overlay | Keys | Notes for the mod |
|---|---|---|
| Colonize prompt (MapOverlayColonizePrompt.java:361-393) | Y, N/Esc, F/Shift+F, Home/Alt+Home | L without Alt falls through to Home (a bug). Alt+Home is **YES** if the scanner is live here. Ctrl+Shift+F = Shift+F (Dup) |
| Bombard prompt (MapOverlayBombardPrompt.java:547-583) | Y, N, Esc, S target, F/Shift+F, Home/Alt+Home | Esc falls through into N. **L without Alt falls through to S and bombards** (a bug) |
| Ship combat prompt (MapOverlayShipCombatPrompt.java:506-588) | E/Esc enter, A auto, S smart, R retreat, W war, H/I info, F/Shift+F, Home/Alt+Home | **Shift+E / Ctrl+E, Shift+A / Ctrl+A, Shift+S / Ctrl+S** set "don't target harmless colony" on / off before starting. These are distinct, so the surveyor's Shift+E/A must not be live here |
| Systems scouted (MapOverlaySystemsScouted.java:411-446), Allocate systems (MapOverlayAllocateSystems.java:247-270) | N next, P previous, C/Enter/Esc continue, F, Home/Alt+Home (scouted only) | Shift+C / Ctrl+C = continue (Dup) |
| Spies (MapOverlaySpies.java:112-155) | Esc/C continue, M manage spies, T threaten, Tab / Shift+Tab cycle empire | Not in keymap's prompt list. The mod's Tab would override the empire cycle |
| Espionage mission (MapOverlayEspionageMission.java:134-173) | 1-6 choose target | Modifiers ignored, so Shift/Ctrl/Alt+digit = digit |
| Ships constructed, Bombarded notice, Advice, Memory low, Java 32-bit, Autosave failed | Esc continue; Alt+L debug | — |

## Systems, Fleets and History screens (the map keys apply here too)

| Chord | Game meaning | Conflict? | Evidence |
|---|---|---|---|
| **Alt+Home** (Systems) | Auto flag colour on all systems | **YES** | map/SystemsUI.java:1017-1019 |
| Home (Systems) | Auto flag colour on the selected system | only if the mod claims Home | same |
| Tab / Shift+Tab (Systems) | Next / previous tab of the systems list | **YES** for the mod's Tab (examine) | SystemsUI.java:977-982 |
| Ctrl+Shift+F (Systems) | Shift+F: flag colour backwards | Dup | SystemsUI.java:1020-1022 |
| Y (Systems) | Year display | — | :1023 |
| + (Systems, Fleets, History) | Zoom in only with Shift (`VK_EQUALS && isShiftDown`); bare = does nothing | — | SystemsUI.java:988; FleetUI.java:1155; HistoryUI.java:357 |
| Alt+- (all three) | Full galaxy view | YES if the mod's Minus ignores Alt | same files |
| Arrows with any modifier (all three) | Pan | Dup | same |
| **Shift+0..9** (History) | **Replay pace x10** (`setTurnPace`: Shift multiplies by 10) | **YES** (bookmarks) | history/HistoryUI.java:290-296, 323-352 |
| Ctrl/Alt+digit (History) | Plain pace | Dup | same |
| Ctrl+B (History) | B: previous turn | Dup | HistoryUI.java:382 |
| Shift+E (History) | E: **exit the History screen** | Dup (E stays) | HistoryUI.java:392-394 |
| Ctrl+Shift+F (History) | F: next turn | Dup | :379 |
| F1 (History) | Help | Listed | :319 |
| Space, Enter, Tab, Backspace, Delete, Ctrl+C, Shift+C, PgUp/PgDn | Nothing on these screens | No | — |

The Fleets screen has no Y, F, Home or Alt+Home (keymap says it does). It has only F1 / Shift+F1, '?', Escape (closes the mass-transport dialog first), + with Shift, -, Alt+- and arrows (FleetUI.java:1131-1184).

## Tactical combat (ShipBattleUI.java:1872-1990)

| Chord | Mod meaning | Game meaning | Conflict? |
|---|---|---|---|
| Arrows | Combat cursor | Move the hovered grid cell (same thing). Left does not call `newTargetGridCell()` (game quirk) | Same function |
| Shift+Arrows | Next occupied cell | Plain move (Shift ignored). Pressing Shift also turns on the game's Shift info view, and releasing it turns it off | Dup; the mod must not consume bare Shift |
| Tab, Enter, Space, /, Ctrl+/, Backspace, Delete, Backslash | Action list, confirm, preview, etc. | Nothing | No |
| Shift+C | Column and row | C: tactical display toggle | Dup |
| Ctrl+PgUp/PgDn, Alt+PgUp/PgDn, Alt+Home | Scanner | Nothing | No |
| Escape | Back to the action list (targeting) | E / Esc: end the combat screen (finish / resume) | Mod-context override; pass it when not targeting |
| Shift/Ctrl/Alt+1..8 | (none) | Action buttons, modifiers ignored | — |
| Shift+A / Ctrl+A | (none) | Distinct: set the harmless-colony flag, then play/pause | — |
| F1 | Key help | Nothing in combat | No |

## Other screens: the "everywhere" and glance keys

| Screen | Chord | Game meaning | Conflict? | Evidence |
|---|---|---|---|---|
| **Load game, Save game** | **Ctrl+Left / Ctrl+Right** | **Narrower / wider file listing** (`loadSaveWidth`) | **YES** | game/LoadGameUI.java:387-400; game/SaveGameUI.java:274-285 |
| Load / Save | Ctrl+Up/Down | Scroll (Dup). Load: Tab toggles the backup listing; C or Ctrl+C cancels; L loads | Dup / mod Tab overrides | LoadGameUI.java:367-386 |
| Planets (Colonies) | Ctrl+arrows | Left/Right previous/next colony, Up/Down scroll | Dup | planets/PlanetsUI.java:847-850 |
| Planets | Ctrl+Home | Home: auto flag colour (Alt+Home: all) | Dup | :851-854 |
| Planets | Ctrl+B | B: +1 base on the selected colonies | Dup | :982-987 |
| Planets | Ctrl+Shift+F | Shift+F: flag colour backwards | Dup | :895-898 |
| Planets | Tab / Shift+Tab | Next / previous view tab | Mod Tab overrides | :841-846 |
| Planets | Shift/Ctrl/Alt+1..5 | Slider decrement / lock / smart max | not claimed here (map-only keys) | :855-894 |
| Tech | Ctrl+arrows | Left/Right scroll the tree; Up/Down category | Dup | tech/AllocateTechUI.java:1235-1246 |
| Tech | Ctrl+Shift+F | F: show free techs toggle | Dup | :1221-1226 |
| Design | Ctrl+Up / Ctrl+Down | Up/Down **fall through** (no `break`) into **O**, which opens the auto-send-fleet options; the net slot change is nothing | Dup; a game bug the owner may want to know about | design/DesignUI.java:882-897 |
| Design (empty slot) | Alt + any letter | Auto-design by letter (A B E F G H I M P; Shift = auto size); any other Alt+key is an error click | Alt+Enter / Alt+Delete / Alt+Backslash never reach it (mod claims them) | :915-919, 1601-1658 |
| Design | Ctrl+C | Clear the design (Ctrl variant is distinct from C) | not claimed here | :913-914 |
| Races | Ctrl+Up/Down | Previous/next empire | Dup | races/RacesUI.java:810-817 |
| Races | Ctrl+Shift+M | M: mute the empire | Listed | :772-781 |
| Races, Systems, Planets | Tab / Shift+Tab | Next / previous tab | Mod Tab overrides | RacesUI.java:804-809 |
| Main menu | F1 | Hot keys (H also) | Listed | game/GameUI.java:1036-1037 |
| Main menu | Ctrl+Home | Home: **opens the game folder in Explorer** | Dup (Home stays) | :1060-1068 |
| Main menu | Ctrl+B | Opens the latest-release web page | not claimed (glance off here) | :1021-1024 |
| Main menu | Ctrl+Shift+M | M: manual | Listed | :1047-1048 |
| Main menu | Ctrl+C | C: continue | not claimed (map only) | :1039-1040 |
| Main menu | Ctrl+- / Ctrl+= | Shrink / expand the window (bare - and + do nothing) | No | :1026-1033 |
| Setup galaxy / race | Ctrl+Shift+M | M: back to the main menu (only without Alt) | Listed | game/SetupGalaxyUI.java:2541-2544 |
| Setup galaxy / race | Ctrl+Shift+F | F: no-fog toggle | Dup | SetupGalaxyUI.java:2537-2540; SetupRaceUI.java:1244-1247 |
| Options (compact) | Ctrl+C / J / L / R | Panel alignment (distinct Ctrl bindings); A / Shift+A cycle alignment | not claimed | game/BaseCompactOptionsUI.java:931-975 |
| Transfer reserve | Enter, Space, F1 | Toggle the advisor (Ctrl: help) | Mod Enter/F1 override | planets/TransferReserveUI.java:1009-1018 |
| Choose research | Enter / S | Pick the **hovered** tech; F1 = advisor; PgUp/PgDn scroll | Mod Enter overrides; with hover mirroring it does the same | tech/SelectNewTechUI.java:473-510 |
| Design list (glass pane) | Ctrl+Home / Ctrl+End | Home/End: top / bottom | Dup | design/DesignSelectionUI.java:426-434 |
| Help overlay (glass pane) | F1, Space, Enter | Next help page; Esc closes | Mod F1 overrides | game/HelpUI.java:117-126 |
| Everywhere | Ctrl+K, Ctrl+. | Nothing on any screen | No | — |

Smaller screens (diplomatic message 1-6 / T / Esc, discover tech Esc/Space/1-4, council 1-4 / Esc, GNN, ground battle, colony view Z / F1, sabotage 1-4, game over, race intro B / Esc / Enter, restart empire, error dialogs, ship rename / scrap S / C / Esc) bind no chord that the mod claims, except F1, Enter and Escape as noted. None of them check modifiers except Alt+L (debug label reload, present on almost every screen) and Ctrl+Alt+E / F (reload English / French labels).

## Corrections to keymap.md

1. **Ctrl+Shift+F on the map** does not "act as Ctrl+F". It cycles the flag colour **backwards**, and it is the only key that does. Claiming it loses that function, so it needs owner approval or another chord.
2. **Alt+Home** (auto flag colour on all systems: main map, Systems screen, colonize / bombard / combat / scouted prompts) is shadowed by the scanner's Alt+Home. It belongs in the "Shadowed" list, which needs approval.
3. **Tab / Shift+Tab on the map** cycle the fleet / transport / rally destination. The mod's Tab (examine) overrides this. It is missing from the shadowed list. Tab also switches tabs on the Planets, Races and Systems screens, toggles the backup listing in Load, and cycles empires in the Spies prompt.
4. **Space on the map** is "next idle fleet", not fleet "send". FleetPanel's Space, and the rally/transport Space, are unreachable because MapOverlayNone takes Space first. Claiming Space in targeting mode overrides next-idle-fleet (PgDn still does it).
5. **Digits:** the shadowed list covers only the colony sliders. Also shadowed are Shift+7 / Shift+8 (reverse flag loops), Ctrl+7 / Ctrl+8 (same-colour flag loops), the transport panel's Shift+1 (fewer transports), and the History screen's Shift+digit (pace x10).
6. **Ctrl+Left / Ctrl+Right** are distinct on the Load and Save screens (listing width). The "everywhere" buffer keys override them.
7. **Numpad + / - / / / 9** are flag loops on the map (VK_ADD, VK_SUBTRACT, VK_DIVIDE, VK_NUMPAD9; the U and I letters are too). The mod's Plus/Minus and / must bind the main-row keys only. **Alt+-** (full view) is distinct, so the mod's Minus must not ignore Alt.
8. The "Selected colony" hotkeys **S, F, W** (and fleet **Space**) do not work on the main map; MapOverlayNone takes them first. "W war view / auto ships": only war view is live.
9. On the map, **A** without Ctrl does nothing (an error click). **Shift+C** also shadows C (Colonies screen): duplicate only, but it is missing from the list.
10. "Systems, Fleets screens: ... Y, F, Home, Alt+Home": only the **Systems** screen has Y, F, Home and Alt+Home. On Systems/Fleets/History, bare `=` does nothing; zoom-in needs Shift (+).
11. Main menu "- / +" are really **Ctrl+-** / **Ctrl+=** (window size). Unlisted main-menu keys: **Home** (open the game folder) and **Alt+V on release** (check for updates).
12. Design "up / down slot": Up/Down fall through to O and open the auto-send-fleet options; the slot does not actually change (DesignUI.java:882-897).
13. Ship combat prompt: Shift/Ctrl+E, A and S are distinct (harmless-colony targeting). The Spies prompt has M, T, Tab and C. Neither is in the prompt list.
14. Correct as stated: K, period, slash, backslash, Delete, comma, semicolon, quote, brackets and backquote are never bound (Backspace is used only inside the design-name field, ConfirmCreateUI.java:309). Ctrl+B in game = B. Ctrl+Shift+M = M everywhere. Ctrl+C = C on the map. '?' is the only character binding.

## Phase-0 verification answers

### 1. Do the listed letter keys ignore modifiers?
Mostly, but not all. On the main map (MapOverlayNone.java):
- Ignore every modifier: **G, D, C, O, Y, N**; the side panel's **Q** (governor), **H** (fleet info) and fleet **L**.
- **S**: Shift is distinct (spy report).
- **F**: Ctrl is distinct (flag); Ctrl+Shift is flag backwards.
- **E / R**: Alt (move all rallies) and Ctrl (rally) are distinct; Shift is ignored.
- **T**: works only with no modifier; Ctrl+T = transports; Shift/Alt+T = error click.
- **A**: only Ctrl+A does anything.
- **W**: Alt+W = grid; Shift/Ctrl ignored.
- **B** (side panel): Shift = minus; Ctrl/Alt ignored.

So Shift+Q, W, E, D and C just repeat the base key, and Shift+A, X, Z do nothing. The surveyor letters are safe **on the map**, but not in the combat prompt (Shift+E, Shift+A distinct). Other screens check modifiers much more (Planets S D W E R G, Load/Save Ctrl+arrows, options Ctrl+C/J/L/R, design Alt+letters).

### 2. Does Alt do anything special?
- The game sets no look-and-feel (default Metal) and has no `JMenuBar` anywhere. So there is no Swing menu activation on Alt, and the `WindowsRootPaneUI` Alt processor is not installed.
- In the game itself, a bare Alt press or release re-runs the map hover, because the hover popup differs while Alt is held (MainUI.java:1522-1532, 698-700). EmpireSystemPanel and PlanetsUI repaint on an Alt change (`repaintOnAltChange`). The advisor avatar hides while Ctrl+Alt is held (AdvisorPanel.java:171).
- Alt chords exist: Alt+L (debug label reload, almost every screen), Ctrl+Alt+E / F (reload labels), Alt+# / Alt+~ (debug test battle, main map), Alt+F9/F10/F11 (combat repulsor debug), Alt+V on release (main menu update check), plus the gameplay Alt chords listed above.
- `RotPUI.keyReleased` consumes every release. That only stops later listeners and InputMap bindings on release; a KeyEventDispatcher sees the release before this.
- Whether a bare Alt tap puts the Windows window into system-menu mode is OS/AWT behaviour that the source cannot settle. Test it at runtime: tap Alt, then press a game letter, and check that it still acts. Alt+Space (system menu) and Alt+F4 are OS-level and reach no game handler.

**Implication for the mod:** never consume bare Shift / Ctrl / Alt press or release events. The game's global `ModifierKeysState` (used by hover, flag colour and click handlers), combat's Shift info view and MainUI's Alt hover all depend on seeing them. Ctrl-tap-to-stop-speech should observe the Ctrl events and pass them on.

### 3. HotSeatDesktop's dispatcher, and real text fields

How the dispatcher works (`ui/multiplayer/HotSeatDesktop.java:129-148`):
- It is registered when a hot-seat / PBEM session opens its desktop (`GameSession.java:528-532`) and removed in `close()`. A newer desktop closes the old one.
- It tracks the set of held key codes (`pressedKeys`): add on press, remove on release.
- When not `covered`, it returns false and passes everything through.
- When covered by the hand-off `HotSeatPrivacyPane` (no PIN), it consumes **every** key event and returns true. A *fresh* Enter press (not auto-repeat, not already held) calls `acknowledge()`.
- When covered by a PIN pane or a private decision panel, it passes events whose source is inside that pane and consumes everything else, so keys never reach the hidden map.
- `HotSeatDesktop.blocksNavigation()` is the public test for "covered".

Coexisting with it:
- AWT calls KeyEventDispatchers in the order they were added. A mod dispatcher installed at agent start therefore runs **before** HotSeatDesktop, because the desktop is created later, at each session open.
- While `HotSeatDesktop.blocksNavigation()` is true, the mod must not act on, or speak, the covered game. It should limit itself to the privacy pane or decision panel, and it must let Enter through on the hand-off pane.
- Treat each claimed chord's press, typed and release events the same way. If the mod passes an Enter press and swallows its release, the code stays in `pressedKeys` and the next Enter is not "fresh", so the hand-off acknowledgement fails.

Order against text fields: KeyEventDispatchers run before the focused component's KeyListeners and its InputMaps (JComponent handles listeners first, then WHEN_FOCUSED / ANCESTOR / IN_FOCUSED_WINDOW bindings). So the mod sees every key first, including those meant for text fields. Note that several game fields register **WHEN_IN_FOCUSED_WINDOW** bindings, which fire while the field is showing, even without focus:
- the PlanetsUI name and notes fields: Esc, Up, Down, Tab, Enter (PlanetsUI.java:244-272);
- ColonizePlanetUI (:129-132), ConfirmCreateUI (:251-254), RacesShipRenameUI (:189-192), SaveGameUI (:373-376): Esc, Enter.

`BaseTextField.processKeyEvent` forwards Tab, on both press and release, to its owner panel's `keyPressed` (BaseTextField.java:47-54).

Real text inputs in the game UI:
- Colonies (Planets) screen: colony name and notes (`BaseTextField`).
- Colonize planet: colony name. Design screen: create-design name (ConfirmCreateUI). Races: ship rename. Save game: new file name.
- Setup race: leader name and homeworld (`JTextField`). The ship-set field is not focusable.
- Compact options: search field (`SearchTextField`).
- Systems screen info panel: system notes (`JTextArea`, SystemInfoPanel.java:281).
- Custom species editor: `RTextField`s (DNAWorkshopUI / SpeciesSettings).
- `StringDialogUI` (a JDialog with a JTextPane; diplomacy uses it) and `ListDialogUI` (a JDialog).
- Hot seat: setup names (`JTextField`), PIN (`JPasswordField`), combo boxes in decision panels.
- Separate windows: the VIP console command field and the GovernorFrame (its own JFrame; only Alt+L).

The JDialogs, the Governor window and the VIP console are separate windows. KeyboardFocusManager dispatchers are global, so the mod sees their keys too and must scope its contexts by focused window.
