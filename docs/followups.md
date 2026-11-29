# Follow-ups

Loose ends found while building and merging, with where they came from. Remove a line when it is done.

- Tech news prompt (DiscoverTechUI): the frame-empire mode is implemented but not seen live: it needs a successful tech theft from an empire while two other empires are known to frame (spies placed and a theft rolled during a turn); the reallocate mode was walked live 2026-11-29. (phase 4)
- Hot seat: hot-seat saves go through HotSeatPersistence.save, which needs a hook so they get sidecars. (phase 9)
- Races (phase 7): not reached live yet: the council's accept/reject ruling, the sabotage result screen, the frame-an-empire choice (DiscoverTechUI steal mode), Manage Spies and the Manage Diplomats rows with empires in range, Status charts with many turns of data.
- Combat: narration during the game's Auto-Play runs on its thread and is caught by the per-frame check, so it can lag. (phase 5)
- Front end (audit): the main menu's restart-only state (canRestart) is untested; it needs a display change, and Restart relaunches the JVM.
- Map prompts not seen live: fleet redirect in flight (needs hyperspace communications) and retreat destination. (phase 3)
- Fleets screen (phase 6): a real mass deployment, rally to stargates, stop rallies, cancel transports and undeploy not seen live (need the orders or techs).
- On-demand advisor (phase 8): reached from the F1 key help's Advisor row (owner ruling); its welcome and each element's help are spoken (extras/AdvisorWatch) as the game's hover reaches an element, which the mod's focus does only for elements that have a hover (map controls, side panel, button bar now included). Its round X button is now a map control (MapChrome, 2026-11-29).
- Game over (phase 8): Exit to the main menu (without "A few more turns") not walked live.
