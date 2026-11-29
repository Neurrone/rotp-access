# Owner decisions (planning session, 2026-11-29)

These are settled: don't ask about them again. `plan.md` holds the design detail and `keymap.md` (approved) the keys.

## Scope and architecture
- Target **ROTP Fusion** (`../Rotp-Fusion`) only, not the original base game.
- A standalone javaagent mod in this repo, not a fork, copying the module layout of `../snd-access`.
- Installing Temurin JDK 21, Maven and Gradle via winget is approved. None are installed yet.
- The game's built-in VIP text console is skipped entirely. The mod targets the normal GUI.
- Every screen and mechanic is covered. Excluded: map editor, debug options, test battle.
- Localization: ship English only, with the infrastructure complete, so adding a language means adding only its translation file.

## Map
- The map follows the Civ-V-Access model. It is always live with a cursor, Enter selects, Tab examines the selection (side panel plus action list), and targeting mode is used for orders. There are no star lanes in ROTP.
- 1x1 light-year cells, ES2-style. When a cell holds several objects, its glance lists them and Enter opens a picker.
- Coordinate origin (0, 0) is the player's original homeworld (`Empire.homeSysId`, which is final).
- **Shift+arrows are a "sweep"** (keep that word):
  - The fan is anchored at the first press's cell.
  - Pressing the same arrow again moves to the next item; the opposite arrow goes back.
  - Start and end of a sweep are announced.
  - At the last item, pressing again starts a new sweep from there.
  - An empty fan doesn't move the cursor and says "Nothing <direction>".
- Scanner: the per-other-empire system subcategories come last.
- Surveyor radius: default 10 ly, steps of 5, from 5 to 30.
- Range is spoken only on transitions ("out of range", "in range"). Travel turns are spoken only in targeting mode.
- While targeting, the map's (or the combat grid's) label becomes the instruction, e.g. "Select destination for <fleet>". The same applies to combat weapon and move targeting.
- Visuals: the map scrolls to keep the cursor cell on screen, and an outline is drawn on the cursor cell. When focus moves, the game's hover is mirrored with a synthetic mouse-move.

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
