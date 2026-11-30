# Follow-ups

Loose ends found while building and merging, with where they came from. Remove a line when it is done.

- Combat: narration during the game's Auto-Play runs on its thread and is caught by the per-frame check, so it can lag. (phase 5)
- On-demand advisor (phase 8): reached from the F1 key help's Advisor row (owner ruling); its welcome and each element's help are spoken (extras/AdvisorWatch) as the game's hover reaches an element, which the mod's focus does only for elements that have a hover (map controls, side panel, button bar now included). Its round X button is now a map control (MapChrome, 2026-11-29).
- Installer (phase 10): snd-access's installer is a Rust + wxWidgets GUI (cargo, libclang, CMake, Ninja, a wxWidgets build of several GB), not a simple copy; the release ships `rotp-access-install.cmd` instead. Port it when the toolchain and disk allow, with the install logic of deploy.ps1 (ini block, backup, uninstall).
- Dev environment (phase 9): the /eval JShell replaces the game's default uncaught-exception handler, so error pages (ErrorUI) never show in dev runs unless SwingExceptionHandler is put back; the different-build load error was verified that way.
- Error page (phase 9): the different-build message is its fifth line; focus lands on "OS = WINDOWS".

- Hot seat (phase 9): not yet seen live in a real match (each needs several shared turns of staging that this session did not reach): an invasion report, the council vote and ruling under hot seat, diplomatic offers between the two humans, espionage and sabotage missions with their native screens, a seat eliminated mid-match. Walked live in a real two-human match on 2026-11-29: the research decision from a finished field, the auto-resolved battle report, the bombard prompt (screen-audit.md).
- Main menu blank after Cancel on the species page (2026-11-30, turn-81 save, Display Mode Borderless): main menu, New Game, Cancel. The game selects GameUI through its dialog layer (RotPUI.selectDialogPanel) but GameUI stays a child of RotPUI and is not showing; the screen is blank grey, no access screen is active (MainMenuScreen needs the panel showing), and only the game's own keys answer (C continues). Check whether the game does this without the mod; if it does, make the main menu screen active on GameUI selected in the dialog layer, or report it upstream.
