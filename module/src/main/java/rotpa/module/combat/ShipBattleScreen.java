package rotpa.module.combat;

import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotp.model.colony.Colony;
import rotp.model.combat.CombatStack;
import rotp.model.combat.FlightPath;
import rotp.model.combat.ShipCombatManager;
import rotp.model.combat.ShipCombatResults;
import rotp.model.empires.Empire;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.ships.ShipDesign;
import rotp.ui.combat.ShipBattleUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphDir;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.map.Compass;
import rotpa.core.map.Heading;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * Tactical combat (ShipBattleUI). Three stops:
 * <ul>
 * <li>the grid, 10 by 8 cells: the cursor is the focused cell, and the
 * game's own hovered cell follows it; each cell reads what the game draws
 * there. Enter does the default action at the cell (move here, fire all),
 * or in targeting mode confirms the target;</li>
 * <li>the active stack's action list, on the player's stack's turn: only the
 * actions it has now. Choosing one that needs a cell enters targeting: the
 * grid's label becomes the instruction, cells say whether they are valid,
 * Escape returns to the list;</li>
 * <li>the battle bar: the game's buttons along the bottom.</li>
 * </ul>
 * Once the game draws the results page, the screen reads it and offers Exit.
 */
final class ShipBattleScreen extends GameScreen {
    static final String GRID = "grid";
    static final String ACTIONS = "actions";

    private final GraphNavigator nav;
    private final CombatLog events;
    private boolean wasActive;
    private int roundSaid = -1;
    private final Narrator narrator;
    private final CombatScanner scanner = new CombatScanner();

    private ShipCombatManager battle;
    private Actions.Action targeting;
    private int cursorX;
    private int cursorY;
    private String turnKey;
    private Object resultsSaid;
    private boolean exited;

    ShipBattleScreen(GraphNavigator nav, CombatLog events, Narrator narrator) {
        super(ShipBattleUI.class);
        this.nav = nav;
        this.events = events;
        this.narrator = narrator;
    }

    @Override
    public String key() {
        return "ship-battle";
    }

    private ShipBattleUI ui() {
        return (ShipBattleUI) panel();
    }

    private ShipCombatManager mgr() {
        return Battle.mgr(ui());
    }

    @Override
    public Object occasion() {
        ShipCombatManager m = mgr();
        return m == null ? null : m.results();
    }

    @Override
    public String screenName() {
        ShipCombatManager m = mgr();
        if (m == null) {
            return null;
        }
        // A new battle resets the mod's state first, so the round said here stays said.
        sync(m);
        String sys = Battle.player().sv.knownName(m.system().id);
        String title = sys.isEmpty() ? GameText.t("SHIP_COMBAT_TITLE_UNNAMED") : GameText.t("SHIP_COMBAT_TITLE", sys);
        // The opening names the round too: said separately, it would be cut
        // off by the screen's name (which interrupts) or follow the landing.
        int round = m.turnCounter();
        // The results page draws its title alone; the round is the battle's.
        if (round >= 0 && !Battle.resultsShown(ui())) {
            String turn = Loc.get("ui", "combat.turn", "n", round + 1);
            if (round != roundSaid) {
                roundSaid = round;
                events.keep(turn);
            }
            return Loc.get("ui", "combat.title_turn", "title", title, "turn", turn);
        }
        return title;
    }

    @Override
    public Object initialFocusStop() {
        return GRID;
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    // ---- per frame (Combat.tick) ----

    /** A new battle resets the mod's state; the player's stack's turn is announced; results logged once. */
    void tick() {
        ShipBattleUI ui = Battle.ui();
        ShipCombatManager m = Battle.mgr(ui);
        sync(m);
        boolean active = m != null && isActive();
        if (wasActive && !active) {
            events.clear(); // the battle is over: its Combat buffer goes with it
        }
        wasActive = active;
        if (!active) {
            return;
        }
        narrator.observe();
        if (Battle.resultsShown(ui)) {
            targeting = null;
            if (resultsSaid != m.results()) {
                resultsSaid = m.results();
                events.sayResult(String.join(". ", summary(ui, m)));
            }
            return;
        }
        if (targeting != null && !Battle.playerTurn(ui, m)) {
            targeting = null;
        }
        announceTurn();
    }

    /** The game draws an attack's result over a stack (the host's SYNC hook). */
    void attackResult(CombatStack target, float dmg, String result) {
        if (Battle.mgr(Battle.ui()) == battle && battle != null) {
            narrator.attackResult(target, dmg, result);
        }
    }

    /** The game ends a stack's turn (the host's SYNC hook, EDT). */
    void turnDone(CombatStack st) {
        ShipBattleUI ui = Battle.ui();
        if (st != null && Battle.mgr(ui) == battle && battle != null) {
            roundCheck(battle);
            narrator.turnDone(st);
        }
    }

    // A new battle: the mod's own state starts over, the cursor on the active stack.
    private void sync(ShipCombatManager m) {
        if (m == battle) {
            return;
        }
        battle = m;
        events.clear(); // a new battle starts its own Combat buffer
        roundSaid = -1;
        targeting = null;
        turnKey = null;
        exited = false;
        scanner.forget();
        narrator.reset(m);
        if (m != null && m.currentStack() != null) {
            cursorX = m.currentStack().x;
            cursorY = m.currentStack().y;
            // The screen's landing reads the cursor's cell, the acting stack:
            // its turn is not read a second time.
            turnKey = System.identityHashCode(m.currentStack()) + "/" + m.turnCounter();
        }
    }

    /** After the game painted the battle (EDT): a look for the narrator, and the dev parity check. */
    void paintedBattle(ShipBattleUI ui) {
        ShipCombatManager m = Battle.mgr(ui);
        if (m == null || m != battle) {
            return;
        }
        Actions.checkParity(ui, m);
    }

    // A new round of the battle: "Turn n" in speech and in the Combat buffer
    // (the game's round counter starts at 0 for the first round).
    private void roundCheck(ShipCombatManager m) {
        int round = m.turnCounter();
        if (round < 0 || round == roundSaid) {
            return;
        }
        if (m.autoResolve) {
            // Auto-resolve runs the rest of the battle at once and narrates
            // none of it (the results page says it): no bare round lines.
            roundSaid = round;
            return;
        }
        roundSaid = round;
        events.say(Loc.get("ui", "combat.turn", "n", round + 1), false);
    }

    // The player's stack's turn: the cursor moves to it and the stack's cell
    // is read (with its moves and weapons left), as any landing is. Only the
    // round boundary goes to the Combat buffer.
    private void announceTurn() {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        roundCheck(m);
        if (!Battle.playerTurn(ui, m)) {
            return;
        }
        CombatStack cur = m.currentStack();
        String key = System.identityHashCode(cur) + "/" + m.turnCounter();
        if (key.equals(turnKey)) {
            return;
        }
        turnKey = key;
        cursorX = cur.x;
        cursorY = cur.y;
        rotpa.core.graph.ControlId cell = cellId(cur.x, cur.y);
        if (cell.equals(nav.focusedId())) {
            nav.readFocus(); // already there (a lone stack that did not move): read it for its new turn
        } else {
            nav.focusNode(cell, true);
        }
    }

    // ---- the graph ----

    @Override
    public void build(GraphBuilder b) {
        ShipBattleUI ui = ui();
        ShipCombatManager m = Battle.mgr(ui);
        if (m == null || ui.combatGrids == null || ui.combatGrids[0][0] == null) {
            return;
        }
        sync(m);
        if (Battle.resultsShown(ui)) {
            results(b, ui, m);
            return;
        }
        grid(b, ui, m);
        if (Battle.playerTurn(ui, m)) {
            actions(b, ui, m);
        }
        bar(b, ui, m);
    }

    static ControlId cellId(int x, int y) {
        return ControlId.structural(CompositeKey.of("combat-cell", x, y));
    }

    private void grid(GraphBuilder b, final ShipBattleUI ui, final ShipCombatManager m) {
        b.beginStop(GRID);
        b.pushContext("combat-grid", this::gridLabel);
        for (int y = 0; y < Battle.ROWS; y++) {
            for (int x = 0; x < Battle.COLS; x++) {
                b.addNode(cellId(x, y), cell(ui, m, x, y));
            }
        }
        for (int y = 0; y < Battle.ROWS; y++) {
            for (int x = 0; x < Battle.COLS; x++) {
                if (x > 0) {
                    b.connect(cellId(x, y), GraphDir.LEFT, cellId(x - 1, y));
                }
                if (x < Battle.COLS - 1) {
                    b.connect(cellId(x, y), GraphDir.RIGHT, cellId(x + 1, y));
                }
                if (y > 0) {
                    b.connect(cellId(x, y), GraphDir.UP, cellId(x, y - 1));
                }
                if (y < Battle.ROWS - 1) {
                    b.connect(cellId(x, y), GraphDir.DOWN, cellId(x, y + 1));
                }
            }
        }
        b.popContext();
        b.setStart(cellId(cursorX, cursorY));
    }

    private String gridLabel() {
        ShipCombatManager m = mgr();
        if (targeting != null && m != null && m.currentStack() != null) {
            return targeting.instruction(m.currentStack());
        }
        return Loc.get("ui", "combat.grid");
    }

    private NodeVtable cell(final ShipBattleUI ui, final ShipCombatManager m, final int x, final int y) {
        NodeVtable vt = new NodeVtable();
        // While aiming a weapon, its button's right click (Backslash) fires it without the animation.
        Supplier<List<String>> hints = () -> targeting != null && Actions.quietFire(targeting.kind)
                && Battle.playerTurn(ui, m) && targeting.validAt(m, m.currentStack(), x, y)
                        ? Hints.of().add("hint.backslash", Loc.get("ui", "combat.hint.quiet_fire")).lines()
                        : Collections.<String>emptyList();
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> glance(ui, m, x, y), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        vt.details = () -> {
            List<String> out = new ArrayList<String>();
            out.add(Battle.position(x, y));
            out.addAll(hints.get());
            return out;
        };
        // The box the game draws beside a hovered stack on the player's turn,
        // less what the readout already said.
        vt.tooltip = () -> {
            List<String> box = new ArrayList<String>(Battle.overlay(ui, m, x, y));
            box.removeAll(Arrays.asList(glance(ui, m, x, y).split(", ")));
            return box;
        };
        vt.subject = Battle.occupant(m, x, y);
        vt.hotspot = new rotpa.module.game.Hotspot(ui, () -> Battle.cellBounds(ui, x, y));
        vt.excludeFromSearch = true;
        vt.onFocus = () -> {
            cursorX = x;
            cursorY = y;
            Rectangle r = Battle.cellBounds(ui, x, y);
            if (r != null) {
                Mouse.hover(ui, Mouse.center(r));
            }
        };
        vt.onActivate = () -> enter(x, y);
        vt.onSecondary = () -> secondary(x, y);
        return vt;
    }

    // Backslash on a cell, the game's right click: while aiming a weapon it
    // fires without the animation; otherwise the game moves its pointer back
    // to the acting stack (ShipBattleUI.mouseReleased), so the cursor goes there.
    private void secondary(int x, int y) {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        if (targeting != null && Actions.quietFire(targeting.kind) && Battle.playerTurn(ui, m)) {
            if (!targeting.validAt(m, m.currentStack(), x, y)) {
                Speech.say(Loc.get("ui", "combat.invalid_target"));
                return;
            }
            act(targeting, x, y, true);
            return;
        }
        jumpActive();
    }

    /** What a cell shows: validity while targeting, its stack or asteroid, missiles, and the active stack's options there. */
    private String glance(ShipBattleUI ui, ShipCombatManager m, int x, int y) {
        List<String> parts = new ArrayList<String>();
        boolean turn = Battle.playerTurn(ui, m);
        CombatStack cur = m.currentStack();
        if (targeting != null && turn) {
            parts.add(Loc.get("ui", targeting.validAt(m, cur, x, y) ? "combat.valid" : "combat.invalid"));
        }
        List<CombatStack> here = Battle.at(m, x, y);
        CombatStack occupant = Battle.occupant(m, x, y);
        if (occupant == null) {
            parts.add(Loc.get("ui", Battle.asteroid(m, x, y) ? "combat.asteroids" : "combat.empty"));
        }
        for (CombatStack st : here) {
            parts.add(Battle.describe(m, st));
        }
        if (turn && targeting == null) {
            String option = option(m, cur, x, y, occupant);
            if (option != null) {
                parts.add(option);
            }
        }
        // Coordinates end every cell, as on the galaxy map (owner, 2026-12-02).
        parts.add(Battle.position(x, y));
        return String.join(", ", parts);
    }

    // The active stack's options at a cell, as the game shades and labels them.
    private static String option(ShipCombatManager m, CombatStack cur, int x, int y, CombatStack occupant) {
        if (occupant == null) {
            if (Battle.canMove(m, cur, x, y)) {
                FlightPath p = Battle.path(m, cur, x, y);
                return Loc.plural("ui", "combat.option.move", p.size());
            }
            if (Battle.canTeleport(m, cur, x, y)) {
                return GameText.t("SHIP_COMBAT_ACTION_TELEPORT");
            }
            return null;
        }
        if (!Battle.hostileTarget(cur, occupant)) {
            return null;
        }
        List<String> usable = new ArrayList<String>();
        for (int i = 0; i < cur.numWeapons(); i++) {
            if (Battle.canUseWeapon(cur, i, occupant)) {
                usable.add(cur.wpnName(i));
            }
        }
        return usable.isEmpty() ? Loc.get("ui", "combat.option.no_fire")
                : Loc.get("ui", "combat.option.fire", "weapons", String.join(", ", usable));
    }

    private void actions(GraphBuilder b, final ShipBattleUI ui, final ShipCombatManager m) {
        final CombatStack cur = m.currentStack();
        b.beginStop(ACTIONS);
        b.pushContext("combat-actions", () -> Loc.get("ui", "combat.actions_of", "name", Battle.name(cur)));
        for (final Actions.Action a : Actions.available(m)) {
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.BUTTON;
            vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> a.label(cur), AnnouncementKinds.LABEL));
            vt.onActivate = () -> choose(a);
            // The game draws this action as a button of the hovered cell, when it is one there,
            // with a numbered tab on that cell; the tab is where it is hovered (the button may lie
            // over another cell, and hovering that cell would replace the buttons).
            vt.hotspot = new rotpa.module.game.Hotspot(ui, () -> {
                Rectangle q = Actions.quickBounds(ui, a);
                return q != null ? q : Actions.paintedBounds(ui, a);
            }).with(() -> Actions.paintedBounds(ui, a));
            vt.onFocus = () -> hoverAction(ui, m, a);
            b.addItem(ControlId.structural(CompositeKey.of("combat-action", a.key())), vt);
        }
        b.popContext();
    }

    // Landing on an action: the game draws it only among the buttons of the
    // hovered cell (its own cell for Retreat and Turn done, the cursor's cell
    // for the targeted ones). When they are not up, that cell is hovered and
    // painted first, so the buttons are built, then the action's tab is hovered.
    private void hoverAction(ShipBattleUI ui, ShipCombatManager m, Actions.Action a) {
        Rectangle q = Actions.quickBounds(ui, a);
        if (q == null) {
            CombatStack cur = m.currentStack();
            int x = a.kind.targeted || cur == null ? cursorX : cur.x;
            int y = a.kind.targeted || cur == null ? cursorY : cur.y;
            Rectangle cell = Battle.cellBounds(ui, x, y);
            if (cell == null) {
                return;
            }
            Mouse.hover(ui, Mouse.center(cell));
            ui.paintImmediately(0, 0, ui.getWidth(), ui.getHeight());
            q = Actions.quickBounds(ui, a);
        }
        if (q != null) {
            Mouse.hover(ui, Mouse.center(q));
        }
    }

    // ---- doing things ----

    private void choose(Actions.Action a) {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        if (!Battle.playerTurn(ui, m)) {
            Speech.say(Loc.get("ui", "combat.not_your_turn"));
            return;
        }
        CombatStack cur = m.currentStack();
        if (!a.kind.targeted) {
            act(a, cur.x, cur.y);
            return;
        }
        targeting = a;
        if (a.kind != Actions.Kind.MOVE && a.kind != Actions.Kind.TELEPORT && !a.validAt(m, cur, cursorX, cursorY)) {
            int[] near = nearestValid(m, cur, a);
            if (near != null) {
                cursorX = near[0];
                cursorY = near[1];
            }
        }
        // The grid's label is now the instruction; the landing reads it first.
        nav.focusNode(cellId(cursorX, cursorY), true, true);
    }

    private int[] nearestValid(ShipCombatManager m, CombatStack cur, Actions.Action a) {
        int[] best = null;
        double bestD = Double.MAX_VALUE;
        for (int x = 0; x < Battle.COLS; x++) {
            for (int y = 0; y < Battle.ROWS; y++) {
                if (a.validAt(m, cur, x, y)) {
                    double d = Math.hypot(x - cursorX, y - cursorY);
                    if (d < bestD) {
                        bestD = d;
                        best = new int[] {x, y};
                    }
                }
            }
        }
        return best;
    }

    // Enter on a cell: confirm the target, or the default action there.
    private void enter(int x, int y) {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        if (!Battle.playerTurn(ui, m)) {
            Speech.say(Loc.get("ui", "combat.not_your_turn"));
            return;
        }
        if (targeting != null) {
            if (!targeting.validAt(m, m.currentStack(), x, y)) {
                Speech.say(Loc.get("ui", "combat.invalid_target"));
                return;
            }
            act(targeting, x, y);
            return;
        }
        Actions.Action a = Actions.defaultAt(m, x, y);
        if (a == null) {
            Speech.say(Loc.get("ui", "combat.no_default"));
            return;
        }
        act(a, x, y);
    }

    private void act(Actions.Action a, int x, int y) {
        act(a, x, y, false);
    }

    private void act(Actions.Action a, int x, int y, boolean rightClick) {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        targeting = null;
        CombatStack before = m.currentStack();
        narrator.beforeAction(a.kind.targeted);
        boolean done = Actions.perform(ui, m, a, x, y, rightClick);
        narrator.afterAction();
        if (!done) {
            Speech.say(Loc.get("ui", "combat.action_failed", "action", a.label(before)));
            return;
        }
        // A new stack's turn moves the cursor to it; the same stack still
        // acting stays where the player put the cursor.
        announceTurn();
        // Put the game's hover back on the cursor (the action hovered its target).
        Rectangle r = Battle.cellBounds(ui, cursorX, cursorY);
        if (r != null && !Battle.resultsShown(ui)) {
            Mouse.hover(ui, Mouse.center(r));
        }
    }

    // ShipBattleUI's arrows index its grid by the hovered cell, which a
    // hovered bar button sets to -1 (mouseMovedTo): an arrow that reached it
    // from the bar crashed the game (ArrayIndexOutOfBounds in keyPressed).
    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean onCancel() {
        if (targeting == null) {
            ShipBattleUI ui = ui();
            if (ui != null && (Battle.resultsShown(ui) || Battle.finished(mgr()))) {
                return false; // the results page: the game's Escape continues, as Exit does
            }
            // The game's Escape resolves the whole battle at once (ShipBattleUI:
            // finish()); the battle bar's Auto Resolve does that on purpose.
            // Escape does nothing here (owner, 2026-12-02: no words for it).
            return true;
        }
        targeting = null;
        Speech.say(Loc.get("ui", "combat.target.cancelled"));
        nav.focusStop(ACTIONS);
        return true;
    }

    // ---- the battle bar (paintMenuBarToImage) ----

    private void bar(GraphBuilder b, final ShipBattleUI ui, final ShipCombatManager m) {
        b.beginStop("bar");
        boolean over = Battle.finished(m) || Battle.resultMode(ui);
        final boolean performing = m.performingStackTurn;
        if (over) {
            barButton(b, ui, "exitBox", () -> GameText.t("SHIP_COMBAT_EXIT"), () -> !Reflect.is(ui, "blockExit"),
                    null);
            return;
        }
        barButton(b, ui, "resolveBox",
                () -> GameText.t(m.autoResolve ? "SHIP_COMBAT_AUTO_RESOLVING" : "SHIP_COMBAT_AUTO_RESOLVE"),
                () -> !m.performingStackTurn, harmlessHints(m));
        if (m.autoResolve) {
            return;
        }
        barButton(b, ui, "retreatBox", () -> retreatLabel(ui, m), () -> !m.performingStackTurn && retreatAllowed(ui, m),
                null);
        barButton(b, ui, "playPauseBox",
                () -> GameText.t(m.autoComplete ? "SHIP_COMBAT_PAUSE_BATTLE" : "SHIP_COMBAT_PLAY_BATTLE"),
                () -> m.autoComplete || !m.performingStackTurn, null);
        barButton(b, ui, "tacticalBox",
                () -> GameText.t(ui.showTacticalInfo() ? "SHIP_COMBAT_STATS_ON" : "SHIP_COMBAT_STATS_OFF"),
                () -> true, null);
        barButton(b, ui, "nextBox", () -> GameText.t("SHIP_COMBAT_NEXT"),
                () -> !m.performingStackTurn && !m.autoComplete && !m.autoResolve, null);
    }

    private static boolean retreatAllowed(ShipBattleUI ui, ShipCombatManager m) {
        return m.playerCanRetreat() || ui.options().playerCanRetreat(m.turnCounter());
    }

    private static String retreatLabel(ShipBattleUI ui, ShipCombatManager m) {
        String label = GameText.t("SHIP_COMBAT_RETREAT_ALL");
        if (!retreatAllowed(ui, m)) {
            label += " - " + (ui.options().selectedRetreatRestrictionTurns() - m.turnCounter());
        }
        return label;
    }

    // Shift and Ctrl on Auto-Resolve set whether the player's ships spare harmless colonies (mouseReleased).
    private static Supplier<List<String>> harmlessHints(final ShipCombatManager m) {
        return () -> {
            Empire attacker = m.results().attacker();
            if (attacker == null || !attacker.isPlayer()) {
                return Collections.emptyList();
            }
            return Hints.of().add("hint.shift_enter", Loc.get("ui", "combat.hint.spare_harmless"))
                    .add("hint.ctrl_enter", Loc.get("ui", "combat.hint.target_harmless")).lines();
        };
    }

    private void barButton(GraphBuilder b, final ShipBattleUI ui, final String field, final Supplier<String> label,
            final BooleanSupplier enabled, final Supplier<List<String>> hints) {
        final Rectangle box = Reflect.get(ui, field);
        if (box == null || box.width <= 0) {
            return;
        }
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        parts.add(NodeAnnouncement.kinded(() -> enabled.getAsBoolean() ? null : Loc.get("ui", "state.unavailable"),
                AnnouncementKinds.ENABLED));
        if (hints != null) {
            parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
            vt.details = hints;
        }
        vt.announcements = parts;
        vt.onFocus = () -> Mouse.hover(ui, Mouse.center(box));
        vt.hotspot = new rotpa.module.game.Hotspot(ui, () -> box);
        vt.onClick = (button, mods) -> {
            if (!enabled.getAsBoolean()) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            if (field.equals("exitBox")) {
                if (exited) {
                    return; // the turn resumes once
                }
                exited = true;
            }
            narrator.beforeAction();
            Mouse.click(ui, Mouse.center(box), button, mods & (InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK));
            narrator.afterAction();
            Speech.queue(label.get());
            announceTurn();
        };
        b.addItem(ControlId.structural(CompositeKey.of("combat-bar", field)), vt);
    }

    // ---- the results page (drawResults) ----

    private void results(GraphBuilder b, final ShipBattleUI ui, final ShipCombatManager m) {
        b.beginStop("results");
        List<String> lines = resultLines(ui, m);
        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT;
            vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> line, AnnouncementKinds.LABEL));
            vt.hotspot = rotpa.module.game.DrawnText.spot(() -> line);
            b.addItem(ControlId.structural(CompositeKey.of("combat-result", i)), vt);
        }
        barButton(b, ui, "exitBox", () -> GameText.t("SHIP_COMBAT_EXIT"), () -> !Reflect.is(ui, "blockExit"), null);
        // The line under the page (BasePanel.drawSkipText): Escape continues, as Exit does.
        NodeVtable cont = new NodeVtable();
        cont.controlType = ControlTypes.TEXT;
        cont.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> GameText.t("CLICK_CONTINUE"),
                AnnouncementKinds.LABEL));
        cont.hotspot = new rotpa.module.game.Hotspot(ui, () -> skipTextBox(ui));
        b.addItem(ControlId.structural("combat-result:continue"), cont);
    }

    // Where BasePanel.drawSkipText writes its line: centred, its baseline s8 above the bottom.
    private static java.awt.Rectangle skipTextBox(ShipBattleUI ui) {
        java.awt.FontMetrics fm = ui.getFontMetrics(ui.narrowFont(20));
        String s = GameText.t("CLICK_CONTINUE");
        int w = fm.stringWidth(s);
        int base = ui.getHeight() - rotp.ui.BasePanel.s8;
        return new java.awt.Rectangle((ui.getWidth() - w) / 2, base - fm.getAscent(), w, fm.getAscent() + fm.getDescent());
    }

    /** The results page, line by line: title, then each side's name, ships and planet. */
    static List<String> resultLines(ShipBattleUI ui, ShipCombatManager m) {
        List<String> out = new ArrayList<String>();
        ShipCombatResults res = m.results();
        Empire left = Reflect.get(ui, "leftEmpire");
        Empire right = Reflect.get(ui, "rightEmpire");
        SpaceMonster monster = Reflect.get(ui, "monster");
        Map<ShipDesign, Integer> leftFleet = Reflect.get(ui, "leftFleet");
        Map<ShipDesign, Integer> rightFleet = Reflect.get(ui, "rightFleet");
        Empire victor = res.victor();
        Empire colonyEmp = res.colonyStack == null ? null : res.colonyStack.empire();
        String sys = Battle.player().sv.knownName(m.system().id);
        out.add(sys.isEmpty() ? GameText.t("SHIP_COMBAT_TITLE_UNNAMED") : GameText.t("SHIP_COMBAT_TITLE", sys));
        side(out, left.name(), left == victor, leftFleet, res, colonyEmp == left, m);
        if (monster != null) {
            side(out, monster.name(), res.isMonsterVictory(), null, res, false, m);
        } else {
            side(out, right.name(), right == victor, rightFleet, res, colonyEmp == right, m);
        }
        return out;
    }

    private static void side(List<String> out, String name, boolean won, Map<ShipDesign, Integer> fleet,
            ShipCombatResults res, boolean colony, ShipCombatManager m) {
        out.add(won ? Loc.get("ui", "combat.result.victor", "name", name,
                "victorious", GameText.t("SHIP_COMBAT_TITLE_VICTORIOUS")) : name);
        if (fleet != null) {
            for (Map.Entry<ShipDesign, Integer> e : fleet.entrySet()) {
                ShipDesign d = e.getKey();
                int start = e.getValue();
                Integer deadN = res.shipsDestroyed().get(d);
                Integer retrN = res.shipsPostRetreated().get(d);
                int dead = deadN == null ? 0 : deadN;
                int retr = retrN == null ? 0 : retrN;
                String line = Loc.get("ui", "combat.result.ships", "name", d.name(), "from", start, "to", start - dead);
                if (start == dead) {
                    line = Loc.get("ui", "combat.result.status", "line", line,
                            "status", GameText.t("SHIP_COMBAT_RESULTS_DESTROYED"));
                } else if (retr > 0) {
                    line = Loc.get("ui", "combat.result.status", "line", line,
                            "status", GameText.t("SHIP_COMBAT_RESULTS_RETREATED"));
                }
                out.add(line);
            }
        }
        if (colony) {
            planet(out, res, m);
        }
    }

    // ShipBattleUI.drawPlanetResult's numbers.
    private static void planet(List<String> out, ShipCombatResults res, ShipCombatManager m) {
        Colony col = m.system().colony();
        int popLost = res.popDestroyed();
        int factLost = res.factoriesDestroyed();
        int baseLost = res.basesDestroyed();
        int currPop = col == null ? 0 : (int) Math.ceil(col.population());
        int currFact = col == null || currPop == 0 ? 0 : (int) col.industry().factories();
        int currBase = col == null || currPop == 0 ? 0 : col.defense().activeBases();
        int startFact = currFact + factLost;
        if (res.bioDestroyed()) {
            startFact = res.startingFactories().intValue();
            currFact = res.currentFactories().intValue();
        }
        out.add(fromTo("SHIP_COMBAT_SYSTEM_POP", currPop + popLost, currPop));
        out.add(fromTo("SHIP_COMBAT_SYSTEM_FACT", startFact, currFact));
        if (currBase + baseLost > 0) {
            out.add(fromTo("SHIP_COMBAT_SYSTEM_BASE", currBase + baseLost, currBase));
        }
    }

    private static String fromTo(String gameKey, int from, int to) {
        return Loc.get("ui", "combat.result.ships", "name", GameText.t(gameKey), "from", from, "to", to);
    }

    // The event said when the results page appears: title and who won.
    private static List<String> summary(ShipBattleUI ui, ShipCombatManager m) {
        List<String> lines = resultLines(ui, m);
        return lines;
    }

    // ---- the combat keys (Combat registers them; each applies only here) ----

    boolean live() {
        return isActive() && nav.screen() == this && !Battle.resultsShown(ui());
    }

    boolean gridFocused() {
        // A cell's landing moves the cursor to it, so a focused cell is the cursor's.
        return live() && cellId(cursorX, cursorY).equals(nav.focusedId());
    }

    /** Shift+arrow: the nearest occupied cell in that direction's 90-degree fan from the cursor. */
    void nextOccupied(Heading h) {
        ShipCombatManager m = mgr();
        int[] best = null;
        double bestAlong = Double.MAX_VALUE;
        double bestAcross = Double.MAX_VALUE;
        for (int x = 0; x < Battle.COLS; x++) {
            for (int y = 0; y < Battle.ROWS; y++) {
                if (Battle.at(m, x, y).isEmpty()) {
                    continue;
                }
                int east = x - cursorX;
                int north = cursorY - y;
                double along = h.along(east, north);
                double across = Math.abs(h.across(east, north));
                if (along <= 0 || across > along) {
                    continue;
                }
                if (along < bestAlong || (along == bestAlong && across < bestAcross)) {
                    bestAlong = along;
                    bestAcross = across;
                    best = new int[] {x, y};
                }
            }
        }
        if (best == null) {
            Speech.say(Loc.get("ui", "combat.nothing_dir", "direction", h.word()));
            return;
        }
        jump(best[0], best[1]);
    }

    private void jump(int x, int y) {
        cursorX = x;
        cursorY = y;
        nav.focusNode(cellId(x, y), true, true);
    }

    /** /: the active stack, and where it is from the cursor. */
    void speakActive() {
        CombatStack cur = mgr().currentStack();
        if (cur == null) {
            return;
        }
        Speech.say(Loc.get("ui", "combat.active_at", "stack", Battle.describe(mgr(), cur),
                "coords", Battle.position(cur.x, cur.y), "offset", Compass.offsets(cur.x - cursorX, cursorY - cur.y)));
    }

    /** Ctrl+/: the cursor to the active stack. */
    void jumpActive() {
        CombatStack cur = mgr().currentStack();
        if (cur != null) {
            jump(cur.x, cur.y);
        }
    }

    /** Shift+C. */
    void speakPosition() {
        Speech.say(Battle.position(cursorX, cursorY));
    }

    /** Space: the preview at the cursor: path length, what reaches the target, its shield and hit points. */
    void preview() {
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        CombatStack cur = m.currentStack();
        if (!Battle.playerTurn(ui, m)) {
            Speech.say(Loc.get("ui", "combat.not_your_turn"));
            return;
        }
        List<String> parts = new ArrayList<String>();
        CombatStack target = Battle.occupant(m, cursorX, cursorY);
        if (target == null) {
            if (Battle.canMove(m, cur, cursorX, cursorY)) {
                parts.add(Loc.plural("ui", "combat.preview.path", Battle.path(m, cur, cursorX, cursorY).size()));
            } else {
                parts.add(Loc.get("ui", "combat.preview.no_path"));
            }
            if (Battle.canTeleport(m, cur, cursorX, cursorY)) {
                parts.add(GameText.t("SHIP_COMBAT_ACTION_TELEPORT"));
            }
        } else if (target == cur) {
            parts.add(Battle.describe(m, cur));
        } else {
            parts.add(Battle.name(target));
            parts.add(Battle.shield(target));
            parts.add(Battle.hits(target));
            if (Battle.hostileTarget(cur, target)) {
                for (int i = 0; i < cur.numWeapons(); i++) {
                    String block = Battle.weaponBlock(cur, i, target);
                    parts.add(Loc.get("ui", "combat.labelled", "label", cur.wpnName(i),
                            "value", block == null ? Loc.get("ui", "combat.preview.ready") : block));
                }
            }
        }
        Speech.say(String.join(", ", parts));
    }

    CombatScanner scanner() {
        return scanner;
    }

    void scan(int which, int delta) {
        String said = scanner.press(mgr(), which, delta, cursorX, cursorY);
        Speech.say(said);
    }

    void scanJump() {
        int[] at = scanner.cell(mgr(), cursorX, cursorY);
        if (at == null) {
            Speech.say(rotpa.core.map.Scanner.emptyText());
            return;
        }
        jump(at[0], at[1]);
    }

    // ---- the game's own keys here, for the key help ----

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        ShipBattleUI ui = ui();
        ShipCombatManager m = mgr();
        if (ui == null || m == null) {
            return out;
        }
        if (Battle.resultsShown(ui) || Battle.finished(m)) {
            out.add(new KeyOffer("combat.game.exit", "E", GameText.t("SHIP_COMBAT_EXIT"), () -> gameKey(KeyEvent.VK_E)));
            return out;
        }
        out.add(new KeyOffer("combat.game.play", "A", GameText.t(m.autoComplete ? "SHIP_COMBAT_PAUSE_BATTLE"
                : "SHIP_COMBAT_PLAY_BATTLE"), () -> gameKey(KeyEvent.VK_A)));
        out.add(new KeyOffer("combat.game.next", "N", GameText.t("SHIP_COMBAT_NEXT"), () -> gameKey(KeyEvent.VK_N)));
        out.add(new KeyOffer("combat.game.retreat", "R", GameText.t("SHIP_COMBAT_ACTION_RETREAT"),
                () -> gameKey(KeyEvent.VK_R)));
        out.add(new KeyOffer("combat.game.stats", "C", GameText.t(ui.showTacticalInfo() ? "SHIP_COMBAT_STATS_ON"
                : "SHIP_COMBAT_STATS_OFF"), () -> gameKey(KeyEvent.VK_C)));
        out.add(new KeyOffer("combat.game.finish", "E", GameText.t("SHIP_COMBAT_AUTO_RESOLVE"),
                () -> gameKey(KeyEvent.VK_E)));
        return out;
    }

    private void gameKey(int code) {
        ShipBattleUI ui = ui();
        if (ui == null) {
            return;
        }
        narrator.beforeAction();
        ui.keyPressed(new KeyEvent(ui, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code,
                KeyEvent.CHAR_UNDEFINED));
        narrator.afterAction();
    }
}
