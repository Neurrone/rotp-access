# Galaxy map inventory (state, actions, model calls)

Implementation inventory for the galaxy map, its side panel and its prompts. Keys are in `chord-conflicts.md` and `keymap.md`; this file covers state, actions and model calls.
All paths are relative to `Rotp-Fusion/src/rotp/`. Line numbers are from the checkout read on 2026-11-29.

## 1. Main map: selection, coordinates, overlays, turn processing

### 1.1 Selection state (MainUI)
All selection state is in session variables, so it survives screen switches but is per session (`sessionVar(...)`).

| State | Getter / setter | Notes |
|---|---|---|
| Clicked (selected) sprite | `clickedSprite()` / `clickedSprite(Sprite)` ui/main/MainUI.java:791-797 | Setter also stores `lastSystemSelected` when it is a `StarSystem` (:795-796). |
| Last selected system | `lastSystemSelected()` / `(Sprite)` MainUI.java:788-789 | Used by flag cycling (overlay/MapOverlayNone.java:397) and `reselectCurrentSystem()` (MainUI.java:818-821). |
| Hovering sprite | `hoveringSprite()` / `hoveringSprite(Sprite)` MainUI.java:799-806 | Setter shows the side panel if the sprite has one and no turn is running (:804-805). |
| Last hovering sprite | `lastHoveringSprite()` MainUI.java:807-808 | Used to send `mouseExit`. |
| Map hover (raw) | `GalaxyMapPanel.hoverSprite` field ui/main/GalaxyMapPanel.java:165 | Package-private; set by `mouseMoved` (:1440) and `advanceMap()` (MainUI.java:915). `clearHoverSprite()` :201. |
| What the side panel shows | `SpriteDisplayPanel.spriteToDisplay()` ui/main/SpriteDisplayPanel.java:171-178 | **Hovering wins over clicked.** The mod must clear the hover (`hoveringSprite(null)`) after selecting, or a mouse resting on the map changes the panel. |
| `isClicked(s)` / `isHovering(s)` | ui/map/IMapHandler.java:76-77 | Identity compare with the above. |

Selection paths (all EDT):

| Call | file:line | What it does |
|---|---|---|
| `clickingOnSprite(o, count, right, click, middle, e)` | MainUI.java:667-690 | The map mouse path (GalaxyMapPanel.mouseReleased :1525-1526). If the overlay consumes clicks, only next-turn sprites react (:670-675). Else offers the sprite to `displayPanel.useClickedSprite` first (:677); if the panel did not use it, calls `o.click(...)`, then if `o.persistOnClick()`: right click → `handleRightClick`, else `clickedSprite(o)` (:680-688). |
| `selectSprite(...)` | MainUI.java:513-536 | Same as above but sets `clickedSprite` **without** the `persistOnClick()` check (so enemy fleets/transports can be selected). Used by the VIP console (ui/vipconsole/VIPFleetView.java:276). |
| `selectSystem(StarSystem)` | MainUI.java:537-547 | `sys.click(...)`, clears hover, `clickedSprite(sys)`, then **recentres on the player's empire bounds, not on the system** (:542-545). Use `clickingOnSprite` + `recenterMapOn` instead. |
| `handleRightClick(s)` | MainUI.java:691-695 | Right click on a star while a star is selected → `player().changeRalliesFromAToB(selected, s)`. |
| `clickingNull(cnt, right)` | MainUI.java:663-665 | Click on empty space → `displayPanel.useNullClick`. |
| `hoveringOverSprite(o, bypassMouse)` | MainUI.java:697-736 | Ignored when the mouse is off the map unless `bypassMouse` (:702-704). Hovering a star while a fleet is selected re-sends the fleet to the panel (`useClickedSprite(clickedSprite())`, :715-723) - this is how a fleet's tentative destination is previewed. Then overlay, then `displayPanel.useHoveringSprite(o)` (:727); unused → becomes `hoveringSprite`. |
| Keyboard cycling | MapOverlayNone.java:426-495 | `goToSystem`: `hoveringOverSprite(sys, true)` + `clickedSprite(sys)` + `recenterMapOn(sys)` (:431-435); in transport/relocation mode it hovers and clicks the target instead (:421-430). Fleets: `clickingOnSprite(fleet,...)` + `recenterMapOn(fleet)` (:474-475). This is the model the mod should copy. |
| `StarSystem.click(...)` | model/galaxy/StarSystem.java:944-947 | Empty: selecting a star has no side effect beyond `clickedSprite`. |
| `persistOnClick()` | StarSystem.java:709 (true); ShipFleet.java:225 and Transport.java:72 (only the player's own) | Enemy fleets/transports are hover-only via the mouse path. |

Ordering of hit tests (for "what is under the cursor" parity): next-turn sprites, map controls, base controls, overlay mask, then (Ctrl) systems, ships of `player().visibleShips()`, flight paths, systems (GalaxyMapPanel.java:1178-1280). Stars: hidden when `!displayed` or `player().hiddenSystem(sys)` (StarSystem.java:930-934). Display priority: star 6 (StarSystem.java:269), fleet 8 (ShipFleet.java:137), transport 8 (Transport.java:68).

### 1.2 Map coordinates and view
State is **static**, shared by every GalaxyMapPanel (main, fleets, systems, history) (GalaxyMapPanel.java:145-149).

| Item | file:line | Use |
|---|---|---|
| Galaxy size (ly) | `sizeX()` (package) / `sizeY()` GalaxyMapPanel.java:214-215; `galaxy().width()/height()` model/galaxy/Galaxy.java:194-195 | Bounds for the cursor. |
| Scale = ly visible across the panel | `scaleX()`, `scaleY()` public GalaxyMapPanel.java:219-220; `scaleX = scaleY*w/h` (`setScale` :348-357) | Zoom. Min 4 ly, max `2*maxScale()` (`adjustZoom` :547-556, animated by `zoomTimer` :1319-1335). |
| Centre | `center` Location; `centerX(float)`/`centerY(float)` public setters :210-211; getters are package-private :212-213 | `center` is the same object as `MainUI.mapFocus()` (MainUI.java:779-786) after `recenterMap` (:543). |
| Visible world rect | `mapMinX = cx-0.4*scaleX`, `mapMaxX = cx+0.6*scaleX` (same for Y) GalaxyMapPanel.java:206-209 (private) | The focus point sits at 40% of width/height, not the middle. |
| World → pixel | `mapX(float)`, `mapY(float)` public :324-331 = `((x-cx)/scaleX+0.4)*width` | Outline a cell: pixel rect from `mapX(x0)..mapX(x0+s)`, `mapY(y0)..mapY(y0+s)`. ROTP y grows downward. |
| ly → pixels | `scale(float d)` public :309-311 | Cell size in pixels. |
| Pixel → world | `objX/objY` private :314-321 | Not needed by the mod. |
| Scroll to a point | `recenterMapOn(IMappedObject)` public :529-534 → `recenterMap` clamps to galaxy, moves `mapFocus`, clears the range map (:535-546) | `Location` implements `IMappedObject` (model/galaxy/Location.java:21), so the mod can pass a `new Location(x,y)`. "Keep visible": check `0 <= mapX(x) < getWidth()` first; recentre only when outside. |
| Fit a box | `setBounds(x1,x2,y1,y2)` :340-347 | Changes scale; used by `selectSystem`. |
| Drag | `dragMap(dx,dy)` :1286-1317 | Mouse only. |
| Paint hook | `GalaxyMapPanel.paintComponent` :389-390 draws the buffer then `parent.paintOverMap(this, g2)`; MainUI.paintOverMap :842-847 calls `overlay.paintOverMap` | Hook after :390 for the cursor outline (drawn over overlays). The map buffer itself is repainted on every paint (:384), so no stale buffer issue. |
| Turn-time save/restore | `saveMapState()` / `restoreMapState()` MainUI.java:237-266 | Called from the turn thread (model/game/GameSession.java:1553, :1748). |
| Grid | `drawGrids` :651; `gridOrigin()` MainUI.java:823-830 (circular grid round the selection) | The game's own grid is visual only. |

### 1.3 Overlays (IMapOverlay)
Field `MainUI.overlay` (MainUI.java:136); `overlay()` getter :290; `setOverlay` :289; `clearOverlay()` → `overlayAdvice` or `overlayNone` (:168-171). Instances are built once in the constructor (:187-201).
Interface ui/main/overlay/IMapOverlay.java:15-69: `hoveringOverSprite`, `advanceMap`, `paintOverMap`, `handleKeyPress`, `handleKeyReleased`, `consumesClicks` (default true: map clicks blocked, :63), `masksMouseOver`, `canChangeMapScale` (default false), `hideNextTurnNotice` (default true), `drawSprites`.
Keys go to the overlay first, then fall through to `overlayNone` (MainUI.java:1520-1535).

| Overlay | Set by (MainUI) | file:line |
|---|---|---|
| `MapOverlayNone` | default, `clearOverlay` | :201, :170 |
| `MapOverlayAdvice` | `showAdvice(key, emp, v1, v2, v3)` | :298-303 |
| `MapOverlayMemoryLow` | `showMemoryLowPrompt()` | :377-381 |
| `MapOverlayJava32Bit` | `showJava32BitPrompt()` | :382-386 |
| `MapOverlayAutosaveFailed` | `showAutosaveFailedPrompt(err)` | :387-391 |
| `MapOverlayBombardPrompt` | `showBombardmentPrompt(sysId, fl)`, `showHotSeatBombardPrompt` | :392-396, :430-434 |
| `MapOverlayBombardedNotice` | `showBombardmentNotice`, `showBombardmentResult` | :397-406 |
| `MapOverlayShipCombatPrompt` | `showShipCombatPrompt(mgr)` | :407-411 |
| `MapOverlayColonizePrompt` | `showColonizationPrompt(sysId, fl, d)`, hot-seat variant | :412-420, :426-429 |
| `MapOverlaySpies` | `showSpyReport()` | :421-425 |
| `MapOverlayEspionageMission` | `showEspionageMission(esp, empId)`, hot-seat variant | :435-444 |
| `MapOverlayShipsConstructed` | `showShipsConstructed(map)` | :445-452 |
| `MapOverlaySystemsScouted` | `showSystemsScouted(map)` | :453-460 |
| `MapOverlayAllocateSystems` | `allocateSystems(map)` | :461-469 |

Detect "a prompt is up": `mainUI().overlay() != overlayNone` (the `overlayNone` field is private, so compare `overlay() instanceof MapOverlayNone`). Leaving a prompt: `resumeTurn()` = `clearOverlay()` + `session().resumeNextTurnProcessing()` (MainUI.java:918-922); outside a turn `resumeOutsideTurn()` (:923-927). `advanceMap()` (:912-917) is what "click to continue" calls. Details per overlay in section 4.

### 1.4 "Turn is processing"
- `GameSession.performingTurn()` static, MainUI's `enableButtons()` is `!performingTurn()` (MainUI.java:512; model/game/GameSession.java:515). Field `performingTurn` is a plain static boolean (not volatile) written by the turn thread (GameSession.java:169, :1548, :1816).
- `MainUI.displayNextTurnNotice()` = performing turn and the overlay does not hide it (MainUI.java:645-649); the progress text is `NoticeMessage.title()` / `step()` (ui/NoticeMessage.java:19-43), set by `NoticeMessage.setStatus/resetSubstatus` from the turn thread (GameSession.java:1551, :1688, :1700).
- Details in section 5.

## 5. Turn flow and visibility

### 5.1 Next Turn
| Step | file:line |
|---|---|
| Triggers: Next Turn button (`MainButtonPanel` :285-286), N key (MapOverlayNone.java:236-243), both call `parent.handleNextTurn()` (= `displayPanel.handleNextTurn()` → current card's `handleNextTurn`, MainUI.java:470, SpriteDisplayPanel.java:92) then `session().nextTurn()`. Ignored while `performingTurn` (MainButtonPanel.java:270-276). | ui/main/MainButtonPanel.java:270-286 |
| `GameSession.nextTurn()` → hot-seat/rostered branches, else `nextTurnLoop()`: sets `performingTurn = true`, starts `new Thread(nextTurnProcess(), "NextTurnProcess")` | model/game/GameSession.java:1397-1419 |
| Phases on that thread: PREPARE (clears alerts, scouted, ships constructed, allocation requests :1567-1576), LAUNCH `gal.preNextTurn()` (:1579), MOVEMENT `advanceTime()` + `moveShipsInTransit()` (:1590-1595), COUNCIL, EMPIRE_TURNS (+ `setVisibleShips(true)` :1606-1609), SPACE_COMBAT `postNextTurn1()` (:1619), INVASIONS (:1632), POST_COLONIZATION (:1645), DIPLOMACY `assessTurn()` (:1653), DECISIONS (:1660), SpyReportAlert (:1674-1680), REFRESH (:1682-1694), autosave (:1700), allocate pop-up (:1707-1711) | GameSession.java:1544-1711 |
| Between phases: `processNotifications()` (:1847) → `DesktopTurnNotificationSink.deliver` (ui/DesktopTurnNotificationSink.java:15-27) → `RotPUI.processNotifications` → each `tn.notifyPlayer()` **on the turn thread** (ui/RotPUI.java:255-277). Notifications are sorted by `compareTo` (GameSession.java:1874). | GameSession.java:1847-1887 |
| Waits: a prompt calls `session().pauseNextTurnProcessing(s)` (sets `suspendNextTurn`, :343-348); the turn thread then loops in `waitUntilNextTurnCanProceed()` = `while (suspendNextTurn) sleep(200)` (:1420-1423); `resumeNextTurnProcessing()` clears it (:349-352), normally via `MainUI.resumeTurn()`. | GameSession.java:343-352, 1420-1423 |
| End: `showDisplayPanel()`, `selectMainPanel()`, `notifications().clear()`, minimum 500 ms (:162, :1716-1737); `finally`: `restoreMapState()`, memory-low prompt, then `performingTurn = false` (:1746-1816). | GameSession.java:1716-1816 |
| Turn / year: `galaxy().currentTurn()` = `currentTime+1`, `currentYear()` = `beginningYear()+currentTime` (model/galaxy/Galaxy.java:561-565); time advances in `advanceTime()` (:293) during MOVEMENT. Display string: `displayYearOrTurn()` (util/Base.java:655-660), `longYearOrTurn()` (:661). | |
| Turn-ended signal for the mod: `performingTurn` going false (no event). Hook the end of the `nextTurnProcess` lambda's `finally` or poll from the EDT pump. | |

### 5.2 Visibility rules (respect fog of war)
| Question | Method | file:line |
|---|---|---|
| Player's view of systems | `player().sv` (`SystemInfo`) | model/empires/Empire.java:194 |
| Is system explored (scouted) | `sv.isScouted(sysId)` | model/empires/SystemInfo.java:88 |
| Name as the player knows it | `sv.name(i)` (id if unknown), `sv.knownName(i)` ("" if unknown), `sv.descriptiveName(i)` | SystemInfo.java:55-58 |
| Owner as known | `sv.empire(i)`, `sv.empId(i)`; colony `sv.colony(i)`; pop/factories/bases/shield `sv.population(i)` etc. (last known values) | SystemInfo.java:60-72 |
| Planet type, resources, artifacts | `sv.planetType(i)`, `isRich/isPoor/isUltraRich/isArtifact/isOrionArtifact` | SystemInfo.java:63, 96-102 |
| Guarded (monster), alert, attack target | `sv.isGuarded(i)`, `isAttackTarget(i)`; `MainUI.alertColor(sv)` | SystemInfo.java:95, 92; MainUI.java:639 |
| Flag | `sv.flagColorId(i)`, `toggleFlagColor(i, reverse)`, `resetFlagColor(i)`, `forceAutoFlagColor(i, all)` | SystemInfo.java:108-126 |
| Rally | `sv.rallySystem(i)`, `rallySystem(i, sys)`, `stopRally(i)`, `hasRallyPoint(i)` | SystemInfo.java:131, 139-140, 103 |
| Distance from player's nearest colony | `sv.distance(i)` | SystemInfo.java:64 |
| In ship (fuel) range | `sv.inShipRange(i)` = `distance <= empire().shipRange()`; scout: `inScoutRange(i)` | SystemInfo.java:151-153 |
| Player ranges | `shipRange()` = `tech().shipRange()`, `scoutRange()`, `darkRange()` | Empire.java:1246-1248 |
| Scan ranges | `planetScanningRange()`, `shipScanningRange()`; `canScanTo(loc)` | Empire.java:379-382, 2244 |
| Hidden in dark-galaxy mode | `player().hiddenSystem(sys)` (false unless dark galaxy) | Empire.java:2024-2028 |
| Can the player see this fleet / transport | membership in `player().visibleShips()` (rebuilt by `setVisibleShips` once per turn and after launches; contains fleets and transports) | Empire.java:398, 2159-2200 |
| Monsters seen | `player().visibleMonsters()` | Empire.java:399 |
| Sees all ships of an empire (unity/self/monster) | `canSeeShips(empId)` | Empire.java:491-500 |
| Not cloaked | `ShipFleet.visibleTo(empId/Empire)` - cloaking test only, not range | model/galaxy/ShipFleet.java:196-206, 325-334 |
| Map draws fleets from | `new ArrayList<>(pl.visibleShips())` | GalaxyMapPanel.java:1020, 1098 |
| Systems / fleets / transports / nebulae lists | `galaxy().system(i)`, `numStarSystems()`, `ships.allFleets()`, `ships.allFleets(empId)`, `ships.inTransitFleets()`, `transports()`, `nebulas()` | Galaxy.java:148-178, 637; model/galaxy/Ships.java:726-762 |
| Point in nebula | `Nebula.contains(x,y)` and `Galaxy.nebulaContaining` are **not public** (Nebula.java:273, Galaxy.java:351); public `StarSystem.inNebula()` (StarSystem.java:379) | Use reflection/MethodHandle or a same-package helper. |

