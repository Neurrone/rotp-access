# Follow-ups

Loose ends found while building and merging, with where they came from. Remove a line when it is done.

- Design screen: the deploy dialog's buttons are reachable only as the name field's Enter and Escape; every on-screen control must be reachable on its own (remove them from Coverage.IGNORED and declare them). (phase 4 report)
- Tech news prompt (DiscoverTechUI): the reallocate and frame-empire modes are implemented but never seen live. (phase 4)
- Design screen: the governor's auto-design count (Alt+wheel) and the Shift/Ctrl wheel steps on auto counts are not reachable. (phase 4)
- Sliders: Home/End to minimum/maximum (keymap) is not implemented anywhere yet. (phases 1, 4)
- Options search results: focus does not point the sighted view at the focused result. (phase 1 merge)
- Map: a coverage check of its own (every visible star, fleet and transport reachable by cursor, scanner and sweep), since /coverage scans fields and Swing controls, not map sprites. (phase 2 merge)
- Hot seat: hot-seat saves go through HotSeatPersistence.save, which needs a hook so they get sidecars. (phase 9)
- SelectNewTechUI: the game's own Up/Down may overrun its list with more than 10 techs (game bug; the mod never sends it those keys). (phase 4)
