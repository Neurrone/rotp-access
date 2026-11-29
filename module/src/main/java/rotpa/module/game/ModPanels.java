package rotpa.module.game;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import rotp.ui.BasePanel;
import rotp.util.ModifierKeysState;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.text.HtmlLines;

/**
 * The parts every {@code BaseModPanel} shares (the setup screens and every
 * options page), read by name: its hit boxes ({@code Box}, a Rectangle whose
 * bounds the last paint set), the standard bottom buttons and the keys of
 * their labels, which change with the modifier keys held
 * (docs/frontend-inventory.md 0.3).
 */
public final class ModPanels {
    private ModPanels() {
    }

    /** The standard buttons: box field, label-key method, the hint for its right click (or null). */
    private static final String[][] BUTTONS = {
            {"defaultBox", "defaultButtonKey", null},
            {"lastBox", "lastButtonKey", null},
            {"userBox", "userButtonKey", "hint.act.user_file"},
            {"guideBox", "guideButtonKey", null},
            {"exitBox", "exitButtonKey", null},
    };

    /** A Box field's live bounds (null when there is none). */
    public static ParamNodes.Where box(Object panel, String field) {
        return () -> {
            Rectangle r = Reflect.get(panel, field);
            return r == null ? null : new Rectangle(r);
        };
    }

    /** A Box's live bounds. */
    public static ParamNodes.Where box(Rectangle box) {
        return () -> box == null ? null : new Rectangle(box);
    }

    /** Declares the standard buttons the game drew (Default, Last, User, Guide, Exit). */
    public static void buttons(GraphBuilder b, BasePanel panel, Consumer<String> feedback) {
        for (String[] button : BUTTONS) {
            if (!ParamNodes.shown(box(panel, button[0]).get())) {
                continue;
            }
            b.addItem(ControlId.structural(CompositeKey.of("mod-button", button[0])),
                    button(panel, button[0], button[1], button[2], feedback));
        }
    }

    /**
     * A painted button whose label key comes from labelMethod and changes with
     * the modifiers held: its label is the plain one, its hints name each
     * modified click by the label the game shows for it.
     */
    public static NodeVtable button(BasePanel panel, String boxField, String labelMethod, String rightHint,
            Consumer<String> feedback) {
        return new ParamNodes.Spec(panel, box(panel, boxField), feedback)
                .label(() -> buttonLabel(panel, labelMethod, ModifierKeysState.NONE))
                .hints(() -> buttonHints(panel, labelMethod, rightHint))
                .tooltip(Guide.gated(() -> boxGuide(Reflect.get(panel, boxField))))
                .type(ControlTypes.BUTTON)
                .build();
    }

    /** The label the game paints on a button with a modifier state held. */
    public static String buttonLabel(Object panel, String labelMethod, ModifierKeysState s) {
        String key = Modifiers.read(s, () -> Reflect.call(panel, labelMethod));
        return key == null ? "" : GameText.t(key);
    }

    private static final ModifierKeysState[] MODIFIED = {
            ModifierKeysState.SHIFT, ModifierKeysState.CTRL, ModifierKeysState.CTRL_SHIFT};
    private static final String[] MODIFIED_KEYS = {"hint.shift_enter", "hint.ctrl_enter", "hint.ctrl_shift_enter"};

    static List<String> buttonHints(Object panel, String labelMethod, String rightHint) {
        Hints h = Hints.of();
        Set<String> seen = new LinkedHashSet<String>();
        seen.add(buttonLabel(panel, labelMethod, ModifierKeysState.NONE));
        for (int i = 0; i < MODIFIED.length; i++) {
            String l = buttonLabel(panel, labelMethod, MODIFIED[i]);
            if (seen.add(l)) {
                h.add(MODIFIED_KEYS[i], l);
            }
        }
        if (rightHint != null) {
            h.add("hint.backslash", Loc.get("ui", rightHint));
        }
        return h.lines();
    }

    /**
     * A point inside target that the panel's own hit test resolves to target:
     * BaseModPanel.mouseMoved takes the FIRST box in its boxBaseList holding
     * the point, and boxes overlap (an empty spacer row's value box reaches
     * into the next row's label), so the centre is not always the control's.
     * Tries the centre, then a grid across the box. Panels without hit boxes
     * get the centre.
     */
    public static Point hitPoint(Object panel, Rectangle target) {
        Point center = Mouse.center(target);
        List<Rectangle> boxes = Reflect.get(panel, "boxBaseList");
        if (boxes == null || boxes.isEmpty()) {
            return center;
        }
        List<Point> candidates = new ArrayList<Point>();
        candidates.add(center);
        for (int fy = 1; fy <= 3; fy++) {
            for (int fx = 1; fx <= 7; fx++) {
                candidates.add(new Point(target.x + target.width * fx / 8, target.y + target.height * fy / 4));
            }
        }
        Rectangle[] snapshot = boxes.toArray(new Rectangle[0]);
        for (Point p : candidates) {
            for (Rectangle box : snapshot) {
                if (box.contains(p)) {
                    if (box.equals(target)) {
                        return p;
                    }
                    break; // another box wins here
                }
            }
        }
        // No box claims it (a control hit-tested some other way): its centre.
        return center;
    }

    /**
     * A Box's guide, what the game's Guide popup shows while it is hovered
     * (Box.getGuide: its parameter's guide, else its label's help), as lines.
     * The game draws it only while the Guide is on: use it through
     * {@link Guide#gated}.
     */
    public static List<String> boxGuide(Object box) {
        if (box == null) {
            return new ArrayList<String>();
        }
        String help = Reflect.call(box, "getGuide");
        return HtmlLines.lines(help);
    }
}
