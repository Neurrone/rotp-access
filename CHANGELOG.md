# Changelog

## V0.1.2

- Every screen re-verified against what the game draws: text that was drawn but not read is now read, and text the game does not show (advisor and guide help while they are off, info panels before their click) is no longer read or kept in the UI buffer.
- Map cells always end with their coordinates. Fleet destinations are said only where the game shows them, named as their cell is, with coordinates.
- Shift+Tab is the previous section in the map's panels; Escape goes back to the map. The map is silent while a turn is being processed.
- The species colour, the main menu's language and the design screen's tint are dropdowns. The picker for a cell with several things opens without a prompt.
- The research screen's tech tree is a grid of tier columns; G, H, I or Backslash on a tech opens the game's info panel for it.
- Nebulae are announced when the cursor enters or leaves one, like range; cells no longer repeat "Nebula". Range and nebula changes are said however the cursor moved: arrows, jumps, or the game selecting something. `Shift+C` adds whether the cell is in range, and "In nebula" when it is.
- The map cursor follows a selection the game makes, also while the side panel is open.
- Other empires' fleets always say Ally or Enemy. A deployed fleet offers its ship counts. Controls the game shows greyed, such as Set Rally Point with one colony, are read as unavailable.
- Empty lists say "None". Colours the game uses for meaning are read as words (a governed colony, alert rows, planet types, a system with an event, the default ship design).
- "ROTP Access" is the first entry of the game's settings pages; sub-menu buttons no longer read a "Default" the game does not show.
- In the DNA workshop, Escape on the guide popup says "Guide closed".
- After an action changes the side panel's card, focus goes to the new card's first item.
- Tech news buttons say their key digit, as the game draws it ("2, +25%").
- Front-end screens read only what the game draws: option guides only while the game's Guide is on, descriptions only where the page shows them; and they now read text they used to miss (the version link's info box, the chosen species' descriptions, the DNA workshop's description line, the classic settings pages' instruction line, Tune Galaxy's "close this panel first" line, the autoplay warning).
- The DNA workshop's GMO file box opens its list with `Enter`; its files are choices and `Escape` closes it.

## V0.1.1

- Each ROTP Access release now names the Fusion release it is tested with (Fusion-2026-11-28 for this one); see Installation. If the game is a different release, the mod says so when the game starts and keeps the message in the log buffer.
- Find (`Ctrl+Shift+F`): search the galaxy map by name (the matches become the scanner's last category) or the current screen's controls.
- "Read tooltips automatically": an item's tooltip, such as an option's full guide, is read after it. "Read usage hints automatically" reads the usage hints after the tooltip. Both are on at first, and the UI buffer (formerly the control buffer) shows everything in the same order, one usage hint per line.
- A setting's one-line description is now part of its readout.
- Sweep quarters no longer overlap: `Shift+Up` covers from northwest up to, but not including, northeast, and so on. The start now says "Entities northwest up to northeast of Sol".
- `Home` and `End` on a slider go to its minimum and maximum.
- The map's left-edge controls and main button bar are reachable from the map's examine view; the design dialog's buttons, and Smart Max, Lock and Unlock for several colonies, are now controls.
- Many screens checked in real games, with fixes to what they read.

## V0.1.0

- Initial release.
