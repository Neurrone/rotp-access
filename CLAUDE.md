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
- The Windows release (`rotp-Fusion-<date>-windows.zip` on the game's GitHub releases) is `rotp-Fusion-<date>.exe` (launch4j 3.14, GUI header, the mini jar wrapped inside the EXE) plus `jre\` (bundled JRE 25). The EXE runs `jre\bin\javaw.exe -Xms2000m -Xmx3500m <ini options> -classpath "<exe>;anything" rotp.RotpGovernor`, with no program argument. The player deploy adds the agent through its `.l4j.ini`.
- The turn runs on a `NextTurnProcess` thread that calls the Swing UI directly and sleep-polls while each prompt is up. Mod hooks must only enqueue; all mod logic runs on the EDT.

## Build and dev loop
- `tools/build-game.ps1` builds the game's compressed "mini" jar from `../Rotp-Fusion` (oggenc and cwebp from its repo root) into `devgame/rotp.jar` and deletes the game's multi-GB `target/`. The mod compiles against `devgame/rotp.jar` (`gameJar` in gradle.properties). Disk is tight: never keep the uncompressed jars.
- Gradle runs with no daemon (`org.gradle.daemon=false` in gradle.properties): on Windows a daemon inherits the output handles of the build that started it and outlives it, so a caller reading that output (a pipe, a script, an agent's tool call) hung after the build had finished. Builds are plain `gradle build`, from any shell, piped or not; a module build takes about 10 s.
- `gradle build` builds and tests all five modules; `gradle :module:build` then `curl -X POST localhost:8771/reload` hot-reloads core and module code. Host, contracts and devrepl changes need a game restart.
- `run-dev.ps1 [-NoBuild] [-Speak] [-Save <file.rotp>]` launches the game from `devgame/` with the agent and the dev server on 127.0.0.1:8771, speech muted unless `-Speak` (the `/speech` tap records everything); `curl -X POST localhost:8771/mute -d off` makes a running muted game audible (speech and sound effects; music from the next screen), `-d on` mutes it again. Wait with `curl --retry-connrefused .../health`. Stop the game with `tools/stop-game.ps1` (only the game's JVM, never other Java processes).
- Dev endpoints: `/eval` (JShell; game, contracts and host types, not module types), `/input` (a key verb with optional `ctrl+`/`shift+`/`alt+`, `key:<VK>`, `type:<text>` or an action id; it runs the mod's path, then delivers unclaimed keys to RotPUI, so it works with the game window in the background), `/screenshot`, `/gui` (game panel, glass pane, map overlay, access screen and graph), `/buffers`, `/speech?since=N`, `/log?since=N`, `/wait`, `/reload`, `/module` (generation and leak canary).
- The mod's log is also written to `rotp-access.log` beside the agent jar (a player's `<game>\mods\rotp-access`; dev: `host/build/libs`), started afresh each launch with the previous kept as `.1`. Startup removes stale module copies (`rotpa-module-gen*.jar`) from the temp folder; copies a running game holds stay.
- The agent keeps the Java Access Bridge out of the game's JVM (empty `javax.accessibility.assistive_technologies`, set in premain before AWT starts), so the screen reader does not announce Swing focus changes; `-Drotpa.accessBridge=on` keeps it.
- `sounds/` holds the mod's own copies of game sounds the game cannot play (its `click_menu.ogg` decodes to 0 frames). The module looks in `<agent jar folder>\sounds` (the host sets `rotpa.home`); `run-dev.ps1` points `-Drotpa.sounds` at the repo's folder. `deploy.ps1` and `build_release.ps1` copy it into `mods\rotp-access\sounds`.
- Hooks only queue (`Dispatcher.gameEvent`); the module drains them on the EDT each pump tick (30 ms). New hooks go in `RotpaAgent`'s tables and need a restart.
- The launch4j EXE runs `rotp.RotpGovernor` with a 3500 MB max heap, so the game's relaunch-with-more-memory path never triggers there even without a program argument.

## Player deploy and release
Verified 2026-11-29 on the official 2026-11-28 Windows release (the game commit in `devgame/rotp.jar.commit`), installed in a folder whose path has a space:
- launch4j reads `<exe base name>.l4j.ini` beside the EXE: one JVM option per line, `#` lines are comments, the options go after its own `-Xms/-Xmx` and before `-classpath`. It expands `%EXEDIR%` (the EXE's folder), so the ini needs no absolute paths.
- An option whose path has a space must be quoted on its line (`"-javaagent:%EXEDIR%\mods\rotp-access\rotpa-host-all.jar"`); unquoted, javaw exits with code 1 and nothing is shown.
- A UTF-8 BOM ends up glued to the first option (`ï»¿"-javaagent:...`) and javaw exits with code 1, silently. The ini must be written without one.
- With the ini patched the mod loads from `<game>\mods\rotp-access\`, Prism picks the running screen reader, and the game's config and saves stay beside the EXE (`Rotp.jarPath()` is the EXE's folder).
- `<exe> --l4j-debug` writes `launch4j.log` beside the EXE with the exact java command line: the first thing to check when a deployed launch does nothing.
- `JAVA_TOOL_OPTIONS='-Drotpa.dev=1 -Drotpa.dev.port=<port> -Drotpa.nospeech=true'` set in the environment before starting the EXE (or rotp-access.cmd) turns on the dev server in a deployed launch without touching the ini.
- `deploy.ps1 [-GameDir <folder>] [-Uninstall [-RemoveSettings]] [-NoBuild] [-JvmOption ...]` installs into a game folder from the repo (gradle build first) or from a release (it sits in the release's `mods\rotp-access\`): copies the jars, prism.dll and its LICENSES into `<game>\mods\rotp-access\`, writes a marked block into each `rotp*.exe`'s ini (backup `<ini>.rotpa-backup` once, or a `<ini>.rotpa-none` marker when there was no ini; re-runs replace the block), and writes `rotp-access.cmd` (the jar launcher, always passes `arg1`) when the folder has a `rotp*.jar`. It refuses while the game runs from that folder. Uninstall restores the backup (or strips only the block when the player edited the ini since) and keeps `settings.json` unless `-RemoveSettings`.
- `build_release.ps1` builds `releases\RotpAccess-v<modVersion>.zip` (root = the game folder: the install/uninstall `.cmd`s from `release\`, the player docs as `rotp-access-docs\` (the mdBook built from `docs_src/` by `build_docs.ps1`, which needs `mdbook` on PATH; the changelog is one of its pages, not a file in the zip root), and `mods\rotp-access\`). It requires a `## V<modVersion>` section in CHANGELOG.md. `create-release.ps1 v<modVersion>` publishes it to GitHub (needs a pushed tag and an `origin`). The release triggers `build-docs.yml`, which deploys the docs to Pages from the tag (the repo's `github-pages` environment allows `v*` tags since 2026-11-29); `gh workflow run build-docs.yml --ref main` redeploys them by hand.
- `.cmd` files must keep CRLF line endings (`.gitattributes`).
- Player docs: `docs_src/` (mdBook; `docs_src/src/SUMMARY.md` lists the pages; the changelog page includes `CHANGELOG.md`). `.github/workflows/build-docs.yml` builds and deploys them to GitHub Pages on a release or by hand. Keep them in step with `docs/keymap.md` and the key table when keys change.

## Conventions (in addition to snd-access's)
- Never cache game state; re-read it when speaking. Speak only what the sighted UI would show (fog of war).
- Game text comes through the game's own `text(...)`/labels; mod text comes from `Loc` tables (English only for now; adding a language is adding its file).
- Every mod key lives in the one key table, with its context; it does nothing outside that context. Before binding any key that overrides a game binding, tell the owner and get approval.
- Every action of every selectable entity is in its action list, showing only the actions valid right now.
- A screen is done only when its audit is recorded in `docs/screen-audit.md`: `GET /coverage` reports nothing uncovered in each main state (or each remaining area is shown, from the game's code, not to be a control and listed in `Coverage.IGNORED`), every control has been operated with the game state confirmed, and the readout matches a `/screenshot` of the same state. Every node that stands for something drawn sets `NodeVtable.hotspot`.
- Focus on an element of a scrolling area (a table, a list, a scrolled page) scrolls the game's view so that element is visible, through the game's own scrolling (its scroll methods or fields, or `ensureIndexIsVisible`/`scrollRectToVisible` for Swing). Onlookers see what the player is on, and a painted control is only clickable where it is drawn. An element is never declared unreachable because it is scrolled out of view: the whole list is in the graph, whatever the game draws.
- Commit as work lands: at each finished, building step (owner ruling 2026-11-29: autonomous work commits as it goes). Commits are unsigned (owner's global preference).
