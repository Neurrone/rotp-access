# ROTP Access — Claude Code instructions

ROTP Access makes **Remnants of the Precursors (Fusion)** fully playable by blind players using a screen reader. Speech is the only interface: if something fails silently, speaks stale data, or leaves information out, the player has no way to know. A logged failure is actionable; a silent one is invisible.

## Start here
- `docs/decisions.md`: the owner's rulings. Settled, so don't re-ask them.
- `docs/plan.md`: architecture, the full coverage inventory, the map and combat designs, and the phases. Work through the phases in order.
- `docs/keymap.md`: every key. It is **approved** and authoritative over any key named elsewhere.
- `docs/mechanics.md`: the game's mechanics in plain words, with the planned access approach for each.

## Game and references
- Game source: `../Rotp-Fusion` (Java 17, Maven, Swing; upstream https://github.com/BrokenRegistry/Rotp-Fusion). Read the source to answer any question about the game; it is unobfuscated, so there's no decompiling.
- Infrastructure to copy: `../snd-access`, a Java 8 javaagent mod for a libGDX game. Its `contracts`/`core`/`host`/`devrepl` modules are engine-agnostic. Read its `CLAUDE.md`; its conventions apply here unless this file or `docs/` says otherwise.
- Design rulebook: `../endless-space-2-access/docs/generic/` (graph UI, buffers, input, tooltips, widgets, dev server, performance, making-screens-accessible).
- Engine-free map logic to port: `ScannerCursor.cs`, `ScannerTable.cs`, `ScannerWalk.cs`, `InspectGrid.cs` and `CellSkip.cs` in `../endless-space-2-access/ES2Access/ES2/UI/`, and `Core/Speech/CompassDirections.cs`.
- Map interaction model: `../Civ-V-Access`. See its `README.md` and the `src/dlc/UI/InGame/` headers: CursorCore, SurveyorCore, the Scanner*, UnitTargetMode.
- Speech: Prism, vendored and committed in `third_party/prism/` (`prism.h` is authoritative for this dll's error codes).

## Environment facts
- No JDK, Maven or Gradle was installed at planning time. Installing Temurin JDK 21, Maven and Gradle with winget is approved.
- ROTP keeps `Remnants.cfg` and saves **next to its jar** (`Rotp.jarPath()`). Dev runs use their own copy of the jar in `devgame/` (gitignored), never the player's install.
- **Always pass a program argument** (e.g. `arg1`): with none, the game relaunches itself with more memory (`Rotp.java:112-113`), and the agent would be lost.
- The Windows release is a launch4j EXE with a bundled JRE. The player deploy adds `-javaagent:` via its `.l4j.ini` (verify in phase 0).
- The turn runs on a `NextTurnProcess` thread that calls the Swing UI directly and sleep-polls while each prompt is up. Mod hooks must only enqueue; all mod logic runs on the EDT.

## Conventions (in addition to snd-access's)
- Never cache game state; re-read it when speaking. Speak only what the sighted UI would show (fog of war).
- Game text comes through the game's own `text(...)`/labels; mod text comes from `Loc` tables (English only for now; adding a language is adding its file).
- Every mod key lives in the one key table, with its context; it does nothing outside that context. Before binding any key that overrides a game binding, tell the owner and get approval.
- Every action of every selectable entity is in its action list, showing only the actions valid right now.
- Commit only when the owner asks. Commits are unsigned (owner's global preference).
