package rotpa.module.game;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotp.ui.BaseText;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;

/**
 * A control the game paints as a {@link BaseText} (menu entries, links,
 * painted buttons): its text is what the game draws, it exists while the game
 * draws it (visible, with bounds from the last paint), and it is unavailable
 * while the game draws it disabled. Its clicks go to the game's own mouse
 * handler at its position, with the button and modifiers given, and focus on it
 * mirrors the hover.
 */
public final class PaintedText {
    private PaintedText() {
    }

    /** Whether the game drew it in its last paint: visible, with bounds, with text. */
    public static boolean shown(BaseText t) {
        if (t == null) {
            return false;
        }
        Boolean visible = Reflect.get(t, "visible");
        Rectangle b = t.bounds();
        String text = t.displayText();
        return (visible == null || visible) && b.width > 0 && b.height > 0 && text != null && !text.isEmpty();
    }

    public static boolean enabled(BaseText t) {
        Boolean disabled = Reflect.get(t, "disabled");
        return disabled == null || !disabled;
    }

    /**
     * A button for t on panel. hints: the control's usage hints (its other
     * clicks, as the game's own words say them), the readout's last part and
     * the control buffer's lines.
     */
    public static NodeVtable button(final BaseText t, final Component panel, final Supplier<List<String>> hints) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(t::displayText, true, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> enabled(t) ? null : Loc.get("ui", "state.unavailable"), true,
                AnnouncementKinds.ENABLED));
        if (hints != null) {
            parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        }
        vt.announcements = parts;
        vt.details = hints != null ? hints : Collections::emptyList;
        vt.searchText = t::displayText;
        vt.hotspot = new Hotspot(panel, t::bounds);
        vt.onFocus = () -> {
            if (shown(t)) {
                Mouse.hover(panel, Mouse.center(t.bounds()));
            }
        };
        vt.onClick = (button, mods) -> {
            if (!enabled(t)) {
                Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            Mouse.click(panel, Mouse.center(t.bounds()), button, mods);
        };
        return vt;
    }

    /** A plain line of painted text (credits, a version line): read, not operated. */
    public static NodeVtable text(final BaseText t) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(new NodeAnnouncement(t::displayText, true, AnnouncementKinds.LABEL));
        vt.hotspot = new Hotspot(t.panel(), t::bounds);
        return vt;
    }
}
