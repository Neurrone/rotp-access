# Installation

## Requirements

- Windows.
- Remnants of the Precursors Fusion, release **Fusion-2026-11-28**: the file `rotp-Fusion-2026-11-28-windows.zip` from [its release page](https://github.com/BrokenRegistry/Rotp-Fusion/releases/tag/2026/11/28/0052). It holds `rotp-Fusion-2026-11-28.exe` and a `jre` folder. It needs no installation: extract it to a folder of your own, for example in Documents.

  This is the game release ROTP Access is tested with. Fusion publishes a new release every few days, and any of them can change screens the mod reads, so use this one rather than the latest. Each ROTP Access release names the game release it is tested with here and in its release notes. If the game is a different release, the mod says so when the game starts.
- A running screen reader such as NVDA or JAWS. The mod speaks through whichever screen reader is running, and falls back to Windows speech otherwise.

## Installing

1. Download the [latest ROTP Access release](https://github.com/Neurrone/rotp-access/releases/latest): the file named `RotpAccess-v<version>.zip`.
2. Extract it into the game folder, the folder holding the rotp-Fusion EXE. Keep the zip's folders: it adds a `mods` folder with a `rotp-access` folder inside, and puts `rotp-access-install.cmd` and `rotp-access-uninstall.cmd` beside the EXE.
3. Run `rotp-access-install.cmd` from the game folder. A console window opens, says what it did, and waits for a key.
4. Start the game as usual, with the EXE.

The zip also holds this documentation: open `rotp-access-docs\index.html` in the game folder to read it offline.

The installer copies nothing outside the game folder. It adds the mod's lines to the file the game's EXE reads its Java settings from, named like the EXE with `.l4j.ini` at the end. If you already had that file, the installer first saves a copy of it ending in `.rotpa-backup`, and uninstalling puts it back.

If you extracted the zip somewhere else, give the installer the game folder: from a command prompt, run `rotp-access-install.cmd` followed by the game folder in quotes. You can also drop the game folder onto `rotp-access-install.cmd` in File Explorer.

## Verifying

Start the game. Once it has loaded you should hear:

```text
ROTP Access 0.1.0 loaded
```

Then "Main menu" and the first button.

If you hear nothing:

- Check that `rotp-access-install.cmd` said it installed, and that you started the EXE named in its output.
- Start your screen reader before the game.
- The speech library needs the Microsoft Visual C++ runtime, which most computers have. If the mod loads but never speaks, installing the latest "Visual C++ Redistributable" (x64) from Microsoft may fix it.
- Look in the mod's log file, see [Reporting Bugs](reporting-bugs.md).

## Running the jar

If the game folder holds a rotp-Fusion jar file, the installer also writes `rotp-access.cmd` there. Start the game with that file instead of opening the jar directly. It needs Java 17 or newer on your PATH. Opening the jar directly starts the game without the mod.

## Updating the mod

Close the game, extract the new release on top of the existing files, run `rotp-access-install.cmd` again and restart. Installing again is always safe: it replaces the mod's lines and files, and keeps your settings.

## When the game updates

Each Fusion release has an EXE with a new name, so run `rotp-access-install.cmd` again after you put a new game version in the folder.

A new game version can change screens the mod reads, so update the game only to the release a ROTP Access release is tested with (see Requirements). If you run another release, the mod tells you at startup; if something stops speaking, go back to the tested release.

## Uninstalling

Run `rotp-access-uninstall.cmd` in the game folder. It puts the game's `.l4j.ini` file back as it was, or deletes it if the mod created it, and removes the mod's files. The game then starts without the mod.

Your mod settings stay in `mods\rotp-access` unless you run it as `rotp-access-uninstall.cmd /all`.

You can delete `rotp-access-install.cmd`, `rotp-access-uninstall.cmd` and the mod's documentation afterwards.
