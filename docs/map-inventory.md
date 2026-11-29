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
| Turn-time save/restore | `saveMapState()` / `restoreMapState()` MainUI.java:237-266 | Called from the turn thread (model/game/GameSession.java:1553, :1755). |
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
- `GameSession.performingTurn()` static, MainUI's `enableButtons()` is `!performingTurn()` (MainUI.java:512; model/game/GameSession.java:515). Field `performingTurn` is a plain static boolean (not volatile) written by the turn thread (GameSession.java:169, :1548, :1817).
- `MainUI.displayNextTurnNotice()` = performing turn and the overlay does not hide it (MainUI.java:645-649); the progress text is `NoticeMessage.title()` / `step()` (ui/NoticeMessage.java:19-43), set by `NoticeMessage.setStatus/resetSubstatus` from the turn thread (GameSession.java:1551, :1698, :1711).
- Details in section 5.

## 2. Side panel cards

Abbreviations: `ESP` = ui/main/EmpireSystemPanel.java, `SPEND` = ui/main/EmpireColonySpendingPane.java, `INFO` = ui/main/EmpireColonyInfoPane.java, `SP` = ui/main/SystemPanel.java.

### 2.0 Which card shows
- `SpriteDisplayPanel` is a CardLayout of 10 cards (ui/main/SpriteDisplayPanel.java:53-65, 282-312).
- **The card is chosen in `paint()`** by `selectBestPanel(spriteToDisplay())` (:256-263). `spriteToDisplay()` returns the hover if there is one, else the clicked sprite (:171-178). The mod reads `clickedSprite()` and the model, never `currentPanel`.
- `useClickedSprite` re-selects the best panel if the current one refuses the sprite (:144-160). Card selectors: `select*Panel()` (:244-253).

| Sprite / condition (SpriteDisplayPanel.java:180-218) | Card |
|---|---|
| `ShipRelocationSprite` (`sys.rallySprite()`) | `RallyPointPanel` (3.6) |
| `SystemTransportSprite` (`sys.transportSprite()`) | `TransportDeploymentPanel` (3.5) |
| StarSystem, `!sv.isScouted(id)` and `!sv.isColonized(id)` | `UnexploredSystemPanel` |
| StarSystem, not scouted but colonized | `UnexploredAlienSystemPanel` |
| StarSystem, scouted, not colonized | `ExploredSystemPanel` |
| StarSystem, other empire's colony | `WarViewPanel` if `GalaxyMapPanel.isWarView()`, else `AlienSystemPanel` |
| StarSystem, own colony | `WarViewPanel` if war view, else `EmpireSystemPanel` |
| `ShipFleet`, or a fleet's `FlightPathSprite` | `FleetPanel` (3.2) |
| `Transport`, or a transport's `FlightPathSprite` | `TransportPanel` (3.5) |

- War view is a static flag: `GalaxyMapPanel.warView(boolean)` / `isWarView()` (GalaxyMapPanel.java:185-191), toggled by `MapOverlayNone.toggleWarView/setWarView` (overlay/MapOverlayNone.java:376-385).
- Keys reach the card via `SpriteDisplayPanel.keyPressed → currentPanel.keyPressed` (:270-273), called from MapOverlayNone (:81, 96, 348, 357, 371).
- System shown by every card: `systemViewToDisplay()` (SP:114-117; SpriteDisplayPanel.java:96-101).

### 2.1 EmpireSystemPanel (own colony)
Panes top to bottom (ESP:202-242): `SystemViewInfoPane`, `EmpireColonyFoundedPane` (name, flag), `EmpireColonyInfoPane`, `EmpireColonySpendingPane`, `EmpireShipPane`. Every edit is gated by `hotSeatCanEdit(player().id)` (ESP:119).

| Card key | Effect |
|---|---|
| B / Shift+B | `infoPane.basesPane.incrBases(±1,false,false)` (ESP:126-131) |
| F / Shift+F | `foundedPane.toggleFlagColor(shift)` (:132-134) |
| S | `nextShipDesign()` → `shipyard().goToNextDesign()`, then `governIfNeeded()` if build limit > 0 (:135-137, 159-175) |
| Q, 1-5 | forwarded to `spendingPane.keyPressed` (:138-145). W (auto ships, SPEND:448) is **not** forwarded. |

**SystemViewInfoPane** (ui/main/SystemViewInfoPane.java:95-127): sub-card chosen in paint (unscouted → `UnexploredGraphicInfoPane`; uncolonized; else own / `friendlyWith` / `atWarWith` / neutral). Each wraps a `SystemGraphicPane`: name `pl.sv.knownName(id)` (SystemGraphicPane.java:89), planet info `drawPlanetInfo` (:124), stargate icon if `sys.hasStargate(player())`.

Planet info lines are **composed only in SP draw methods**:

| Line | Method (SP) | Model source |
|---|---|---|
| planet type | `drawSystemPlanetType` :374 | `text(sys.planet().type().key())` |
| environment | `drawSystemEnvironment` :398 | `PLANET_HOSTILE/_FERTILE/_GAIA` from `pl.isEnvironmentHostile/Fertile/Gaia(sys)` |
| event | `drawResearchProject` :425 | `sys.hasEvent()`, `text(sys.eventKey())` |
| resources | `drawSystemResources` :439-470 | `planet.isResource*`, `isArtifact`, `isOrionArtifact` |
| population / size | `drawSystemPopulation` :511-538, `drawSystemSize` :540-580 | `pl.sv.currentSize/population`, rebellion |
| treaty | `drawSystemTreatyStatus` :348 | `MAIN_FLEET_ALLY` / `MAIN_FLEET_ENEMY` |
| spy report age | `drawSystemReportAge` :582 | `pl.sv.spyReportAge(id)` |
| transports | :263-310 | `colony().playerPopApproachingSystem()`, `inTransport()`, `enemyPopApproachingPlayerSystem()` |
| alien factories | :326-336 | `planet().alienFactories(empId)` |

| SystemGraphicPane input | Effect |
|---|---|
| Double click | `recenterMap()` → `map().recenterMapOn(sys)` (SystemGraphicPane.java:169-172; SP:196-199) |
| Right click, own colony | `RotPUI.instance().selectColonyViewPanel(sys.id)` (:177-181) |
| Click stargate icon | `pl.sv.removeStargate(id)` + `recalcPlanetaryProduction()` (:183-188); needs `currentHover==3` from `mouseMoved` (:139-160) |
| Wheel | `scrollToNextSystem(up)` → `clickedSprite(next of emp.orderedColonies())` + `recenterMapOn` (:191-195; SP:200-219) |

**EmpireColonyFoundedPane** (ui/main/EmpireColonyFoundedPane.java): name `pl.sv.descriptiveName(id)` or `PLANETS_AGGREGATE_VALUES` in multi-select (:79); flag `pl.sv.flagImage(id)` (:93).

| Input | Effect |
|---|---|
| Flag left click | `toggleFlagColor(false)` → `sv.toggleFlagColor(id, reverse)` (or `sv.setFlagColor` for other selected systems) (:116-138, 194) |
| Flag right click | reverse if `has3Buttons()`, else reset (:188-192) |
| Flag middle click | `resetFlagColor()` → `sv.resetFlagColor(id)` (:140-158, 186) |
| Flag wheel | toggle forward/back (:212-219) |
| Name click | `RotPUI.selectRacesPanel()`, diplomacy tab, `selectedEmpire(player())` (:195-200) |
| `forceAutoFlagColor(all)` | `sv.forceAutoFlagColor` (:97-114) |

Clicks act on `hoverBox`, set only by `mouseMoved` (:161-172, 182): a synthetic click needs a move first. Call the `sv.*` methods instead.

**EmpireColonyInfoPane** (INFO:71-100): values sum over `colonies()` (selection or shown system, :120-136).

| Pane | Title | Value / max |
|---|---|---|
| Population :304-336 | `MAIN_COLONY_POPULATION` (Shift/Alt: `_WORKING_POPULATION`) | `displayPopulation()` or `workingPopulation()` / `maxSize()` |
| Factories :337-368 | `MAIN_COLONY_FACTORIES` | `industry().factories()` / `maxBuildableFactories()`; `MAIN_COLONY_VALUE+` suffix |
| Shield :369-399 | `MAIN_COLONY_SHIELD` | `defense().shieldLevel()` / `maxShieldLevel()`; `MAIN_COLONY_NO_SHIELD` in nebula |
| Bases :400-547 | `MAIN_COLONY_BASES` | `defense().activeBases()` / `max(defense().maxBases())` |
| Production :548-637 | `MAIN_COLONY_PRODUCTION` (`_ALT`) | `totalIncome()`; Shift/Alt: `empire.workerProductivity()`, `factoryNetProductivity()`; ROI colour `showTriggeredROI()` |

- Title click on any pane: `urgeToggle()` → `govUrgePop/Factories/Shield/Bases/BuildUp(b)` + `governIfNeeded()` (:139-158, 204-213). Result text `"/max"` when value ≠ max (:162-166).
- Bases: arrows, wheel, B key → `incrBases(±1, shift×5, ctrl×20)`; right click on value → `incrBases(0)` (max = active count) (:506-547). All end in `c.defense().maxBases(n)` + `c.governIfNeeded()` per colony (:415-441).
- **Paint dependency:** `incrBases` loops over the field `colonies` and uses `maxBasesValue`, both filled only in `paintComponent` (:455-465). The mod calls `defense().maxBases(n)` + `governIfNeeded()` directly, n in 0..`MAX_BASES`.

### 2.2 EmpireColonySpendingPane (governor row + 5 sliders)
Rows: governor row (category −1), then SHIP=0, DEFENSE=1, INDUSTRY=2, ECOLOGY=3, RESEARCH=4 (SPEND:156-176; model/colony/Colony.java:80-85). Labels `text(Colony.categoryName(cat))` = `MAIN_COLONY_SHIP/DEFENSE/INDUSTRY/ECOLOGY/TECHNOLOGY` (Colony.java:72-77; SPEND:525). Gate `hotSeatColonyEditable()` (SPEND:151-155).

| Read (Colony.java) | Method |
|---|---|
| value 0..1 / raw ticks | `pct(cat)` :268 / `allocation(cat)` :248 (`/MAX_TICKS`) |
| locked / adjustable | `locked(cat)` :263; `canAdjust(cat)` = not rebelling and not locked :273-278 |
| warning | `warning(cat)` → `category(cat).warning()` :272 |
| governor order (label colour) / urged | `hasOrder(cat)` :429-447; `isUrged(cat)` :428 |
| remaining | `allocationRemaining()` :380 |
| governor / auto ships | `isGovernor()` :1885; `isAutoShips()` :1898 |

**Result text from the model:** `colony.category(cat).upcomingResult()` → `String[]{resultText, advisorHelp}` (model/colony/ColonySpendingCategory.java:52-59), called at SPEND:526-528. Implementations: ColonyShipyard.java:498 (none, overflow, turns/years, "+N"), ColonyDefense.java:317 (shield, upgrade bases, none), ColonyIndustry.java:248 (refit, factories), ColonyEcology.java:310 (waste, clean, atmosphere, soil...), ColonyResearch.java:74 (project, reserve, RP). Alt+Ctrl shows BC instead: `text("PLANETS_AMT_BC", fmt(category(cat).totalBC(),1))` (SPEND:690-691).

**Composed in paint only:**
- Industry sub-line (SPEND:608-649) from `industry().factoryBalance()` → `[balance, refitFlag, factories, upcomingFactories]` (ColonyIndustry.java:526): `MAIN_COLONY_SPENDING_UNUSED_FACT` / `_NEEDED_FACT`, prefix `MAIN_COLONY_SPENDING_REFIT`, advisor `MAIN_COLONY_FACTORIES_HELP`, `_UNUSED_FACT_HELP`, `_NEEDED_FACT_HELP`.
- Ecology sub-line (SPEND:651-668): `text("MAIN_COLONY_SPENDING_ECO_GROWTH", "%+3.1f" of ecology().upcomingPopGrowthFloat())` (ColonyEcology.java:296).
- Slider tooltip `advStr` (SPEND:670).

| Slider input (handlers SPEND:712-889, mouse :905-968) | Model call |
|---|---|
| Right arrow / N / wheel up → `increment` :841-865 | `colony.increment(cat, +1)`: false if not adjustable or out of range; realigns other sliders, removes spending orders (Colony.java:477-493) |
| Left arrow / Shift+N / wheel down → `decrement` :712-736 | `colony.increment(cat, -1)` |
| Click in bar at fraction p (<.05→0, >.95→1) :940-966 | `colony.forcePct(cat, p)` (Colony.java:466-471); eco also `keepEcoLockedToClean=false` |
| Label click / Ctrl+N → `toggleLock` :866-877 | `colony.toggleLock(cat)` (Colony.java:265); setter `locked(cat,b)` :264 |
| Label Ctrl-click or right click → `toggleOrder` :878-889 | `colony.toggleOrder(cat)` (Colony.java:611-628) + `governIfNeeded(cat==SHIP)` |
| Alt+N → `smoothMaxClick(true,null)` :737-767 | `colony.verifiedSmoothMaxSlider(cat, null, true, nextTotalIncome())` (Colony.java:635); refused if locked |
| Result-box click → `commonResultBox(e)` :768-840 | below; refused if locked |

| Result-box modifiers | Model calls |
|---|---|
| plain | `verifiedSmoothMaxSlider(cat, e, useSmartRefit, income)` |
| Shift+Ctrl | same with `!useSmartRefit` |
| Shift | `clearUnlockedSpending()` (Colony.java:526); `setAllocation(cat, min(allocationRemaining(), category(cat).smartAllocationNeeded(e, income)))` (:251); `checkEcoAtClean()` + `redistributeReducedEcoSpending()`; eco middle button sets `keepEcoLockedToClean` |
| Ctrl | `clearUnlockedSpending()`; eco = `ecology().cleanupAllocationNeeded()` (ColonyEcology.java:617); `redistributeSpending(-1, hadShip, true, income)` |

- The mouse button changes the target: `smartAllocationNeeded(MouseEvent e, income)`: null/left = default, right = max available, middle = alternate (ColonyShipyard.java:681-687, ColonyDefense.java:456-462 (middle = shield only), ColonyIndustry.java:663-669, ColonyEcology.java:641-647, ColonyResearch.java:111-118). Pass null or a synthetic `MouseEvent`.
- **After any change** the pane runs `RotPUI.instance().techUI().adjustPlanetaryResearch(totalPlanetaryResearch()-prev)` + `mapListener.repaintTechStatus()`, or `techUI().resetPlanetaryResearch()` (e.g. SPEND:721-731). The mod must do the same or tech totals go stale. Mouse exit runs `GalaxyMapPanel.checkForEcoClean()` (:900-902).

| Governor row control | Label | Action |
|---|---|---|
| Governor button / Q | `GOVERNOR_IS_ON_BUTTON` / `_OFF_BUTTON` (:275) | `toggleGovernor` → `setGovernor(!isGovernor())`, `govern()` if on (:1034-1044) |
| Coin (governor only) | image (:322-345, 500) | `colony.govFundColony(MouseEvent e)` → `govAutoFundTag().toggle(e)` (:1027-1033; Colony.java:216); **needs a MouseEvent** |
| Options | `GOVERNOR_OPTIONS` (:349) | left: real JFrame `GovernorFrame` (refused in hot seat) (:927, 1053-1091); Shift: `AllSubUI.governorSubUI().start(null)`; right: `AllSubUI.getHandle(GOVERNOR_SPECIAL_UI_KEY).getUI().start(null)` (:917-926) |
| W | | `toggleAutoShips` → `setAutoShips` (:1045-1052); not routed from ESP |

### 2.3 EmpireShipPane (ship build, ESP:243-1035)
| Read | Source |
|---|---|
| title | `MAIN_COLONY_SHIPYARD_CONSTRUCTION` (:341) |
| design | `shipyard().design().name()` (:355, 556); `isDefaultDesign()`, `scrapped()` → `MAIN_COLONY_SHIP_SCRAPPED` |
| expected count | `shipyard().upcomingShipCount()` (:406; ColonyShipyard.java:420) |
| limit | `MAIN_COLONY_SHIPYARD_LIMIT` + `shipyard().buildLimitStr()` (ColonyShipyard.java:293); Alt-hover: `MAIN_COLONY_SHIPYARD_GOV_PCT_VAL`, `100-govShipBuildSparePct()` (:417-433) |
| rally button | `MAIN_COLONY_RELOCATE_LABEL`; enabled = `!performingTurn() && player().canRallyFleetsFrom(id)` (:599, 843; Empire.java:802) |
| rally-to-stargate icon | if no stargate here, rally enabled, `stargateCostPerBC()>0` (:316-323, 840-842) |
| transports / abandon | `MAIN_COLONY_TRANSPORTS_LABEL` / `MAIN_COLONY_ABANDON_LABEL`; enabled = `!performingTurn() && canSendTransportsFrom(sys)` (:687, 726, 844; Empire.java:769); auto-transport marker `noGovAutoTransport()` (:654) |

Interactions (mouseReleased :864-960, wheel :993-1035). Steps ±1, Shift ×5, Ctrl ×20; Alt mode adjusts governor % by 5/20/50.

| Control | Model call |
|---|---|
| Limit arrows, wheel | `shipyard().incrementBuildLimit(n)` / `decrementBuildLimit(n)` (ColonyShipyard.java:294, 304) + `governIfNeeded()` (:762-789) |
| Limit box click | `shipyard().resetBuildLimit()` (ColonyShipyard.java:314; ESP:790-803) |
| Same with Alt | `incrShipBuildSparePct(-n)` + `governIfNeeded()`; reset `resetShipBuildSparePct()` + `governIfNeeded(true)` (:742-761; Colony.java:179-190) |
| Design icon/name (left next, right prev, wheel), arrows | `goToNextDesign()` / `goToPrevDesign()` if `canCycleDesign()` (ColonyShipyard.java:386-405) |
| Rally button | `mapHandler().clickedSprite(sys.rallySprite())` (:922-929; StarSystem.java:202) → RallyPointPanel |
| Rally to stargate | `player().sv.rallyNearestStarGate(id, SystemView.SET_RALLY, speed)` with `options().chainRallySpeed` (:812-835, 930-935; SystemInfo.java:132); hover previews (`PREVIEW_RALLY`/`CLEAR_PREVIEW` :836-839), started from paint (:616-622) |
| Transports button | `TransportDeploymentPanel.enableAbandon=false; clickedSprite(sys.transportSprite())` (:936-949; StarSystem.java:189); Ctrl+click → `colony().toggleGovAutoTransport()` (Colony.java:223) |
| Abandon button | `enableAbandon=true; clickedSprite(sys.transportSprite())` (:950-959) |

### 2.4 Other system cards
All are `SystemPanel` subclasses with a bottom `SystemRangePane` (SP:596-689): `MAIN_ALLIED_COLONY`, or `MAIN_SYSTEM_RANGE` with `ceil(pl.sv.distance(id)*10)/10`, then `MAIN_IN_RANGE_DESC` (`sv.inShipRange`), `MAIN_SCOUT_RANGE_DESC` (`inScoutRange`), else `MAIN_OUT_OF_RANGE_DESC`. No actions.

| Card | Content (model) |
|---|---|
| `AlienSystemPanel` (ui/main/AlienSystemPanel.java:45-183) | owner `pl.sv.empire(id)`, name `pl.sv.descriptiveName(id)` (:68, 95); pop/factories/shield/bases `pl.sv.population/factories/shieldLevel/bases(id)` if `pl.sv.isSpied(id)`, else `RACES_UNKNOWN_DATA` (:113-140); `pl.sv.planetType(id).description(pl)` (:174) |
| `UnexploredAlienSystemPanel` (ui/main/UnexploredAlienSystemPanel.java:46-145) | same data block (:72-144) |
| `ExploredSystemPanel` (ui/main/ExploredSystemPanel.java:47-117) | `MAIN_NO_PLANETS` if `planet().isEnvironmentNone()`, `MAIN_ABANDONED` if `sys.abandoned()`, else `MAIN_NO_COLONIES` (:76-81); `pt.description(player())` |
| `UnexploredSystemPanel` (ui/main/UnexploredSystemPanel.java:42-145) | `MAIN_UNEXPLORED_SYSTEM` (:80); `MAIN_NEBULA_DESC` (:108); `sv.view(id).isGuarded()` → `SYSTEMS_UNSCOUTED_GUARDED` (:129-140) |

- UnexploredGraphicInfoPane: `pl.sv.knownName(id)` + `MAIN_UNEXPLORED_SYSTEM` (ui/main/UnexploredGraphicInfoPane.java:71-81); double click recentre, wheel scroll (:96-104).
- `DetailBasePane` flag (ui/main/DetailBasePane.java:56-115): left `pl.sv.toggleFlagColor(id,false)`, right reverse or reset, middle `resetFlagColor(id)`, wheel cycles; hover-gated. Name click → races/diplomacy for `displayEmpId` (:91-95), **set only in the subclass `paintComponent`** (e.g. AlienSystemPanel.java:60-71).

### 2.5 WarViewPanel (ui/main/WarViewPanel.java)
- Replaces the alien or own card when war view is on. Title `WAR_VIEW_TITLE` (:221).
- List built in `IncomingFleetsPane.buildLists()`, **called only from paint** (:162-205, 217). Rebuild from: orbiting `pl.visibleOrbitingFleet(sys)` (Empire.java:3875) at key 0; incoming `pl.incomingKnownETAFleets(sysId)` (Empire.java:3860) keyed by `travelTurnsRemainingAdjusted()`; own transports ready to launch (`transportAmt()>0`, `transportDestId==sysId`) keyed by `ceil(colony().transport().travelTimeAdjusted(dest))`. Rows: "count designName" per design (cloaking designs skipped) plus `WAR_VIEW_TRANSPORT`, player and alien rows split (:99-140).
- Scroll (clicks/wheel change `offsetY`, :267-284) is reset to 0 by paint (:218): ineffective.
- Exit `WAR_VIEW_EXIT` → `GalaxyMapPanel.warView(false)` (:307, 342-353).

## 3. Fleet, transport and rally orders

### 3.1 Click path
- `MainUI.clickingOnSprite` offers the click to `displayPanel.useClickedSprite` first (1.1). Hover goes to `useHoveringSprite`: this is how a tentative destination reaches the panels (MainUI.java:697-736).
- `FleetPanel` instance: `mainUI().displayPanel().fleetPane()` (SpriteDisplayPanel.java:69).
- **Precedent:** the game's own VIP text console drives fleets without the mouse: `mainUI().selectSprite(fleet,1,false,true,false,null)`, `panel.newAdjustedFleet(counts)`, `panel.sendFleet(dest)`, `panel.undeployFleet()` (ui/vipconsole/VIPFleetView.java:203-236, 267-293).

### 3.2 FleetPanel state (session vars, not fleet fields)
| State | Accessor | file:line |
|---|---|---|
| Selected fleet | `sessionVar("SELECTED_FLEET")` | FleetPanel.java:73-85 |
| Adjusted sub-fleet (copy with counts applied) | `sessionVar("ADJUSTED_FLEET")`; rebuilt by private `newAdjustedFleet()` | :86-107, :183-201 |
| Per-design adjustment (≤0, ships held back) | private `int[] stackAdjustment` | :64, :132-136 |
| Committed / hovered destination | `FLEETDEPLOY_SELECTED_DEST` / `FLEETDEPLOY_TENTATIVE_DEST` | :69-72, :124-131 |
| Displayed fleet (hover wins) | `parent.shipFleetToDisplay()` | :108-111; SpriteDisplayPanel.java:102-117 |

- Session vars are readable through `GameSession.var(key)` (model/game/GameSession.java:1374; util/Base.java:143).
- A deployed fleet's adjusted fleet is the fleet itself (:191-192): count arrows are painted but do nothing.
- Counts adjustable only when `canBeAdjustedBy(pl)` (owner, active, not in transit; model/galaxy/ShipFleet.java:548-556) and the adjusted fleet matches the original's empire, system and destination (FleetPanel.java:880-892). Next turn clears adjustments (:120).

### 3.3 FleetPanel controls
| Control | Label (text key) | Interaction → call | file:line |
|---|---|---|---|
| Header | `MAIN_FLEET_TITLE` / `_TITLE_UNKNOWN` / `_SWARM`, `_DESTINATION`, `_DEST_UNSCOUTED`, `_ORIGIN`, `_LOCATION`, `_IN_TRANSIT`, `_RETREATING`, `_DEPLOYED`, `_IN_ORBIT`, `_ALLY`, `_ENEMY` (from `fl.retreating()`, `pl.sv.knownName(id)`) | wheel → next/previous fleet (`orderedFleets()`), `clickingOnSprite` + `recenterMapOn` | :650-721, :728-751 |
| Pane title | `MAIN_FLEET_DEPLOYMENT` if `canBeSentBy(player)`, else `MAIN_FLEET_DISPLAY` | | :929 |
| ETA / validity line (paint only, `drawInfo`) | `MAIN_FLEET_ETA_NAMED`/`_UNNAMED` (`travelTurnsAdjusted(dest)`), `MAIN_FLEET_INVALID_DESTINATION[2]`, `MAIN_FLEET_OUT_OF_RANGE_DESC` (`player.rangeTo(dest)`), `MAIN_FLEET_CHOOSE_DEST`, `MAIN_FLEET_THROUGH_NEBULA` (`passesThroughNebula`, `speedInNebulaeStr`); others' fleets: `travelTurnsRemainingAdjusted()` if `knowETA`, else `MAIN_FLEET_ETA_UNKNOWN` | | :971-1066 |
| Select none / all | `MAIN_FLEET_SELECT_ALL` | click → private `selectNone()` / `selectAll()` | :940-972, :822-854, :1460-1467 |
| Per-design stack | `MAIN_FLEET_SHIP_COUNT` (sending/total from `origFl.num(d.id())`, `displayFl.num`) | min/down/up/max boxes set adjustment to −all / −n / +n / 0, n = 1 (Shift 5, Ctrl 20); wheel steps 1..10000 by size | :1280-1330, :1345-1376, :1469-1505 |
| Speed filter | | keys 1-9 → `selectSpeed(n)` keeps designs with warp ≥ n | :799-821, :452-478 |
| Rally checkbox | `MAIN_FLEET_SET_RALLY` (`fl.isRallied()`) | `fl.toggleRally()` | :1043-1063, :1450-1455; ShipFleet.java:139-144 |
| Auto-retreat checkbox | `MAIN_FLEET_AUTO_RETREAT` (`fl.retreatOnArrival()`) | `fl.toggleRetreatOnArrival()` (IN_TRANSIT ↔ RETREAT_ON_ARRIVAL only) | :1064-1090, :1444-1449; ShipFleet.java:174-185 |
| Bottom button | `MAIN_FLEET_DEPLOY_FLEET` + `_CANCEL` / `_UNDEPLOY_FLEET` + `_CANCEL` / `_OUT_OF_RANGE` / `_INVALID_RETREAT` / `_CANCEL` | deploy `sendFleet()`, undeploy `undeployFleet()`, cancel `cancelFleet()` | :1625-1667, :1756-1775 |
| Keys | | Esc `cancelFleet`; Space `sendFleet`; Tab/Shift+Tab cycle `player().orderedFleetTargetSystems(fl)` via `useClickedSprite`; L hidden fleet at the same spot; H fleet info | :406-489, :525-555 |
| Map clicks | | right click / right null-click → `cancelFleet`; left on own fleet → `selectNewFleet`; left on valid star → `selectedDest` then **`sendFleet()` at once**; invalid → `misClick()`; origin star deselects | :327-404 |

**Commit, `sendFleet()`** (:202-233):
- In transit: `galaxy().ships.redirectFleet(fl, destId)` relaunches from current x,y (model/galaxy/Ships.java:303-311).
- Else `ships.deploySubfleet(fl, adjusted.numCopy(), destId)` (Ships.java:223-302): checks `subFleet.canReach`; whole fleet → `deployFleet` (:153-208); partial redirect refused in transit (:256-258); merges into an existing deployed fleet with the same destination and travel turns (:263-283), then `session().replaceVarValue(old,new)` swaps the fleet object.
- The remainder stays selected; adjustments rebuilt by `adjustStacksToMatchFleet` (:254-268).
- Public wrappers: `sendFleet(StarSystem)` returns an error string (:1509-1535); `newAdjustedFleet(List<Integer> toSend)` takes counts in visible-design order (:1536-1559).
- "Deployed" = ordered, launched at turn processing (`Ships.launchFleets`, Ships.java:507; rallied :522-530).
- **Undeploy:** `ships.undeployFleet(fl)` merges back into the orbiting fleet or sets ORBITING (Ships.java:427-453); allowed when `canUndeploy()` (deployed and not retreating, or rallied this turn; ShipFleet.java:308-312).

### 3.4 Fleet model checks
| Question | Method | file:line |
|---|---|---|
| Can send at all | `canBeSentBy(emp)` = owner && `canSend()`; `canSend()` = active && (not in transit, or retreating/rallied this turn, or orbiting, or `tech().hyperspaceCommunications()`) | ShipFleet.java:551-559 |
| Valid destination | `canSendTo(id)`: not null id; retreating → `isRetreatingThisTurn() && allowedToRetreatTo(id)`; else not current orbit and `empire().sv.withinRange(id, range())` | :578-594 |
| In range | `canReach(id)` = `sv.withinRange(id, range())` (+ `canSendTo` if retreating) | :759-765 |
| Per design | `canSendDesignTo(d,id)` using `d.range()` | :595-611 |
| Fleet range | `range()`: `tech().shipRange()`, or `scoutRange()` if every design is extended range | :634-646 |
| Empire ranges | `Empire.shipRange()/scoutRange()` → `TechTree.shipRange()/scoutRange()` | Empire.java:1247-1248; tech/TechTree.java:965-966 |
| System in range | `sv.inShipRange(i)`, `inScoutRange`, `withinRange(i,r)`; `distances` from nearest own or allied colony | SystemInfo.java:151-153, :204 |
| ly to range edge | `Empire.rangeTo(sys)` = `ceil(sv.distance(id))` | Empire.java:2353-2355 |
| Candidates | `Empire.orderedFleetTargetSystems(fl)`: all systems within `fl.range()`, `MAP_ORDER` (not filtered by validity) | Empire.java:3759-3768 |
| Travel turns | `fl.travelTurnsAdjusted(dest)` = `ceil(travelTimeAdjusted)`; stargate→stargate = 1; nebula segments at `speedInNebulae`; speed `slowestStackSpeed()` | ShipFleet.java:766-777, :660; model/galaxy/IMappedObject.java:56-88 |
| Sub-fleet speed | `Empire.travelTurnsAdjusted(from,dest,speed)` | Empire.java:1041-1045 |
| Turns left in flight | `Ship.travelTurnsRemainingAdjusted()` | model/galaxy/Ship.java:90 |
| Can see enemy ETA | `Empire.knowETA(ship)` | Empire.java:1325-1333 |
| Retreat rules | `Empire.allowedToRetreatTo(from,to)`, `allowedRetreatSystems(from)`; `ShipFleet.allowedRetreatSystems()` | Empire.java:1489-1540; ShipFleet.java:195 |
| Status | `isOrbiting`, `isDeployed`, `inTransit` (incl. retreat-on-arrival), `retreatOnArrival`, `retreating`, `isRallied`, `isRalliedThisTurn`, `isRetreatingThisTurn`, `hasDestination`, `destination()` | ShipFleet.java:151-194 |
| Auto-retreat on arrival | `arriveFleet` → `retreatFleet(fl, empire().retreatSystem(sys))` | Ships.java:532-545 |
| Combat retreat | `ships.retreatFleet` / `retreatSubfleet`; `cancelRetreatingFleets(empId,sysId)` | Ships.java:313-426 |

There is no "guard" order: the fleet toggles are Rally and Auto-retreat only.

### 3.5 Transports
**Ordering** (`TransportDeploymentPanel`, card for `sys.transportSprite()`), opened from the EmpireShipPane buttons (2.3). `enableAbandon` is **static** (TransportDeploymentPanel.java:53).

| Control | Label | Interaction → call | file:line |
|---|---|---|---|
| Prompt (paint only) | `MAIN_TRANSPORT_[ABANDON_]TITLE`, `_PROMPT`, `_NO_ROOM`, `_SIZE_WARNING` (`maxTransportsAllowed(dest)`), `_SELECT_POP` / `_SELECT_TROOPS` | | :376-409 |
| Amount slider | `MAIN_TRANSPORT_POP_LABEL` / `_TOTAL_POP_LABEL`; value `sprite.amt()` = `homeSystem().transportAmt()`; max `sv.maxTransportsToSend(id)` or full pop when abandoning | arrows `decrement/increment(1)`; left click sets fraction; middle → `sv.maxTransNoLoss`; right → `sv.maxTransToFill`; Ctrl+click → `toggleTransportAutoEco()`; wheel ±1; keys 1 = +1, Alt+1 = −1 | :441-505, :541-593, :146-153; ui/sprites/SystemTransportSprite.java:97-117 |
| ETA (paint only) | `MAIN_TRANSPORT_ETA` with `ceil(from.transportTimeTo(dest))` | | :445, :510; StarSystem.java:384-389 |
| Destination pane | `_NO_SELECTION`, `_ERROR`, `_ABANDON_ERROR`, `_OUT_OF_RANGE` (`sv.inShipRange`), `_UNSCOUTED`, `_HOSTILE` (`canColonize`) | flag: click/right/middle/wheel → `sv.toggleFlagColor` / `resetFlagColor` | :640-712, :786-826 |
| Buttons | `MAIN_TRANSPORT_SEND` / `_ABANDON` / `_CLEAR` + `_CANCEL` (`canSendTransportsTo(dest)`, `sprite.canAccept()`, `canClear()`) | send `acceptTransport()`; clear `clearTransport()`; cancel `cancel()`; double clicks ignored | :888-915, :1000-1015 |
| Map / keys | | left on star → `sprite.clickedDest(sys)` if `canSendTransportsTo` (or `canAbandonTo`); right null-click / Esc → cancel; Space/Enter → accept or clear; Tab/Shift+Tab → `orderedTransportTargetSystems()` | :110-195 |

- `acceptTransport()` → `player().deployTransport(home)` → `sprite.accept(true)` → `colony().scheduleTransportsToSystem(dest, amt, adjustPop=false, govern)` (sending all population = abandon) (:229-238; Empire.java:1020-1023; SystemTransportSprite.java:77-82; model/colony/Colony.java:1438-1480).
- `clear()` → `colony().clearTransport()`; `cancel()` restores the scheduled transport (SystemTransportSprite.java:54-76). Launch at turn end: `Colony.launchTransports()` (Colony.java:1414-1426).
- Checks: `Empire.canSendTransportsFrom(sys)` (own colony, `maxTransportsToSend>0`, no rebellion or quarantine) and `canSendTransportsTo(sys)` (scouted, colonised or abandoned, `sv.inShipRange`, `canColonize`) (Empire.java:769-801).
- Panel-free precedent: `sprite.clickedDest(dest); sprite.amt(n); player().deployTransport(sys); mainUI().clickedSprite(sys)` (ui/vipconsole/VIPStarView.java:554-560, :576-593).

**In flight** (`TransportPanel`): info `MAIN_TRANSPORTS_EMPIRE`, `_COUNT` (`launchSize()`), equipment. Checkbox `MAIN_TRANSPORT_SURRENDER` → `transport().toggleSurrenderOnArrival()` (size 0 / restore `originalSize`) (TransportPanel.java:237-297, :369-380; model/galaxy/Transport.java:73-82). Button `MAIN_TRANSPORTS_SHOW_DEST` (with `travelTurnsRemainingAdjusted()`) → `clickedSprite(dest)`, or `MAIN_TRANSPORT_CANCEL` if the ETA is unknown (:432-462, :525-539). **No redirect or cancel exists.** `Transport.canSendTo` is only a range check (Transport.java:196-202); travel `Transport.travelTimeAdjusted(dest)` (:217-232).

### 3.6 Rally points
`RallyPointPanel` (card for `sys.rallySprite()` = `ShipRelocationSprite`), opened by the rally button when `rallyPointEnabled()` = not performing turn && `canRallyFleetsFrom(id)` (ESP:921-929, :843).

| Control | Label | Interaction → call | file:line |
|---|---|---|---|
| Prompt (paint only) | `MAIN_RALLY_TITLE`, `_PROMPT`, `_NO_SELECTION`, `_ERROR` (`!canRallyFleetsTo`), `_WILL_CANCEL`, `_TRAVEL_TIME` / `_INSTANT_TIME` (`ceil(system().rallyTimeTo(dest))`, only when building ships) | | RallyPointPanel.java:358-363, :509-566; StarSystem.java:390 |
| Forward rallies | `MAIN_RALLY_FORWARD` | `sprite.toggleForwardRallies()` → `sv.toggleForwardRallies(from.id)` | :396, :449-454; ui/sprites/ShipRelocationSprite.java:70-73 |
| Chain via stargates | `MAIN_RALLY_CHAIN` | `toggleChainRally()`; panel-local, reset after each order | :55-62, :416, :455-460 |
| Buttons | `MAIN_RALLY_START` / `_STOP` + `_CANCEL` | start `createRelocationPath()` → `sv.rallySystem(sysId,dest)` or `player().chainRally(from,dest,SET_RALLY,speed)`; stop `sv.stopRally(id)`; cancel `cancelRelocation()` | :217-265, :609-628, :741-755 |
| Map / keys | | left on star → `clickedDest`, **commits at once** if `canRallyFleetsTo`; right null-click / Esc cancel; Space/Enter stop or start; Tab → `orderedColonies()` (falls through into L and plays `misClick`); hover with chain on previews `chainRally(..., PREVIEW_RALLY)` | :83-182 |

- Model: `SystemView.rallySystem(sys)` / `stopRally()` (model/empires/SystemView.java:272-284); `canRallyFleetsFrom/To` need an own system and more than one colony (Empire.java:802-807).
- Nearest stargate: `sv.rallyNearestStarGate(id, SET_RALLY, speed)` (ESP:815-842).
- Move all rallies: `Empire.changeAllExistingRallies(dest)` (Alt+R, overlay/MapOverlayNone.java:166-174); `changeRalliesFromAToB(A,B)` (right click, Empire.java:822-852).
- Ship-build rally `Ships.rallyOrbitingShips` (Ships.java:40-130); forwarding on arrival (Ships.java:550-560).

## 4. Mid-turn prompts, notifications and alerts

### 4.0 Wait mechanism (shared by every prompt)
- `GameSession.suspendNextTurn` is `static volatile boolean` (model/game/GameSession.java:164). `pauseNextTurnProcessing(s)` sets it only while `performingTurn` (:343-348); `resumeNextTurnProcessing()` clears it (:349-352); the turn thread spins in `waitUntilNextTurnCanProceed()` = `while (suspendNextTurn) sleep(200)` (:1420-1423).
- **The wait ends** when something calls `session().resumeNextTurnProcessing()`: on the map, `MainUI.resumeTurn()` = `clearOverlay()` + resume + repaint (ui/main/MainUI.java:918-922); outside a turn `resumeOutsideTurn()` (:923-927, no resume). Full screens resume from their exits: GNNUI.advance (ui/GNNUI.java:173-182), GalacticCouncilUI.exit (:1221-1223), ColonizePlanetUI.finish (:449-465), DiscoverTechUI.finish (:704-713), SelectNewTechUI.selectTech (:359-381), SabotageUI.advanceToNextState (:244-264), GroundBattleUI.advanceScreen (:586-609), ShipBattleUI.finishAndResume / finalFinishAndResume (:1778-1805), diplomacy messages in ui/diplomacy/* (e.g. TurnNotificationMessage.escape :29-31).
- **RotPUI pattern** (on the turn thread): `drawNextTurnNotice=false`, `pauseNextTurnProcessing`, `mainUI().show…()` (sets the overlay), `selectMainPanel()`, `waitUntilNextTurnCanProceed()` (e.g. `promptForColonization`, ui/RotPUI.java:764-774).
- **Delivery:** `processNotifications()` sorts by `displayOrder()` (constants ui/notifications/TurnNotification.java:19-36) → `DesktopTurnNotificationSink` (ui/DesktopTurnNotificationSink.java:14-27) → `RotPUI.processNotifications` → `tn.notifyPlayer()` one by one (ui/RotPUI.java:255-277), at the fixed points listed in 5.1.
- With an overlay up, mouse clicks reach only sprites in `nextTurnControls` (MainUI.java:516-522, 670-676), registered by `addNextTurnControl` **during paint** (the list is cleared at the start of each `paintOverMap`, MainUI.java:843).
- Every overlay gets `baseHandleKeyPress` (overlay/IMapOverlay.java:36-59): F1 help/advisor, Home auto-flag.

### 4.1 MapOverlay* classes (ui/main/overlay/)
| Class | Shown by / blocks? | Shows (text source) | Choices → method | Ends wait |
|---|---|---|---|---|
| MapOverlayNone | default | normal map | map hotkeys | n/a |
| MapOverlayAdvice | `RotPUI.showAdvice` (RotPUI.java:704-710) → `MainUI.showAdvice` (MainUI.java:297-303); **no pause** | `MAIN_ADVISOR_TITLE` (MapOverlayAdvice.java:127); body `text(textKey, var1..3)` (:134-141), fields set in `init` (:66-71) | OK sprite or Esc → `advanceMap()` → `MainUI.clearAdvice()` (:109, 221-223; MainUI.java:291-296); `consumesClicks=false`, map stays usable (:103) | non-blocking |
| MapOverlayMemoryLow | `showMemoryLowPrompt` (MainUI.java:377-381), at turn end (GameSession.java:1757-1758) | `MAIN_MEMORY_LOW_TITLE`, `_DESC`, `_DESC_2`, `_DESC_3` (MapOverlayMemoryLow.java:88-117) | Restart → `restart()` → `Rotp.restartFromLowMemory()` (:52-54, 202-203); Skip / Esc → `skip()` → `clearOverlay` (:55-57, 175-178, 215-216) | not a turn wait |
| MapOverlayJava32Bit | startup (Rotp.java:195) | `MAIN_JAVA_32BIT_TITLE`, `_DESC..3` (MapOverlayJava32Bit.java:86-116) | OK / Esc → `ok()` → `clearOverlay` (:50-53, 137-139, 214-217) | none |
| MapOverlayAutosaveFailed | `showAutosaveFailedPrompt(err)` (GameSession.java:2319, 2361) | `MAIN_AUTOSAVE_FAILED_TITLE`, `_DESC`, `_DESC_2` (err), `_DESC_3` (MapOverlayAutosaveFailed.java:85-115) | OK / Esc → `ok()` → `clearOverlay` (:45-47, 135-137, 162-163) | none |
| MapOverlayShipsConstructed | `ShipConstructionNotification` → `RotPUI.showShipConstruction` (RotPUI.java:942-948) → `MainUI.showShipsConstructed` (MainUI.java:445-452; resumes at once if empty) | `MAIN_FLEET_PRODUCTION_TITLE`, `CLICK_CONTINUE` (MapOverlayShipsConstructed.java:121-125); counts from `GameSession.shipsConstructed()` (Map<ShipDesign,Integer>, :57, 184) | Esc / ClickToContinueSprite → `advanceMap()` (:69-72, 147-148; ui/sprites/ClickToContinueSprite.java:36-37) | resumeTurn |
| MapOverlaySystemsScouted | `SystemsScoutedNotification` (order 0001, auto-added, GameSession.java:1851-1853) → `RotPUI.showSystemsScouted` (:928-934) | `GameSession.systemsScouted()` ("Scouts" / "Allies" / "Astronomers"), sorted by name (MapOverlaySystemsScouted.java:66-91); `MAIN_SCOUT_TITLE` + subtitle by source (:241-252); traits from `pl.sv.isUltraPoor/isPoor/isRich/isUltraRich/isOrionArtifact/isArtifact`, `pl.isEnvironmentHostile/Fertile/Gaia`, type, size (:266-349); `MAIN_ALLOCATE_BRIEF_NUMBER` (:395) | N/P → private `nextSystem/previousSystem` (:415-420), each `recenterMapOn` + `clickedSprite` (:93-103); F/Shift+F flag (:426-427); Home (:436-437); C/Enter/Esc or Close → `advanceMap()` (:421-424, 478-479) | `resumeTurn` if performing turn, else `resumeOutsideTurn` (:127-139) |
| MapOverlayAllocateSystems | turn end (GameSession.java:1719-1723) → `RotPUI.allocateSystems` (:916-927) → `MainUI.allocateSystems` (MainUI.java:461-468) | `GameSession.systemsToAllocate()` (Map<StarSystem,List<String> reasons>), sorted (MapOverlayAllocateSystems.java:56-75); `MAIN_ALLOCATE_TITLE`, `MAIN_ALLOCATE_NOTICE_NUMBER`, `MAIN_ALLOCATE_CHANGE_SPENDING` (:146-177); reasons (:196-211); side panel stays editable (:81) | public `nextSystem()/previousSystem()` (:84-95) on N/P (:251-256); C/Enter/Esc or Close → `advanceMap()` (:257-260, 302-303) | resumeTurn (:103-113) |
| MapOverlayColonizePrompt | `ColonizeSystemNotification` → `DesktopColonizationDecisionAdapter` → `RotPUI.promptForColonization` (ui/DesktopColonizationDecisionAdapter.java:11-12; RotPUI.java:764-774) | `MAIN_COLONIZE_TITLE` (name), `_PROMPT`, `_YES`, `_NO` (MapOverlayColonizePrompt.java:203-217); trait lines (:248-329); `MAIN_COLONIZE_PLAGUE` (:345) | Y / ColonizeYesSprite → `colonizeYes()` → `clearOverlay` + `RotPUI.selectColonizationPanel` (naming, still paused) (:107-118, 369-370; ui/sprites/ColonizeYesSprite.java:70-73); N/Esc / ColonizeNoSprite → `colonizeNo()` → `advanceMap()` (:120-127, 365-367); F/Home flag (:372-382) | No: resumeTurn (:134-135); Yes: `ColonizePlanetUI.finish` (ui/planets/ColonizePlanetUI.java:449-465) |
| MapOverlayBombardPrompt | `BombardSystemNotification` → `RotPUI.promptForBombardment` (BombardSystemNotification.java:58-59, 81-87; RotPUI.java:735-745) | before: `MAIN_BOMBARD_TITLE` / `NEUTRAL_BOMBARD_TITLE`, `MAIN_BOMBARD_TROOPS`, `_PROMPT`, `_YES` / `_DROP_ALL`, `_TARGET`, `_NO` (MapOverlayBombardPrompt.java:290-332); pop/factories/bases/shield from `pl.sv` (:95-99); estimates `fl.expectedBombardDamage(false)/200`, `(true)/50` (:110-111); after: `MAIN_BOMBARD_COMPLETE`, `CLICK_CONTINUE`, damage (:278-285, 376-420) | Y / BombardYesSprite → `bombardYes()` → `fleet.bombard()` (:135-145, 169-181); S / BombardTargetSprite → `bombardTarget()` → `fleet.targetBombard(0.5+selectedBombingTarget)` (:123-134, 156-167), sprite only if `options().targetBombardAllowedForPlayer()` (:202, 357) but **S key not gated** (:561-563); N/Esc / BombardNoSprite → `bombardCancel()` → `advanceMap` (:147-154, 552-558); results: Esc / ClickToContinue → `advanceMap` (:286-287, 553-554) | resumeTurn (:190-191) |
| MapOverlayBombardedNotice | `RotPUI.showBombardmentNotice` (:711-722); `init` **performs `fl.bombard()` itself** (MapOverlayBombardedNotice.java:71); auto-advances if nothing changed (:78-81); `show()` pauses (:107-117) | `MAIN_BOMBARDED_TITLE` (system, attacker), `CLICK_CONTINUE`, before/after pop, factories, bases, shield (:209-261; values :66-75) | Esc / ClickToContinue → `advanceMap` (:386-389, 124-126) | resumeTurn |
| MapOverlayShipCombatPrompt | `ShipCombatManager.promptPlayer` (model/combat/ShipCombatManager.java:776-791) → `RotPUI.promptForShipCombat` (:746-756); skipped when auto-combat is AUTO/SMART (:782-788) | `SHIP_COMBAT_TITLE_DESC` / `_MONSTER_DESC`, `SHIP_COMBAT_TITLE_SYSTEM` / `_UNSCOUTED` (MapOverlayShipCombatPrompt.java:290-305); counts by size from `mgr.activeStacks()` (`st.num`, `st.design().sizeDesc()`, armed colony `MAIN_COLONY_BASES`) (:343-381); smart-resolve comments `ShipCaptainAdvisor` (:662-673); H/I info panes (:137-196, 820-865) | E (or Esc with no info open) ENTER_COMBAT (:510-524); A AUTO_RESOLVE (:525-532); S → RETREAT_ALL if `advisor.playerShouldRetreat()` else SMART_RESOLVE (:533-544); R RETREAT_ALL if `mgr.playerCanRetreat()` (:545-548); Shift/Ctrl set `mgr.dontTargetHarmlessColony(true/false)` (:519-522); W `startWar()` → `embassy.declareWar()` if `options().canStartWar` (:124-135, 552-559), War sprite always added (:496-500, 934-935); H/I cycle `showInfo` (:560-569); F/Home flag | private `startCombat(flag)` → `mgr.playerSelection(flag)` + `resumeNextTurnProcessing()` (:109-115); then a new pause for ShipBattleUI (ShipCombatManager.java:337-340) |
| MapOverlayEspionageMission | `StealTechNotification` without tech → `RotPUI.selectEspionageMissionPanel` (StealTechNotification.java:40-45; RotPUI.java:850-861) | `NOTICE_ESPIONAGE_TITLE`, `_SUBTITLE`, `_FOOTER` (MapOverlayEspionageMission.java:229-242); per category `mission.possibleTechs(cat)`, `NOTICE_ESPIONAGE_NO_TECH` / `_MANY_TECHS` (:338-356) | keys 1-6 if `canSelect(i)` (`mission.techChoice(cat)!=null`, :72-74) → `categorySprites[i].click(...)` (:138-161) → `TechCategorySprite.click` → `mission.stealTech(t)` + `espionageCategorySelected()` → `clearOverlay`, `enableSpyReport`, `RotPUI.selectStealTechPanel` (ui/sprites/TechCategorySprite.java:46-55; overlay :75-82); no cancel (:169-170) | `DiscoverTechUI.finish` (ui/tech/DiscoverTechUI.java:704-713); overlay `advanceMap` → resumeTurn (:314-315) |
| MapOverlaySpies | **outside the turn**: `RotPUI.showSpyReport` (:935-941), from MapOverlayNone (:159), alert right click, SpyReportSprite (ui/sprites/SpyReportSprite.java:49) | empires with `v.spies().report().hasActivity()` (MapOverlaySpies.java:70-89); `NOTICE_SPIES_TITLE`, treaty `v.embassy().treatyStatus()`, spies lost/caught/sabotage/espionage/framed/learned from `SpyReport` (:217-395) | Tab/Shift+Tab or tab sprite → `selectEmpire(e)` (:90-93, 128-142, 482-483); M / Intel → `manageSpies()` (:94-99, 120-122, 599-602); T / Threaten → `threaten()` → `DiplomaticMessage.show(..., DIPLOMACY_THREATEN_MENU)` (:100-104, 124-126, 658-661); C/Esc / Close → `advanceMap()` (:116-118, 540-543) | `resumeOutsideTurn` (:418-421) |

- Public choice methods: `colonizeYes/No`, `bombardYes/Target/Cancel`, Allocate `nextSystem/previousSystem`, Spies `selectEmpire/manageSpies/threaten`, MemoryLow `restart/skip`, Autosave and Java32 `ok`, Espionage `canSelect`, every overlay's `advanceMap()`.
- Private (reach via `overlay.handleKeyPress(KeyEvent)`): ShipCombat `startCombat`, `startWar`; SystemsScouted `next/previousSystem`; Espionage `categorySprites` (package-private).
- Bombard (:606-640), ShipCombat (:979-1036) and Espionage (:434-466) implement `IVIPListener.getMessage()`, a plain-text summary for the VIP console; partly hard-coded English (e.g. "My fleet consist of:", ShipCombat :1015).

### 4.2 TurnNotification implementations (ui/notifications/)
| Class (order) | notifyPlayer → screen | Pause / resume |
|---|---|---|
| SystemsScoutedNotification (0001) | `RotPUI.showSystemsScouted` (SystemsScoutedNotification.java:24-31); skipped in autoplay | overlay |
| GNNRandomEventNotification (0002) | `selectGNNPanel(type, eventId, null)` (:33-35) | RotPUI.java:670-678 / GNNUI.advance |
| DiscoverTechNotification (0020) | `selectDiscoverTechPanel` (:35-36) | RotPUI:816-824 / DiscoverTechUI.finish |
| TradeTechNotification (0020) | `selectTradeTechPanel` unless skip-next set (:42-48) | RotPUI:825-833 |
| PlunderTechNotification / PlunderShipTechNotification (0021) | `selectPlunderTechPanel` / `selectPlunderShipTechPanel` (:42-43 / :39-40) | RotPUI:807-815 / :798-806 |
| StealTechNotification (0022) | tech known → `selectStealTechPanel` (**no pause**, RotPUI:843-849); else espionage overlay (:40-45) | |
| SelectTechNotification (7000+cat) | `researchDecisionAdapter().presentSelection` → `selectSelectNewTechPanel` (:31-34; ui/DesktopResearchDecisionAdapter.java:10-11) | RotPUI:789-797 / SelectNewTechUI.selectTech |
| BombardSystemNotification (4000) | bombard prompt if still valid (:81-87); static `create` decides prompt / notice / AI bombing (:47-70) | overlay |
| ColonizeSystemNotification (4001) | if `fleet.hasShip(design) && !colonized` → colonize prompt (:43-49) | overlay |
| CouncilVoteNotification (5000) | `selectCouncilPanel` (:28-30); **`create()` calls `notifyPlayer()` at once** (:21-23) | RotPUI:552-563 / GalacticCouncilUI.exit |
| GNNNotification / GNNRankingNotification (8000) | `selectGNNPanel(message, eventId, empires)`, filtered by `hideAlliancesGNN` / `hideMinorReports` (GNNNotification.java:79-95; GNNRankingNotification.java:36-40); `notifyImmediateRebellion/Event` bypass the queue (:46-57) | RotPUI:670-678 |
| DiplomaticNotification (8500 or incident order) | `selectDiplomaticMessagePanel` after warning-count limits (:125-147) | RotPUI:863-875 (no wait if `init` fails) |
| (allocate, 9000) | not a notification: run directly at turn end (GameSession.java:1719) | overlay |
| ShipConstructionNotification (9100) | `showShipConstruction` (:25-30) | overlay |
| AdviceNotification (9950) | `RotPUI.showAdvice` (:67) | non-blocking |

Not queued but blocking: `SabotageNotification.addMission` → `selectSabotagePanel` at once (SabotageNotification.java:22-24; RotPUI:679-684); ground battle (RotPUI:695-703); ShipBattleUI (ShipCombatManager.java:300-340). The GNN*Notice, GNNExpansionEvent, GNNRankingNoticeCheck and GNNAllyAtWarNotification classes are builders that call `GNNNotification.notify*` (e.g. GNNAllianceBrokenNotice.java:25-43).

### 4.3 GameAlert and the alert queue
`GameAlert` (ui/notifications/GameAlert.java:21-26): `description()`, `descriptionForEmpire(id)`, `sysId()` (default −1), `system()` = `galaxy().system(sysId())` (null for −1; Galaxy.java:178).

| Alert | Text key | sysId |
|---|---|---|
| AllianceBreakingAlert | MAIN_ALERT_ALLIANCE_BREAKING (:28) | −1 |
| AllianceWeakeningAlert | MAIN_ALERT_ALLIANCE_WEAKENING (:28) | −1 |
| BasesDestroyedAlert | MAIN_ALERT_BASES_DESTROYED / 2 (:38-41) | system (:52) |
| FactoriesDestroyedAlert | MAIN_ALERT_FACTORIES_DESTROYED / 2 (:38-41) | system (:52) |
| InvadersKilledAlert | MAIN_ALERT_INVADERS_KILLED (:36) | system (:46) |
| SpyReportAlert | MAIN_ALERT_SPY_REPORT (:29); created at turn end if `spyActivity` (GameSession.java:1685-1691) | −1 |
| TechStolenAlert | MAIN_ALERT_TECH_STOLEN (:29) | −1 |
| TradeTreatyMaturedAlert | MAIN_ALERT_TRADE_MATURED (:31) | −1 |
| TransportsCapturedAlert | MAIN_ALERT_TRANSPORTS_CAPTURED / INVADERS_CAPTURED (:43-47) | system (:58) |
| TransportsKilledAlert | MAIN_ALERT_TRANSPORTS_KILLED (:36) | system (:46) |
| TransportsPerishedAlert | MAIN_ALERT_TRANSPORTS_PERISHED (:36) | system (:43) |
| TrespassingAlert | MAIN_ALERT_TRESPASSING1 / 2 (:40-44) | sysId (:54) |

- Queue (model/game/GameSession.java): `alertsForEmpire(Empire.PLAYER_ID)` = full list incl. viewed (:452-464); `currentAlert()` = list[viewed] or null (:465-472); `viewedAlerts()` (:473-475); `numAlerts()` (:476); `addAlert` / `addAlertForEmpire` (:477-502); `dismissAlert()` = viewed++, nothing removed (:508-511); cleared at PREPARE by `clearAlerts()` (:503-507, 1574).
- Display: "count of num" = `viewedAlerts()+1` of `numAlerts()` (`MAIN_ALERT_TITLE` / `_TITLE_COUNT`, MainUI.java:962-964); body `alert.description()` wrapped (:975-980). Shown only when `currentAlert()!=null && displayPanel.isVisible()` (`showAlerts`, MainUI.java:279-281), so alerts are hidden while an overlay hides the side panel.
- `AlertDismissSprite.click` (ui/sprites/AlertDismissSprite.java:70-90), no-op unless `showAlerts()`: right click → SpyReportAlert: `RotPUI.showSpyReport()`, else `map.recenterMapOn(alert.system())` (null-safe, GalaxyMapPanel.java:529-534), no dismiss; left click → `GameSession.dismissAlert()` + repaint. Bounds set during paint (MainUI.java:952).

## 5. Turn flow and visibility

### 5.1 Next Turn
| Step | file:line |
|---|---|
| Triggers: Next Turn button (`MainButtonPanel` :285-286), N key (MapOverlayNone.java:236-243), both call `parent.handleNextTurn()` (= `displayPanel.handleNextTurn()` → current card's `handleNextTurn`, MainUI.java:470, SpriteDisplayPanel.java:92) then `session().nextTurn()`. Ignored while `performingTurn` (MainButtonPanel.java:270-276). | ui/main/MainButtonPanel.java:270-286 |
| `GameSession.nextTurn()` → hot-seat/rostered branches, else `nextTurnLoop()`: sets `performingTurn = true`, starts `new Thread(nextTurnProcess(), "NextTurnProcess")` | model/game/GameSession.java:1397-1419 |
| Phases on that thread: PREPARE (clears allocation requests, scouted, alerts :1570-1574), LAUNCH `gal.preNextTurn()` (:1581-1582), MOVEMENT `advanceTime()` + `moveShipsInTransit()` (:1593-1596), COUNCIL (:1601), EMPIRE_TURNS (+ `setVisibleShips(true)` :1602-1610), SPACE_COMBAT `postNextTurn1()` (:1628), INVASIONS `postNextTurn2()` (:1640-1642), POST_COLONIZATION `postNextTurn3()` (:1654-1655), DIPLOMACY `assessTurn()` (:1663-1664), DECISIONS (:1670-1671), SpyReportAlert (:1685-1691), REFRESH (:1694-1706), autosave (:1711-1712), allocate pop-up (:1719-1723) | GameSession.java:1544-1723 |
| Between phases: `processNotifications()` (:1847) → `DesktopTurnNotificationSink.deliver` (ui/DesktopTurnNotificationSink.java:15-27) → `RotPUI.processNotifications` → each `tn.notifyPlayer()` **on the turn thread** (ui/RotPUI.java:255-277). Sorted by `compareTo` (GameSession.java:1874). | GameSession.java:1847-1887 |
| Waits: a prompt calls `session().pauseNextTurnProcessing(s)` (sets `suspendNextTurn`, :343-348); the turn thread loops in `waitUntilNextTurnCanProceed()` = `while (suspendNextTurn) sleep(200)` (:1420-1423); `resumeNextTurnProcessing()` clears it (:349-352), normally via `MainUI.resumeTurn()`. See 4.0. | GameSession.java:343-352, 1420-1423 |
| End: `showDisplayPanel()`, `selectMainPanel()`, `notifications().clear()` (:1725-1728), minimum 500 ms (:162, :1730-1737); `finally`: `restoreMapState()` (:1755), memory-low prompt (:1757-1758), then `performingTurn = false` (:1817; other exits :1751-1810). | GameSession.java:1725-1817 |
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

## 6. Complications for implementation
- **Threading.** Every prompt's setup runs on the `NextTurnProcess` thread: `RotPUI.prompt*/show*`, the overlay `init` (sets `MainUI.overlay`, calls `recenterMapOn`/`clickedSprite`; the bombarded notice even runs `fl.bombard()`), and `selectMainPanel()` (RotPUI.java:711-774). Detect a new prompt from the EDT pump by polling `mainUI().overlay()` identity, or by an advice that only enqueues. Send every choice on the EDT. `performingTurn` is not volatile (GameSession.java:169); `suspendNextTurn` is (:164).
- **The wait is a flag poll.** A resume when nothing waits, or a missed resume, skips a prompt or hangs the turn. Some screens do not pause themselves: `selectStealTechPanel` and `selectColonizationPanel` rely on an earlier pause, advice never pauses, and the spy report resumes nothing.
- **Hover beats selection.** The side panel shows the hover sprite over the clicked one, and picks its card in `paint()` (SpriteDisplayPanel.java:171-178, 256-263). After any mod selection, clear the hover. Read state from `clickedSprite()` and the model.
- **`selectSystem` recentres on the empire, not the system** (MainUI.java:542-545). Use `clickingOnSprite` + `recenterMapOn`, as MapOverlayNone does.
- **A single click commits.** A left click on a valid star sends a fleet (FleetPanel.java:400-403) or sets a rally (RallyPointPanel.java:130-139). Previews must come from the model: `canReach`, `canSendTo`, `travelTurnsAdjusted`, `rangeTo`.
- **Text that exists only in paint code.** This must be rebuilt from the same model calls and `text()` keys listed above:
  - fleet ETA, invalid and nebula lines;
  - transport prompt and ETA; rally travel time;
  - industry and eco sub-lines; planet info lines; war view list;
  - combat ship counts; bombard estimates; scouted traits; spy report paragraphs; espionage tech lists.

  Slider results do have a model method: `category(cat).upcomingResult()`.
- **Paint fills or changes state.**
  - Bases pane `colonies` and `maxBasesValue` (INFO:455-465).
  - `displayEmpId` (DetailBasePane).
  - The transport amount is clamped, or set to full population for abandon (TransportDeploymentPanel.java:448-452).
  - `TransportPanel` selects the destination once arrived (TransportPanel.java:441-445).
  - Overlay click sprites are registered in `nextTurnControls` during paint.
  - The alert box bounds are set during paint.
- **Mouse-only or modifier-dependent actions.**
  - FleetPanel ship-count arrows (Shift ×5, Ctrl ×20) and wheel; the only public count setter is `newAdjustedFleet(List<Integer>)`.
  - Previous ship design, rally to stargate, governor coin, governor options variants, urge toggles, stargate removal.
  - Result-box smart allocation depends on the mouse button (the `MouseEvent` is passed into the model: `smartAllocationNeeded`, `verifiedSmoothMaxSlider`, `govFundColony`).
  - `changeRalliesFromAToB` reads the live static Ctrl/Shift state (Empire.java:832, 838).
  - Flag and name clicks need a prior `mouseMoved` for `hoverBox`.
- **Side effects the mod must repeat.** `techUI().adjustPlanetaryResearch` / `resetPlanetaryResearch` + `repaintTechStatus` after slider changes; `governIfNeeded()` after build-limit, design, bases and urge changes.
- **Fleet identity changes.** Deploy, undeploy and retreat merge fleets and swap references via `replaceVarValue` (Ships.java:204-206, 296-299, 449-451). Never keep a `ShipFleet` across an order.
- **Gaps in the game's own options.**
  - No redirect or cancel for transports in flight (surrender only).
  - A fleet in transit can be redirected only whole, and only with hyperspace communications or after retreating or rallying this turn.
  - No guard order.
  - W (auto ships) is unreachable from the colony card.
  - The combat War button and the bombard S key are not gated.
- **Unguarded turn gating.** Only the rally and transport entry buttons check `performingTurn()` (ESP:843-844). The mod must block every order and edit while a turn is processing.
- **Not public.** `Nebula.contains` and `Galaxy.nebulaContaining` (Nebula.java:273; Galaxy.java:351). Also several overlay choice methods (`startCombat`, `startWar`, SystemsScouted next/prev): call them through `handleKeyPress`. Overlay instance fields are private: compare classes.
