package rotpa.module.game;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlType;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.contracts.speech.TextFilter;

/**
 * Controls over a BaseModPanel's hit boxes (the setup screens): the game
 * keys every click off the Box under the mouse, so a control here is the
 * Box's rectangle, clicked and hovered where the last paint put it. A Box's
 * help (what the game's Guide popup and F1 show for it) is kept in the
 * control buffer.
 */
public final class ModBoxes {
    private ModBoxes() {
    }

    /** A BaseModPanel field holding a Box (or any rectangle), or null. */
    public static Rectangle box(Object panel, String field) {
        return Reflect.get(panel, field);
    }

    /** Whether the last paint gave it bounds. */
    public static boolean shown(Rectangle box) {
        return box != null && box.width > 0 && box.height > 0;
    }

    /** The Guide's description of a Box, markup cleaned; null when it has none. */
    public static String description(Rectangle box) {
        if (box == null) {
            return null;
        }
        String d = Reflect.call(box, "getDescription");
        if (d == null) {
            return null;
        }
        String clean = TextFilter.clean(d);
        return clean.trim().isEmpty() ? null : clean;
    }

    /**
     * What the game's Guide popup and F1 show for a box: its full help (the
     * parameter's, else its label's), else its description; as lines.
     */
    public static List<String> help(Rectangle box) {
        List<String> lines = ModPanels.boxHelp(box);
        if (lines.isEmpty()) {
            String d = description(box);
            if (d != null) {
                lines.add(d);
            }
        }
        return lines;
    }

    /**
     * A control for box: label read live, clicks (with modifiers) forwarded
     * at its centre, the hover mirrored on focus. hints: its other clicks.
     */
    public static NodeVtable control(final Component panel, final Rectangle box, ControlType type,
            Supplier<String> label, final Supplier<List<String>> hints) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = type;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        if (hints != null) {
            parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        }
        vt.announcements = parts;
        vt.details = () -> {
            List<String> out = new ArrayList<String>();
            if (hints != null) {
                out.addAll(hints.get());
            }
            out.addAll(help(box));
            return out;
        };
        vt.searchText = label;
        vt.hotspot = new Hotspot(panel, () -> box);
        vt.onFocus = () -> hover(panel, box);
        vt.onClick = (button, mods) -> click(panel, box, button, mods);
        return vt;
    }

    public static NodeVtable button(Component panel, Rectangle box, Supplier<String> label,
            Supplier<List<String>> hints) {
        return control(panel, box, ControlTypes.BUTTON, label, hints);
    }

    /** Left/Right on the control as the wheel over it (up = the game's next). */
    public static void wheelAdjust(final NodeVtable vt, final Component panel, final Rectangle box) {
        vt.onAdjust = (sign, large) -> {
            if (!shown(box)) {
                rotpa.contracts.ModLog.error("wheel on a box with no bounds", null);
                return;
            }
            Mouse.hover(panel, Mouse.center(box));
            Mouse.wheel(panel, Mouse.center(box), sign > 0 ? -1 : 1, 0);
        };
    }

    public static void hover(Component panel, Rectangle box) {
        if (shown(box)) {
            Mouse.hover(panel, Mouse.center(box));
        }
    }

    public static void click(Component panel, Rectangle box, int button, int mods) {
        if (!shown(box)) {
            rotpa.contracts.ModLog.error("click on a box the game has not drawn", null);
            rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        Mouse.click(panel, Mouse.center(box), button, mods);
    }

    public static List<String> none() {
        return Collections.emptyList();
    }
}
