package rotpa.module;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.text.JTextComponent;

import rotp.ui.BasePanel;
import rotp.ui.RotPUI;

/**
 * Game-touching dev-driver verbs, module-side (the host never links against
 * the game). EDT only; the dev server marshals.
 *
 * <p>/input builds a real AWT KeyEvent with the given modifiers and sends it
 * down the same path a physical key takes: the mod's dispatcher first, then,
 * if unclaimed, the game. The game's only key listener on its main window is
 * RotPUI (docs/chord-conflicts.md), so an unclaimed key is delivered to it
 * directly; this works while the game window is in the background, where AWT
 * would drop a posted event for want of a focus owner. A focused text field
 * gets the event through its own dispatch.</p>
 */
final class DevDriver {
    private DevDriver() {
    }

    private static final Map<String, Integer> VERBS = new LinkedHashMap<String, Integer>();

    static {
        VERBS.put("up", KeyEvent.VK_UP);
        VERBS.put("down", KeyEvent.VK_DOWN);
        VERBS.put("left", KeyEvent.VK_LEFT);
        VERBS.put("right", KeyEvent.VK_RIGHT);
        VERBS.put("enter", KeyEvent.VK_ENTER);
        VERBS.put("escape", KeyEvent.VK_ESCAPE);
        VERBS.put("space", KeyEvent.VK_SPACE);
        VERBS.put("tab", KeyEvent.VK_TAB);
        VERBS.put("backspace", KeyEvent.VK_BACK_SPACE);
        VERBS.put("delete", KeyEvent.VK_DELETE);
        VERBS.put("backslash", KeyEvent.VK_BACK_SLASH);
        VERBS.put("slash", KeyEvent.VK_SLASH);
        VERBS.put("period", KeyEvent.VK_PERIOD);
        VERBS.put("home", KeyEvent.VK_HOME);
        VERBS.put("end", KeyEvent.VK_END);
        VERBS.put("pageup", KeyEvent.VK_PAGE_UP);
        VERBS.put("pagedown", KeyEvent.VK_PAGE_DOWN);
        VERBS.put("plus", KeyEvent.VK_EQUALS);
        VERBS.put("minus", KeyEvent.VK_MINUS);
        for (int f = 1; f <= 12; f++) {
            VERBS.put("f" + f, KeyEvent.VK_F1 + f - 1);
        }
        for (char c = 'a'; c <= 'z'; c++) {
            VERBS.put(String.valueOf(c), KeyEvent.VK_A + (c - 'a'));
        }
        for (int d = 0; d <= 9; d++) {
            VERBS.put(String.valueOf(d), KeyEvent.VK_0 + d);
        }
        VERBS.put("ctrl", KeyEvent.VK_CONTROL);
    }

    private static boolean injecting;

    /** True while the driver itself is delivering an event (the dispatcher must not see it twice). */
    static boolean injecting() {
        return injecting;
    }

    /**
     * A verb: a key name with optional "ctrl+", "shift+", "alt+" prefixes;
     * "key:<VK code>"; "type:<text>" (typed characters); or an action id of
     * the key table ("nav.UP", "buffer.next").
     */
    static String input(String verb, RotpaInput input) {
        verb = verb.trim();
        if (verb.startsWith("type:")) {
            StringBuilder sb = new StringBuilder();
            for (char c : verb.substring(5).toCharArray()) {
                input.typedWithoutPress();
                boolean consumed = send(input, KeyEvent.KEY_TYPED, 0, KeyEvent.VK_UNDEFINED, c);
                sb.append(consumed ? '*' : '.');
            }
            return "typed: " + verb.substring(5) + " (mod consumed: " + sb + ")";
        }
        Boolean acted = input.act(verb);
        if (acted != null) {
            return "ok: action " + verb + " consumed=" + acted;
        }
        int mods = 0;
        String rest = verb.toLowerCase();
        while (true) {
            if (rest.startsWith("shift+")) {
                mods |= InputEvent.SHIFT_DOWN_MASK;
                rest = rest.substring(6);
            } else if (rest.startsWith("ctrl+")) {
                mods |= InputEvent.CTRL_DOWN_MASK;
                rest = rest.substring(5);
            } else if (rest.startsWith("alt+")) {
                mods |= InputEvent.ALT_DOWN_MASK;
                rest = rest.substring(4);
            } else {
                break;
            }
        }
        Integer code;
        if (rest.startsWith("key:")) {
            try {
                code = Integer.parseInt(rest.substring(4).trim());
            } catch (NumberFormatException e) {
                return "bad keycode: " + verb;
            }
        } else {
            code = VERBS.get(rest);
        }
        if (code == null) {
            return "unknown key '" + rest + "' (use " + VERBS.keySet() + ", key:<code>, type:<text>, or an action id)";
        }
        char ch = charFor(code, (mods & InputEvent.SHIFT_DOWN_MASK) != 0);
        if (code == KeyEvent.VK_CONTROL) {
            send(input, KeyEvent.KEY_PRESSED, InputEvent.CTRL_DOWN_MASK, code, KeyEvent.CHAR_UNDEFINED);
            send(input, KeyEvent.KEY_RELEASED, 0, code, KeyEvent.CHAR_UNDEFINED);
            return "ok: ctrl tap";
        }
        boolean consumed = send(input, KeyEvent.KEY_PRESSED, mods, code, ch);
        if (ch != KeyEvent.CHAR_UNDEFINED && (mods & (InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK)) == 0) {
            send(input, KeyEvent.KEY_TYPED, mods, KeyEvent.VK_UNDEFINED, ch);
        }
        send(input, KeyEvent.KEY_RELEASED, mods, code, ch);
        // As a keyboard does: the held modifiers are released after the key, so the
        // game's own modifier record (ModifierKeysState) does not stay pressed.
        int[][] held = {{InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_SHIFT}, {InputEvent.CTRL_DOWN_MASK,
                KeyEvent.VK_CONTROL}, {InputEvent.ALT_DOWN_MASK, KeyEvent.VK_ALT}};
        for (int[] m : held) {
            if ((mods & m[0]) != 0) {
                send(input, KeyEvent.KEY_RELEASED, 0, m[1], KeyEvent.CHAR_UNDEFINED);
            }
        }
        return "ok: " + verb + " -> VK " + code + " consumed by mod=" + consumed;
    }

    private static char charFor(int code, boolean shift) {
        if (code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) {
            char c = (char) ('a' + code - KeyEvent.VK_A);
            return shift ? Character.toUpperCase(c) : c;
        }
        if (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9) {
            return (char) ('0' + code - KeyEvent.VK_0);
        }
        switch (code) {
            case KeyEvent.VK_SPACE:
                return ' ';
            case KeyEvent.VK_ENTER:
                return '\n';
            case KeyEvent.VK_BACK_SPACE:
                return '\b';
            case KeyEvent.VK_SLASH:
                return shift ? '?' : '/';
            case KeyEvent.VK_PERIOD:
                return '.';
            case KeyEvent.VK_EQUALS:
                return shift ? '+' : '=';
            case KeyEvent.VK_MINUS:
                return '-';
            default:
                return KeyEvent.CHAR_UNDEFINED;
        }
    }

    // Returns whether the mod consumed it.
    private static boolean send(RotpaInput input, int id, int mods, int code, char ch) {
        Component target = RotpaInput.focusedTextField();
        // Under the hot-seat cover the event goes where a real one would: the
        // focused control on the cover's panel (or the panel), through the
        // focus manager, so the hot-seat desktop's own dispatcher sees it
        // (the hand-off's fresh-Enter acknowledgement, its blocking).
        Component cover = rotpa.module.multiplayer.HotSeatScreen.pane();
        if (target == null && cover != null) {
            Component owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            target = owner != null && javax.swing.SwingUtilities.isDescendingFrom(owner, cover) ? owner : cover;
        }
        if (target == null) {
            target = RotPUI.instance();
        }
        KeyEvent e = new KeyEvent(target, id, System.currentTimeMillis(), mods, code, ch);
        if (input.keyEvent(e)) {
            return true;
        }
        injecting = true;
        try {
            if (target instanceof JTextComponent || hotSeatDesktop()) {
                target.dispatchEvent(e);
            } else {
                RotPUI ui = RotPUI.instance();
                switch (id) {
                    case KeyEvent.KEY_PRESSED:
                        ui.keyPressed(e);
                        break;
                    case KeyEvent.KEY_TYPED:
                        ui.keyTyped(e);
                        break;
                    default:
                        ui.keyReleased(e);
                }
            }
        } finally {
            injecting = false;
        }
        return false;
    }

    // A hot-seat or play-by-email game: its desktop's dispatcher tracks every
    // press and release (a lost release makes the next Enter not fresh), so
    // every key goes through the focus manager as a real one does.
    private static boolean hotSeatDesktop() {
        rotp.model.game.GameSession s = rotp.model.game.GameSession.instance();
        return s != null && s.hotSeatController() != null;
    }

    /** Paints the game's main window (with its glass pane) into a PNG at path; returns the path. */
    static String screenshot(String path) throws Exception {
        // The root pane: the content and the frame's glass pane on top of it,
        // where the game draws its overlays (help bubbles, option pages).
        JFrame frame = rotp.Rotp.getFrame();
        Component content = frame.getRootPane();
        BufferedImage img = new BufferedImage(Math.max(1, content.getWidth()), Math.max(1, content.getHeight()),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            content.paint(g);
        } finally {
            g.dispose();
        }
        ImageIO.write(img, "png", new File(path));
        return path;
    }

    /** What the game shows: RotPUI's selected panel, its glass pane, the map overlay. */
    static String gameState() {
        StringBuilder sb = new StringBuilder();
        RotPUI ui = RotPUI.instance();
        if (ui == null) {
            return "game UI not created yet\n";
        }
        // The panel the game shows (GameScreen.shownPanel); its selected-panel record too when that differs.
        BasePanel panel = rotpa.module.screens.GameScreen.shownPanel();
        sb.append("panel: ").append(panel == null ? "none" : panel.getClass().getName()).append('\n');
        if (panel != ui.selectedPanel()) {
            sb.append("game's selected panel (stale record): ")
                    .append(ui.selectedPanel() == null ? "none" : ui.selectedPanel().getClass().getName()).append('\n');
        }
        BasePanel glass = ui.glassPane();
        sb.append("glass pane: ").append(glass == null ? "none" : glass.getClass().getName()).append('\n');
        if (panel instanceof BasePanel && panel.glassPane() != null) {
            sb.append("panel glass pane: ").append(panel.glassPane().getClass().getName()).append('\n');
        }
        if (panel instanceof rotp.ui.main.MainUI) {
            sb.append("map overlay: ").append(overlayName((rotp.ui.main.MainUI) panel)).append('\n');
        }
        sb.append("turn running: ").append(rotp.model.game.GameSession.performingTurn()).append('\n');
        Component owner = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        sb.append("focus owner: ").append(owner == null ? "none" : owner.getClass().getName()).append('\n');
        return sb.toString();
    }

    private static String overlayName(rotp.ui.main.MainUI main) {
        Object o = main.overlay();
        return o == null ? "none" : o.getClass().getSimpleName();
    }

    /**
     * Dev verb /hoveraudit: every control of the current screen landed on as
     * the mod lands on it (its onFocus, then the default hover unless that
     * hovered by itself), reporting where the hover went against where the
     * game draws the control (its hotspot). Lines: OK, NO-HOVER (drawn but
     * nothing hovered), OUTSIDE (hovered outside every area it claims),
     * NOT-DRAWN (a hotspot with nothing drawn now), NO-HOTSPOT (no place on
     * screen), PASSIVE (drawn, and deliberately not hovered: the map cursor's
     * cell). Focus is landed on again where it was at the end.
     */
    static String hoverAudit(rotpa.core.nav.GraphNavigator nav) {
        java.awt.Component root = rotp.Rotp.getFrame() == null ? null
                : ((javax.swing.JFrame) rotp.Rotp.getFrame()).getRootPane();
        StringBuilder sb = new StringBuilder();
        String[] names = {"OK", "NO-HOVER", "OUTSIDE", "NOT-DRAWN", "NO-HOTSPOT", "SELECTS", "PASSIVE"};
        int[] counts = new int[names.length];
        rotpa.core.graph.GraphNode was = nav.focusedNode();
        java.util.List<rotpa.core.graph.GraphNode> nodes = new java.util.ArrayList<rotpa.core.graph.GraphNode>();
        java.util.Map<rotpa.core.graph.GraphNode, java.util.List<java.awt.Rectangle>> drawn =
                new java.util.IdentityHashMap<rotpa.core.graph.GraphNode, java.util.List<java.awt.Rectangle>>();
        // Where each is drawn, read before any landing: the screen as the player has it.
        for (rotpa.core.graph.GraphNode n : nav.renderedNodes()) {
            if (!n.focusable || n.vtable == null) {
                continue;
            }
            nodes.add(n);
            Object hs = n.vtable.hotspot;
            drawn.put(n, hs instanceof rotpa.module.game.Hotspot && root != null
                    ? ((rotpa.module.game.Hotspot) hs).all(root) : null);
        }
        for (rotpa.core.graph.GraphNode n : nodes) {
            java.util.List<java.awt.Rectangle> areas = drawn.get(n);
            int verdict;
            if (areas == null) {
                verdict = 4;
            } else if (areas.isEmpty()) {
                verdict = 3;
            } else if (rotpa.module.game.Hotspot.isPassive(n.vtable.hotspot)) {
                verdict = 6;
            } else if (n.vtable.onFocus != null && (n.vtable.controlType == rotpa.core.graph.ControlTypes.TAB
                    || n.vtable.selected != null)) {
                // Landing on it changes the selection (a tab opens, an empire is chosen):
                // not landed on here, so the rest is measured on the same screen.
                verdict = 5;
            } else {
                long before = rotpa.module.game.Mouse.hovers();
                land(n);
                java.awt.Point p = rotpa.module.game.Mouse.hovers() == before ? null
                        : rotpa.module.game.Mouse.lastHoverIn(root);
                // Where it is drawn after its landing (a landing that scrolls moves it).
                java.util.List<java.awt.Rectangle> now = ((rotpa.module.game.Hotspot) n.vtable.hotspot).all(root);
                if (!now.isEmpty()) {
                    areas = now;
                }
                verdict = p == null ? 1 : 2;
                for (java.awt.Rectangle r : areas) {
                    if (p != null && r.contains(p)) {
                        verdict = 0;
                    }
                }
            }
            counts[verdict]++;
            if (verdict != 0 && verdict != 5 && verdict != 6) {
                sb.append(names[verdict]).append("  ").append(n.id).append("  ")
                        .append(String.valueOf(rotpa.core.graph.GraphAnnouncer.composeFull(n)).replace(NL, ' '))
                        .append(NL);
            }
        }
        if (was != null) {
            land(was);
        }
        StringBuilder head = new StringBuilder("screen ").append(nav.screen() == null ? "none" : nav.screen().key());
        for (int i = 0; i < names.length; i++) {
            head.append("  ").append(names[i]).append(' ').append(counts[i]);
        }
        return head.append(NL).append(sb).toString();
    }

    private static final char NL = (char) 10;

    // A landing's hover as the mod makes it (RotpaModule.tickHover).
    private static void land(rotpa.core.graph.GraphNode n) {
        long before = rotpa.module.game.Mouse.hovers();
        if (n.vtable.onFocus != null) {
            try {
                n.vtable.onFocus.run();
            } catch (Throwable t) {
                rotpa.contracts.ModLog.error("hover audit: onFocus failed for " + n.id, t);
            }
        }
        if (rotpa.module.game.Mouse.hovers() == before && !rotpa.module.game.Hotspot.isPassive(n.vtable.hotspot)) {
            rotpa.module.game.Mouse.hoverAt(n.vtable.hotspot);
        }
    }
}
