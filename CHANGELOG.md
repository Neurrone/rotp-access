# Changelog

## V0.1.1

- Each ROTP Access release now names the Fusion release it is tested with (Fusion-2026-11-28 for this one); see Installation. If the game is a different release, the mod says so when the game starts and keeps the message in the log buffer.
- Find (`Ctrl+Shift+F`): search the galaxy map by name (the matches become the scanner's last category) or the current screen's controls.
- "Read tooltips automatically": an item's tooltip, such as an option's full guide, is read after it. "Read usage hints automatically" reads the usage hints after the tooltip. Both are on at first, and the UI buffer (formerly the control buffer) shows everything in the same order, one usage hint per line.
- A setting's one-line description is now part of its readout.
- Front-end screens read only what the game draws: option guides only while the game's Guide is on, descriptions only where the page shows them; and they now read text they used to miss (the version link's info box, the chosen species' descriptions, the DNA workshop's description line, the classic settings pages' instruction line, Tune Galaxy's "close this panel first" line, the autoplay warning).
- The DNA workshop's GMO file box opens its list with `Enter`; its files are choices and `Escape` closes it.
- Sweep quarters no longer overlap: `Shift+Up` covers from northwest up to, but not including, northeast, and so on. The start now says "Entities northwest up to northeast of Sol".
- `Home` and `End` on a slider go to its minimum and maximum.
- The map's left-edge controls and main button bar are reachable from the map's examine view; the design dialog's buttons, and Smart Max, Lock and Unlock for several colonies, are now controls.
- Many screens checked in real games, with fixes to what they read.

## V0.1.0

- Initial release.
