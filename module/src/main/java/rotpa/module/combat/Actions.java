package rotpa.module.combat;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.combat.CombatStack;
import rotp.model.combat.ShipCombatManager;
import rotp.ui.combat.ShipBattleUI;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;

/**
 * The active stack's actions: which it has now (computed from the model with
 * the rules ShipBattleUI paints its action buttons by), and doing one through
 * the game's own button. The game builds those buttons only while painting
 * the hovered cell, so an action at a cell hovers that cell, paints, and
 * clicks the button the paint built ({@code clickAction}, exactly what a
 * mouse click on it runs). Turn done and Retreat are the game's N and R keys.
 */
final class Actions {
    private Actions() {
    }

    /** Whether the game's right click on this kind's button fires it without the animation. */
    static boolean quietFire(Kind k) {
        return k == Kind.FIRE_ALL || k == Kind.WEAPON || k == Kind.SPECIAL;
    }

    enum Kind {
        MOVE("ShipMoveButton", true),
        TELEPORT("ShipTeleportButton", true),
        FIRE_ALL("ShipFireAllButton", true),
        WEAPON("ShipWeaponButton", true),
        SPECIAL("ShipSpecialButton", true),
        RETREAT("ShipRetreatButton", false),
        DONE("ShipDoneButton", false);

        final String button;
        /** Whether it acts on a cell the player picks (targeting mode). */
        final boolean targeted;

        Kind(String button, boolean targeted) {
            this.button = button;
            this.targeted = targeted;
        }
    }

    /** One action of the list: a kind, and for a weapon or device its index on the stack. */
    static final class Action {
        final Kind kind;
        final int index;

        Action(Kind kind, int index) {
            this.kind = kind;
            this.index = index;
        }

        String key() {
            return kind + ":" + index;
        }

        /** The button's label, in the game's words. */
        String label(CombatStack cur) {
            switch (kind) {
                case MOVE:
                    return GameText.t("SHIP_COMBAT_ACTION_MOVE");
                case TELEPORT:
                    return GameText.t("SHIP_COMBAT_ACTION_TELEPORT");
                case FIRE_ALL:
                    return GameText.t("SHIP_COMBAT_ACTION_FIRE_ALL");
                case WEAPON:
                case SPECIAL:
                    return Battle.weaponLabel(cur, index);
                case RETREAT:
                    return GameText.t("SHIP_COMBAT_ACTION_RETREAT");
                default:
                    return GameText.t("SHIP_COMBAT_ACTION_TURN_DONE");
            }
        }

        /** The targeting instruction: what the grid's label becomes. */
        String instruction(CombatStack cur) {
            switch (kind) {
                case MOVE:
                    return Loc.get("ui", "combat.target.move");
                case TELEPORT:
                    return Loc.get("ui", "combat.target.teleport");
                case FIRE_ALL:
                    return Loc.get("ui", "combat.target.fire_all");
                default:
                    return Loc.get("ui", "combat.target.weapon", "weapon", cur.wpnName(index));
            }
        }

        /** Whether this action can be done at the cell. */
        boolean validAt(ShipCombatManager mgr, CombatStack cur, int x, int y) {
            CombatStack target = mgr.stackAt(x, y);
            switch (kind) {
                case MOVE:
                    return Battle.canMove(mgr, cur, x, y);
                case TELEPORT:
                    return Battle.canTeleport(mgr, cur, x, y);
                case FIRE_ALL:
                    return Battle.canFireAll(cur, target);
                case WEAPON:
                case SPECIAL:
                    return Battle.canUseWeapon(cur, index, target);
                default:
                    return target == cur;
            }
        }
    }

    /** The actions the active stack has right now, in the order the keymap lists them. */
    static List<Action> available(ShipCombatManager mgr) {
        List<Action> out = new ArrayList<Action>();
        CombatStack cur = mgr.currentStack();
        if (cur == null) {
            return out;
        }
        if (anyCell(mgr, cur, new Action(Kind.MOVE, 0))) {
            out.add(new Action(Kind.MOVE, 0));
        }
        if (anyCell(mgr, cur, new Action(Kind.TELEPORT, 0))) {
            out.add(new Action(Kind.TELEPORT, 0));
        }
        if (anyCell(mgr, cur, new Action(Kind.FIRE_ALL, 0))) {
            out.add(new Action(Kind.FIRE_ALL, 0));
        }
        for (int i = 0; i < cur.numWeapons(); i++) {
            Action a = new Action(cur.weapon(i).isSpecial() ? Kind.SPECIAL : Kind.WEAPON, i);
            if (anyCell(mgr, cur, a)) {
                out.add(a);
            }
        }
        if (cur.canRetreat()) {
            out.add(new Action(Kind.RETREAT, 0));
        }
        out.add(new Action(Kind.DONE, 0));
        return out;
    }

    private static boolean anyCell(ShipCombatManager mgr, CombatStack cur, Action a) {
        for (int x = 0; x < Battle.COLS; x++) {
            for (int y = 0; y < Battle.ROWS; y++) {
                if (a.validAt(mgr, cur, x, y)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The default action at a cell (Enter on the grid): move here, or fire all at the stack there. */
    static Action defaultAt(ShipCombatManager mgr, int x, int y) {
        CombatStack cur = mgr.currentStack();
        Action move = new Action(Kind.MOVE, 0);
        if (move.validAt(mgr, cur, x, y)) {
            return move;
        }
        Action fire = new Action(Kind.FIRE_ALL, 0);
        return fire.validAt(mgr, cur, x, y) ? fire : null;
    }

    /**
     * Does the action through the game. Targeted actions run the button the
     * game paints for the cell; Turn done and Retreat are the game's keys.
     * False (logged) when the game did not offer the button the model expected.
     */
    static boolean perform(ShipBattleUI ui, ShipCombatManager mgr, Action a, int x, int y) {
        return perform(ui, mgr, a, x, y, false);
    }

    /**
     * rightClick: the game's right click on the button (a weapon, device or
     * Fire All fired without its animation: ShipWeaponButton.clickAction).
     */
    static boolean perform(ShipBattleUI ui, ShipCombatManager mgr, Action a, int x, int y, boolean rightClick) {
        if (!a.kind.targeted) {
            int code = a.kind == Kind.RETREAT ? KeyEvent.VK_R : KeyEvent.VK_N;
            ui.keyPressed(new KeyEvent(ui, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code,
                    KeyEvent.CHAR_UNDEFINED));
            return true;
        }
        Object button = paintedButton(ui, mgr, a, x, y);
        if (button == null) {
            ModLog.error("combat action " + a.key() + " at " + x + "," + y
                    + ": the game painted no usable button for it; painted: " + painted(ui), null);
            return false;
        }
        Reflect.call(button, "clickAction", new Class<?>[] {boolean.class}, rightClick);
        return true;
    }

    // Hover the cell, paint it, and find the button the paint built.
    private static Object paintedButton(ShipBattleUI ui, ShipCombatManager mgr, Action a, int x, int y) {
        hoverAndPaint(ui, x, y);
        List<?> buttons = Reflect.get(ui, "shipActionButtons");
        if (buttons == null) {
            return null;
        }
        for (Object b : new ArrayList<Object>(buttons)) {
            if (!b.getClass().getSimpleName().equals(a.kind.button)) {
                continue;
            }
            if (a.kind == Kind.WEAPON && !Integer.valueOf(a.index).equals(Reflect.get(b, "index"))) {
                continue;
            }
            if (a.kind == Kind.SPECIAL && !Integer.valueOf(a.index).equals(Reflect.get(b, "weaponIndex"))) {
                continue;
            }
            return Reflect.is(b, "canUse") ? b : null;
        }
        return null;
    }

    /** The game's hover on a cell, painted at once so its action buttons exist. */
    static void hoverAndPaint(ShipBattleUI ui, int x, int y) {
        java.awt.Rectangle r = Battle.cellBounds(ui, x, y);
        if (r == null) {
            return;
        }
        Mouse.hover(ui, Mouse.center(r));
        ui.paintAllImmediately();
    }

    /** Where the game drew this action's button for the hovered cell, or null. */
    static java.awt.Rectangle paintedBounds(ShipBattleUI ui, Action a) {
        List<?> buttons = Reflect.get(ui, "shipActionButtons");
        if (buttons == null) {
            return null;
        }
        for (Object b : new ArrayList<Object>(buttons)) {
            if (!b.getClass().getSimpleName().equals(a.kind.button)) {
                continue;
            }
            Integer idx = a.kind == Kind.WEAPON ? Reflect.get(b, "index")
                    : a.kind == Kind.SPECIAL ? Reflect.get(b, "weaponIndex") : Integer.valueOf(a.index);
            if (idx != null && idx == a.index) {
                return new java.awt.Rectangle((java.awt.Rectangle) b);
            }
        }
        return null;
    }

    /**
     * The numbered tab the game draws for the action's button on the hovered
     * stack's own cell (ShipActionButton.quick): the place to hover it, since
     * the button itself may lie over another cell, and hovering that cell
     * replaces the buttons. Null when the paint built no such tab.
     */
    static java.awt.Rectangle quickBounds(ShipBattleUI ui, Action a) {
        List<?> buttons = Reflect.get(ui, "shipActionButtons");
        if (buttons == null) {
            return null;
        }
        for (Object b : new ArrayList<Object>(buttons)) {
            if (!b.getClass().getSimpleName().equals(a.kind.button)) {
                continue;
            }
            Integer idx = a.kind == Kind.WEAPON ? Reflect.get(b, "index")
                    : a.kind == Kind.SPECIAL ? Reflect.get(b, "weaponIndex") : Integer.valueOf(a.index);
            if (idx != null && idx == a.index) {
                java.awt.Rectangle q = Reflect.get(b, "quick");
                return q == null || q.isEmpty() ? null : new java.awt.Rectangle(q);
            }
        }
        return null;
    }

    // ---- dev parity: the model's rules against the buttons the paint built ----

    /** What the paint built for the hovered cell: "Kind:index:usable" per button. */
    static List<String> painted(ShipBattleUI ui) {
        List<String> out = new ArrayList<String>();
        List<?> buttons = Reflect.get(ui, "shipActionButtons");
        if (buttons == null) {
            return out;
        }
        for (Object b : new ArrayList<Object>(buttons)) {
            String name = b.getClass().getSimpleName();
            for (Kind k : Kind.values()) {
                if (k.button.equals(name)) {
                    Integer idx = k == Kind.WEAPON ? Reflect.get(b, "index")
                            : k == Kind.SPECIAL ? Reflect.get(b, "weaponIndex") : Integer.valueOf(0);
                    out.add(k + ":" + idx + ":" + (k == Kind.FIRE_ALL || Reflect.is(b, "canUse")));
                }
            }
        }
        return out;
    }

    /** The same list from the model's rules (ShipBattleUI.paintStackActions). */
    static List<String> modelled(ShipCombatManager mgr, int x, int y) {
        List<String> out = new ArrayList<String>();
        CombatStack cur = mgr.currentStack();
        CombatStack target = mgr.stackAt(x, y);
        if (target == null) {
            if (mgr.canTacticallyMoveTo(cur, x, y) && Battle.path(mgr, cur, x, y) != null) {
                out.add(Kind.MOVE + ":0:true");
            }
            if (mgr.canTeleportTo(cur, x, y)) {
                out.add(Kind.TELEPORT + ":0:true");
            }
        } else if (target == cur) {
            out.add(Kind.DONE + ":0:true");
            if (cur.canRetreat()) {
                out.add(Kind.RETREAT + ":0:true");
            }
        } else if (!target.inStasis && (target.isMonster() || target.empire() != cur.empire())) {
            if (cur.numWeapons() > 0 && !cur.isColony()) {
                out.add(Kind.FIRE_ALL + ":0:true");
            }
            for (int i = 0; i < cur.numWeapons(); i++) {
                Kind k = cur.weapon(i).isSpecial() ? Kind.SPECIAL : Kind.WEAPON;
                out.add(k + ":" + i + ":" + (Battle.weaponBlock(cur, i, target) == null));
            }
        }
        return out;
    }

    private static String lastParityKey;

    /**
     * Dev only: after the game painted its buttons for the hovered cell,
     * checks the model's rules give the same buttons; a mismatch is logged
     * once per cell and stack turn.
     */
    static void checkParity(ShipBattleUI ui, ShipCombatManager mgr) {
        if (!Boolean.getBoolean("rotpa.dev") || !Battle.playerTurn(ui, mgr)) {
            return;
        }
        Integer gx = Reflect.get(ui, "mouseGridX");
        Integer gy = Reflect.get(ui, "mouseGridY");
        if (gx == null || gy == null || gx < 0 || gy < 0 || gx >= Battle.COLS || gy >= Battle.ROWS
                || Reflect.get(ui, "currentGrid") == null) {
            return;
        }
        List<String> painted = painted(ui);
        List<String> model = modelled(mgr, gx, gy);
        if (painted.equals(model)) {
            return;
        }
        String key = gx + "," + gy + "/" + System.identityHashCode(mgr.currentStack()) + "/" + mgr.turnCounter()
                + "/" + painted + model;
        if (!key.equals(lastParityKey)) {
            lastParityKey = key;
            ModLog.error("combat action parity mismatch at " + gx + "," + gy + ": painted " + painted
                    + ", model " + model, null);
        }
    }
}
