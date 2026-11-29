# Front-end inventory: menus, setup, load/save, options

This covers the screens outside the galaxy map: the main menu, new-game setup, load and save, the intro, the error screens, and the options framework. Paths are relative to `Rotp-Fusion/src/rotp/`. Line numbers come from the source at the time of writing.

Abbreviations: **L/R/M** = left, right and middle click. **Release** = the game acts on `mouseReleased`, not `mouseClicked`. **hoverBox** = the `BaseModPanel.Box` under the mouse. Every setup and options screen keys all its clicks off `hoverBox`, so a click does nothing unless `hoverBox` was set first.

## 0. Cross-cutting facts

### 0.1 Which screen is showing (poll this)

| What | How to read it | Evidence |
|---|---|---|
| Main card | `RotPUI.instance().selectedPanel()` returns the `BasePanel` last passed to `selectPanel`/`selectDialogPanel`. The card name is in the private `currentPane` field. | ui/RotPUI.java:359, 1009-1022 |
| Overlay | `RotPUI.instance().glassPane()` returns the frame's glass pane if it is a visible `BasePanel`, else null. Options panels (Main, Advanced, every compact sub-panel), HelpUI, RaceIntroUI, SelectRestartEmpireUI and ErrorDialogPanel are all glass panes. | ui/BasePanel.java:176-185, 212-219 |
| Key routing | `RotPUI.keyPressed/Released/Typed` sends keys to `glassPane()` if there is one, else to `selectedPanel`. A real focused Swing text field gets the keys first. | ui/RotPUI.java:1061-1083 |
| Focus theft | `RotPUI.paint` calls `requestFocusInWindow()` on every repaint (unless hot-seat blocks it). It can pull focus out of a JTextField (leader name, homeworld, save name, options search). | ui/RotPUI.java:350 |
| Screens by card | GameUI = `RotPUI.gameUI()` (card "Game"); SetupRaceUI = `RotPUI.setupRaceUI()`; SetupGalaxyUI = `RotPUI.setupGalaxyUI()`; LoadGameUI ("Load", also used for restart); SaveGameUI ("Save"); ErrorUI ("Error"); MainUI ("Main", the map, plus RaceIntroUI glass pane at game start). | ui/RotPUI.java:117-145, 370-417, 632-655 |
| Options stack | Compact option panels come from a pool `optionsPanels`. The top one is `optionsPanels.get(optionPanelId)` (both private). `RotPUI.getOptionPanel()` pushes one, `releaseOptionPanel()` pops it. The visible one is always `glassPane()`. | ui/RotPUI.java:85-118 (`instance.nextOptionPanel`) |
| Main-menu sub-state | `GameUI.onTop` (private static) is false while MainOptionsUI is open. GameUI then skips painting, and `animate` drives the glass pane. | ui/game/GameUI.java:127, 159, 551, 584, 1268 |
| Known oddity | `selectSetupRacePanel(String leaderName)` registers `setupGalaxyUI` as `selectedPanel` while showing the race card. Don't trust `selectedPanel()` after that call. | ui/RotPUI.java:370-373 |

### 0.2 Modifier state is global and sticky

`util/ModifierKeysState` is a static enum state: NONE, SHIFT, CTRL or CTRL_SHIFT. `BasePanel.checkModifierKey(e)` and `setModifierKeysState(e)` set it from the last key or mouse event (ui/BasePanel.java:418-446; util/ModifierKeysState.java:49-90). Every Exit, Default, Last and User button picks its behaviour, and its label, from `ModifierKeysState.get()`, not from the click event. A mod that calls `doExitBoxAction()` and the others must first set the state: call `ModifierKeysState.set(syntheticEvent)` or `checkForChange(e)`, or `reset()` for a plain action. ListDialogUI and StringDialogUI call `ModifierKeysState.reset()` when they close.

### 0.3 BaseModPanel: shared base of SetupRace, SetupGalaxy and all options panels

File: ui/game/BaseModPanel.java.

- **Hit areas.** `Box extends Rectangle`. Each Box registers itself in `boxBaseList` (protected) and may carry a `label` key (`getLabel()`) or an `IParam` (`getParam()`) for help (892-1077). Bounds are set during painting, so a Box that has never been painted has empty bounds.
- **Hover.** `mouseMoved` sets `mX, mY` (protected static) and picks the first Box in `boxBaseList` that contains the point. It sets `hoverBox`/`prevHover`/`hoverChanged`, calls `loadGuide()`, and repaints (783-813). `hoverBox` is a protected field; read it by reflection or from a helper class in package `rotp.ui.game`.
- **Hover text.** Each Box has text getters:
  - `getDescription()`: `param.getGuiDescription()`, else `param.getToolTip()`, else `IParam.langDesc(label)`.
  - `getHelp()`, `getFullHelp()`, `getGuide()`: HTML (1015-1077).
  
  The **Guide** popup (`guidePopUp`, an HTML `JTextPane` overlay) shows `getGuide()` for the hovered Box, but only while the Guide toggle `showGuide` is on (`loadGuide`, 863-871). F1 shows `getFullHelp()` for the hovered Box (`showContextualHelp`, 872-880). The popup's text is in `GuidePopUp.text` (private, 1171).
- **Standard bottom buttons.** These all act on mouse release, through each subclass's `mouseReleased`:

| Button | Label | NONE | SHIFT | CTRL | CTRL+SHIFT | Evidence |
|---|---|---|---|---|---|---|
| exitBox | `text(exitButtonKey())`: SETTINGS_EXIT / SETTINGS_APPLY / SETTINGS_CANCEL by modifier. Sub-menus use `exitSubButton`. | save options to LIVE file, `close()` | (compact) apply without closing | reload LIVE file (cancel), close | same as CTRL | 451-492; compact override BaseCompactOptionsUI:761-818 |
| defaultBox | `defaultButtonKey()`: SETTINGS_GLOBAL_DEFAULT / SETTINGS_LOCAL_DEFAULT / SETTINGS_GLOBAL_RESTORE / SETTINGS_LOCAL_RESTORE | main panel: reset all non-cfg options; sub-menu: reset this panel | reset this panel | main: restore all from LIVE; sub: restore panel | restore panel from LIVE | 632-712 |
| lastBox | SETTINGS_GLOBAL_LAST_SET / LOCAL_LAST_SET / GLOBAL_LAST_GAME / LOCAL_LAST_GAME | load GAME_OPTIONS_FILE (all) | this panel only | load LAST_OPTIONS_FILE (all) | this panel only | 714-767 |
| userBox | SETTINGS_GLOBAL_USER_SET / LOCAL_USER_SET / GLOBAL_USER_SAVE / LOCAL_USER_SAVE | load USER_OPTIONS_FILE | this panel only | save to user file | save panel | 494-597. **Right-click opens a modal JFileChooser** (Ctrl+right = save dialog), 527-549 |
| guideBox | SETTINGS_GUIDE | toggle `showGuide` (hover popups on/off) | | | | 436-447 |

- **Keys handled by every BaseModPanel** (`keyPressed`, 816-861):
  - F1: help for the hovered Box, else panel help. Shift+F1: hot-key list in guidePopUp.
  - G: toggle the Guide.
  - Alt+F, Alt+M, Alt+R: set `defaultSettings` to Fusion, MOO1 or ROTP.
  - Alt+L, Ctrl+Alt+E, Ctrl+Alt+F: reload labels (debug).
  
  Subclasses add their own keys after calling `super.keyPressed`.

## 1. Main menu (GameUI, card "Game")

File: ui/game/GameUI.java. Every item is a `BaseText`, a painted string with bounds. `hoverBox` here is a `BaseText` field (138), not a BaseModPanel Box. All clicks are handled on **release** (`mouseReleased` 1288-1341). Every button (1-3) does the same thing: the code ignores which button was pressed and checks only Ctrl. Middle click acts like left click. There is no wheel handling.

Normal layout (paint 692-730): Continue, New Game, Load, Save, Settings, Manual (if `manualExists()`), Exit. When `canRestart()` (display mode, scale or screen changed this session), **only Settings and Restart are drawn**, but the keys and stale bounds of the others still work.

| Control | Label source | State read | Left | Ctrl+click | Keys | Hover | Evidence |
|---|---|---|---|---|---|---|---|
| Continue | `GAME_MENU_CONTINUE`; after a game is in progress, `GAME_MENU_REPLAY_LAST_TURN` (in "Ctrl" view, see updateTextValues) | `canContinue()`: hot-seat state, or a game in progress, or a recent session. Drawn disabled if false. | `continueGame()`: PBEM sent file, else hot-seat desktop, else `loadLastSavedGame` then `selectMainPanel()`. Errors go to a JOptionPane. | `replayLastTurn()`: `session().loadRecentStartGame(true)`. Hot-seat shows a JOptionPane. | Esc or C = continue; R = replay last turn | yellow highlight only | 524-538, 831, 1037, 1047, 1173-1219, 1304-1308 |
| New Game | `GAME_MENU_NEW_GAME` / `GAME_MENU_NEW_GAME_NEW_DICE` | always enabled | `newGame(false)` → `RotPUI.selectSetupRacePanel()` | `newGame(true)`: `setupGalaxyUI().init(); startGame()`, a new game with the last settings (no setup screens) | N; Ctrl+N | highlight | 1038, 1220-1233, 1309-1310 |
| Load | `GAME_MENU_LOAD_GAME` / `GAME_MENU_LOAD_OPTIONS` | always | `loadGame()` → `selectLoadGamePanel()`. With the debug VIP option, opens the console menu instead. | `loadOptions()`: **modal JFileChooser**, then `newGameOptions().updateAllNonCfgFromFile` | L; Ctrl+L | highlight | 1039-1044, 1132-1150, 1234-1239, 1311-1315 |
| Save | `GAME_MENU_SAVE_GAME` / `GAME_MENU_SAVE_OPTIONS` | `canSaveGame()`: game in progress or Ctrl held; hot-seat uses `HotSeatPersistence.canSave` | `saveGame()` → `selectSaveGamePanel()` | `saveOptions()`: **modal JFileChooser** save | S; Ctrl+S | highlight | 835-837, 1048-1053, 1151-1172, 1240-1245, 1316-1320 |
| Settings | `GAME_MENU_SETTINGS` | always | `goToSettings()`: `onTop=false; RotPUI.mainOptionsUI().init()` opens the MainOptionsUI glass pane (section 9) | same | T | highlight | 1054, 1265-1272 |
| Manual | `GAME_MENU_OPEN_MANUAL` | `canOpenManual()`; drawn only if the manual exists | `openManual()`: copies the PDF and opens it in the OS viewer | same | M or O | highlight | 1045-1046, 1118-1131 |
| Exit | `GAME_MENU_EXIT` | always | `exitGame()` → `GameSession.exit()` (no confirmation) | same | E or X | highlight | 1055-1056, 1246-1251 |
| Restart | `GAME_MENU_RESTART` | `canRestart()` | `Rotp.restart()` (relaunches the JVM; the agent is lost) | same | (no key) | highlight | 840-844, 1252, 1323-1324 |
| Shrink / Enlarge | `GAME_SHRINK` / `GAME_ENLARGE`; `GAME_WINDOW_SIZE` shows the % | `UserPreferences.screenSizePct()` | `shrinkFrame()` / `expandFrame()` | same | Ctrl+Minus / Ctrl+Equals | highlight | 1026-1033, 1071-1094, 1325-1328 |
| Discuss (Reddit) | `GAME_DISCUSS_ONLINE` | | opens a browser | | | | 1302-1303 |
| Version and update links | `GAME_VERSION`; `GAME_MENU_LAST_*`, `GAME_MENU_NEW_RELEASE` | `showLastUpdatedLink`, `showNewUpdatedLink` | `versionAction()` (online update check); links open the browser | | Alt+V (on release): update check; Ctrl+B: releases page | **Hover draws an info paragraph** (`GAME_MENU_GITHUB_REPOSITORY`, `GAME_MENU_*_DESC`) through `drawInfo`. This is the only hover description on this screen. | 762-800, 1001-1015, 1329-1340 |
| Language flag (top right) | `LanguageManager.current().selectedLanguageName()` | `LanguageManager.selectedLanguage()` | Hovering `languageBox` shows the `GameLanguagePane` (a separate JPanel list). Releasing on a name calls `selectLanguage(i)`. | | none: **mouse-only** | the list appears on hover and hides when the mouse leaves | 1349-1350, 1430-1553, 1253-1264 |
| Other keys | | | | | H or F1: HelpUI hot-key overlay (glass pane). Z (hold): hide the text. PgUp/PgDn: debug VIP panel on/off. Home: open the jar folder. | | 1017-1068 |

Notes: the item list is drawn from paint code, not from a model, so the mod should mirror the order above and the `canX()` checks. The `canX()` methods are private: reimplement them or call them by reflection. `continueGame()` is public.

## 2. Species setup (SetupRaceUI, card "SetupRace")

File: ui/game/SetupRaceUI.java. It extends BaseModPanel with `isSubMenu=false` (init0 194-207). `paramList = AllSubUI.optionsRace()` (222). Opened by `RotPUI.selectSetupRacePanel()` → `init()` (240-253), which also saves the LIVE options file.

| Control | Label source | State read | Left | Right | Middle | Wheel / keys | Hover | Evidence |
|---|---|---|---|---|---|---|---|---|
| Title | `text("SETUP_SELECT_RACE")`, painted into the background image | | | | | | | 975-995 |
| Species boxes ×16 (`raceBox[i]`) | No text: a mugshot image only. Name = `new Species(id).setupName()` where `id = newGameOptions().startingRaceOptions().get(i)` | selected = `newGameOptions().selectedPlayerRace()` (outlined) | `selectRace(i)` → `newGameOptions().selectedPlayerRace(id)`, `raceChanged()` | same as left | same | none | yellow outline. Guide = help for label `SETUP_RACE_RACES`. The `ParamListPlayerSpecies.getRowGuide` builds name plus descriptions 1-4 (1394-1405). | 612-638, 820-830, 1309-1315 |
| Selected species panel | `playerSpecies.setupName()` and `getDescription(1..4)`, painted | `playerSpecies` is a **private field**. Rebuild it: `playerIsCustom.get()` ? `opts.playerCustomSpecies(opts)` : `new Species(opts.selectedPlayerRace())` | | | | | | 651-711, 847-866 |
| Custom-species checkbox (`checkBox`) | no text; label key `SETUP_RACE_CHECK_BOX` (help) | `IRaceOptions.playerIsCustom` (ParamBoolean, model/game/IRaceOptions.java:69) | `playerIsCustom.toggle(e,this)`, `checkBoxChanged()` | same (toggle) | resets to default | wheel toggles | outline | 525-548, 1298-1301, 1364-1367 |
| Customize button (`playerRaceSettingBox`) | `text("SETUP_BUTTON_CUSTOM_PLAYER_RACE")` | | `goToPlayerRaceCustomization` → `selectDNAWorkshopPanel(true)`, hides this panel | same | same | | outline | 512-523, 1209-1214, 1296-1297 |
| Ship set (`shipSetBox` over `shipSetTxt`) | `text("SETUP_SHIP_SET_LABEL")`; value = `playerShipSet.displaySet()` | `IRaceOptions.playerShipSet` (PlayerShipSet extends ParamList, IRaceOptions.java:66) | ParamList toggle: next. **Opens the modal ListDialogUI** if Ctrl is held or the list size is at least `minListSizePopUp` (8). | prev | default | wheel next/prev | entering `shipSetTxt` sets `hoverBox` | 712-725, 831-836, 1303-1307, 1336-1339, 1359-1363; ParamList.java:150-166 |
| Homeworld name | `text("SETUP_HOMEWORLD_NAME_LABEL")`; real `JTextField homeWorld` | `newGameOptions().selectedHomeWorldName()` | mouse entering the field focuses it (`mouseEntered` 1330-1334) | | | type into the field. **The value is saved only on `mouseExited`** (1346-1349) or by `raceChanged()` overwriting it. | outline | 728-743, 1325-1356 |
| Leader name | `text("SETUP_LEADER_NAME_LABEL")`; real `JTextField leaderName` | `newGameOptions().selectedLeaderName()` | same pattern | | | same; saved on mouse exit | outline | 745-760, 1326-1329, 1343-1345 |
| Empire colour ×16 (`colorBox[i]`) | `text("SETUP_RACE_COLOR")` heading. The boxes are unlabelled colour squares with no name in the UI. | `newGameOptions().selectedPlayerColor()` (index) | `selectColor(i)` | same | same | | outline | 762-792, 868-874, 1316-1321 |
| Help "?" (`helpBox`) | "?" | | `showHelp()` → `loadHelpUI()`, a HelpUI glass pane of painted brown boxes | `showHotKeys()` | = left | | | 254-270, 486-496, 1275-1281 |
| Cancel (`cancelBox`) | `text("SETUP_BUTTON_CANCEL")` | | `doCancelBoxAction`: save LIVE, `selectGamePanel()`, `close()` | same | same | Esc | | 444-454, 499-509, 1283-1284 |
| Next (`exitBox`) | `text("SETUP_BUTTON_NEXT")` | | `doNextBoxAction`: save LIVE, `selectSetupGalaxyPanel()` | same | same | Enter | | 455-467, 1285-1286 |
| Default / Last / User / Guide | BaseModPanel (section 0.3) | | as section 0.3 | User right: JFileChooser | | | | 1287-1294 |
| Keys | | | | | | F (no Alt): toggle `IGameOptions.noFogOnIcons`. N: rename species (`nameSubUI`/`nameFrSubUI` compact panel, English and French only, else a mis-click sound). R (no Alt): random species, `playerIsCustom=false`. Plus the BaseModPanel keys. | | 1239-1268, 837-842, 1215-1233 |

Hover: `mouseMoved` is inherited from BaseModPanel. Releasing with `hoverBox == null` does nothing (1273). The text fields are real Swing components. `mouseEntered` on a field calls `requestFocus()` and fakes `hoverBox`.

## 3. Galaxy setup (SetupGalaxyUI, card "SetupGalaxy")

All paths relative to `Rotp-Fusion/src/rotp/ui/game/`. SGU = `SetupGalaxyUI.java`, BMP = `BaseModPanel.java`.

### Detecting the screen and its sub-states
- Shown by `RotPUI.selectSetupGalaxyPanel()` -> `setupGalaxyUI.init()` then `selectPanel("SetupGalaxy", ...)` (RotPUI.java:396). Active when `RotPUI.instance().selectedPanel() == RotPUI.setupGalaxyUI()` **and** `glassPane() == null`.
- Option pages and dialogs open as a **glass pane** over it (`BaseCompactOptionsUI.start` -> `enableGlassPane(this)`, BaseCompactOptionsUI.java:746; AbstractOptionsUI.java:362; hot-seat panel SGU:299). While one is up, `isOnTop == false` (BMP:111, set by `goTo*` SGU:1962-1986) and `paintComponent` returns early (SGU:1408). Key events go to the glass pane first (RotPUI.java:1062).
- `isTuneGalaxy` (SGU:240) true while the "Tune galaxy" overlay is open; the galaxy grid is forced on and the bottom buttons are masked with text `SETTINGS_MOD_ADVANCED_SYSTEMS_OPTIONS_CLOSE` (SGU:1436).
- `starting` (SGU:233) true while the galaxy is being generated after Start ("SETUP_CREATING_GALAXY" notice, SGU:1428).
- Hover: `hoverBox` (Box) and `hoverPolyBox` (arrow triangle) in BMP:105-107. `SetupGalaxyUI.mouseBoxIndex()` (static, SGU:281) = `hoverBox.mouseBoxIndex()`: the opponent slot under the mouse.
- `opts = guiOptions()` (SGU:407) is the `IGameOptions` being edited; every value below is read from it or from static params in `IGalaxyOptions`/`IMainOptions`.

### Enumerating controls generically
- Every control is a `BaseModPanel.Box` (extends `Rectangle`, BMP:892) or `PolyBox` (extends `Polygon`, BMP:1079). Constructors add them to `boxBaseList` / `polyBoxList` (BMP:102-104, 1092). `Box.getParam()` (an `IParam`) and `Box.getLabel()` (a label key) are package-visible getters (BMP:932-933); `Box.getDescription()/getHelp()/getGuide()` (BMP:1015-1049) give the description, help and guide-popup HTML.
- Boxes that are not currently shown have bounds `0,0,0,0`; bounds are only set while painting (`initBackImg` for most, SGU:2086+, `drawOpponentBoxes` for opponent slots SGU:1086). So "visible" = `width > 0` after one paint. Opponent-slot boxes are reset to 0 each paint (SGU:1018) then set for the first `min(numCols^2, numOpponents, 49)` slots.
- Arrow PolyBoxes have no param/label; they are paired with a Box by field name only (e.g. `shapeBoxL`/`shapeBox`/`shapeBoxR`). The mod should call the param's `prev()/next()` directly rather than the arrow.
- `mouseReleased` re-runs `mouseMoved` then dispatches on `hoverBox` identity (SGU:2557). To invoke a control the mod can either call the model method listed below, or set `mX/mY` via a synthetic `mouseMoved` at the box centre and send a synthetic `mouseReleased` (works for all, but needs bounds, i.e. a prior paint).

### Common conventions
- Param `toggle(MouseEvent, frame)` (ParamList.java:156): left = `next()`, right = `prev()`, middle = `setFromDefault`; Ctrl-click, or list size >= `minListSizePopUp` (default 8, IMainOptions.java:395) opens the modal `ListDialogUI` instead. `getDir` left=+1, right=-1, other=0 (AbstractParam.java:521). Wheel `toggle(MouseWheelEvent)`: rotation < 0 (wheel up) = next (AbstractParam.java:526).
- After changes: `postSelectionLight` (guide reload + repaint), `postSelectionMedium` (regenerates galaxy preview), `postSelectionFull` (also opponent count/mugs) SGU:1839-1866.
- Values are drawn as text with `Box.drawString` -> `param.guideValue()` (BMP:1004) or explicit `text(...)` in paint code (noted below).

### Controls

| Control | Label source | State read | Left | Right | Middle | Wheel / keys | Hover | Evidence |
|---|---|---|---|---|---|---|---|---|
| Help "?" (`helpBox`) | `SETTINGS_BUTTON_HELP` | - | `showHelp()` -> `loadHelpUI()` (big HelpUI overlay of all areas) | `showHotKeys()` (HelpUI text `SETUP_GALAXY_HELP_HK`) | same as left | F1 / Shift+F1 (BMP:819) | yellow circle | SGU:2563, 552-568 |
| Back (`backBox`) | `SETUP_BUTTON_BACK` (`backButtonKey()`) | - | `doBackBoxAction()`: save LIVE options, `close()`, `selectSetupRacePanel(leaderName)` | same | same | Esc | yellow text | SGU:2572, 841-856, 1541 |
| Start (`exitBox`) | `ParamButtonHelp` "SETUP_START": `SETUP_BUTTON_START`, Ctrl -> `SETUP_BUTTON_RESTART` | `hotSeatSetup` | `doStartBoxAction()`: Ctrl/Ctrl+Shift -> `restartGame()` (goes to LoadGameUI restart, SGU:2004); else `startGame()` (SGU:2016): saves, `GameSession.startGame(opts)`, `selectIntroPanel()` via `invokeLater` | same | same | Enter | yes | SGU:2592, 828-840, 146-153 |
| Default (`defaultBox`) | `ParamDefaultButtonHelp` "SETTINGS_BUTTON_DEFAULT" (key varies with modifiers) | - | `doDefaultBoxAction`: none = reset all non-cfg to default; Shift = reset this panel; Ctrl = restore LIVE file; Ctrl+Shift = restore this panel from LIVE | same | same | - | guide | SGU:2574, BMP:652-700 |
| Last (`lastBox`) | "SETTINGS_BUTTON_LAST" | - | `doLastBoxAction`: none = load GAME_OPTIONS file (last game); Shift = this panel only; Ctrl = LAST_OPTIONS file; Ctrl+Shift = panel from LAST | same | same | - | guide | SGU:2580, BMP:728-766 |
| User (`userBox`) | "SETTINGS_BUTTON_USER" | - | load user options file (Shift = panel only; Ctrl = save all; Ctrl+Shift = save panel) | **opens JFileChooser** (open; Ctrl = save) then same | as left | - | guide | SGU:2578, BMP:524-610 |
| Guide (`guideBox`) | `guideKey` | `IMainOptions.showGuide` | `doGuideBoxAction()`: toggles auto guide popup | same | same | G | - | SGU:2576, BMP:436-447, 834 |
| Classic options (`settingsBox`) - only when `compactOptionOnly` = "No" | `SETUP_BUTTON_SETTINGS` | `opts.compactOptionOnly().get()` | `goToOptions()`: `close()`, `RotPUI.advancedOptionsUI().init()` (AdvancedOptionsUI glass pane) | same | same | B cycles compactOptionOnly (SGU:2536) | yellow | SGU:2582, 1962-1968, 1505 |
| Compact static options (`compactSetupBox`) - only when compact = "Yes" | `SETUP_BUTTON_MERGED_STATIC_SETTINGS` | same | `goToMergedStatic()`: `RotPUI.setupUI()` = BaseCompactOptionsUI("SETTINGS_MOD_STATIC_TITLE", `SETUP_PARAMETERS`) `.start("START_GALAXY", this)` | same | same | - | yellow | SGU:2586, 1974-1980; RotPUI.java:87 |
| Compact game/rules options (`compactOptionBox`) - compact only | `SETUP_BUTTON_MERGED_DYNAMIC_SETTINGS` | same | `goToMergedDynamic()`: `RotPUI.rulesUI()` ("SETTINGS_MOD_DYNAMIC_TITLE", `RULES_OPTIONS`) | same | same | - | yellow | SGU:2588, 1981-1987 |
| Tune galaxy (`tuneGalaxyBox`) | `SETUP_BUTTON_TUNE_GALAXY` | `isTuneGalaxy` | `goToTuneGalaxyOptions()`: `new ParamSubUI(MOD_UI, "ADVANCED_SYSTEMS_OPTIONS").hovering(this, rect 20,15,660,550)` -> a BaseCompactOptionsUI glass pane over the left half, galaxy preview stays visible | same | same | T | yellow | SGU:2584, 2055-2065; ParamSubUI.java:202 |
| Hot-seat button (`HotSeatButton`, a **real JButton**) | `HOTSEAT_SETUP_SINGLE`, or `HOTSEAT_SETUP_BUTTON`/`PBEM_SETUP_BUTTON` with human count | `hotSeatSetup`, `playByEmail` | ActionListener -> `editHotSeatPlayers()` opens `HotSeatSetupPanel` glass pane | - | - | Swing focus/Space only if focused | own paint | SGU:294-303, 1402-1405, 2953 |
| Galaxy preview (`galaxyBox`) | label `SETUP_GALAXY_PREVIEW` | `showGrid`; `opts` empire spreading factor | `toggleGalaxyGrid`: toggle grid | toggle grid | `opts.resetEmpireSpreadingFactor()` | wheel: `opts.toggleEmpireSpreadingFactor(e)` | grid shown while hovered | SGU:2590, 1943-1957, 2759 |
| Galaxy shape (`shapeBox` + L/R arrows) | param `shapeSelection` (IGalaxyOptions.java:331); heading `SETUP_GALAXY_SHAPE_LABEL` in background | `text(opts.selectedGalaxyShape())` | `shapeSelection.toggle(e,this)` | prev | default | wheel toggle; arrows prev/next | guide | SGU:2594-2599, 1257 |
| Shape options 1-4 (`mapOption1..4Box` + arrows) | param = `opts.galaxyShape().paramOption1..4()` (set by `refreshShapeOptions`, SGU:346); count = `shapeOptionsList().size()` | `opts.galaxyShape().getOption1..4()` (text-galaxy and bitmap: raw string; else `text(...)`) | `paramOptionN().toggle(e,this)` | prev | default | wheel toggle; arrows prev/next | guide | SGU:2600-2623, 1264-1318 |
| Bitmap file (option 3 of Bitmap shape) | `getNameFromPath(option3)` or `SETUP_BITMAP_NO_SELECTION` | `getOption3()` | via param -> `GalaxyBitmapShape` calls `selectBitmapFromList()` -> **modal JFileChooser** | | | | | SGU:865-911; GalaxyBitmapShape.java:40 |
| Galaxy size (`sizeBox` + arrows) | `sizeSelection` (IGalaxyOptions.java:393); heading `SETUP_GALAXY_SIZE_LABEL` | `text(opts.selectedGalaxySize())` | toggle | prev | default | wheel | guide | SGU:2624-2629, 1321 |
| Stars per empire (`sizeOptionBox`) - only dynamic size | `opts.dynStarsPerEmpire()`; text `SETUP_GALAXY_SIZE_STAR_PER_EMPIRE` | `dynStarsPerEmpire().guideValue()` | `toggle(e,null,this)` | prev | default | wheel; arrows `prev(e)/next(e)` | guide | SGU:2654-2665, 1326 |
| Random size min/max (`sizeMinBox`, `sizeMaxBox`) - only random size | `randomNumStarsLim1/2`; text `SETUP_RANDOM_NUM_STARS_LIM_MIN/MAX` (swapped if lim1>lim2) | `opts.randomNumStarsLim1/2()` | toggle + `postSelectionMedium` | prev | default | wheel; arrows | guide | SGU:2630-2653, 1332-1351 |
| Difficulty (`diffBox` + arrows) | `difficultySelection` (IGalaxyOptions.java:519); heading `SETUP_GAME_DIFFICULTY_LABEL` | `text(opts.selectedGameDifficulty())` + " (NN%)" from `aiProductionModifier()` or `customDifficulty` - **percentage composed only in paint** | toggle | prev | default | wheel; arrows | guide | SGU:2682-2687, 1353-1361 |
| Galaxy random source (`wysiwygBox` + arrows) | `galaxyRandSource` (IGalaxyOptions.java:297) | 0 -> `SETTINGS_MOD_GALAXY_RAND_RANDOM`, else `SETTINGS_MOD_GALAXY_RAND_WYSIWYG` with value | toggle | prev | default | wheel; arrows | guide | SGU:2688-2693, 1363-1373 |
| Opponent count (`oppBox` + up/down) - fixed count | `aliensNumber` (IGalaxyOptions.java:557); headings `SETUP_OPPONENTS_HEADER_1` (player species name) / `_2` | `opts.selectedNumberOpponents()` | toggle | prev | default | wheel; U arrow = next, D = prev | guide | SGU:2694-2699, 1035-1058 |
| Random opponent count (`oppRandomBox`, a tiny 13x4 px bar) | `randomNumAliens` (bool) | `randomNumAliens.get()` | toggle + `postSelectionFull` | toggle | default | wheel | guide | SGU:2724, 2809, 2067 |
| Opponent min/max (`oppMinBox`, `oppMaxBox` + arrows) - random count | `randomNumAliensLim1/2` | `opts.randomNumAliensLim1/2()` | toggle + full | prev | default | wheel; arrows | guide | SGU:2700-2723 |
| Global opponent AI (`aiBox` + arrows) | param `opponentAI` (`OPPONENT_AI`); heading `SETUP_OPPONENT_AI` | `opts.selectedOpponentAIOption()` (shown via `langLabel`) | `toggleOpponentAI`: list size >= popup limit or Ctrl -> modal `ListDialogUI` `selectGlobalAIFromList()`; else next | prev (or dialog) | `opponentAI.defaultValue()` | wheel: rotation>0 prev, <0 next (`opts.prev/nextOpponentAI()`) | guide | SGU:2666-2671, 1868-1890, 971 |
| Global abilities (`abilitiesBox` + arrows) | `globalAbilities` (`GLOBAL_ABILITY`, ISpecies.java:35); heading `SETUP_OPPONENT_CR` | `globalCROptions.get()` | `globalAbilities.toggle(e,this)` (may pop ListDialogUI) | prev | default | wheel; arrows | guide (species skills HTML) | SGU:2672-2677 |
| New races (`newRacesBox`) | `showNewRaces` (IGalaxyOptions.java:312); heading `SETUP_NEW_RACES_HEADER` | `showNewRaces.get()` | `toggleNewRaces`: toggle + rebuild species list | toggle | toggle | wheel toggle | guide | SGU:2678, 1891 |
| Show/select abilities per opponent (`showAbilitiesBox`) | `useSelectableAbilities` (`SELECT_CR_OPTIONS`); heading `SETUP_SHOW_ABILITIES_HEADER` | `.get()` | toggle; **Ctrl-click resets every opponent's abilities to default** | toggle | toggle | wheel toggle | guide | SGU:2680, 1921-1931 |
| Opponent species slot i (`oppSet[i]`, i<49) | param `specificOpponent` (`SPECIFIC_OPPONENT`), index = `mouseBoxIndex` | `opts.selectedOpponentRace(i)` (null = random). **Shown only as a portrait; no name text is drawn** | `toggleOpponent(i,...)`: `opts.nextOpponent(i)` (skips species already used MAX_OPPONENT_TYPE times; cycles through null=random). Shift+left: apply to all later **empty** slots | `opts.prevOpponent(i)` | `selectedOpponentRace(i,null)` (random); Ctrl+middle: all later slots | wheel: next/prev | guide = species name + 4 description lines (`getRowGuide`, SGU:2905) | SGU:2738-2750, 1932-1942; IGameOptions.java:532-575 |
| Opponent AI slot i (`oppAI[i]`) - only when global AI = "Selectable" (`opts.selectableAI()`) | `specificAI` (`SPECIFIC_AI`) | `text(opts.specificOpponentAIOption(i+1))` drawn on the portrait | `toggleSpecificOpponentAI`: click always opens **modal ListDialogUI** `selectSpecificAIFromList(i)` | same dialog | `specificAI.defaultValue()` | wheel: `opts.next/prevSpecificOpponentAI(i+1)` (Ctrl+wheel = dialog) | guide | SGU:2730, 2815, 1897-1920, 943 |
| Opponent abilities slot i (`oppAbilities[i]`) - only when `useSelectableAbilities` | `specificAbilities` (`SPECIFIC_ABILITY`, ISpecies.java:77) | `specificAbilities.guideValue(i+1)` = `opts.specificOpponentCROption(i+1)` | `specificAbilities.toggle(e,this)` | prev | default | wheel toggle | guide | SGU:2734, 2821 |

Static text painted into the background only (no Box): titles `SETUP_SELECT_OPPONENTS`, `SETUP_SELECT_GALAXY`, the player's portrait, headings above; autoplay warning `SETTINGS_AUTOPLAY_WARNING` when `opts.isAutoPlay()` (SGU:1377).

### Keys (SGU:2527, then BMP:816 via `super.keyPressed`)
Esc = Back; Enter = Start (Ctrl held = restart); B = cycle `compactOptionOnly` (switches between classic and compact buttons); F = toggle no-fog (`noFogChanged`, not Alt); M = main menu (`goToMainMenu`, saves LIVE; Ctrl = restore LIVE first, then `selectGamePanel()`); T = tune galaxy; G = guide toggle; F1 = contextual help for `hoverBox` (`guidePopUp.setDest(hoverBox,true)` full help) else panel help; Shift+F1 = hot keys; Alt+F / Alt+M / Alt+R = set default ruleset Fusion / MOO1 / ROTP; Alt+L, Ctrl+Alt+E/F = debug reload labels. **No key moves between controls or changes a value**; all value changes are mouse-only.

### Hover
- `BMP.mouseMoved` (BMP:783): finds first Box in `boxBaseList` containing the point -> `hoverBox`; if changed, `loadGuide()` + repaint; else checks `polyBoxList` -> `hoverPolyBox`.
- `loadGuide()` (BMP:863): if `showGuide` is on, `guidePopUp.setDest(hoverBox,false)` shows a JTextPane HTML popup with `Box.getGuide()` (= `param.getGuide()`, else `IParam.langHelp(label)`). F1 shows `getFullHelp()`. The popup is a real `JTextPane` (`guidePopUp.pane`), so its text can also be read from the component.
- For opponent slots, `getGuide()` depends on `mouseBoxIndex()`, i.e. on `hoverBox`. `specificAbilities`/`specificAI` read/write the option through `Utils.currentIndex() = mouseBoxIndex()+1` (ISpecies.java:23, SGU:2875). **The mod must set `hoverBox` to the slot (or call `opts.*(i+1)` directly) before using these params**, or the wrong opponent is changed.
- Hover highlighting (yellow outline) is drawn in `highlightHovered` (SGU:1153).

### Modal / blocking behaviour
- `ListDialogUI.showDialog(0)` (global/specific AI, any ParamList with >= 8 entries or Ctrl-click): modal JDialog, blocks the EDT handler until closed (SGU:963, 990).
- `JFileChooser` for the bitmap galaxy (SGU:893) and for the User button right-click (BMP:533-545).
- `JOptionPane.showMessageDialog` `HOTSEAT_OPTIONS_ERROR` if hot-seat start is invalid (SGU:2025).
- Option pages (Advanced, compact static, compact rules, tune galaxy, hot-seat setup) are glass panes, not modal dialogs. Closing a BaseCompactOptionsUI calls `parentUI.init()` (BaseCompactOptionsUI.java:782), which re-runs `SetupGalaxyUI.init()` and makes it top again.

### Exits
Back/Esc -> SetupRaceUI; M -> main menu (GameUI); Start/Enter -> game start -> RaceIntroUI glass pane over MainUI (or HotSeat desktop); Ctrl+Start -> LoadGameUI restart mode.

### Quirk
`RotPUI.selectSetupRacePanel(String)` (used by Back) passes `setupGalaxyUI` as the selected panel (RotPUI.java:370-373): after Back, `selectedPanel()` still returns SetupGalaxyUI although the "SetupRace" card is shown. Use the CardLayout card / `currentPane` (private) or `SetupRaceUI.isShowing()` instead.

## 4. Load game (LoadGameUI)

**Showing:** `RotPUI.instance().selectedPanel() instanceof LoadGameUI` and `glassPane() == null` (RotPUI.java:400-413). Two entry modes: normal (`init()`, :120) and restart-with-new-options (`init(GalaxyCopy)`, :115, sets private `restart=true`; called from SetupGalaxyUI.java:2014 via RotPUI.selectRestartGamePanel :410).

**Sub-state (all package-private fields on LoadGameUI, readable by reflection):** `saveFiles`/`saveSizes`/`saveDates` (parallel lists, display names without extension; entry 0 is the localized `LOAD_GAME_AUTOSAVE` label when `hasAutosave`), `start` (scroll offset), `selectIndex` (row inside the visible 20-row window, file = `start+selectIndex`, -1 = none), `selectedFile` (real filename passed to load), `sortOrder` (1..6 = name/date/size, up/down, LoadGameUI.java:66-72; default date-up), `showingBackups`, `hasBackupDir`, `saveDirInfo`/`backupDirInfo` (tab label strings), `loading`, `hoverBox` (Shape). MAX_FILES=20 (:66).

All drawing and mouse handling is in inner `LoadListingPanel` (:506), which fills the whole panel; the outer `LoadGameUI.mouseReleased` (:358, which would go to the main panel) is effectively unreachable.

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Title | `text("LOAD_GAME_TITLE")` | - | - | - | - | - | - | LoadGameUI.java:534 |
| Save-dir tab (only if backup dir exists) | `saveDirInfo` = `text("LOAD_GAME_SAVE_DIR", count)` | `!showingBackups` = active | if showing backups: `toggleSaveBackupListing()` (:324) -> `sortListing()` | same as left | same as left | Tab toggles either way (:381, only if `hasBackupDir`) | highlight only | :170, :565, :825 |
| Backup-dir tab | `backupDirInfo` = `text("LOAD_GAME_BACKUP_DIR", count)` | `showingBackups` | if not showing backups: toggle | same | same | Tab | highlight only | :174, :579, :821 |
| Sort header: file name | `text("LOAD_GAME_FILENAME")` | `sortOrder` 1/2 | `sortByFileName()` (:300) toggles up/down, `sortListing()` | same | same | none | highlight | :677, :805 |
| Sort header: size | `text("LOAD_GAME_SIZE")` | `sortOrder` 5/6 | `sortBySize()` (:316) | same | same | none | highlight | :686, :809 |
| Sort header: date | `text("LOAD_GAME_DATE")` | `sortOrder` 3/4 | `sortByDate()` (:308) | same | same | none | highlight | :695, :813 |
| File row (x20) | filename from `saveFiles`, size `shortFmt(saveSizes)`, date `saveDates`; overflow shows `LOAD_GAME_TOO_LONG` | selected = `boxIndex==selectIndex` | select: sets `selectIndex`, `selectedFile=selectedFileName()` (:831-840); double-click: `loadGame(selectedFile)` (:829) — note: uses the *previous* selection when the double-click is on a new row (load fires before the selection update) | same | same | Up/Down `scrollUp/scrollDown` (:290/:280) move the selection inside the window, then scroll the window, updating `selectedFile`; wheel = N x scrollUp/Down (:333); drag inside list scrolls (`scrollY`, :701) | row tint only | :603-620, :712, :793-841 |
| Load button | `text("LOAD_GAME_OK")` | enabled if `!selectedFile.isEmpty()` (`canLoad`, :404) | `loadGame(selectedFile)` (:476) | same | same | Enter or L -> `loadGame` if `selectIndex>=0` (:369-380) | brighter only when enabled | :629, :801 |
| Cancel button | `text("LOAD_GAME_CANCEL")` | - | `cancelLoad()` (:495): restart mode -> `selectSetupGalaxyPanel()`, else `selectGamePanel()` (main menu) | same | same | Esc or C (:385-386) | highlight | :653, :817 |
| Row width (hidden) | - | `IGameOptions.loadSaveWidth` | - | - | - | Ctrl+Right/Left: `loadSaveWidth.next()/prev()`, re-sort (:387-401) | - | :387 |

**Model calls:** normal load -> `SwingUtilities.invokeLater(GameSession.instance().loadSession(dir, file, false))` (:491-494), dir = `GameSession.saveDir()` or `backupDir()`; sets `GameUI.gameName`. Restart mode -> `restartGame()` (:460): `preloadGame()` reads the save, then `SelectRestartEmpireUI.init(oldGalaxy,newSession)`, `disableGlassPane()`, `open()` (glass pane). A bad file throws `RuntimeException(text("LOAD_GAME_BAD_VERSION"))` inside invokeLater -> goes to the Swing exception handler / ErrorUI.

**Notes:** `sortListing()` resets `selectIndex=0` and the first entry, but keeps `start` (:213-219). Mouse buttons >3 are ignored; left/right/middle all act the same. Hover shows no description text, only highlighting. While `loading`, a `LOAD_GAME_LOADING` notice is painted (:668-671) but input is not blocked. No JOptionPane/JFileChooser. Folder is `IMainOptions.saveDirectoryPath()`, falling back to the jar path.

## 5. Save game (SaveGameUI)

**Showing:** `selectedPanel() instanceof SaveGameUI` (RotPUI.java:414). Opened from the main menu (S / Save item).

**Sub-state (package-private):** `saveFiles`/`saveSizes`/`saveDates` (entry 0 is always an empty "new file" row where the text field sits, :123), `start`, `selectIndex` (-1 at open), `sortOrder`, `saving`, `hoverBox`. Private `newFileField` (a real Swing `BaseTextField` / JTextField, SaveGameUI.java:76), pre-filled with `GameUI.gameName` (:111); `getText()` is the name that will be saved.

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Title | `text("SAVE_GAME_TITLE")` | - | - | - | - | - | - | SaveGameUI.java:~367 |
| File-name field (row 0) | real JTextField | `newFileField.getText()` | focus; double-click selects all (:637-643) | same | same | typing edits it; bindings WHEN_IN_FOCUSED_WINDOW: Enter -> `SaveAction` -> `saveGame()`; Escape -> `CancelAction` -> `cancel()`, which is BasePanel's empty `cancel()` (so it does nothing) (:~470-474, :681-693) | - | :76, :450 |
| Sort headers (name/size/date) | `text("SAVE_GAME_FILENAME"/"SAVE_GAME_SIZE"/"SAVE_GAME_DATE")` | `sortOrder` | `sortByFileName/Size/Date()` (:218-240) -> `sortListing()`; selection index is kept, but the file under it changes | same | same | - | highlight | :649-660 |
| Existing file row | `saveFiles[i]`, size, date | `selectIndex` | select row and copy its name into `newFileField` (:665-676); no double-click action | same | same | Up/Down (:265-268) move the row highlight only; they do NOT copy the name into the field. Wheel = one step per event (:243). scrollUp clamps the selection at 1, not 0 (:213) | row tint | :436, :633-678 |
| Save button | `text("SAVE_GAME_OK")` | name non-empty | `saveGame(fullSelectedFileName())` (:307) | same | same | Enter or S -> `saveGame()` (:295) | highlight | :462, :645 |
| Cancel button | `text("SAVE_GAME_CANCEL")` | - | `cancelSave()` (:343) -> `selectGamePanel()` | same | same | Esc or C (:271-272) | highlight | :481, :661 |
| Row width (hidden) | - | `loadSaveWidth` | - | - | - | Ctrl+Right/Left (:273-284) | - | |

**Model call:** `saveGame(s)` (:307): hot-seat guard -> `showError(text("HOTSEAT_FINISH_CHOICE"))` (ErrorDialogPanel glass pane); `validFileName` (row 0 needs a non-empty field); then `options().prepareToSave(true)`, saves the options files, and `invokeLater(GameSession.instance().saveSession(s,false); selectGamePanel())` (:329-339). On failure: `showError("Save unsuccessful: "+s)`. Overwrites with no confirmation.

**Notes / risks:** keystrokes reach `SaveGameUI.keyPressed` only when the RotPUI has focus (RotPUI.paint calls `requestFocusInWindow()` on every paint, RotPUI.java:350), while typed characters need the text field to have focus. Which one has focus is not deterministic, so check it at runtime. Enter can fire both the key binding and `keyPressed`, which may save twice. The mod should set the name with `newFileField.setText()` and call `saveGame(String)` directly.

## 6. Select empire for restart (SelectRestartEmpireUI)

**Showing:** it is a **glass pane**: `open()` -> `enableGlassPane(this)` (SelectRestartEmpireUI.java:112-116). `selectedPanel()` is still LoadGameUI. Detect with `glassPane() instanceof SelectRestartEmpireUI`. The class is package-private (`final class`, :48). Singleton `SelectRestartEmpireUI.instance()` (:91, package-private).

**Sub-state (private fields):** `empireList`, `homeworldList`, `raceList`, `abilitiesList`, `valueList` (parallel, from `oldGalaxy.empires()` `EmpireBaseData`, :118-147; the value is `DNAFactory.getTotalCost()`), `start`, `selectIndex`, `selectedOpponent` (= start+selectIndex), `loading`. MAX_LENGTH=20.

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Title | `text("SETUP_SELECT_EMPIRE_TITLE")` | - | - | - | - | - | - | :317 |
| Column headers | `SETUP_SELECT_EMPIRE_EMPIRE/HOME/RACE/ABILITIES/VALUE` | - | not clickable (their boxes are not hit-tested) | - | - | - | highlight code exists but is never triggered | :427-470 |
| Empire row | empire name, home star, race, abilities, value | `selectIndex` | select (:586-596); double-click calls `setOpponent(selectIndex)`, which passes the row index, not `start+index` (wrong when scrolled) | same | same | Up/Down (:240-241), wheel one step (:219) | row tint | :355-377, :568-598 |
| Select button | `text("SETUP_SELECT_EMPIRE_SELECT_BUTTON")` | `selectedOpponent>=0` | `setOpponent(selectedOpponent)` (:260) | same | same | Enter or L (:242-253) | brighter when enabled | :388, :576 |
| Cancel button | `text("SETUP_SELECT_EMPIRE_CANCEL_BUTTON")` | - | `cancelSelect()` (:281): `disableGlassPane()`, `selectSetupGalaxyPanel()` | same | same | Esc or C (:254-255) | highlight | :412, :580 |

**Model call:** `setOpponent(idx)` -> `oldGalaxy.selectEmpire(idx)`, `GameSession.loadSession(newSession)`, then invokeLater `GameSession.instance().restartGame(newGameOptions(), oldGalaxy)`, `selectIntroPanel()` (:260-279). No modals.

## 7. Race intro (RaceIntroUI)

**Showing:** glass pane over MainUI: `selectIntroPanel()` selects MAIN_PANEL, then `enableGlassPane(raceIntroUI)` (RotPUI.java:415-418). Detect with `glassPane() instanceof RaceIntroUI` (also `RotPUI.raceIntroUI()`). A fade-out is in progress when `opacityDecr > 0` (package-private).

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Intro text (static) | title = `player().introduction().get(0)` with `[race]` replaced, then `replaceTokens`; paragraphs = `introduction().get(i>0)` with `[race] [title] [fulltitle] [home]` replaced and `replaceTokens(...,"player")` | painted once into the cached `introBack` image | - | - | - | - | - | RaceIntroUI.java:134-197, :219-222 |
| Home system name | `pl.sv.knownName(pl.homeSysId())` | - | - | - | - | - | - | :124-132 |
| Begin button | `text("INTRO_BEGIN")`. It is a real Swing component (`ButtonPanel` subclass `BeginButton`) | always enabled | `buttonClicked` -> `finish()` | per ButtonPanel | per ButtonPanel | Enter, Esc or B -> `finish()` (:267-274) | ButtonPanel hover colour | :297-320 |

**Exit:** `finish()` (:259) starts the fade; `animate()` (:62), once `opacity<=0`, calls `RotPUI.selectMainPanelNewGame()` (RotPUI.java:472), which calls `disableGlassPane()`. With animations off, the exit is immediate. A click anywhere other than the button does nothing (:285-294).

**Mod note:** the intro text exists only inside paint code. Rebuild it by repeating the same token replacement on `player().introduction()`.

## 8a. Error screen (ErrorUI)

**Showing:** `selectedPanel() instanceof ErrorUI` (RotPUI.java:632-655, ERROR_PANEL). Set from `RotPUI.selectErrorPanel(Throwable)`, which is also used for startup exceptions. Writes `ERROR_REPORT_<date>.txt` next to the jar (RotPUI.java:657).

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Whole page (text only) | hard-coded English: `BASE_TITLE + mode[errorMode]`, `DESC_1 + file[errorMode] + DESC_2`, email/reddit, OS, `exception.toString()` + stack lines (each wrapped block capped at 10 lines), version | private `exception`; `init(Throwable)` returns the full report string (`textForReport`, ErrorUI.java:70) | `advanceMode()` -> `selectGamePanel()` (main menu) | same | same | Esc -> `advanceMode()` (:178-182) | none | ErrorUI.java:91-145, :156-188 |

**Mod note:** hook `RotPUI.selectErrorPanel` or `ErrorUI.init(Throwable)` (its return value is the report text), or read the newest ERROR_REPORT file. No Loc keys are involved.

## 8b. Error dialog (ErrorDialogPanel)

**Showing:** glass pane, created by `BasePanel.showError(String)` (BasePanel.java:186-190), currently used by SaveGameUI (:309, :336). Detect with `glassPane() instanceof ErrorDialogPanel`. Message = package-private field `error`; displayed as `text(error)` (ErrorDialogPanel.java:52).

| Control | Label source | State read | Left | Right | Middle | Wheel/keys | Hover | Evidence file:line |
|---|---|---|---|---|---|---|---|---|
| Message box (whole screen) | `text(error)` | `error` field | `exit()` -> `disableGlassPane()` | same (any button) | same | Esc -> `exit()` (:76-80) | none | ErrorDialogPanel.java:66-97 |

**Modal behaviour:** none of these screens opens a JOptionPane, JDialog or JFileChooser. Modality comes only from glass panes: RotPUI sends keys to `glassPane()` first, if one is visible (RotPUI.java:1062-1083).

## 9. Classic options panels (AbstractOptionsUI → MainOptionsUI, AdvancedOptionsUI)

Files: ui/game/AbstractOptionsUI.java, MainOptionsUI.java, AdvancedOptionsUI.java. These are glass panes over the current card.

- **MainOptionsUI** ("GAME_SETTINGS_TITLE", GUI_ID `MAIN_OPTIONS`). Opened from GameUI Settings (`init()` → `enableGlassPane`, AbstractOptionsUI:352-365). The params are `MainOptions.vanillaSettingsUI()` (`globalOptions=true`). Exit (`doExitBoxAction` MainOptionsUI:24-43) runs `UserPreferences.save()`, saves or restores LIVE, hides the glass pane, and calls `GameUI.setOnTop()`.
- **AdvancedOptionsUI** ("SETTINGS_TITLE", `ADVANCED_OPTIONS`). Params are `IAdvOptions.advancedOptions()`. Opened from SetupGalaxyUI:1965. Closing calls `close()` → `RotPUI.setupGalaxyUI().init()` (366-371).
- **Layout.** `activeList` is a flat list in which `null` marks a column break. `buildRowCountList` records the breaks in the private `lastRowList`, then strips the nulls (118-132). Each setting has a `ModText` in the private `btList`, which shows `param.getGuiDisplay()` (label and value in one string). **The description `param.getGuiDescription()` is always painted under each setting**, not only on hover (paint 425-430).
- **Interaction** (`mouseReleased` 479-500, `mouseCommon` 321-342):
  - L, R and M on a setting all call `param.toggle(e, null, this)` → `AbstractParam.toggle(MouseEvent, MouseWheelEvent, BasePanel)` → the param's own `toggle(e, frame)` (section 11). The local `up`/`mid` flags are computed and never used.
  - A sub-menu param is handled differently: `close()`, `disableGlassPane()`, `param.toggle(e, GUI_ID, this)`.
  - Wheel (513-519) → `param.toggle(w)`.
- **Keys** (445-454): Esc = Exit, plus the BaseModPanel keys.
- **Hover**: `mouseMoved` 455-478 uses `Box.checkIfHovered()`. The Guide popup shows if Guide is on. F1 gives full help.

## 10. Compact options panel (BaseCompactOptionsUI): every sub-UI, plus the "Setup"/"Rules" panels

File: ui/game/BaseCompactOptionsUI.java (with SearchTextField.java and ResultTextArea.java).

**Opening.**
- `ParamSubUI.toggle(e, p, pUI)` / `start(pUI)` / `hovering(pUI, rect)` → `RotPUI.getOptionPanel()` (pushes a pooled panel) → `ui.initUI(GUI_TITLE_ID, GUI_ID[, hovering, location])` → `ui.start(p, parentUI)` (ParamSubUI.java:179-211).
- `RotPUI.setupUI()` and `rulesUI()` open "SETTINGS_MOD_STATIC_TITLE"/SETUP_PARAMETERS and "SETTINGS_MOD_DYNAMIC_TITLE"/RULES_OPTIONS.
- `start()` (702-751) saves LIVE and calls `enableGlassPane(this)`.
- With `parentUI == null` (opened in-game) it hides the map and display panel.
- In a hot-seat match, non-display panels give a **JOptionPane** `HOTSEAT_SHARED_POLICIES` and refuse to open (682-701).

**Closing.** `close()` (769-800) removes the search fields and hides the glass pane, then reopens the parent:
- a parent BaseCompactOptionsUI → `parent.start()`
- a parent BaseModPanel → `parent.init()`
- DesignUI → `selectDesignPanel()`
- no parent → restore the map

It then calls `terminate()`, which pops the pool.

**Hovering mode.** `hovering=true` makes a preview panel, in the given rectangle, that refreshes its parent through `preview("quickGenerate")` whenever a value changes (paint 456-458, 902-905).

**Layout.**
- `optionsList = AllSubUI.getHandle(GUI_ID).optionsMap()`, a `SafeListPanel`: an `ArrayList<SafeListParam>`, **one inner list per column** (195-200).
- `singleInit` (201-235) flattens it into `activeList`, which includes titles and spacers, and creates two ModTexts per param: `btListLeft[i]` shows `getGuiDisplay(0)` (the label part) and `btListRight[i]` shows `getGuiDisplay(1)` (the value part). `getGuiDisplay(idx)` splits the label text on `%1` (AbstractParam.java:230-255).
- Column breaks are the running totals in the private `lastRowList`.
- The right-hand text is coloured to show default or custom (`isDefaultValue()`). Ghost params (`isGhost()`) are drawn at 50% alpha but **are still clickable**. Params with an invalid value get a marker. Sub-menus get an icon, plus a "more" icon when `getUnseen() > 0` (466-495).

| Control | Label source | State read | Left | Right | Middle | Wheel / keys | Hover | Evidence |
|---|---|---|---|---|---|---|---|---|
| Setting row (left text or right text) | `param.getGuiDisplay(0)` and `(1)` | `param.get()`, `guideValue()`, `isDefaultValue()`, `isGhost()`, `isValidValue()` | `mouseCommon` → `param.toggle(e, null, this)`; type-specific (section 11). Sub-menu: `close()`, `disableGlassPane()`, `param.toggle(e, GUI_ID, this)` opens the child panel. | type-specific (usually previous) | type-specific (usually reset to default) | wheel → `param.toggle(w)`; ignored on sub-menus | **`descBox`** (a `JTextPane` at the bottom) gets `hoverBox.getDescription()` on hover (`checkIfHovered(descBox)`, BaseModPanel:938-958). Guide popup if on. | 618-675, 1013-1052, 1053-1077 |
| Title / spacer rows | `getGuiDisplay(0)` (ParamTitle, gui `HEADERS`) | | no-op | | | | Guide = `headerHelp` | ParamTitle.java:42-51 |
| Exit | `exitButtonKey()`: SETTINGS_EXIT, SETTINGS_APPLY (Shift), SETTINGS_CANCEL (Ctrl) | | `doExitBoxAction`: NONE saves LIVE and closes; SHIFT applies (saves, stays open); CTRL restores LIVE, `UserPreferences.reload()`, closes | same | same | Esc | | 761-768, 801-818, 937-939, 1059-1067 |
| Default / Last / User / Guide | section 0.3. Compact overrides: Default (NONE) first runs `setLocalToDefault(false,true)`; Last and User call `UserPreferences.reload()` | | | User right: JFileChooser | | | | 819-851 |
| Search icon and box | `searchIconBox` = Box(`SEARCH_KEY`) for help. The field is a real `SearchTextField` (JTextField subclass). | `searchField.getText()` | **Focus comes only from mouse hover** (`mouseEntered`/`mouseMoved` with `e.getComponent()==searchField`, 975-987, 1013-1028). Typing starts `newSearch()` on a **background thread** (`SearchLoop`, SearchTextField:88-130). | | | | | 911-921, 270-301 |
| Search results | `ResultTextArea` (a JTextArea, not focusable). Each line is `"[panel] <COL_SEP> param.getGuiDisplay()"`. At most 10 results (`MAX_PARAM`), minimum score 100 (`MIN_PCT`). | `resultField.finalList` (a `ParamSearchList` of `ParamSearchResult{param, ui}`); `selectedResult` | **Mouse-only.** The row comes from caret position under the mouse (`selectParam`, ResultTextArea:44-58). Release → `parent.searchMouseAction(e, null, param or ui)` (628-645): a sub-menu opens; otherwise `param.toggle`. | same, through toggle | same | wheel → toggle | | ResultTextArea.java:60-82 |
| Keys | | | | | | Esc: Exit (NONE state). A / Shift+A: cycle panel alignment. Ctrl+C, J, L, R: centered, justified, left, right. Changing a modifier re-reads `descBox` text. Plus the BaseModPanel keys. | | 926-974 |

**Enumerating the open panel (Q4).** Yes, this is clean:
- `((BaseModPanel) RotPUI.instance().glassPane()).activeList()` is **public** (BaseModPanel:158). It returns the params in paint order: column by column, top to bottom, including titles and spacers.
- For column structure, use `AllSubUI.getHandle(GUI_ID).optionsMap()` (one `SafeListParam` per column). `GUI_ID()` is protected and `guiTitleID` is private (title text = `text(guiTitleID)`), so read them by reflection or from a helper class compiled into package `rotp.ui.game`.
- For AbstractOptionsUI, `activeList()` works the same way, but the column breaks are only in the private `lastRowList`.
- `hoverBox.getParam()` maps the hovered Box back to its IParam.

To change a value without the mouse:
1. Call the IParam methods directly (`next()`, `prev()`, `setFromDefault(false,true)`, `set(v)`, or `toggle(syntheticMouseEvent, null, panel)` for the modifier increments).
2. Then call `param.updated(true)` and `panel.refreshGui(0)` (public), or `repaint()`, so the panel and `isDefaultValue` colouring update.

`AbstractParam.toggle(e, w, frame)` also runs the dependency-link checks (AbstractParam:268-340). `next()` and `prev()` do not.

## 11. IParam API (ui/util/IParam.java, AbstractParam.java)

### 11.1 Read API

| Method | Returns | Evidence |
|---|---|---|
| `getLangLabel()` | label key = `gui + name` | AbstractParam:226 |
| `getLabel()` | `langLabel(getLangLabel())`, the raw label text (may contain `%1`) | IParam:101 |
| `getGuiDisplay()` | label with `%1` replaced by `guideValue()`. The value as shown by the classic panels. | AbstractParam:229 |
| `getGuiDisplay(0)` / `(1)` | the label part and the value part, as the compact panel shows them | AbstractParam:230-255 |
| `guideValue()` | the value as shown to the player (localized). `guideSelectedValue`, `guideDefaultValue`, `guideMinimumValue`, `guideMaximumValue` also exist. | IParam:100-106; ParamInteger:177-188 |
| `get()` | the raw typed value. ParamList returns the cfg key; ParamListMultiple returns line-separated values. | |
| `getIndex()` | the list index (bool: 0 or 1) | ParamList:171; ParamBoolean:109 |
| `getGuiDescription()` | `langLabel(key + "_DESC")`: the one-line description that `descBox` shows | AbstractParam:227 |
| `getDescription()` / `getToolTip()` | description, with tooltip as fallback | IParam:108, 136-140 |
| `getHelp()`, `getGuide()`, `getFullHelp()`, `getGuide(id)`, `getRowGuide(id)` | **HTML** help, including default value, modifier help and the table of values. Strip the tags before speaking. | IParam:142-249 |
| `getModifiers()` | the increments shown in help (Integer and Float: base, Shift, Ctrl, Ctrl+Shift) | ParamInteger:169 |
| `isDefaultValue()`, `isGhost()`, `isValidValue()`, `isActive()` (ParamList: list not empty), `isTitle()`, `isSubMenu()`, `isCfgFile()`, `isDuplicate()`, `getUnseen()`, `heightFactor()` | state flags. There is no `visible`/`enabled` flag beyond `isGhost`, `isActive` and ParamBoolInt's `isEnabled`. | IParam:75-91; AbstractParam:98 |
| `getListForUI()`, ParamList `listSize()`, `getGuiValue(id)`, `name(id)` | list entries (localized) for building a chooser | ParamList:172-175, 279 |

### 11.2 Act API

| Method | Effect |
|---|---|
| `next()` / `prev()` | one base step (bool flips; list wraps if `loop`; numbers clamp or loop at the limits). Returns "force refresh". Skips the dependency handling done by `toggle(e,w,f)`. |
| `toggle(MouseWheelEvent)` | wheel up = +1, down = −1, times `getInc(e)` (Shift, Ctrl and Ctrl+Shift increments for numbers) |
| `toggle(MouseEvent, BasePanel)` | `getDir`: left = +1, right = −1, **middle = 0 → `setFromDefault(false,true)`** for Boolean, Integer, Float, List and Directory (AbstractParam:521-529) |
| `toggle(MouseEvent, MouseWheelEvent, BasePanel)` | the wrapper the panels call: runs the type toggle, then dependency links (AbstractParam:268-340) |
| `toggle(MouseEvent, String, BasePanel)` | sub-menu open (ParamSubUI) |
| `set(v)`, `setFromIndex(i)`, `setFromCfgValue(s)`, `setFromDefault(excludeCfg, excludeSubMenu)`, `resetToDefaultValue()` | direct setters |
| `updated(true)` | marks the param for repaint in the compact panel |

### 11.3 Type behaviour (L / R / M / wheel)

| Type | Left | Right | Middle | Wheel | Modal? | Evidence |
|---|---|---|---|---|---|---|
| ParamBoolean | flip | flip | default | flip | no | ParamBoolean.java:114-122 |
| ParamInteger (also ParamIntegerSound, ParamIntegerFormerBoolean) | +inc | −inc | default | ±inc. Inc = base / Shift / Ctrl / Ctrl+Shift. | no | ParamInteger.java:195-198, 303-330 |
| ParamFloat | +inc | −inc | default | ±inc | no | ParamFloat.java:189-192, 279-300 |
| ParamBoolInt (int with an on/off sign) | toggles the boolean (sign of the value) | next; Shift+right = prev | (treated as left) | ParamInteger wheel | no | ParamBoolInt.java:71-100 |
| ParamList (also ParamFlagColor, ParamTech/ParamAAN/ParamAAN2, ParamOptions, PlayerShipSet) | next, **or the modal ListDialogUI** if Ctrl is held or `listSize() >= minListSizePopUp` (default 8, IMainOptions:395) | prev, or the dialog (same rule) | default | next/prev | ListDialogUI (JDialog, modal) | ParamList.java:142-166, 299-322 |
| ParamListMultiple | next/prev shift every selected index. **Bug:** `id+1 % maxSize` in `next()` does not wrap. | | default | | ListDialogUI `showDialogGetId` | ParamListMultiple.java:110-145, 172-193 |
| ParamString (also ParamSpeciesName) | **modal `JOptionPane.showInputDialog`** | same | same | none | JOptionPane | ParamString.java:60-86 |
| ParamDirectory | **modal JFileChooser** (directories only) | same | default | none | JFileChooser | ParamDirectory.java:43-57 |
| ParamSubUI | opens the child compact panel | same | same | none | glass pane swap | ParamSubUI.java:177-185 |
| ParamTitle / ParamSpacer / ParamObject (ParamCR) / ParamImage | no-op | | | | | ParamTitle.java:42-44; ParamObject.java:43-44 |
| ParamButtonHelp / ParamDefaultButtonHelp | help-only description of the bottom buttons; the key depends on ModifierKeysState | | | | | ParamButtonHelp.java |

## 12. Modal dialogs used by options

**ListDialogUI** (ui/util/ListDialogUI.java). `JDialog(frame, modal=true)`, built from real Swing components (fully accessible to Swing introspection).
- Parts: a `JLabel` holding `<html>` + `getGuiDescription()`; a `JList` of localized entries; buttons "?" (Guide), `BUTTON_TEXT_CANCEL` and `BUTTON_TEXT_SET`. Set is the root pane's default button, so Enter sets (235).
- A double-click on a row clicks Set (449-456).
- **Each selection change applies the value live**: `param.setFromCfgValue` plus `panel.preview` (424-447). Cancel restores the initial value.
- There is no explicit Escape binding.
- `showDialog`/`showDialogGetId` **block** inside the click handler (a nested event loop on the EDT) until the dialog closes (294-332). They then call `ModifierKeysState.reset()` and `refreshGui`.
- Arrow keys work natively on the JList.

**StringDialogUI** (ui/util/StringDialogUI.java). Modal JDialog with an `RTextField` and Cancel/Set buttons; Enter in the field sets (186-190). Used only by `SpeciesSettings:826` and `RacesDiplomacyUI:1366`, not by ParamString, which uses JOptionPane.

**JFileChooser** (`RotpFileChooser`). Used by the User button's right-click, GameUI Ctrl+L and Ctrl+S, and ParamDirectory.

**JOptionPane**. Used by ParamString edits, the hot-seat refusals (GameUI:1175, 1193; BaseCompactOptionsUI:688), and the hot-seat shared-policies notice.

All of these block the EDT handler that opened them. A mod that triggers one from its EDT pump will be re-entered through the dialog's nested event loop, so the pump must tolerate that. They are real Swing windows, so the mod can find them through `Window.getWindows()` and read or drive their components.
