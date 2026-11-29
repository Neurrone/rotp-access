# Reporting Bugs

When something goes wrong, the mod's log file usually says why. It is `rotp-access.log` in the `mods\rotp-access` folder of the game folder. It is started afresh at each launch; the previous launch's log is kept as `rotp-access.log.1`.

When you report a bug, include:

- what you did and what you heard, or what you expected to hear
- `rotp-access.log`, or `rotp-access.log.1` if you have started the game again since
- the save file, if the bug happens in a game. Saves are in the game folder, with the mod's `.rotpa.json` file beside each

Say which version of ROTP Access and of the game you are using. The mod says its version when the game starts.

## The screen reader says "panel"

The mod speaks everything itself, so it keeps the Java Access Bridge out of the game: the screen reader then does not announce the game's own focus changes, such as "panel". If you need the Access Bridge in the game anyway, add a line `"-Drotpa.accessBridge=on"` to the game's `.l4j.ini` (or after `java` in `rotp-access.cmd`).
