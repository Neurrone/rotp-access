# Loadstone support for ROTP Access: what the installer has to do

Hi! I'd like to publish ROTP Access through Loadstone. It's a screen-reader accessibility mod for Remnants of the Precursors (the Fusion fork, https://github.com/BrokenRegistry/Rotp-Fusion), at https://github.com/Neurrone/rotp-access. I read SPEC.md, and almost everything maps onto existing steps. Two things don't, both in how the game has to be told to load the mod. Here is the whole install, then what's missing.

## The game

- Java (Swing), released as a standalone download from GitHub only (no Steam/GOG). The Windows zip holds a launch4j EXE named after the game version, e.g. `rotp-Fusion-2026-11-28.exe`, plus a bundled JRE in `jre\`. Some players run the jar instead (`rotp-<version>.jar`) with their own Java.
- Every game release changes those file names. The folder has no file with a fixed name to detect it by.

## What our installer does (today a PowerShell script behind a .cmd)

1. **Copy the mod files** into `<game>\mods\rotp-access\`: two jars (the agent and the module) and `prism.dll` (with its licenses). `extract-archive` covers this.
2. **Make the EXE start the JVM with our agent.** launch4j reads `<exe base name>.l4j.ini` from beside the EXE: plain text, one JVM option per line, `#` comments, no `key=value` structure. It appends those lines to the JVM command line after its own `-Xms/-Xmx`. We need three lines there:
   ```
   "-javaagent:%EXEDIR%\mods\rotp-access\rotpa-host-all.jar"
   "-Drotpa.module=%EXEDIR%\mods\rotp-access\rotpa-module.jar"
   "-Djna.library.path=%EXEDIR%\mods\rotp-access"
   ```
   Facts we verified on the real release (launch4j 3.14):
   - launch4j expands `%EXEDIR%` itself, so the lines need no absolute paths and survive moving the folder.
   - Each line has to be quoted, or a game folder with a space in its path breaks the launch.
   - The file usually doesn't exist yet. When it does, the player may have their own lines in it, which must survive.
   - **A UTF-8 byte-order mark breaks the launch**: launch4j glues it onto the first option and javaw exits with code 1 and no message. So a created file must have no BOM, and an existing file with one should have it stripped.
   - There can be more than one `rotp*.exe` in a folder. We write an ini for each.
   - The game must not be running while we write (Loadstone already warns).
3. **Jar players**: we drop a `rotp-access.cmd` beside the jar that finds `rotp*.jar` itself and runs java with the same three options plus a program argument. That's a static file `extract-archive` can place.
4. **Uninstall**: delete our files and take our three lines back out of the ini, leaving the player's own lines. If we created the ini, delete it.

## What Loadstone would need

1. **Game detection without fixed names**: `markers` that accept globs (`rotp*.exe`, `rotp*.jar`), or another way to recognise the folder. Our game package would only declare the `standalone` distribution.
2. **A step that keeps a set of plain lines in a text file**, since `edit-ini` only edits `key=value` lines. For example an `edit-lines` step, or `ensure-line` / `remove-line` ops on `edit-ini`, that:
   - adds the lines if missing (idempotently, e.g. as a marked block), leaving every other line as it was;
   - creates the file if missing, **without a byte-order mark**;
   - has an uninstall counterpart that removes exactly those lines, and deletes the file if it only held them.
3. **A file name derived from a glob match**, because the ini's name follows the versioned EXE's. For example, run a step once per match with a token for the matched file's stem: `"forEach": "${gameDir}/rotp*.exe"`, `"file": "${gameDir}/${match.stem}.l4j.ini"`. Without this, `createIfMissing` can't name the file.

With those three, our manifest would be: extract the archive into `${gameDir}/mods/rotp-access`, plus the jar launcher, then one line-editing step per `rotp*.exe`, with its uninstall counterpart. The same features would help any launch4j- or Java-agent-based mod, and any game that reads JVM or engine options from a plain text file.

Happy to send a PR for any of this if you tell me the shape you'd prefer.
