# Screen audit

Each screen is done when `GET /coverage` reports nothing uncovered in its main states (or each remaining area is shown, from the game's code, not to be a control and listed in `Coverage.IGNORED`), every control has been operated with the game state confirmed, and the readout matches a `/screenshot` of the same state.

## Combat (phase 5), 2026-11-29

Walked on a quick-start game with a Meklar fleet built at the player's homeworld by `/eval` (war declared), through the real turn flow (Next Turn, the prompt during the turn, the battle, Exit resuming the turn).

| Screen / state | /coverage | Notes |
|---|---|---|
| Combat prompt (MapOverlayShipCombatPrompt, during the turn) | 6 game areas, 0 uncovered (10 mod controls, 4 without a hotspot: the summary and planet lines, and the fleet information toggle, which the game has only as the H/I key) | Coverage now scans a map overlay's sprite fields; while the turn is processing the map's own controls are inert (MainUI.selectSprite, MainButtonPanel.enableButtons) and are skipped. `MapOverlayShipCombatPrompt.mask` (the map darkening) is in IGNORED. |
| Tactical battle, player's stack's turn | 88 areas, 0 uncovered (87 mod controls, all with hotspots) | Grid cells, the battle bar; with an enemy hovered, 90 areas incl. the action buttons, 0 uncovered. |
| Results page | 1 area (Exit), 0 uncovered | On the results page only Exit is live (ShipBattleUI.mouseReleased); Coverage drops the stale grid and bar rectangles there. |

Operated and confirmed: prompt Enter battle, Auto-Resolve, fleet information cycle (pane content matched the screenshot), the war button (disabled when already at war); battle: move, fire all, single weapon in targeting mode, Escape out of targeting, Turn done, Retreat All, Auto-Play, Exit (turn resumed once; the next turn prompt followed). Readouts compared with screenshots: prompt forces and planet lines, cell glances (stacks, hit points, shields, asteroids, planet population and factories), the stack scan overlay, the results page.
