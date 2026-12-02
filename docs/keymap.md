# ROTP Access — key map (APPROVED by the owner 2026-11-29, including the mouse-button keys)

## Rules
- The mod's key dispatcher sees every key first. A chord the mod claims never reaches the game; every other key falls through, so the game's own hotkeys keep working.
- **Every action of every entity is in that entity's action list, with no exception**, whether or not the game also has a hotkey for it. Every on-screen control (button bars, status widgets, alerts, help) is reachable by Tab/arrows and activatable without the game's hotkeys.
- **No mod key may override a game binding without the owner's prior approval.** An override is a chord the game gives its own meaning. A chord where the game just ignores the modifier (Ctrl+C acts as C) loses nothing, but is still listed.
- **Every mod key has a context and does nothing outside it**: it is not claimed there, so the key reaches the game exactly as if the mod were absent. Glances (Ctrl+K, Ctrl+B, Ctrl+.) apply on in-game screens only. Map keys (arrows, sweep, scanner, surveyor, bookmarks, / and Ctrl+/, Shift+C) apply only while the map has focus. Combat keys apply only on the combat screen. Targeting keys apply only while targeting. The F1 help lists only the keys live in the current context.
- The mod settings are a page in the game's own options (see plan.md 6.4); there is no hotkey for them.
- All mod keys are in one table with action ids, so they are **rebindable**: a capture flow in the mod settings writes overrides to `settings.json` and rejects conflicts with other mod keys and with the game hotkeys listed here.
- Context matters. Map-cursor keys apply while the map cursor has focus. When focus is inside a side panel (Tab), the mod yields digits and letters to the game, so its own panel shortcuts work there.
- Mod keys are not active while a real text field has focus (save name, colony name, design name, notes). Only F1 and Escape still work there.

## Everywhere

| Key | Action | Game function shadowed → where it moves |
|---|---|---|
| F1 | Key help for the current context: the mod's keys first, then the game hotkeys live here | game help bubbles → included in the key help |
| Ctrl (tap) | Stop speech | — |
| Ctrl+Up / Ctrl+Down | Review buffer: previous / next line; at the first / last line it re-reads that line and plays the game's miss click | — |
| Ctrl+Left / Ctrl+Right | Previous / next buffer | — |
| Ctrl+Home / Ctrl+End | First / last line of the buffer; in the log, Ctrl+End is the most recent event | — |
| Ctrl+K | Turn and year (in-game screens) | none: no game handler uses K |
| Ctrl+B | Treasury (what the map's treasury widget shows): reserve in BC, tax rate, tax revenue per turn. In-game screens only | in-game Ctrl+B acts as B (raise max bases), which stays on B; the main menu's Ctrl+B (open the latest-release web page) is untouched because the key is not active there |
| Ctrl+. | Research summary: each field's % allocation, project and RP remaining, as the map's research widget shows them. In-game screens only | none: no game handler uses the period key |
| Ctrl+Shift+M | Mod accessibility on / off (always active, even when the mod is off). Off: the mod claims no other key, speaks and draws nothing. In hot seat the state is per player | none distinct: the game ignores modifiers on M, so this only duplicates plain M (manual on the main menu, back to main menu in galaxy setup, manage spies in the spy report, mute in Races), which stays on M |
| Ctrl+Shift+F | Find: a text prompt (letters echoed, Backspace, Enter searches, Escape closes). On the map cursor, the matches are the scanner's last category, "Search results" (one subcategory per scanner category, each thing once; best match, then nearest), left with Ctrl+PgUp/PgDn; on other screens, focus goes to the best match among every control of the screen and Up/Down/Home/End step through the matches, Escape ends | map: acts as Ctrl+F (flag colour), which stays on Ctrl+F |

Hover mirroring: whenever accessibility focus moves onto something the game reacts to on hover (map objects, buttons, list rows, techs, weapon buttons, design components), the mod sends the game a synthetic mouse-move at that control's position. The sighted view then shows the same hover highlight or popup the mouse would. The map cursor is the exception: it does not hover what it is on, so the side panel changes only on Enter, except while targeting an order, where the star under the cursor is hovered for the game's route and ETA preview (owner, 2026-11-30). The OS pointer is not moved; `java.awt.Robot` is used only if a synthetic event turns out not to work for a particular panel.

## Mouse-button equivalents (revision 4: owner's scheme, 2026-11-29)
The game gives many controls different meanings for its mouse buttons: 69 files use right click, 53 middle click, 59 modifier+click and 43 the wheel. The game's own convention, stated in its help texts, is: left = forward / do, right = reverse or the alternative, middle = reset, Ctrl/Shift/Alt+click = special variants, wheel = step. The mod forwards these as the click the game expects, at the focused control's position:

| Key | Sends | Game binding overridden |
|---|---|---|
| Enter | Left click | none (Enter on a mod-focused control is the mod's) |
| Delete | Middle click, everywhere (owner ruling) | none: no game handler uses Delete |
| Backslash | Right click, everywhere (owner ruling) | none: no game handler uses Backslash |
| Ctrl / Shift / Alt + any of these | The same click with those modifiers held | none |
| Left / Right on a stepped control | Wheel step (or the control's own next / prev) | none |

The game does use right click on the map:
- with a fleet being sent, it cancels the order;
- with a system selected, right-clicking another star moves all rally points from the first to the second;
- on the alert box, it shows the alert's system;
- right-drag selects several fleets on the Fleets screen.

Usage hints (ES2 model): a control whose non-left clicks do something says so in a hint part at the end of its readout, e.g. "Backslash: previous value. Delete: reset". The hint can be switched off in settings, and is always in the control's review buffer. Hints come from what the control's handler actually does: declared per control type (e.g. per IParam type), plus the game's own help texts. They are never guessed from appearance.


## Menus, lists, panels, tables

| Key | Action |
|---|---|
| Up / Down | Previous / next item (tables keep the column) |
| Left / Right | Adjust a slider by one step; collapse / expand a tree; previous / next column in a table |
| Shift+Left / Shift+Right | Large slider step |
| Home / End | First / last item; on a slider, minimum / maximum |
| Enter | Activate; on a slider, toggle its lock |
| Escape | Back / close (one layer) |
| Tab / Shift+Tab | Next / previous section; going round (last to first, first to last) plays the game's menu click |
| Alt+Up / Alt+Down | Previous / next group within a section |
| Letters | Type-ahead in pure lists. Where the game binds letters, they stay the game's (use Ctrl+Shift+F instead) |

## Galaxy map (also the Fleets, Systems and History screens)

| Key | Action |
|---|---|
| Arrows | Move the cursor one cell |
| Shift+Arrows | Directional sweep: the first press lists the objects in that direction's 90° fan from the cursor (the anchor; half-open: north runs from exactly northwest up to but not including exactly northeast, which is the east fan's, so the four fans never overlap), nearest first, and jumps to the first. Pressing the same Shift+arrow again goes to the next object in the same fan from the same anchor; Shift+opposite arrow goes back one, and from the first object back to the anchor, which ends the sweep. Shift+perpendicular arrow ends the sweep without moving. A plain arrow, Enter, a scanner jump or the game moving the selection ends the sweep and moves as usual (the next sweep starts where the cursor is) (owner, 2026-11-30). Starting a sweep is announced with the fan's span, the start point (the named system in the start cell, else its coordinates) and the count ("Entities northwest up to northeast of Sol, 7 entities"), each step speaks "2 of 7" plus the glance, and ending one is announced ("Sweep ended") before whatever the ending key says. At the last object the key stays put and speaks just as a step does ("7 of 7", with the glance): no special wording (owner ruling 2026-11-29). If the fan holds nothing visible, the cursor does not move, no sweep starts (an active sweep is kept), and it says "0 entities northwest up to northeast of Sol". (Name "sweep": owner ruling) |
| Alt+Left / Alt+Right | For the fleet or transport at the cursor: jump to its origin / destination |
| Plus / Minus | Cell size larger / smaller (1, 3, 5, 9 ly) |
| Enter | Select what is in the cell (picker if several things are there) |
| Tab / Shift+Tab | Next / previous section, round in screen order: navigation bar (with the turn / year counter before Next Turn), toolbar (regions by Alt+Up/Down), the galactic map, the selection's side panel (including its **action list**), alerts (owner, 2026-11-30) |
| Escape | Back to the galactic map from any other section |
| Ctrl+Up / Ctrl+Down | On the map: review the cursor cell, one thing per line |
| / | Speak the current selection, its coordinates and where it is relative to the cursor (as in Civ-V-Access) |
| Ctrl+/ | Jump the cursor to the current selection (as in Civ-V-Access) |
| Ctrl+C | Jump to your capital |
| Backspace | Return the cursor to where it was before the last jump (during a sweep: to the anchor) |
| Shift+C | Cursor coordinates as "(x, y)", x east and y north, then In Range / In range with reserve fuel tanks / Out of Range, then "In nebula" only when in one; origin (0, 0) is your original homeworld's position, which never moves even if the homeworld is lost |
| Shift+digit | Set bookmark |
| Ctrl+digit | Jump to bookmark |
| Alt+digit | Distance and direction to bookmark |
| Ctrl+Alt+E | Event log as a list (game screen only; elsewhere in a game it is claimed and does nothing, since the game would take it as Alt+E, moving every rally point; also the navigation bar's Event log button, before Next Turn, labelled with the bound keys). A region per turn; Enter on an event with a place moves the cursor there and returns to the galactic map; Escape closes it (owner, 2026-12-02) |
| **Scanner** | |
| Ctrl+PgUp / Ctrl+PgDn | Category |
| Ctrl+Shift+PgUp / Ctrl+Shift+PgDn | Subcategory |
| Alt+PgUp / Alt+PgDn | Item (nearest first) |
| Alt+Home | Move the cursor to the item |
| Alt+End | Repeat the item's distance and direction |
| **Surveyor** (radius around the cursor: default 10 ly, steps of 5, from 5 to 30) | |
| Shift+W / Shift+X | Radius larger / smaller |
| Shift+Q | Star systems by owner |
| Shift+A | Your fleets |
| Shift+Z | Other fleets and monsters |
| Shift+E | Colonizable systems |
| Shift+D | Threat: hostile ships and how soon they can reach the cursor |

**Fleets screen's map only** (owner-approved 2026-11-30; the game binds neither `[` nor `]`; rebindable, context "on the Fleets screen's map"):

| Key | Action |
|---|---|
| [ | Mark the first corner of a box selection at the cursor ("Selection started at (2, 3)") |
| ] | Select the colonies and fleets in the rectangle of cells from the corner to the cursor, through the game's own drag select ("Selected 3 colonies and 2 fleets: Fierias, Thuban, Mirak, Mrrshan Fleet, Mrrshan Fleet") |
| Shift+] | Remove them from the selection ("Unselected ...") |
| / | With several selected: the whole selection ("5 selected: Fierias, Thuban, ...") |
| Ctrl+/ | With several selected: the next selected thing on each press ("2 of 5" and the cell), wrapping |
| Escape | A pending corner: dropped ("Selection cancelled"). A rally, deploy, transport or spending pane open: backs out of it as its Cancel button does (approved override of the game's Escape, which leaves the screen). Otherwise the game's |

On the Fleets screen, Set Rally Points, Deploy Fleets and Send Transports choose their destination in targeting mode on this map (below).

Action lists (inside the side panel, reached with Tab):
- **Fleet:** Move (opens targeting), Change ship counts, Retreat / Guard, Undeploy, Info.
- **Own colony:** Send transports, Abandon, Set / stop rally point, Flag colour, Colony view.
- **Other systems:** Flag colour, Info.
- Flag colour is one dropdown, or one per flag ("Flag 1, top left" .. "Flag 4, bottom left") when the game's "Number of flags" is above 1. On any of them, Delete (middle click) clears every flag and Shift+Delete (Shift+middle click) re-applies Auto-Flag to a scouted system: the mouse-button rule above, no new binding (owner, 2026-12-01).

Choosing an action that needs a target (Move, Send transports, Set rally point, retreat destination) enters **targeting mode**. Focus moves to the map, and **the map's own label becomes the instruction** ("Select destination for <fleet>"). It is spoken on entering, and again whenever focus comes back to the map, until targeting ends. Then:

| Key | Targeting mode |
|---|---|
| Arrows, jumps, scanner, surveyor | Work as usual; the scanner opens on "valid destinations", sorted by travel turns |
| Space | Preview: distance, turns, nebula slowdown |
| Enter | Confirm |
| Escape | Cancel, back to the action list |
| Tab | Back to the side panel (e.g. to change ship counts) |

Range speech (no per-cell spam):
- **Outside targeting mode:** three bands, as the game's "show ranges" display draws them: "In Range" (the filled area, the empire's ship range), "In range with reserve fuel tanks" (out to the outer outline, ship range plus the Reserve Fuel Tanks bonus) and "Out of Range". The mod speaks the new band once when the cursor crosses from one band to another. Nothing is said while it stays in one band.
- **In targeting mode:** "In Range" / "Out of Range" only, using the selected fleet's own range. Each valid destination star also gets its travel turns ("3 turns").

Visuals for sighted onlookers: the map scrolls so the cursor cell always stays visible (only when the cell would otherwise go off screen), and an outline is drawn around the cursor cell. Nothing else is highlighted: the scanner and targeting only move the outline when they move the cursor (Alt+Home, Backspace back), as a normal move does (owner ruling 2026-11-29).

## Tactical combat

| Key | Action |
|---|---|
| Arrows | Move the combat cursor (drives the game's own hovered cell, which the game already outlines) |
| Shift+Arrows | Next occupied cell in that direction |
| Tab | The active stack's action list: Move, Teleport, Fire all, each weapon, each special device, Retreat, Done |
| Enter (on the grid) | In targeting mode: confirm the target. Otherwise: the default action at the cursor (move here / fire all) |
| Space | Preview: path length, which weapons reach, the target's shields and HP |

Choosing Move, Teleport, a weapon or a special device enters targeting mode. The grid's label becomes the instruction ("Select target for Beam Laser", "Select square to move to"), cells say whether they are valid targets, Enter confirms and Escape returns to the action list.
| / and Ctrl+/ | Speak / jump to the active stack |
| Shift+C | The square as "(x, y)", (0, 0) at the bottom left |
| Ctrl+PgUp/PgDn, Alt+PgUp/PgDn, Alt+Home | Scanner over stacks: yours / enemy / missiles / planet |

## Game hotkeys (from the game's own `*_HELP_HK` labels in `lang/en/labels.txt` and the key handlers)

Main map (`MapOverlayNone`, falling through to the side panel):
- **Screens:** G game menu, S systems, F fleets, D design, R/E races, C colonies, T tech, O options.
- **Turn and info:** N next turn, H fleet info under the mouse, Y year display, Shift+S spy report.
- **Cycling:** F2/F3 colonies, F5/F6 colonies that built a ship, F7/F8 threatened colonies (Shift / Ctrl / Ctrl+Shift variants for invasion targets), F9/F10 your fleets, F11/F12 AI fleets, Space/PgDn/PgUp idle fleets (Shift: automated but idle).
- **War view and flags:** W war view, Alt+W grid, Home auto-flag, Alt+Home auto-flag all, Ctrl+F flag colour, numpad * - 9 + (and 7, 8, U, I) flag loops.
- **Orders:** Ctrl+T send transports, Ctrl+A abandon, Ctrl+R rally, Alt+R all rallies, # / ~ fleet commander.
- **Map view:** arrows pan, + - zoom (Alt+- full view), Escape.
- **Selected colony:** 1-5 (+Shift decrease, +Ctrl lock, +Alt smart max) spending sliders, B / Shift+B max bases, S ship design, Q governor, W auto ships, F flag, L.
- **Selected fleet:** 1-9 ship counts, Space send, Tab cycle destination, H, L, Escape.
- **Transports / rally panels:** 1, Space / Enter, Tab, L, Escape.

Other screens:
- **Planets:** up / down scroll, left / right colony, Tab, F, Home, B, 1-5 with modifiers, Ctrl+A, Q, Y, Z (with Ctrl variants), S D W E R (with Alt / Ctrl / Shift variants), G with Ctrl / Shift, F12.
- **Tech:** 1-6 (+Shift), Ctrl+1-6 lock, arrows, =, A / F free tech, G / H / I tech info.
- **Design:** up / down slot, S scrap, R rename, D create, C / Ctrl+C clear, O options, Alt+A/B/E/F/G/H/I/M/P auto designs (+Shift), Shift+Alt hull.
- **Races / intelligence:** up / down empire, Tab, A audience, M mute, R recall, D diplomats, S spies, H tech descriptions.
- **Systems, Fleets screens:** arrows, zoom, Y, F, Home, Alt+Home.
- **History:** 1-0 pace, arrows, zoom, B / F previous / next turn, P pause, R reset.
- **Main menu:** H / F1, - / +, C / Escape continue, R replay last turn, N / Ctrl+N new / quick start, L / Ctrl+L, S / Ctrl+S, T settings, O / M manual, E / X exit, Z, PageUp / PageDown console (claimed by the mod there, with any modifiers, and doing nothing).
- **Setup screens:** B, F, T, M, N, R, G guide, Alt+F / Alt+M / Alt+R defaults, Enter, Escape.
- **Combat:** 1-8 action buttons, arrows, A play / pause, C tactical, N next, R retreat, E / Escape, Shift (hold) info.
- **Prompts:** Y / N, S (bombard target), E / A / S / R / W / H / I / F (combat prompt), 1-6 (diplomatic replies, espionage choice).
- Shift+F1 shows each screen's list (visual only).

Shadowed on the map cursor (yielded again inside the side panel):
- digits with Shift / Ctrl / Alt (bookmarks) shadow the colony slider shortcuts (Shift / Ctrl / Alt + 1-5);
- Shift+Q / W / E / A / D / X / Z (surveyor) shadow letter keys that ignore Shift (Q governor, W war view / auto ships, E races, A, D design);
- arrows and + / - (cursor and cell size) shadow map pan and zoom, which the cursor now drives;
- Ctrl+C acts as C (Colonies screen) in the game, so nothing is lost.
- / and Ctrl+/: no game binding (Shift+/ produces '?', which is the game's help on the map, design, fleets and systems screens, and stays the game's).

Keys no game handler uses on any screen (VK codes never referenced in `ui/`; '?' is the only character-based binding): **K, /, \, [, ], ;, ', comma, period, backquote**, with any modifier. Punctuation positions depend on the keyboard layout; K does not.

Phase 0 task: a verified chord-conflict table produced by reading every `keyPressed` handler (about 40 files), shown to the owner before any binding is implemented.

## To verify in phase 0
- That the listed letter keys really ignore modifiers.
- That Alt does nothing on Windows (the game has no menu bar).
- That the dispatcher sees keys before text-field InputMaps, and coexists with HotSeatDesktop's dispatcher.
